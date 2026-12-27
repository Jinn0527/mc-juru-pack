package kr.jurumarble.ui;

import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/** Private playback, without touching the shared event's decoder, artwork or audio clock. */
final class AlbumPreview implements AutoCloseable {
    private static final Identifier ID=Identifier.parse("jurumarble_ui:album/film");
    private FinaleStream movie;
    private DynamicTexture screen;
    private volatile boolean failed,ready;
    private long started;
    AlbumPreview(){
        Path file=Minecraft.getInstance().gameDirectory.toPath().resolve("juru-media/film.jf");
        if(Files.isRegularFile(file))movie=new FinaleStream(file,()->ready=true,e->failed=true);
        else failed=true;
    }
    int frame(){
        if(!ready&&!failed)return -1;
        if(started==0)started=System.nanoTime();
        return (int)((System.nanoTime()-started)*6e-8);
    }
    boolean draw(GuiGraphicsExtractor g,int frame,AlbumDraft d){
        if(failed||frame<0)return false;
        if(screen==null){
            screen=new DynamicTexture("Private album preview",FinaleStream.SIDE,FinaleStream.SIDE,false);
            Minecraft.getInstance().getTextureManager().register(ID,screen);
        }
        if(movie.read(frame,screen.getPixels().getPixelBytes())>=0)screen.upload();
        int slot=FinaleShots.cut(frame);
        double t=frame/60.;
        if(AlbumDraft.editable(slot)&&d.slots[slot]!=null){
            double k=(frame-FinaleShots.START[slot-1])/(double)(FinaleShots.START[slot]-FinaleShots.START[slot-1]);
            float side=Math.min(g.guiWidth(),g.guiHeight());
            int size=Math.round(side/FinaleShots.crop(slot,k*k*(3-2*k)));
            int x=(g.guiWidth()-size)/2,y=(g.guiHeight()-size)/2;
            int a=(int)((g.guiWidth()-side)/2),b=(int)((g.guiHeight()-side)/2);
            g.enableScissor(a,b,a+(int)side,b+(int)side);
            d.slots[slot].draw(g,x,y,size);
            g.disableScissor();
        }else ReunionFilm.finale(g,screen.getTextureView(),t);
        return true;
    }
    @Override public void close(){
        if(movie!=null)movie.close();
        if(screen!=null)Minecraft.getInstance().getTextureManager().release(ID);
    }
}
