package kr.jurumarble.ui;

import java.io.IOException;
import java.nio.file.*;
import java.util.Locale;
import javax.imageio.ImageIO;
import javax.sound.sampled.AudioSystem;

/** Private per-instance clip. Decode outside the render loop. */
final class MemoryFile {
    static Path frame(Path root,int i){return root.resolve(String.format(Locale.ROOT,"%04d.jpg",i));}
    static int[] decode(Path path)throws IOException{
        var image=ImageIO.read(path.toFile());
        if(image==null||image.getWidth()!=960||image.getHeight()!=540)throw new IOException("Invalid memory frame");
        int[] pixels=image.getRGB(0,0,960,540,null,0,960);
        for(int i=0;i<pixels.length;i++){
            int argb=pixels[i];
            pixels[i]=0xff000000 | (argb & 0xff00) | (argb & 255)<<16 | (argb>>>16 & 255);
        }
        return pixels;
    }
    static boolean ready(Path dir){
        try(var sound=AudioSystem.getAudioInputStream(dir.resolve("sound.wav").toFile())){
            if(sound.getFormat().getChannels()!=2 || sound.getFrameLength()!=48000*60 || sound.getFormat().getSampleRate()!=48000)return false;
            for(int n=0;n<1200;n++)if(Files.size(frame(dir,n))<100)return false;
            decode(frame(dir,0));decode(frame(dir,1199));
            return true;
        }catch(Exception e){return false;}
    }
}
