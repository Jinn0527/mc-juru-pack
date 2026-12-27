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
    private final CompletableFuture<BufferedImage> loading;
    private DynamicTexture texture;
    private AlbumMotion cached;
    private int side;

    CutMonitor(int slot,AlbumPhoto.Crop crop,boolean previous){
        this.slot=slot;
        id=Identifier.parse("jurumarble_ui:album/monitor_"+(previous?"previous":"current"));
        loading=CompletableFuture.supplyAsync(()->{
            try{
                if(crop==null){
                    try(var stream=getClass().getResourceAsStream("/album/"+slot+".jpg")){
                        return ImageIO.read(stream);
                    }
                }
                var image=crop.photo().read();
                int w=image.getWidth(),h=image.getHeight(),s=crop.side(w,h);
                var square=image.getSubimage(crop.pos(w,s,crop.x()),crop.pos(h,s,crop.y()),s,s);
                int n=Math.clamp(s,64,1280);
                return AlbumImages.resize(square,n,n);
            }catch(Exception ex){return null;}
        },Album.WORK);
    }
    boolean draw(GuiGraphicsExtractor g,AlbumMotion m,int frame,boolean still){
        if(texture==null){
            var image=loading.getNow(null);
            if(image==null)return false;
            side=image.getWidth();
            texture=new DynamicTexture("Album cut monitor",side,side+FinaleShots.ROWS,false);
            Minecraft.getInstance().getTextureManager().register(id,texture);
            var pixels=texture.getPixels();
            int[] row=new int[side];
            for(int y=0;y<side;y++){
                image.getRGB(0,y,side,1,row,0,side);
                for(int x=0;x<side;x++)pixels.setPixel(x,y,row[x]);
            }
        }
        if(!m.equals(cached)){
            FinaleShots.path(texture.getPixels().getPixelBytes(),side,slot,m);
            texture.upload();
            cached=m;
        }
        ReunionFilm.editor(g,texture.getTextureView(),frame,still);
        return true;
    }
    public void close(){
        loading.cancel(false);
        if(texture!=null)Minecraft.getInstance().getTextureManager().release(id);
    }
}
