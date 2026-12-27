package kr.jurumarble.ui;

import java.nio.ByteBuffer;
import java.util.Arrays;

/** Coordinates within the square actually shared with viewers. */
record AlbumMotion(View start,View end,double pan,double zoom,Effects effects){
    record Effects(double from,double to,int type,int frames){
        static final String[] NAMES={"바로 전환","디졸브","빛 번짐","암전","왼쪽 밀기","오른쪽 밀기","원형 열기","커튼 열기","줌 인","회전 줌","사선 닦기"};
        Effects{
            if(!Double.isFinite(from+to))throw new IllegalArgumentException();
            from=Math.clamp(from,-360,360);to=Math.clamp(to,-360,360);
            if(type<0||type>=NAMES.length)type=0;
            frames=Math.clamp(frames,6,48);
        }
        int duration(int n){return Math.min(frames,n-1);}
        double angle(double t,double bias){return from+(to-from)*curve(t,bias);}
    }
    AlbumMotion(View a,View b,double p,double z){this(a,b,p,z,new Effects(0,0,0,18));}
    AlbumMotion with(Effects e){return new AlbumMotion(start,end,pan,zoom,e);}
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
    // Leave the JPEG itself intact. Read both the original and extended trailers.
    private static final int V1=0x4a4d3031,V2=0x4a4d3032;
    static final int BYTES=52;
    private static int trailer(byte[] data){
        for(int len:new int[]{BYTES,36}){
            int n=data.length-len;
            if(n>=4&&data[n-2]==-1&&data[n-1]==-39&&ByteBuffer.wrap(data).getInt(n)==(len==36?V1:V2))return len;
        }
        return 0;
    }
    static AlbumMotion read(byte[] data){
        int len=trailer(data);
        if(len==0)return null;
        var b=ByteBuffer.wrap(data,data.length-len+4,len-4);
        try{
            var base=new AlbumMotion(new View(b.getFloat(),b.getFloat(),b.getFloat()),
                new View(b.getFloat(),b.getFloat(),b.getFloat()),b.getFloat(),b.getFloat());
            return len==36?base:base.with(new Effects(b.getFloat(),b.getFloat(),b.getInt(),b.getInt()));
        }catch(IllegalArgumentException bad){return null;}
    }
    static byte[] attach(byte[] jpeg,AlbumMotion m){
        int n=jpeg.length-trailer(jpeg);
        if(m==null)return Arrays.copyOf(jpeg,n);
        var data=Arrays.copyOf(jpeg,n+BYTES);
        var b=ByteBuffer.wrap(data,n,BYTES).putInt(V2);
        for(View v:new View[]{m.start,m.end})b.putFloat((float)v.x).putFloat((float)v.y).putFloat((float)v.size);
        b.putFloat((float)m.pan).putFloat((float)m.zoom);
        b.putFloat((float)m.effects.from).putFloat((float)m.effects.to).putInt(m.effects.type).putInt(m.effects.frames);
        return data;
    }
}
