package kr.jurumarble.ui;

import java.util.ArrayDeque;
import static java.lang.Math.*;
import static kr.jurumarble.ui.AlbumMotion.*;

/** A gesture is one undo unit, regardless of the number of mouse events. */
final class AlbumTimeline {
    private record Snapshot(AlbumMotion motion,int channel,int frame){}
    private final ArrayDeque<Snapshot> undo=new ArrayDeque<>(),redo=new ArrayDeque<>();
    private Snapshot gesture;
    private final int last;
    AlbumMotion motion;
    int channel,frame;
    AlbumTimeline(AlbumMotion initial,int count){
        motion=initial;last=count-1;
    }
    double time(){return frame/(double)last;}
    int tick(){return AlbumMotion.tick(time());}
    int frame(Key k){return (int)round(k.tick()*last/(double)END);}
    Track track(){return motion.tracks().get(channel);}
    int selected(){
        var keys=track().keys();
        int i=track().index(tick());
        if(frame(keys.get(i))==frame)return i;
        return i+1<keys.size()&&frame(keys.get(i+1))==frame?i+1:-1;
    }
    int segment(){
        int i=selected();
        return i<0?track().segment(tick()):min(i,track().keys().size()-2);
    }
    Key current(){return selected()<0?track().sample(tick()):track().keys().get(selected());}
    Key anchor(){return track().keys().get(segment());}
    void seek(int target){frame=clamp(target,0,last);}
    void jump(int direction){
        int dest=direction<0?0:last;
        for(Key k:track().keys()){
            int pos=frame(k);
            if((pos-frame)*direction>0&&(dest-pos)*direction>0)dest=pos;
        }
        frame=dest;
    }
    void begin(){gesture=snapshot();}
    void end(){gesture=null;}
    private Snapshot snapshot(){return new Snapshot(motion,channel,frame);}
    boolean canUndo(){return !undo.isEmpty();}
    boolean canRedo(){return !redo.isEmpty();}
    void restore(boolean forward){
        end();
        var from=forward?redo:undo;
        if(from.isEmpty())return;
        (forward?undo:redo).push(snapshot());
        Snapshot s=from.pop();motion=s.motion;channel=s.channel;frame=s.frame;
    }
    void replace(AlbumMotion next){
        if(motion.equals(next))return;
        if(gesture==null||gesture.motion==motion){
            undo.push(gesture==null?snapshot():gesture);
            if(undo.size()>80)undo.removeLast();
        }
        redo.clear();motion=next;
    }
    void put(Key k){replace(motion.set(channel,track().put(k)));}
    void value(double a,double b){
        Key k=current();
        put(new Key(k.tick(),a,b,k.ease()));
    }
    void curve(Ease e){put(anchor().curved(e));}
    void add(){if(selected()<0)put(current());}
    boolean removable(){return frame>0&&frame<last&&selected()>0&&selected()<track().keys().size()-1;}
    void remove(){if(removable())replace(motion.set(channel,track().remove(selected())));}
    void move(int target){
        if(!removable())return;
        int i=selected();
        var keys=track().keys();
        int l=frame(keys.get(i-1))+1,r=frame(keys.get(i+1))-1;
        if(l>r)return;
        int pos=clamp(target,l,r);
        if(pos==frame)return;
        Key k=keys.get(i);
        replace(motion.set(channel,track().remove(i).put(k.timed(AlbumMotion.tick(pos/(double)last)))));
        frame=pos;
    }
}
