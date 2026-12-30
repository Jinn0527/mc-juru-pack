package kr.jurumarble.ui;

import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import javax.imageio.ImageIO;

/** Editor only. An ordinary cut samples original frames and never launches RIFE. */
final class AlbumFlow {
    private static final Path HOME=Path.of(System.getenv().getOrDefault("LOCALAPPDATA","."),"JuruMarble","RIFE","4.6").toAbsolutePath();
    private static final String EXE="rife-ncnn-vulkan.exe";
    // Official Windows 20221029 distribution. No executable paths or arguments come from the server.
    private static final Map<String,String> FILES=Map.of(
        EXE,"4B970319DB2814C82B15FCEED8193151560A676A9EB63F20D4877BE77B98F44F",
        "vcomp140.dll","54FE6B087528B33C2969143D811EB62F1BD49071D37DE9DB0745FC079764D698",
        "rife-v4.6/flownet.bin","F334ED2260149CE0188A6DCF049844E8B0CDD912E01CBCFB63553157D2508958",
        "rife-v4.6/flownet.param","28DF14D57A225725EE5386F52EBA422488450D37C9F40800ED4F62E8BA846692");
    private static final boolean installed=System.getenv("LOCALAPPDATA")!=null
        &&FILES.keySet().stream().allMatch(name->Files.isRegularFile(HOME.resolve(name)));
    static boolean available(){return installed;}
    private static void verify()throws IOException{
        if(!available())throw new IOException("RIFE runtime not installed");
        try{
            var digest=MessageDigest.getInstance("SHA-256");
            for(var file:FILES.entrySet()){
                try(var in=new DigestInputStream(Files.newInputStream(HOME.resolve(file.getKey())),digest)){
                    in.transferTo(OutputStream.nullOutputStream());
                }
                if(!HexFormat.of().formatHex(digest.digest()).equalsIgnoreCase(file.getValue()))
                    throw new IOException("RIFE runtime mismatch");
            }
        }catch(NoSuchAlgorithmException e){throw new IOException(e);}
    }

    private static final class Sink {
        final byte[] data;
        final IntBuffer raw;
        final OutputStream out;
        final int side;
        Sink(OutputStream pipe,int side){
            this.side=side;out=pipe;
            data=new byte[side*side*4];raw=ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN).asIntBuffer();
        }
        void load(BufferedImage image)throws IOException{
            if(image==null||image.getWidth()!=side||image.getHeight()!=side)throw new IOException("Invalid frame");
            raw.put(0,image.getRGB(0,0,side,side,null,0,side));
        }
        void send()throws IOException{
            for(int offset=0;offset<data.length;offset+=65536)
                out.write(data,offset,Math.min(65536,data.length-offset));
        }
    }
    static void write(OutputStream pipe,LiveFilm movie,AlbumPhoto.Crop crop,AlbumMotion.Span span,int count,int side)throws IOException{
        var sink=new Sink(pipe,side);
        var keys=new ArrayList<Integer>();
        for(int i=span.first();i<=span.last();i++){
            int key=movie.key(i);
            if(keys.isEmpty()||keys.getLast()!=key)keys.add(key);
        }
        if(!span.rife()||keys.size()>=count||keys.size()<2){
            int previous=-1;
            for(int i=0;i<count;i++){
                int key=movie.key((int)Math.round(span.sample(i,count)));
                if(key!=previous){sink.load(movie.square(key,crop,side));previous=key;}
                sink.send();
            }
            return;
        }
        verify();
        Path work=Files.createTempDirectory("juru-rife-");
        Path input=work.resolve("input"),output=work.resolve("output");
        try{
            Files.createDirectory(input);Files.createDirectory(output);
            for(int i=0;i<keys.size();i++){
                var image=movie.square(keys.get(i),crop,side);
                if(!ImageIO.write(image,"png",input.resolve(name(i)).toFile()))throw new IOException("PNG unavailable");
            }
            // The CLI maps output i to i * sourceCount / requestedCount and pads its tail.
            int n=keys.size();
            int requested=(int)Math.round((count-1.)*n/(n-1));
            var p=new ProcessBuilder(HOME.resolve(EXE).toString(),"-i",input.toString(),"-o",output.toString(),
                "-n",""+requested,"-m","rife-v4.6","-j","2:2:2","-f","%06d.png")
                .directory(HOME.toFile()).redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .redirectError(ProcessBuilder.Redirect.DISCARD).start();
            try{
                if(!p.waitFor(150,TimeUnit.SECONDS)||p.exitValue()!=0)throw new IOException("RIFE failed");
            }catch(InterruptedException e){Thread.currentThread().interrupt();throw new IOException(e);}
            finally{if(p.isAlive())p.destroyForcibly();}
            for(int i=0;i<count;i++){
                if(i==0||i==count-1)sink.load(movie.square(i==0?keys.getFirst():keys.getLast(),crop,side));
                else sink.load(ImageIO.read(output.resolve(name(i+1)).toFile()));
                sink.send();
            }
        }finally{
            // Only the two generated directories in this private job may be cleaned.
            for(Path dir:List.of(input,output)){
                if(!Files.isDirectory(dir,LinkOption.NOFOLLOW_LINKS))continue;
                try(var files=Files.newDirectoryStream(dir,"*.png")){
                    for(Path file:files)Files.deleteIfExists(file);
                }
                Files.deleteIfExists(dir);
            }
            Files.deleteIfExists(work);
        }
    }
    private static String name(int i){return String.format(Locale.ROOT,"%06d.png",i);}
}
