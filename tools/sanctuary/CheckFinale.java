package kr.jurumarble.ui;

import java.nio.*;
import java.nio.file.*;
import java.util.concurrent.atomic.AtomicReference;
import javax.sound.sampled.AudioSystem;

/** Offline check with the same LWJGL decoder as the mod. Optional output folder for frame inspection. */
public final class CheckFinale {
    public static void main(String[] args)throws Exception{
        var path=Path.of(args[0]);
        try(var audio=AudioSystem.getAudioInputStream(path.resolve("music.wav").toFile())){
            if(audio.getFormat().getChannels()!=2 || audio.getFormat().getSampleRate()!=44100 ||
                audio.getFrameLength()!=44100L*FinaleStream.SECONDS)throw new AssertionError("Audio duration");
        }
        var error=new AtomicReference<Exception>();
        long begin=System.nanoTime();
        var frame=ByteBuffer.allocate(FinaleStream.SIDE*FinaleStream.SIDE*4);
        try(var movie=new FinaleStream(path.resolve("film.jf"),()->{},error::set)){
            for(int i=0;i<FinaleStream.FRAMES;i++){
                int actual;
                while((actual=movie.read(i,frame))<0){
                    if(error.get()!=null)throw error.get();
                    if(System.nanoTime()-begin>300_000_000_000L)throw new AssertionError("Timed out at "+i);
                    Thread.sleep(1);
                }
                if(actual!=i)throw new AssertionError("Unexpected frame "+actual);
                if(args.length>1 && (i==540||i==796||i==1830||i==2120||i==2219))
                    Files.write(Path.of(args[1],i+".rgba"),frame.array());
            }
        }
        System.out.println("Verified "+FinaleStream.FRAMES+" frames and audio in "+(System.nanoTime()-begin)/1e9+" s");
    }
}
