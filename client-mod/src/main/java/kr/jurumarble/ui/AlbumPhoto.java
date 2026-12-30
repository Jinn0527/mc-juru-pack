package kr.jurumarble.ui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import kr.jurumarble.ui.mixin.GuiBlitInvoker;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.concurrent.*;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

final class AlbumPhoto {
    static final Identifier SHEET=Identifier.parse("jurumarble_ui:textures/film/album.png");
    static int serial;
    final int sharedId;
    byte[] jpeg;
    // Only the crop affects JPEG pixels. Timeline edits replace the small trailer.
    private record Cached(double x,double y,double zoom,byte[] base){}
    private volatile java.lang.ref.SoftReference<Cached> cached=new java.lang.ref.SoftReference<>(null);
    private record Rendered(double x,double y,double zoom,byte[] base){}
    private volatile java.lang.ref.SoftReference<Rendered> rendered=new java.lang.ref.SoftReference<>(null);
    private boolean requested;
    private int filled;
    private volatile int gridHint=-1;
    void part(java.nio.ByteBuffer b){
        int n=b.getInt(),offset=b.getInt();
        if(n<1||n>LiveFilm.MAX||offset!=filled||b.remaining()>n-offset)return;
        if(offset==0){gridHint=-1;cached.clear();jpeg=new byte[n];}
        if(jpeg==null||jpeg.length!=n)return;
        filled+=b.remaining();b.get(jpeg,offset,filled-offset);
    }
    int grid(){
        if(!fetched())return 0;
        if(gridHint>=0)return gridHint;
        if(LiveFilm.read(jpeg)!=null)return gridHint=LiveFilm.GRID;
        var sheet=LivePhoto.sheet(jpeg);
        return gridHint=sheet==null?0:sheet.grid();
    }
    int sourceEnd(){
        var movie=grid()==LiveFilm.GRID?LiveFilm.read(jpeg):null;
        return movie==null?60:movie.sourceEnd();
    }
    AlbumMotion initial(int slot){
        var path=AlbumMotion.initial(slot,grid());
        int end=sourceEnd();
        return end==LiveFilm.SHORT_LAST?path.trim(new AlbumMotion.Span(0,end,end)):path;
    }
    boolean live(){return grid()!=0;}
    boolean fetched(){return jpeg!=null&&filled==jpeg.length;}
    private final Identifier id=Identifier.parse("jurumarble_ui:album/"+(++serial));
    private CompletableFuture<BufferedImage> loading;
    private boolean failed;
    private int width,height;
    AlbumPhoto(int id,byte[] jpeg){sharedId=id;this.jpeg=jpeg;filled=jpeg==null?0:jpeg.length;}
    BufferedImage read()throws IOException{
        var image=ImageIO.read(new ByteArrayInputStream(jpeg));
        if(image==null)throw new IOException();
        return image;
    }
    // Only the active preview needs a second, full-resolution texture.
    private static AlbumPhoto detail;
    private static final Identifier FULL=Identifier.parse("jurumarble_ui:album/detail");
    private static CompletableFuture<BufferedImage> decoding;
    private static int fullWidth,fullHeight;
    static void clearDetail(){
        if(fullWidth>0)Minecraft.getInstance().getTextureManager().release(FULL);
        if(decoding!=null)decoding.cancel(false);
        decoding=null;detail=null;fullWidth=fullHeight=0;
    }
    private boolean full(){
        if(detail!=this){
            clearDetail();
            detail=this;
            decoding=CompletableFuture.supplyAsync(()->{
                try{
                    if(sharedId>=0)return read();
                    try(var stream=AlbumPhoto.class.getResourceAsStream("/album/"+(-sharedId)+".jpg")){
                        return ImageIO.read(stream);
                    }
                }catch(Exception ex){return null;}
            },Album.WORK);
        }
        if(decoding!=null&&decoding.isDone()){
            var image=decoding.getNow(null);decoding=null;
            if(image!=null){
                upload(FULL,image);fullWidth=image.getWidth();fullHeight=image.getHeight();
            }
        }
        return fullWidth>0;
    }
    static void blit(GuiGraphicsExtractor g,Identifier id,int x,int y,int size,float u,float v,float w,float h){
        var view=Minecraft.getInstance().getTextureManager().getTexture(id).getTextureView();
        ((GuiBlitInvoker)g).jurumarble$blit(RenderPipelines.GUI_TEXTURED,view,
            RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR),
            x,y,x+size,y+size,u,u+w,v,v+h,0xffffffff);
    }
    void release(){
        if(detail==this)clearDetail();
        if(width!=0)Minecraft.getInstance().getTextureManager().release(id);
        width=height=0;
        if(loading!=null)loading.cancel(false);
        loading=null;
    }
    private boolean ready(){
        if(!fetched()){
            if(!requested){requested=true;Album.send(14,sharedId);}
            return false;
        }
        if(width>0)return true;
        if(failed)return false;
        if(loading==null)loading=CompletableFuture.supplyAsync(()->{
            try{
                var im=read();int w=im.getWidth(),h=im.getHeight();
                double f=Math.min(1,512.0/Math.max(w,h));
                return AlbumImages.resize(im,Math.max(1,(int)(w*f)),Math.max(1,(int)(h*f)));
            }catch(Exception ex){return null;}
        },Album.WORK);
        if(!loading.isDone())return false;
        var image=loading.getNow(null);loading=null;
        if(image==null){failed=true;return false;}
        width=image.getWidth();height=image.getHeight();
        upload(id,image);
        return true;
    }
    private static void upload(Identifier id,BufferedImage image){
        int width=image.getWidth(),height=image.getHeight();
        var tex=new DynamicTexture("Album",width,height,false);
        var pixels=tex.getPixels();
        int[] row=new int[width];
        for(int y=0;y<height;y++){
            image.getRGB(0,y,width,1,row,0,width);
            for(int x=0;x<width;x++)pixels.setPixel(x,y,row[x]);
        }
        tex.upload();Minecraft.getInstance().getTextureManager().register(id,tex);
    }
    static void original(GuiGraphicsExtractor g,int slot,int x,int y,int size){
        int i=slot-1;
        if(size>64){
            var frame=detail!=null&&detail.sharedId==-slot?detail:new AlbumPhoto(-slot,null);
            if(frame.full()){blit(g,FULL,x,y,size,0,0,1,1);return;}
        }
        blit(g,SHEET,x,y,size,(i%5*192+.5f)/960,(i/5*192+.5f)/960,191f/960,191f/960);
    }
    record Crop(AlbumPhoto photo,double x,double y,double zoom,AlbumMotion motion){
        Crop(AlbumPhoto p){this(p,.5,.5,1,p.sharedId==0?AlbumMotion.read(p.jpeg):null);}
        int side(int w,int h){return Math.max(1,(int)(Math.min(w,h)/zoom));}
        int pos(int w,int size,double center){return Math.clamp((int)Math.round(w*center-size*.5),0,w-size);}
        Crop adjust(double dx,double dy,double factor){
            int w=photo.width,h=photo.height;
            if(w==0)return this;
            double z=Math.clamp(zoom*factor,1,4),s=Math.min(w,h)/z;
            return new Crop(photo,Math.clamp(x-dx*s/w,s/2/w,1-s/2/w),Math.clamp(y-dy*s/h,s/2/h,1-s/2/h),z,motion);
        }
        Crop animated(AlbumMotion m){return new Crop(photo,x,y,zoom,m);}
        AlbumMotion path(int slot){return motion==null?photo.initial(slot):motion;}
        void draw(GuiGraphicsExtractor g,int left,int top,int size){
            draw(g,left,top,size,motion==null?new AlbumMotion.View(.5,.5,1):motion.start());
        }
        void draw(GuiGraphicsExtractor g,int left,int top,int size,AlbumMotion.View v){
            if(!photo.ready()){
                g.fill(left,top,left+size,top+size,photo.failed?0xff8a3931:0xff665848);
                return;
            }
            boolean large=size>64&&photo.full();
            int w=large?fullWidth:photo.width,h=large?fullHeight:photo.height,s=side(w,h);
            float a=(float)(s*v.size());
            blit(g,large?FULL:photo.id,left,top,size,(float)(pos(w,s,x)+v.x()*s-a/2)/w,
                (float)(pos(h,s,y)+v.y()*s-a/2)/h,a/w,a/h);
        }
        // The same baked shot can be reused after a keyframe edit or a move to an equal-length slot.
        byte[] forSlot(int slot,boolean bake)throws IOException{
            var film=LiveFilm.read(photo.jpeg);
            if(film==null)return encode();
            var span=path(slot).span();
            int frames=span.duration(FinaleShots.START[slot]-FinaleShots.START[slot-1]);
            var cached=photo.rendered.get();
            if(cached!=null&&cached.x==x&&cached.y==y&&cached.zoom==zoom
                &&cached.base.length+AlbumMotion.bytes(motion)<=FinaleShots.MAX_BYTES
                &&AlbumVideo.matches(AlbumVideo.read(LiveFilm.read(cached.base)),span,frames))
                return AlbumMotion.attach(cached.base,motion);
            if(photo.sharedId==0&&zoom==1&&AlbumVideo.matches(AlbumVideo.read(film),span,frames)
                &&photo.jpeg.length-AlbumMotion.trailer(photo.jpeg)+AlbumMotion.bytes(motion)<=FinaleShots.MAX_BYTES)
                return AlbumMotion.attach(photo.jpeg,motion);
            if(!bake||frames<2||!AlbumVideo.available())return encode();
            try{
                int limit=FinaleShots.MAX_BYTES-AlbumMotion.bytes(motion);
                var im=photo.read();int w=im.getWidth(),h=im.getHeight(),s=side(w,h);
                var square=im.getSubimage(pos(w,s,x),pos(h,s,y),s,s);
                byte[] cover=AlbumImages.encode(square,FinaleShots.MAX_SIDE,360000);
                var rendered=AlbumVideo.bake(film,this,slot,cover,limit);
                if(rendered!=null){
                    photo.rendered=new java.lang.ref.SoftReference<>(new Rendered(x,y,zoom,rendered));
                    return AlbumMotion.attach(rendered,motion);
                }
            }catch(IOException|RuntimeException ex){
                System.err.println("Album AVC fallback: "+ex.getClass().getSimpleName());
            }
            return encode();
        }
        byte[] encode()throws IOException{
            if(photo.sharedId==0&&zoom==1&&photo.jpeg.length-AlbumMotion.trailer(photo.jpeg)+AlbumMotion.bytes(motion)<=FinaleShots.MAX_BYTES)
                return AlbumMotion.attach(photo.jpeg,motion);
            var hit=photo.cached.get();
            if(hit!=null&&x==hit.x&&y==hit.y&&zoom==hit.zoom&&hit.base.length+AlbumMotion.bytes(motion)<=FinaleShots.MAX_BYTES)
                return AlbumMotion.attach(hit.base,motion);
            var im=photo.read();int w=im.getWidth(),h=im.getHeight(),s=side(w,h);
            int limit=FinaleShots.MAX_BYTES-AlbumMotion.bytes(motion);
            if(!photo.live()&&w==h&&s==w&&w<=FinaleShots.MAX_SIDE&&photo.jpeg.length<=FinaleShots.MAX_BYTES){
                var tagged=AlbumMotion.attach(photo.jpeg,motion);
                if(tagged.length<=FinaleShots.MAX_BYTES&&(AlbumMotion.read(tagged)!=null)==(motion!=null))return tagged;
            }
            var square=im.getSubimage(pos(w,s,x),pos(h,s,y),s,s);
            if(photo.live()){
                byte[] cover=AlbumImages.encode(square,FinaleShots.MAX_SIDE,Math.min(450000,limit/4));
                var movie=LiveFilm.read(photo.jpeg);
                if(movie!=null){
                    byte[] clip=movie.crop(this,cover,limit);
                    photo.cached=new java.lang.ref.SoftReference<>(new Cached(x,y,zoom,clip));
                    return AlbumMotion.attach(clip,motion);
                }
                var strip=LivePhoto.crop(this,640);
                byte[] sheet=LivePhoto.encode(strip,limit-cover.length-10,photo.grid());
                byte[] base=LivePhoto.join(cover,sheet,photo.grid());
                photo.cached=new java.lang.ref.SoftReference<>(new Cached(x,y,zoom,base));
                return AlbumMotion.attach(base,motion);
            }
            return AlbumMotion.attach(AlbumImages.encode(square,FinaleShots.MAX_SIDE,limit),motion);
        }
    }
}
