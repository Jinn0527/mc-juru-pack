package kr.jurumarble.ui;

import java.awt.image.BufferedImage;
import java.util.concurrent.CompletableFuture;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/** The editor and finale sample the same frame data and transition shader. */
final class CutMonitor implements AutoCloseable {
    private final int slot;
    private final Identifier id;
    private CompletableFuture<Prepared> loading;
    private record Prepared(int side,int[] rgba){
        static Prepared convert(BufferedImage image){
            if(image==null)return null;
            int n=image.getWidth();
            int[] p=image.getRGB(0,0,n,n,null,0,n);
            for(int i=0;i<p.length;i++){
                int c=p[i];
                p[i]=(c&0xff00ff00)|((c>>>16)&255)|((c&255)<<16);
            }
            return new Prepared(n,p);
        }
    }
    private DynamicTexture texture;
    private AlbumMotion cached;
    private int side;
    private final int grid;

    CutMonitor(int slot,AlbumPhoto.Crop crop,boolean previous){
        this.slot=slot;
        grid=crop==null?0:crop.photo().grid();
        id=Identifier.parse("jurumarble_ui:album/monitor_"+(previous?"previous":"current"));
        loading=CompletableFuture.supplyAsync(()->{
            try{
                if(crop==null){
                    try(var stream=getClass().getResourceAsStream("/album/"+slot+".jpg")){
                        return ImageIO.read(stream);
                    }
                }
                if(grid==6)return LiveFilm.read(crop.photo().jpeg).monitor(crop);
                if(grid!=0)return LivePhoto.crop(crop,grid==8?640:480);
                var image=crop.photo().read();
                int w=image.getWidth(),h=image.getHeight(),s=crop.side(w,h);
                var square=image.getSubimage(crop.pos(w,s,crop.x()),crop.pos(h,s,crop.y()),s,s);
                int n=Math.clamp(s,64,1280);
                return AlbumImages.resize(square,n,n);
            }catch(Exception ex){return null;}
        },Album.WORK).thenApplyAsync(Prepared::convert,Album.WORK);
    }
    boolean draw(GuiGraphicsExtractor g,AlbumMotion m,int frame,boolean still){
        if(texture==null){
            var image=loading.getNow(null);
            if(image==null)return false;
            loading=null;
            side=image.side();
            texture=new DynamicTexture("Album cut monitor",side,side+FinaleShots.ROWS,false);
            Minecraft.getInstance().getTextureManager().register(id,texture);
            texture.getPixels().getPixelBytes().order(java.nio.ByteOrder.LITTLE_ENDIAN).asIntBuffer().put(image.rgba());
        }
        if(!m.equals(cached)){
            var pixels=texture.getPixels().getPixelBytes();
            FinaleShots.path(pixels,side,slot,m,grid);
            if(cached==null)texture.upload();
            else{
                // Only the camera and time lookup rows change while dragging.
                int rows=((FinaleShots.START[slot]-FinaleShots.START[slot-1])*3+side-1)/side;
                com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder().writeToTexture(
                    texture.getTexture(),pixels.slice(side*side*4,rows*side*4),0,0,0,side,side,rows);
            }
            cached=m;
        }
        ReunionFilm.editor(g,texture.getTextureView(),frame,still);
        return true;
    }
    void filmstrip(GuiGraphicsExtractor g,int x,int y,int sourceEnd){
        if(texture==null||grid==0)return;
        float height=side/(float)(side+FinaleShots.ROWS);
        for(int i=0;i<8;i++){
            int frame=Math.round(i*(grid==8?60:grid==6?sourceEnd:15)/7f);
            float size=1f/grid;
            AlbumPhoto.blit(g,id,x+24*i,y,24,(frame%grid)*size,(frame/grid)*size*height,size,size*height);
        }
    }
    public void close(){
        if(loading!=null)loading.cancel(false);
        if(texture!=null)Minecraft.getInstance().getTextureManager().release(id);
    }
}
