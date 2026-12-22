package kr.jurumarble.ui;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.file.*;
import java.util.ArrayDeque;
import java.util.function.Consumer;
import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryUtil;

/** JF01. Decode ahead off-thread and apply every due delta before a single upload. */
final class FinaleStream implements AutoCloseable {
    static final int SIDE=1440, FPS=60, SECONDS=37, FRAMES=SECONDS*FPS;
    private static final int TILE=16, COLS=SIDE/TILE, AHEAD=72, MAX_BYTES=96<<20;

    private static final class Frame implements AutoCloseable {
        final int[] tiles=new int[COLS*COLS];
        final int index;
        int count;
        ByteBuffer pixels;
        Frame(int index){this.index=index;}
        int size(){return pixels==null?0:pixels.remaining();}
        public void close(){if(pixels!=null)STBImage.stbi_image_free(pixels);}
        void apply(ByteBuffer dst){
            if(count==tiles.length){dst.put(0,pixels,0,size());return;}
            for(int k=0;k<count;){
                int tile=tiles[k],run=1;
                int limit=Math.min(count-k,COLS-Math.max(k%COLS,tile%COLS));
                while(run<limit && tiles[k+run]==tile+run)run++;
                int src=(k/COLS*SIDE+k%COLS)*TILE*4;
                int dest=(tile/COLS*SIDE+tile%COLS)*TILE*4;
                for(int y=0;y<TILE;y++,src+=SIDE*4,dest+=SIDE*4)
                    dst.put(dest,pixels,src,run*TILE*4);
                k+=run;
            }
        }
    }

    // A shot change or fade costs much more than the small motion between cuts.
    private final ArrayDeque<Frame> ready=new ArrayDeque<>();
    private int buffered;
    private boolean closed;
    private final Thread worker;

    FinaleStream(Path path,Runnable onReady,Consumer<Exception> onError){
        worker=Thread.ofPlatform().daemon().name("Juru finale").start(()->{
            try(var in=new DataInputStream(new BufferedInputStream(Files.newInputStream(path)))){
                if(in.readInt()!=0x4a463031)throw new IOException("Invalid finale header");
                var jpeg=MemoryUtil.memAlloc(4*1024*1024);
                try{
                    for(int n=0;n<FRAMES;n++){
                        synchronized(ready){
                            while(!closed && (ready.size()>=AHEAD || buffered>=MAX_BYTES))ready.wait();
                            if(closed)return;
                        }
                        var next=new Frame(n);
                        decode(in,next,jpeg);
                        synchronized(ready){
                            if(closed){next.close();return;}
                            ready.addLast(next);
                            buffered+=next.size();
                        }
                        if(n==9)onReady.run(); // include the opening shutter flash
                    }
                }finally{MemoryUtil.memFree(jpeg);}
            }catch(InterruptedException e){Thread.currentThread().interrupt();}
            catch(Exception e){onError.accept(e);}
        });
    }
    private static void decode(DataInputStream in,Frame frame,ByteBuffer jpeg)throws IOException{
        int[] tiles=frame.tiles;
        int count=0;
        for(int i;(i=in.readUnsignedShort())!=65535;){
            if(i>=tiles.length || (count>0 && i<=tiles[count-1]))throw new IOException("Invalid tile");
            tiles[count++]=i;
        }
        frame.count=count;
        if(frame.index==0 && count!=tiles.length)throw new IOException("Incomplete first frame");
        if(count==0)return;
        int size=in.readInt();
        if(size<=0||size>jpeg.capacity())throw new IOException("Invalid JPEG size");
        byte[] bytes=in.readNBytes(size);
        if(bytes.length!=size)throw new EOFException();
        jpeg.clear().put(bytes).flip();
        int[] w={0},h={0},channels={0};
        if(!STBImage.stbi_info_from_memory(jpeg,w,h,channels) || w[0]!=SIDE || h[0]!=TILE*Math.ceilDiv(count,COLS))
            throw new IOException("Invalid tile atlas");
        frame.pixels=STBImage.stbi_load_from_memory(jpeg,w,h,channels,4);
        if(frame.pixels==null)throw new IOException(STBImage.stbi_failure_reason());
    }

    private Frame poll(int target){
        synchronized(ready){
            Frame f=ready.peekFirst();
            if(f==null || f.index>target)return null;
            buffered-=f.size();
            ready.notifyAll();
            return ready.removeFirst();
        }
    }
    // The destination retains previous pixels. Never skip a delta, even at low game FPS.
    int read(int target,ByteBuffer destination){
        int latest=-1;
        for(Frame f;(f=poll(target))!=null;){
            try{f.apply(destination);latest=f.index;}
            finally{f.close();}
        }
        return latest;
    }
    public void close(){
        synchronized(ready){
            closed=true;
            ready.forEach(Frame::close);
            ready.clear();
            ready.notifyAll();
        }
        worker.interrupt();
    }
}
