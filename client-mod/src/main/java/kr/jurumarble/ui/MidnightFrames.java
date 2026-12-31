package kr.jurumarble.ui;
import java.io.*;
import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryUtil;

final class MidnightFrames implements AutoCloseable {
    static final int W=1024,H=512,FPS=24,COUNT=29*FPS;
    record Frame(int index, ByteBuffer pixels) implements AutoCloseable {
        public void close(){ STBImage.stbi_image_free(pixels); }
    }
    private final ArrayDeque<Frame> ready=new ArrayDeque<>();
    private final Thread loader;
    volatile Exception failure;
    private boolean stopped;
    private final java.nio.file.Path file;
    MidnightFrames(java.nio.file.Path file){
        this.file=file;
        loader=Thread.ofPlatform().daemon().name("Juru-NewYear-MidnightFrames").start(this::read);
    }
    private void read(){
        try(var in=new DataInputStream(new BufferedInputStream(java.nio.file.Files.newInputStream(file)))){
            var scratch=MemoryUtil.memAlloc(1<<20);
            try {
                var buf=new byte[1<<20];
                int[] w={0},h={0},channels={0};
                for(int i=0;i<COUNT;i++){
                    synchronized(this){
                        while(!stopped&&ready.size()>=12)wait();
                        if(stopped)return;
                    }
                    int bytes=in.readInt();
                    if(bytes<16||bytes>buf.length)throw new IOException("Corrupt image");
                    in.readFully(buf,0,bytes);
                    scratch.clear().put(buf,0,bytes).flip();
                    var data=STBImage.stbi_load_from_memory(scratch,w,h,channels,4);
                    if(data==null)throw new IOException("Bad JPEG");
                    var frame=new Frame(i,data);
                    if(w[0]!=W||h[0]!=H){frame.close();throw new IOException("Wrong dimensions");}
                    synchronized(this){
                        if(stopped){frame.close();return;}
                        ready.addLast(frame);
                    }
                }
            }finally{MemoryUtil.memFree(scratch);}
        }catch(InterruptedException ex){Thread.currentThread().interrupt();}
        catch(Exception e){failure=e;}
    }
    synchronized boolean primed(){return ready.size()>=9;}
    synchronized Frame next(int at){
        Frame f=null;
        while(!ready.isEmpty()&&ready.getFirst().index<=at){
            if(f!=null)f.close();
            f=ready.removeFirst();
        }
        if(f!=null)notifyAll();
        return f;
    }
    public synchronized void close(){
        stopped=true;loader.interrupt();notifyAll();
        while(!ready.isEmpty())ready.removeFirst().close();
    }
}
