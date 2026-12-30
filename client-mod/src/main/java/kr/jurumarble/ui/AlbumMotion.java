package kr.jurumarble.ui;

import java.nio.ByteBuffer;
import java.util.*;
import static java.lang.Math.*;

/** Immutable per-property keys. Normalized times survive moves between different length shots. */
record AlbumMotion(List<Track> tracks, Effects effects, Span span) {
    // Source time in sixtieths. V4 used fifteenths.
    record Span(int first,int last,int frames,boolean rife){
        Span(int first,int last,int frames){this(first,last,frames,false);}
        Span range(int from,int to,int length){return new Span(from,to,length,rife&&length>=0);}
        Span toggle(){return new Span(first,last,frames,!rife);}
        static final Span ALL=new Span(0,60,0);
        Span{
            if(rife&&(last>30||frames<0)||first<0||last>60||last<=first||frames< -1||frames>203)throw new IllegalArgumentException();
        }
        int duration(int count){return frames<0?0:Math.min(count,frames==0?60:frames);}
        double sample(int frame,int count){
            if(frames<0)return 0;
            return first+(last-first)*clamp(frame/(double)Math.max(1,duration(count)-1),0,1);
        }
    }
    AlbumMotion(List<Track> tracks,Effects effects){this(tracks,effects,Span.ALL);}
    AlbumMotion trim(Span s){return new AlbumMotion(tracks,effects,s);}
    static final int MOVE=0, ZOOM=1, TURN=2, ALPHA=3, END=65535, LIMIT=208;
    static final String[] LABEL={"이동","확대","회전","불투명도"};
    record Effects(int type,int frames){
        static final String[] NAMES={"바로 전환","디졸브","빛 번짐","암전","왼쪽 밀기","오른쪽 밀기","원형 열기","커튼 열기","줌 인","회전 줌","사선 닦기"};
        Effects{
            if(type<0||type>=NAMES.length)type=0;
            frames=clamp(frames,6,48);
        }
        int duration(int n){return min(frames,n-1);}
    }
    record View(double x,double y,double size){
        View{
            if(!Double.isFinite(x+y+size))throw new IllegalArgumentException();
            size=clamp(size,.25,1);
            x=clamp(x,size/2,1-size/2);
            y=clamp(y,size/2,1-size/2);
        }
        View adjust(double dx,double dy,double factor){return new View(x-dx*size,y-dy*size,size/factor);}
    }
    // The old bias curve is retained exactly until its handles are edited.
    record Ease(double x1,double y1,double x2,double y2,double bias){
        static final Ease SMOOTH=new Ease(1./3,0,2./3,1,0), LINEAR=new Ease(0,0,1,1,0);
        Ease{
            if(!Double.isFinite(x1+y1+x2+y2+bias))throw new IllegalArgumentException();
            x1=clamp(x1,0,1);y1=clamp(y1,0,1);x2=clamp(x2,0,1);y2=clamp(y2,0,1);
            bias=clamp(bias,-1,1);
        }
        static Ease old(double b){return new Ease((1-b)/3,0,1-(1+b)/3,1,b);}
        private static double cubic(double a,double b,double t){
            double s=1-t;
            return t*(3*s*s*a+3*s*t*b+t*t);
        }
        double at(double t){
            if(t<=0||t>=1)return clamp(t,0,1);
            if(bias!=0){
                double v=t+bias*t*(1-t);
                return v*v*(3-2*v);
            }
            if(x1==y1&&x2==y2)return t;
            double l=0,r=1;
            for(int i=0;i<28;i++){
                double m=(l+r)*.5;
                if(cubic(x1,x2,m)<t)l=m;else r=m;
            }
            return cubic(y1,y2,(l+r)*.5);
        }
    }
    record Key(int tick,double a,double b,Ease ease){
        Key{
            if(tick<0||tick>END||!Double.isFinite(a+b))throw new IllegalArgumentException();
            Objects.requireNonNull(ease);
        }
        Key timed(int pos){return new Key(pos,a,b,ease);}
        Key curved(Ease curve){return new Key(tick,a,b,curve);}
    }
    record Track(List<Key> keys){
        Track{
            keys=List.copyOf(keys);
            if(keys.size()<2||keys.size()>LIMIT||keys.getFirst().tick!=0||keys.getLast().tick!=END)
                throw new IllegalArgumentException();
            for(int i=1;i<keys.size();i++)if(keys.get(i-1).tick>=keys.get(i).tick)throw new IllegalArgumentException();
        }
        int index(int tick){
            int l=0,r=keys.size();
            while(l+1<r){
                int m=(l+r)/2;
                if(keys.get(m).tick<=tick)l=m;else r=m;
            }
            return l;
        }
        int segment(int tick){return min(index(tick),keys.size()-2);}
        Key sample(int tick){
            int i=index(tick);
            Key a=keys.get(i);
            if(a.tick==tick)return a;
            Key b=keys.get(i+1);
            double k=a.ease.at((tick-a.tick)/(double)(b.tick-a.tick));
            return new Key(tick,a.a+(b.a-a.a)*k,a.b+(b.b-a.b)*k,a.ease);
        }
        Track put(Key key){
            int i=index(key.tick);
            var list=new ArrayList<>(keys);
            if(keys.get(i).tick==key.tick)list.set(i,key);
            else if(list.size()<LIMIT)list.add(i+1,key);
            return new Track(list);
        }
        Track remove(int i){
            if(i<=0||i>=keys.size()-1)return this;
            var list=new ArrayList<>(keys);list.remove(i);return new Track(list);
        }
    }
    AlbumMotion{
        tracks=List.copyOf(tracks);
        if(tracks.size()!=4)throw new IllegalArgumentException();
        for(int i=0;i<4;i++)for(Key k:tracks.get(i).keys)
            if(k.a<(i==TURN?-360:i==ZOOM?.25:0)||k.a>(i==TURN?360:1)||k.b<0||k.b>1)throw new IllegalArgumentException();
    }
    AlbumMotion with(Effects e){return new AlbumMotion(tracks,e,span);}
    AlbumMotion set(int channel,Track track){
        var list=new ArrayList<>(tracks);list.set(channel,track);return new AlbumMotion(list,effects,span);
    }
    private static Track pair(double a,double b,double c,double d,double bias){
        return new Track(List.of(new Key(0,a,b,Ease.old(bias)),new Key(END,c,d,Ease.SMOOTH)));
    }
    private static AlbumMotion legacy(View a,View b,double pan,double zoom,double from,double to,Effects e){
        return new AlbumMotion(List.of(pair(a.x,a.y,b.x,b.y,pan),pair(a.size,0,b.size,0,zoom),
            pair(clamp(from,-360,360),0,clamp(to,-360,360),0,pan),pair(1,0,1,0,0)),e);
    }
    static AlbumMotion initial(int slot,int grid){
        var m=initial(slot);
        return grid==6?m.trim(new Span(0,30,30)):m;
    }
    static AlbumMotion initial(int slot){
        View a=new View(.5,.5,1),b=new View(.5,.5,.94);
        return legacy(slot%2==0?a:b,slot%2==0?b:a,0,0,0,0,new Effects(0,18));
    }
    static int tick(double time){return (int)round(clamp(time,0,1)*END);}
    View start(){return at(0);}
    View at(double time){
        int t=tick(time);
        var p=tracks.get(MOVE).sample(t);
        return new View(p.a,p.b,tracks.get(ZOOM).sample(t).a);
    }
    double angle(double time){return tracks.get(TURN).sample(tick(time)).a;}
    double opacity(double time){return tracks.get(ALPHA).sample(tick(time)).a;}

    // JPEG followed by version, transition, four bounded tracks, length and end marker.
    private static final int V6=0x4a4d3036,V5=0x4a4d3035,V4=0x4a4d3034;
    private static final int V1=0x4a4d3031,V2=0x4a4d3032,V3=0x4a4d3033,FOOT=0x4b455933;
    private int length(){return (span.equals(Span.ALL)?22:26)+30*tracks.stream().mapToInt(t->t.keys.size()).sum();}
    static int trailer(byte[] data){
        var buf=ByteBuffer.wrap(data);
        int size=data.length;
        if(size>=12&&buf.getInt(size-4)==FOOT){
            int len=buf.getInt(size-8);
            if(len>=262&&len<=26+120*LIMIT&&len<=size-4&&buf.getShort(size-len-2)==(short)0xffd9
                &&(buf.getInt(size-len)==V3||buf.getInt(size-len)==V4||buf.getInt(size-len)==V5||buf.getInt(size-len)==V6))return len;
        }
        for(int len:new int[]{52,36}){
            int n=size-len;
            if(n>=4&&buf.getShort(n-2)==(short)0xffd9&&buf.getInt(n)==(len==36?V1:V2))return len;
        }
        return 0;
    }
    static AlbumMotion read(byte[] data){
        int len=trailer(data);
        if(len==0)return null;
        var b=ByteBuffer.wrap(data,data.length-len+4,len-4);
        try{
            if(len<=52){
                var a=new View(b.getFloat(),b.getFloat(),b.getFloat());
                var z=new View(b.getFloat(),b.getFloat(),b.getFloat());
                double pan=b.getFloat(),zoom=b.getFloat();
                return len==36?legacy(a,z,pan,zoom,0,0,new Effects(0,18)):
                    legacy(a,z,pan,zoom,b.getFloat(),b.getFloat(),new Effects(b.getInt(),b.getInt()));
            }
            var e=new Effects(b.get()&255,b.get()&255);
            int version=b.getInt(data.length-len);
            int unit=version==V4?4:1;
            var trim=version==V3?Span.ALL:new Span((b.get()&255)*unit,(b.get()&255)*unit,b.getShort(),version==V6);
            var all=new ArrayList<Track>();
            for(int i=0;i<4;i++){
                int n=b.getShort()&65535;
                if(n<2||n>LIMIT||b.remaining()<30*n+8)return null;
                var keys=new ArrayList<Key>(n);
                for(int j=0;j<n;j++)keys.add(new Key(b.getShort()&65535,b.getFloat(),b.getFloat(),
                    new Ease(b.getFloat(),b.getFloat(),b.getFloat(),b.getFloat(),b.getFloat())));
                all.add(new Track(keys));
            }
            return b.remaining()==8?new AlbumMotion(all,e,trim):null;
        }catch(IllegalArgumentException|java.nio.BufferUnderflowException bad){return null;}
    }
    static int bytes(AlbumMotion m){return m==null?0:m.length();}
    static byte[] attach(byte[] jpeg,AlbumMotion m){
        int n=jpeg.length-trailer(jpeg),len=bytes(m);
        var data=Arrays.copyOf(jpeg,n+len);
        if(m==null)return data;
        boolean trimmed=!m.span.equals(Span.ALL);
        var b=ByteBuffer.wrap(data,n,len).putInt(m.span.rife?V6:trimmed?V5:V3).put((byte)m.effects.type).put((byte)m.effects.frames);
        if(trimmed)b.put((byte)m.span.first).put((byte)m.span.last).putShort((short)m.span.frames);
        for(Track track:m.tracks){
            b.putShort((short)track.keys.size());
            for(Key k:track.keys){
                b.putShort((short)k.tick).putFloat((float)k.a).putFloat((float)k.b);
                Ease e=k.ease;
                b.putFloat((float)e.x1).putFloat((float)e.y1).putFloat((float)e.x2).putFloat((float)e.y2).putFloat((float)e.bias);
            }
        }
        b.putInt(len).putInt(FOOT);
        return data;
    }
}
