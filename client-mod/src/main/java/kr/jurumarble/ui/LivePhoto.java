package kr.jurumarble.ui;

import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.ByteBuffer;
import java.util.Arrays;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;

/** Standard cover JPEG, optional 4 x 4 or 8 x 8 JPEG sheet, then the existing motion trailer. */
final class LivePhoto {
    private static final int LEGACY=0x4a4c5031,MAGIC=0x4a4c5032;
    static final int MAX=4096;
    record Sheet(int offset,int length,int grid){}
    static Sheet sheet(byte[] data){
        if(data==null)return null;
        int end=data.length-AlbumMotion.trailer(data);
        if(end<18)return null;
        var b=ByteBuffer.wrap(data);
        int magic=b.getInt(end-6);
        if(b.getShort(end-2)!=(short)0xffd9||(magic!=LEGACY&&magic!=MAGIC))return null;
        int len=b.getInt(end-10);
        if(len<4||len>end-14)return null;
        int pos=end-10-len;
        return b.getShort(pos-2)==(short)0xffd9&&b.getShort(pos)==(short)0xffd8
            &&b.getShort(end-12)==(short)0xffd9?new Sheet(pos,len,magic==LEGACY?4:8):null;
    }
    static byte[] join(byte[] cover,byte[] sheet,int grid){
        byte[] data=Arrays.copyOf(cover,cover.length+sheet.length+10);
        ByteBuffer.wrap(data).position(cover.length).put(sheet).putInt(sheet.length).putInt(grid==4?LEGACY:MAGIC).putShort((short)0xffd9);
        return data;
    }
    static byte[] encode(BufferedImage image,int budget,int grid)throws IOException{
        // Resize each cell separately to avoid bleeding into its neighbours.
        int w=image.getWidth()/grid,h=image.getHeight()/grid;
        for(float quality:new float[]{.91f,.81f,.69f,.60f}){
            byte[] bytes=AlbumImages.jpeg(image,quality);
            if(bytes.length<=budget)return bytes;
        }
        if(Math.min(w,h)<=96)throw new IOException("Live photo exceeds limit");
        return encode(resize(image,(int)(w*.8),(int)(h*.8),grid),budget,grid);
    }
    static BufferedImage resize(BufferedImage src,int w,int h,int grid){
        int a=src.getWidth()/grid,b=src.getHeight()/grid;
        if(w==a&&h==b)return src;
        var dst=new BufferedImage(w*grid,h*grid,BufferedImage.TYPE_INT_RGB);
        var g=dst.createGraphics();
        try{
            for(int y=0;y<grid;y++)for(int x=0;x<grid;x++)
                g.drawImage(AlbumImages.resize(src.getSubimage(x*a,y*b,a,b),w,h),x*w,y*h,null);
        }finally{g.dispose();}
        return dst;
    }
    static BufferedImage crop(AlbumPhoto.Crop c,int maxSide)throws IOException{
        byte[] data=c.photo().jpeg;
        var sheet=sheet(data);
        if(sheet==null)return null;
        int grid=sheet.grid();
        var reader=ImageIO.getImageReadersByFormatName("JPEG").next();
        try(var in=new MemoryCacheImageInputStream(new ByteArrayInputStream(data,sheet.offset,sheet.length))){
            reader.setInput(in);
            int w=reader.getWidth(0),h=reader.getHeight(0);
            if(w<64||h<64||w>MAX||h>MAX||w%grid!=0||h%grid!=0)throw new IOException("Invalid live photo");
            var src=reader.read(0);
            w/=grid;h/=grid;
            int n=c.side(w,h),l=c.pos(w,n,c.x()),t=c.pos(h,n,c.y());
            int side=Math.clamp(n,64,maxSide*4/grid);
            var dst=new BufferedImage(side*grid,side*grid,BufferedImage.TYPE_INT_RGB);
            var g=dst.createGraphics();
            try{
                for(int y=0;y<grid;y++)for(int x=0;x<grid;x++){
                    var tile=src.getSubimage(x*w+l,y*h+t,n,n);
                    g.drawImage(n==side?tile:AlbumImages.resize(tile,side,side),x*side,y*side,null);
                }
            }finally{g.dispose();}
            return dst;
        }finally{reader.dispose();}
    }
}
