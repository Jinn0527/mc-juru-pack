package kr.jurumarble.ui;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

/**
 * A shot is a JPEG poster, optional Annex B AVC + footer, the editable JMF1/JMF2
 * proxy and the normal keyframe trailer. Legacy JMF1 clips retain their original duration. Only
 * source timing is baked; transforms and transitions remain shader tracks.
 */
final class AlbumVideo {
    private static final int MAGIC=0x4a415632, AI=0x4a415633, FOOT=18, MAX_SIDE=1200;
    private static volatile Path program;
    static void setup(Path game){
        // Reuse the pack's DreamDisplays installation. Never execute a path from a packet.
        program=game.resolve("dreamdisplays/ffmpeg/windows-x64-9.1/ffmpeg.exe").toAbsolutePath();
    }
    static boolean available(){return program!=null&&Files.isRegularFile(program);}
    record Clip(int start,int length,int side,int frames,int first,int last,boolean rife){}
    static Clip read(LiveFilm movie){
        int end=movie.start()-FOOT;
        if(end<4)return null;
        var b=ByteBuffer.wrap(movie.data);
        int kind=b.getInt(end+12);
        if(kind!=MAGIC&&kind!=AI)return null;
        int bytes=b.getInt(end),side=b.getShort(end+4),frames=b.getShort(end+6);
        int first=b.getShort(end+8),last=b.getShort(end+10);
        if(bytes<8||bytes>end-4||side<64||side>MAX_SIDE||side%2!=0||frames<2||frames>203
                ||first<0||last<=first||last>LiveFilm.LAST||b.getShort(end-bytes-2)!=(short)0xffd9
                ||b.getInt(end-bytes)!=1)return null;
        return new Clip(end-bytes,bytes,side,frames,first,last,kind==AI);
    }
    static boolean matches(Clip c,AlbumMotion.Span span,int frames){
        return c!=null&&c.frames==frames&&c.first==span.first()&&c.last==span.last()&&c.rife==span.rife();
    }
    static byte[] attach(byte[] proxy,byte[] video,int side,int frames,AlbumMotion.Span span,int limit)throws IOException{
        var movie=LiveFilm.read(proxy);
        if(movie==null||proxy.length+video.length+FOOT>limit)throw new IOException("AVC size");
        int split=movie.start();
        var b=ByteBuffer.allocate(proxy.length+video.length+FOOT);
        b.put(proxy,0,split).put(video).putInt(video.length).putShort((short)side).putShort((short)frames)
            .putShort((short)span.first()).putShort((short)span.last()).putInt(span.rife()?AI:MAGIC).putShort((short)0xffd9)
            .put(proxy,split,proxy.length-split);
        return b.array();
    }

    private static Process launch(String... args)throws IOException{
        var cmd=new ArrayList<>(List.of(program.toString(),"-nostdin","-hide_banner","-loglevel","error",
            "-protocol_whitelist","pipe","-filter_threads","2","-threads","2","-max_alloc","67108864"));
        cmd.addAll(List.of(args));
        return new ProcessBuilder(cmd).redirectError(ProcessBuilder.Redirect.DISCARD).start();
    }
    private static Future<?> timeout(Process p,int seconds){
        return TIMER.schedule(()->{if(p.isAlive())p.destroyForcibly();},seconds,TimeUnit.SECONDS);
    }
    private static final ScheduledExecutorService TIMER=Executors.newSingleThreadScheduledExecutor(
        Thread.ofPlatform().daemon().name("Album codec timer").factory());
    // Each input is a distinct captured image, not a repeated 60 Hz placeholder.
    static byte[] encode(LiveFilm film,AlbumPhoto.Crop crop,AlbumMotion.Span span,int frames,int side,int max)throws IOException{
        int rate=(int)Math.min(24000000L,(long)max*8*60*82/100/frames);
        var process=launch("-f","rawvideo","-pix_fmt","bgr0","-video_size",side+"x"+side,
            "-framerate","60","-i","pipe:0","-an","-pix_fmt","yuv420p",
            "-frames:v",""+frames,"-c:v","libx264","-preset","veryfast","-crf","16",
            "-threads","3","-bf","0","-maxrate",""+rate,"-bufsize",""+(max*2),
            "-f","h264","pipe:1");
        var timer=timeout(process,span.rife()?210:35);
        var output=CompletableFuture.supplyAsync(()->{
            try(var in=process.getInputStream()){
                var bytes=in.readNBytes(max+1);
                if(bytes.length>max)process.destroyForcibly();
                return bytes;
            }catch(IOException e){throw new UncheckedIOException(e);}
        },Thread::startVirtualThread);
        try{
            try(var stdin=process.getOutputStream()){
                AlbumFlow.write(stdin,film,crop,span,frames,side);
            }
            var data=output.get();
            if(process.waitFor()!=0||data.length<8||data.length>max||ByteBuffer.wrap(data).getInt()!=1)
                throw new IOException("AVC encoding failed");
            return data;
        }catch(InterruptedException e){Thread.currentThread().interrupt();throw new IOException(e);}
        catch(ExecutionException e){throw new IOException(e);}
        finally{timer.cancel(false);process.destroyForcibly();}
    }
    static byte[] bake(LiveFilm movie,AlbumPhoto.Crop crop,int slot,byte[] cover,int limit)throws IOException{
        var span=crop.path(slot).span();
        int duration=span.duration(FinaleShots.START[slot]-FinaleShots.START[slot-1]);
        if(!available()||duration<2||span.last()>LiveFilm.LAST||movie.key(span.first())==movie.key(span.last()))return null;
        var original=movie.image(span.first());
        int side=Math.clamp(crop.side(original.getWidth(),original.getHeight()),64,MAX_SIDE)&~1;
        int budget=limit-FOOT-cover.length-950000;
        if(budget<200000)return null;
        byte[] video=encode(movie,crop,span,duration,side,budget);
        if(video==null)return null;
        int room=limit-video.length-FOOT;
        // Keep original JPEG bytes if they fit; otherwise keep an editable reduced proxy.
        byte[] proxy=movie.proxy(crop,cover,Math.min(room,2100000));
        return attach(proxy,video,side,duration,span,limit);
    }

    // Decode only the current and following shots. Never wait for a process on the render thread.
    static final class Player implements AutoCloseable {
        record Frame(int index,byte[] pixels){}
        final Clip clip;
        private final ArrayBlockingQueue<Frame> ready=new ArrayBlockingQueue<>(4);
        private final ArrayBlockingQueue<byte[]> pool=new ArrayBlockingQueue<>(6);
        private final Thread worker;
        private volatile Process process;
        private volatile boolean closed;
        volatile boolean failed;
        Player(LiveFilm film,Clip clip){
            this.clip=clip;
            worker=Thread.ofPlatform().daemon().name("Album AVC").start(()->decode(film.data));
        }
        private void decode(byte[] data){
            Process p=null;
            Future<?> timer=null;
            try{
                if(closed)return;
                p=launch("-f","h264","-max_pixels","1600000","-probesize","32768","-analyzeduration","0",
                    "-i","pipe:0","-an","-sn","-dn","-frames:v",""+clip.frames,
                    "-vf","scale="+clip.side+":"+clip.side,"-pix_fmt","rgba","-threads","1","-f","rawvideo","pipe:1");
                process=p;
                if(closed)return;
                timer=timeout(p,60);
                var stdin=p.getOutputStream();
                Thread.startVirtualThread(()->{
                    try(stdin){stdin.write(data,clip.start,clip.length);}
                    catch(IOException ignored){}
                });
                try(var in=new DataInputStream(p.getInputStream())){
                    for(int i=0;i<clip.frames&&!closed;i++){
                        byte[] buf=i<6?new byte[clip.side*clip.side*4]:pool.take();
                        // Bound each native read. Large requests on Windows process pipes
                        // repeatedly allocate a full-frame buffer even for short reads.
                        for(int off=0;off<buf.length;off+=65536)
                            in.readFully(buf,off,Math.min(65536,buf.length-off));
                        ready.put(new Frame(i,buf));
                    }
                }
            }catch(IOException|InterruptedException ex){if(!closed)failed=true;}
            finally{
                if(timer!=null)timer.cancel(false);
                if(p!=null)p.destroyForcibly();
            }
        }
        Frame poll(int index){
            Frame latest=null,head;
            while((head=ready.peek())!=null&&head.index<=index){
                if(latest!=null)release(latest);
                latest=ready.poll();
            }
            return latest;
        }
        void release(Frame f){pool.offer(f.pixels);}
        public void close(){
            closed=true;
            worker.interrupt();
            var p=process;
            if(p!=null)Thread.startVirtualThread(p::destroyForcibly);
        }
    }
}
