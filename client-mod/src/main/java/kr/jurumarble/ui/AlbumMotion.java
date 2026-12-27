package kr.jurumarble.ui;

import java.nio.ByteBuffer;
import java.util.Arrays;

/** Coordinates within the square actually shared with viewers. */
record AlbumMotion(View start,View end,double pan,double zoom){
    record View(double x,double y,double size){
        View{
            if(!Double.isFinite(x+y+size))throw new IllegalArgumentException();
            size=Math.clamp(size,.25,1);
            x=Math.clamp(x,size/2,1-size/2);
            y=Math.clamp(y,size/2,1-size/2);
        }
        View adjust(double dx,double dy,double factor){
            return new View(x-dx*size,y-dy*size,size/factor);
        }
    }
    AlbumMotion{
        if(!Double.isFinite(pan+zoom))throw new IllegalArgumentException();
        pan=Math.clamp(pan,-1,1);zoom=Math.clamp(zoom,-1,1);
    }
    static AlbumMotion initial(int slot){
        View a=new View(.5,.5,1),b=new View(.5,.5,.94);
        return slot%2==0?new AlbumMotion(a,b,0,0):new AlbumMotion(b,a,0,0);
    }
    static double curve(double t,double bias){
        double v=t+bias*t*(1-t);
        return v*v*(3-2*v);
    }
    View at(double t){
        double p=curve(t,pan),z=curve(t,zoom);
        return new View(start.x+(end.x-start.x)*p,start.y+(end.y-start.y)*p,start.size+(end.size-start.size)*z);
    }
    // Fixed-size private marker immediately before JPEG EOI would break some decoders.
    // Use a trailer after EOI so older clients still decode the same still.
    private static final int MAGIC=0x4a4d3031;
    static final int BYTES=36;
    private static boolean tagged(byte[] data){
        int n=data.length-BYTES;
        return n>=4&&data[n-2]==-1&&data[n-1]==-39&&ByteBuffer.wrap(data).getInt(n)==MAGIC;
    }
    static AlbumMotion read(byte[] data){
        if(!tagged(data))return null;
        var b=ByteBuffer.wrap(data,data.length-BYTES+4,32);
        try{return new AlbumMotion(new View(b.getFloat(),b.getFloat(),b.getFloat()),
            new View(b.getFloat(),b.getFloat(),b.getFloat()),b.getFloat(),b.getFloat());}
        catch(IllegalArgumentException bad){return null;}
    }
    static byte[] attach(byte[] jpeg,AlbumMotion m){
        int n=jpeg.length-(tagged(jpeg)?BYTES:0);
        if(m==null)return Arrays.copyOf(jpeg,n);
        var data=Arrays.copyOf(jpeg,n+BYTES);
        var b=ByteBuffer.wrap(data,n,BYTES).putInt(MAGIC);
        for(View v:new View[]{m.start,m.end})b.putFloat((float)v.x).putFloat((float)v.y).putFloat((float)v.size);
        b.putFloat((float)m.pan).putFloat((float)m.zoom);
        return data;
    }
}
