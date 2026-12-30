package kr.jurumarble.ui;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.FilterMode;
import java.awt.image.*;
import java.util.*;
import java.util.concurrent.*;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import net.minecraft.client.renderer.RenderPipelines;

/** 0.3 seconds of world-only samples, starting with the local shutter. */
final class LiveCapture {
    private static final long SECOND=1_000_000_000L;
    private static Shot shot;
    private static final ExecutorService READS=Executors.newSingleThreadExecutor(
        Thread.ofPlatform().daemon().name("Live frame conversion").factory());
    private record Sample(long stamp,CompletableFuture<BufferedImage> data){}
    private static final class Shot {
        final long start=System.nanoTime();
        final Object world;
        final TextureTarget target;
        final ArrayList<Sample> samples=new ArrayList<>(31);
        final CompletableFuture<BufferedImage[]> result=new CompletableFuture<>();
        int next;
        Shot(RenderTarget src,Object world){
            this.world=world;
            double scale=Math.min(1,Math.min(1920./Math.max(src.width,src.height),1200./Math.min(src.width,src.height)));
            int w=Math.max(16,(int)Math.round(src.width*scale)),h=Math.max(16,(int)Math.round(src.height*scale));
            target=new TextureTarget("Live photo",w,h,GpuFormat.RGBA8_UNORM,null);
        }
        void read(RenderTarget src,long elapsed){
            copy(src,target);
            samples.add(new Sample(elapsed,download(target)));
        }
        void finish(){
            if(samples.size()<3){result.complete(null);return;}
            var all=samples.stream().map(Sample::data).toArray(CompletableFuture[]::new);
            CompletableFuture.allOf(all).orTimeout(4,TimeUnit.SECONDS).whenCompleteAsync((unused,error)->{
                if(error!=null){result.complete(null);return;}
                try{
                    var frames=new BufferedImage[LiveFilm.LAST+1];
                    for(int i=0;i<=LiveFilm.LAST;i++){
                        long t=Math.min(i,LiveFilm.SHORT_LAST)*SECOND/60;
                        Sample best=samples.getFirst();
                        for(var item:samples)if(Math.abs(item.stamp-t)<Math.abs(best.stamp-t))best=item;
                        frames[i]=best.data.join();
                    }
                    result.complete(frames);
                }catch(RuntimeException ex){result.complete(null);}
            },Album.WORK);
        }
    }
    // Read whole rows at once. Only the mapped buffer access belongs on the GPU callback.
    static CompletableFuture<BufferedImage> original(RenderTarget src){
        try{
            if(src.getColorTexture().getFormat()==GpuFormat.RGBA8_UNORM)return download(src);
        }catch(RuntimeException ignored){}
        var result=new CompletableFuture<BufferedImage>();
        net.minecraft.client.Screenshot.takeScreenshot(src,img->READS.execute(()->{
            try(img){
                int w=img.getWidth(),h=img.getHeight();
                var rgb=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
                var pixels=((DataBufferInt)rgb.getRaster().getDataBuffer()).getData();
                for(int y=0;y<h;y++)for(int x=0;x<w;x++)pixels[y*w+x]=img.getPixel(x,y);
                result.complete(rgb);
            }catch(RuntimeException ex){result.completeExceptionally(ex);}
        }));
        return result;
    }
    private static CompletableFuture<BufferedImage> download(RenderTarget src){
        var future=new CompletableFuture<BufferedImage>();
        int w=src.width,h=src.height;
        var device=RenderSystem.getDevice();
        var texture=src.getColorTexture();
        var buf=device.createBuffer(()->"Album readback",GpuBuffer.USAGE_MAP_READ|GpuBuffer.USAGE_COPY_DST,4L*w*h);
        try{
            device.createCommandEncoder().copyTextureToBuffer(texture,buf,0,()->{
                try(buf;var view=buf.map(true,false)){
                    var rgb=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
                    int[] pixels=((DataBufferInt)rgb.getRaster().getDataBuffer()).getData();
                    var source=view.data().order(java.nio.ByteOrder.LITTLE_ENDIAN).asIntBuffer();
                    for(int y=0;y<h;y++)source.get(y*w,pixels,(h-1-y)*w,w);
                    READS.execute(()->{
                        for(int i=0;i<pixels.length;i++){
                            int v=pixels[i];
                            pixels[i]=((v&255)<<16)|(v&0xff00)|((v>>>16)&255);
                        }
                        future.complete(rgb);
                    });
                }catch(RuntimeException e){future.completeExceptionally(e);}
            },0);
        }catch(RuntimeException e){buf.close();throw e;}
        return future;
    }
    static boolean recording(){return shot!=null;}
    static void reset(){
        var active=shot;
        shot=null;
        if(active==null)return;
        active.result.complete(null);
        active.target.destroyBuffers();
    }
    static void copy(RenderTarget from,RenderTarget to){
        try(var pass=RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                ()->"Album sample",to.getColorTextureView(),Optional.empty())){
            pass.setPipeline(RenderSystem.getCompiledPipeline(RenderPipelines.TRACY_BLIT));
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("InSampler",from.getColorTextureView(),RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
            pass.draw(3,1,0,0);
        }
    }
    static CompletableFuture<BufferedImage[]> sample(RenderTarget src,Object level,boolean shutter){
        if(shot==null&&!shutter)return null;
        try{
            if(shot!=null&&(shot.world!=level||shot.result.isDone()||shutter))reset();
            if(shutter)shot=new Shot(src,level);
            var active=shot;
            if(active==null)return null;
            long elapsed=shutter?0:System.nanoTime()-active.start;
            if(elapsed*60>=active.next*SECOND){
                active.read(src,Math.min(elapsed,SECOND*LiveFilm.SHORT_LAST/60));
                active.next=(int)(elapsed*60/SECOND)+1;
            }
            if(elapsed>=SECOND*LiveFilm.SHORT_LAST/60){
                shot=null;
                active.target.destroyBuffers();
                active.finish();
            }
            return shutter?active.result.completeOnTimeout(null,6,TimeUnit.SECONDS):null;
        }catch(RuntimeException ex){
            reset();
            org.slf4j.LoggerFactory.getLogger("jurumarble_ui").warn("Live photo unavailable, using stills",ex);
            return null;
        }
    }
}
