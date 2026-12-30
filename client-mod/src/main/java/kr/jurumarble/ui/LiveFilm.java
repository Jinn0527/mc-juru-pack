package kr.jurumarble.ui;

import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.ByteBuffer;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;

/** Motion JPEG with a fixed offset table for both clip lengths. Offsets are relative to the start of the movie.
 * Adjacent timeline samples may share one JPEG when the game runs below 60 Hz. */
final class LiveFilm {
    static final int LAST=30, GRID=6, MAX=8<<20;
    static final int SHORT_LAST=18;
    private static final int SHORT_MAGIC=0x4a4d4632, MAGIC=0x4a4d4631, HEADER=(LAST+2)*4;
    final byte[] data;
    final int[] offsets=new int[LAST+2];
    private LiveFilm(byte[] data){this.data=data;}
    int key(int i){while(i>0&&offsets[i]==offsets[i-1])i--;return i;}
    int length(int i){
        int j=i+1;
        while(offsets[j]==offsets[i])j++;
        return offsets[j]-offsets[i];
    }
    static LiveFilm read(byte[] data){
        if(data==null||data.length>MAX)return null;
        int end=data.length-AlbumMotion.trailer(data)-10;
        if(end<HEADER+8)return null;
        var b=ByteBuffer.wrap(data);
        if((b.getInt(end+4)!=MAGIC&&b.getInt(end+4)!=SHORT_MAGIC)||b.getShort(end+8)!=(short)0xffd9)return null;
        int size=b.getInt(end);
        if(size<HEADER+4||size>end-4)return null;
        int start=end-size;
        if(b.getShort(start-2)!=(short)0xffd9)return null;
        var film=new LiveFilm(data);
        int prev=HEADER;
        for(int i=0;i<=LAST+1;i++){
            int off=b.getInt(start+4*i);
            if(off<prev||off>size||(i==0&&off!=HEADER))return null;
            if(off!=prev&&(off-prev<4||b.getShort(start+prev)!=(short)0xffd8||b.getShort(start+off-2)!=(short)0xffd9))return null;
            film.offsets[i]=start+off;prev=off;
        }
        return prev==size&&film.offsets[LAST]<end?film:null;
    }
    static byte[] join(byte[] cover,byte[][] frames,int limit)throws IOException{
        int size=HEADER;
        for(int i=0;i<=LAST;i++)if(i==0||frames[i]!=frames[i-1])size+=frames[i].length;
        if(size+cover.length+10>limit)throw new IOException("Movie too large");
        var b=ByteBuffer.allocate(size+cover.length+10).put(cover);
        int base=b.position(),pos=HEADER;
        b.position(base+HEADER);
        for(int i=0;i<=LAST;i++){
            if(i==0||frames[i]!=frames[i-1]){pos=b.position()-base;b.put(frames[i]);}
            b.putInt(base+i*4,pos);
        }
        b.putInt(base+HEADER-4,size);
        return b.putInt(size).putInt(MAGIC).putShort((short)0xffd9).array();
    }
    static byte[] encode(byte[] cover,BufferedImage[] frames,int limit)throws IOException{
        int count=1;
        for(int i=1;i<=LAST;i++)if(frames[i]!=frames[i-1])count++;
        int budget=limit-cover.length-10-HEADER;
        if(budget<10000)throw new IOException("No movie budget");
        int w=frames[0].getWidth(),h=frames[0].getHeight();
        int goal=budget/count;
        float quality=.92f;
        // Estimate once, then enforce the hard byte limit even for noisy action.
        int bytes=AlbumImages.jpeg(frames[0],quality).length;
        if(bytes>goal)quality=Math.clamp(.92f-.20f*(bytes/(float)goal-1),.69f,.92f);
        for(int attempt=0;attempt<7;attempt++){
            int used=0;
            byte[][] out=new byte[LAST+1][];
            for(int i=0;i<=LAST;i++){
                if(i>0&&frames[i]==frames[i-1]){out[i]=out[i-1];continue;}
                out[i]=AlbumImages.jpeg(AlbumImages.resize(frames[i],w,h),quality);
                used+=out[i].length;
                if(used>budget)break;
            }
            if(used<=budget)return join(cover,out,limit);
            if(quality>.73f)quality-=.11f;
            else{w=Math.max(64,w*4/5);h=Math.max(64,h*4/5);}
        }
        throw new IOException("Movie exceeds limit");
    }
    BufferedImage image(int i)throws IOException{
        var reader=ImageIO.getImageReadersByFormatName("JPEG").next();
        try(var in=new MemoryCacheImageInputStream(new ByteArrayInputStream(data,offsets[i],length(i)))){
            reader.setInput(in);
            int w=reader.getWidth(0),h=reader.getHeight(0);
            if(w<16||h<16||w>1920||h>1920||w*h>1920*1200)throw new IOException("Frame dimensions");
            return reader.read(0);
        }finally{reader.dispose();}
    }
    int sourceEnd(){
        return ByteBuffer.wrap(data).getInt(data.length-AlbumMotion.trailer(data)-6)==SHORT_MAGIC?SHORT_LAST:LAST;
    }
    static byte[] duration(byte[] bytes,int last){
        if(last==SHORT_LAST)ByteBuffer.wrap(bytes).putInt(bytes.length-6,SHORT_MAGIC);
        return bytes;
    }
    int start(){return offsets[0]-HEADER;}
    byte[] proxy(AlbumPhoto.Crop c,byte[] cover,int limit)throws IOException{
        if(c.zoom()==1&&c.photo().sharedId==0&&data.length-AlbumMotion.trailer(data)-start()+cover.length<=limit){
            int end=data.length-AlbumMotion.trailer(data);
            return ByteBuffer.allocate(cover.length+end-start()).put(cover).put(data,start(),end-start()).array();
        }
        var frames=new BufferedImage[LAST+1];
        for(int i=0;i<=LAST;i++)frames[i]=key(i)==i?square(i,c,640):frames[i-1];
        return duration(encode(cover,frames,limit),sourceEnd());
    }
    BufferedImage square(int i,AlbumPhoto.Crop c,int max)throws IOException{
        var im=image(i);
        int w=im.getWidth(),h=im.getHeight(),s=c.side(w,h),n=Math.clamp(s,64,max);
        return AlbumImages.resize(im.getSubimage(c.pos(w,s,c.x()),c.pos(h,s,c.y()),s,s),n,n);
    }
    byte[] crop(AlbumPhoto.Crop c,byte[] cover,int limit)throws IOException{
        var frames=new BufferedImage[LAST+1];
        for(int i=0;i<=LAST;i++)frames[i]=key(i)==i?square(i,c,1200):frames[i-1];
        return duration(encode(cover,frames,limit),sourceEnd());
    }
    BufferedImage monitor(AlbumPhoto.Crop c)throws IOException{
        int n=448;
        var result=new BufferedImage(n*GRID,n*GRID,BufferedImage.TYPE_INT_RGB);
        var g=result.createGraphics();
        try{
            BufferedImage tile=null;
            for(int i=0;i<=LAST;i++){
                if(key(i)==i)tile=square(i,c,n);
                g.drawImage(tile,(i%GRID)*n,(i/GRID)*n,n,n,null);
            }
        }finally{g.dispose();}
        return result;
    }
}