package kr.jurumarble.ui;

import java.io.*;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import java.nio.file.*;
import java.util.Locale;
import java.util.zip.ZipFile;
import javax.imageio.ImageIO;
import javax.sound.sampled.AudioSystem;

/**
 * Use one source per playback so a partial pack cannot mix two different edits.
 * The film normally comes from juru-media/memory.zip, which the modpack downloads only when it changes.
 */
record MemoryFile(ResourceManager pack,ZipFile zip){
    private static ZipFile opened;
    private static synchronized ZipFile archive(){
        if(opened==null){
            var file=Minecraft.getInstance().gameDirectory.toPath().resolve("juru-media/memory.zip");
            if(Files.isRegularFile(file))try{opened=new ZipFile(file.toFile());}
            catch(IOException e){org.slf4j.LoggerFactory.getLogger("jurumarble_ui").warn("회상 파일을 열 수 없습니다.",e);}
        }
        return opened;
    }
    static MemoryFile source(){
        var file=archive();
        return file!=null?new MemoryFile(null,file):new MemoryFile(Minecraft.getInstance().getResourceManager(),null);
    }
    private static Identifier id(String file){return Identifier.parse("jurumarble:memory/"+file);}
    private static String frame(int i){return String.format(Locale.ROOT,"%04d.jpg",i);}
    private InputStream open(String file)throws IOException{
        if(pack!=null)return pack.open(id(file));
        var entry=zip.getEntry(file);
        if(entry==null)throw new FileNotFoundException(file);
        return zip.getInputStream(entry);
    }
    BufferedInputStream sound()throws IOException{return new BufferedInputStream(open("sound.wav"));}
    int[] decode(int n)throws IOException{
        java.awt.image.BufferedImage image;
        try(var in=open(frame(n))){image=ImageIO.read(in);}
        if(image==null||image.getWidth()!=960||image.getHeight()!=540)throw new IOException("Invalid memory frame");
        int[] pixels=image.getRGB(0,0,960,540,null,0,960);
        for(int i=0;i<pixels.length;i++){
            int argb=pixels[i];
            pixels[i]=0xff000000 | (argb & 0xff00) | (argb & 255)<<16 | (argb>>>16 & 255);
        }
        return pixels;
    }
    boolean ready(){
        try(var in=sound();var sound=AudioSystem.getAudioInputStream(in)){
            if(sound.getFormat().getChannels()!=2 || sound.getFrameLength()!=48000*60 || sound.getFormat().getSampleRate()!=48000)return false;
            for(int n=0;n<1200;n++){
                if(pack!=null){if(pack.getResource(id(frame(n))).isEmpty())return false;}
                else{var entry=zip.getEntry(frame(n));if(entry==null||entry.getSize()<100)return false;}
            }
            decode(0);decode(1199);
            return true;
        }catch(Exception e){return false;}
    }
}
