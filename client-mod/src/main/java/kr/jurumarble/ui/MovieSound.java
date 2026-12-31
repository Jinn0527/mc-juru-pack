package kr.jurumarble.ui;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.concurrent.CompletableFuture;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.resources.Identifier;

/** Preload the film PCM on its decoder thread. Seek by the film clock after device reload. */
final class MovieSound {
    private final AudioFormat format;
    private final byte[] data;
    private Track track;
    private long retryAt;

    private MovieSound(AudioFormat format,byte[] data){
        this.format=format;
        this.data=data;
    }
    static MovieSound read(AudioInputStream in,int seconds) throws IOException {
        var fmt=in.getFormat();
        if(!AudioFormat.Encoding.PCM_SIGNED.equals(fmt.getEncoding()) || fmt.isBigEndian()
            || fmt.getSampleSizeInBits()!=16 || fmt.getChannels()!=2 || fmt.getFrameSize()!=4
            || (fmt.getSampleRate()!=44100 && fmt.getSampleRate()!=48000)
            || in.getFrameLength()!=(long)fmt.getSampleRate()*seconds)throw new IOException("Invalid film PCM");
        int size=Math.toIntExact(in.getFrameLength()*fmt.getFrameSize());
        byte[] pcm=in.readNBytes(size);
        if(pcm.length!=size)throw new IOException("Truncated film PCM");
        return new MovieSound(fmt,pcm);
    }
    static MovieSound readMemory(AudioInputStream in,int seconds) throws IOException {
        MovieSound sound=read(in,seconds);
        MemoryGain.apply(sound.data);
        return sound;
    }
    void sync(double seconds){
        if(seconds<0)return;
        var manager=Minecraft.getInstance().getSoundManager();
        long now=System.nanoTime();
        if(now<retryAt || track!=null && manager.isActive(track))return;
        int offset=(int)(seconds*format.getSampleRate())*format.getFrameSize();
        if(offset>=data.length)return;
        retryAt=now+500_000_000L;
        track=new Track(offset);
        manager.play(track);
    }
    void close(){
        if(track!=null)Minecraft.getInstance().getSoundManager().stop(track);
        track=null;
    }
    private final class Track extends SceneSound {
        final int start;
        Track(int offset){
            super(Identifier.parse("jurumarble_ui:ship.live"),1,1);
            start=offset;
        }
        @Override public CompletableFuture<AudioStream> getAudioStream(SoundBufferLibrary library,Identifier id,boolean repeat){
            return CompletableFuture.completedFuture(new AudioStream(){
                int pos=start;
                @Override public AudioFormat getFormat(){return format;}
                @Override public ByteBuffer read(int size){
                    int n=Math.min(size,data.length-pos);
                    if(n<=0)return null;
                    ByteBuffer buffer=ByteBuffer.allocateDirect(n);
                    buffer.put(data,pos,n);
                    pos+=n;
                    return buffer.flip();
                }
                @Override public void close(){}
            });
        }
    }
}
