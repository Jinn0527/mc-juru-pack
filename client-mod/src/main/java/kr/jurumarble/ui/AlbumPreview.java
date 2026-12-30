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
    private final FinaleShots shots=new FinaleShots("jurumarble_ui:album/preview-shot");
    private final java.util.Map<Integer,java.util.concurrent.CompletableFuture<byte[]>> preparing=new java.util.HashMap<>();
    private FinaleStream movie;
    private DynamicTexture screen;
    private volatile boolean failed,ready;
    private long started;
    AlbumPreview(AlbumDraft draft){
        for(int i=2;i<=24;i++){
            var crop=draft.slots[i];
            if(crop==null)continue;
            int slot=i;
            preparing.put(i,java.util.concurrent.CompletableFuture.supplyAsync(()->{
                try{return crop.forSlot(slot,false);}catch(Exception ex){return null;}
            },Album.WORK));
        }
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
        int decoded=movie.read(frame,screen.getPixels().getPixelBytes());
        for(var it=preparing.entrySet().iterator();it.hasNext();){
            var e=it.next();
            if(!e.getValue().isDone())continue;
            byte[] data=e.getValue().getNow(null);
            if(data!=null)shots.receive(new FinaleShots.Part(e.getKey(),data.length,0,data));
            it.remove();
        }
        var alternate=shots.frame(frame);
        double t=frame/60.;
        int slot=FinaleShots.cut(frame);
        if(decoded>=0&&!shots.blending(frame))screen.upload();
        if(alternate!=null)shots.draw(g,screen.getTextureView(),null,t,frame);
        else if(AlbumDraft.editable(slot)&&d.slots[slot]!=null){
            double k=(frame-FinaleShots.START[slot-1])/(double)(FinaleShots.START[slot]-FinaleShots.START[slot-1]-1);
            int side=Math.min(g.guiWidth(),g.guiHeight());
            var c=d.slots[slot];
            c.draw(g,(g.guiWidth()-side)/2,(g.guiHeight()-side)/2,side,c.path(slot).at(k));
        }else ReunionFilm.finale(g,screen.getTextureView(),t);
        return true;
    }
    @Override public void close(){
        preparing.values().forEach(job->job.cancel(false));
        shots.clear();
        if(movie!=null)movie.close();
        if(screen!=null)Minecraft.getInstance().getTextureManager().release(ID);
    }
}
