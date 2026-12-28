package kr.jurumarble.ui;

import java.nio.ByteBuffer;
import java.util.Arrays;

/** Run with the JDK alone. Covers timeline edits and the JPEG wire format without a game session. */
public final class AlbumTimelineTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    static void near(double a,double b){check(Math.abs(a-b)<.00005);}
    public static void main(String[] args) {
        var m=AlbumMotion.initial(2);
        var range=new AlbumMotion.Span(3,12,45);
        near(range.sample(0,63),3);
        near(range.sample(22,63),7.5);
        near(range.sample(44,63),12);
        near(range.sample(62,63),12);
        near(range.sample(36,37),12);
        check(range.duration(37)==37);
        check(AlbumMotion.Span.ALL.duration(203)==60);
        near(new AlbumMotion.Span(3,12,-1).sample(0,63),0);
        byte[] original={(byte)255,(byte)216,(byte)255,(byte)217};
        var timed=AlbumMotion.attach(original,m.trim(range));
        check(AlbumMotion.read(timed).span().equals(range));
        check(AlbumMotion.read(AlbumMotion.attach(timed,m)).span().equals(AlbumMotion.Span.ALL));
        check(Arrays.equals(original,AlbumMotion.attach(timed,null)));
        timed[original.length+6]=12;
        check(AlbumMotion.read(timed)==null);
        var l=new AlbumTimeline(m,63);
        l.seek(31);l.channel=1;
        l.begin();l.value(.8,0);l.value(.6,0);l.value(.5,0);l.end();
        near(l.motion.at(.5).size(),.5);
        check(l.track().keys().size()==3);
        l.restore(false);check(l.motion.equals(m));l.restore(true);
        l.move(52);l.move(99);check(l.frame==61);
        l.remove();check(l.track().keys().size()==2);
        l.seek(62);l.remove();check(l.track().keys().size()==2);
        l.seek(0);l.value(.5,0);l.seek(62);l.value(.5,0);
        l.seek(31);l.channel=0;l.value(.65,.32);
        l.curve(new AlbumMotion.Ease(.15,.7,.65,.85,0));
        l.channel=2;l.value(-270,0);
        l.channel=3;l.value(.3,0);
        near(l.motion.at(.5).x(),.65);near(l.motion.angle(.5),-270);near(l.motion.opacity(.5),.3);
        var edited=l.motion.with(new AlbumMotion.Effects(9,42));
        byte[] jpg={(byte)255,(byte)216,0,1,(byte)255,(byte)217};
        byte[] bytes=AlbumMotion.attach(jpg,edited);
        check(AlbumMotion.read(jpg)==null);
        check(Arrays.equals(AlbumMotion.attach(bytes,null),jpg));
        check(Arrays.equals(AlbumMotion.attach(bytes,edited),bytes));
        AlbumMotion read=AlbumMotion.read(bytes);
        check(read.effects().equals(edited.effects()));
        for(int i=0;i<=202;i++){
            double t=i/202.;
            near(read.at(t).x(),edited.at(t).x());near(read.at(t).y(),edited.at(t).y());
            near(read.at(t).size(),edited.at(t).size());near(read.angle(t),edited.angle(t));
            near(read.opacity(t),edited.opacity(t));
        }
        ByteBuffer.wrap(bytes).putFloat(jpg.length+10,Float.NaN);
        check(AlbumMotion.read(bytes)==null);
        for(int version=1;version<=2;version++){
            var old=ByteBuffer.allocate(jpg.length+(version==1?36:52)).put(jpg).putInt(0x4a4d3030+version);
            for(float f:new float[]{.5f,.5f,1,.4f,.6f,.5f,.5f,-.5f})old.putFloat(f);
            if(version==2)old.putFloat(-90).putFloat(90).putInt(4).putInt(14);
            var legacy=AlbumMotion.read(old.array());
            check(legacy!=null);
            near(legacy.at(.5).size(),1-.5*.375*.375*(3-2*.375));
            near(legacy.angle(1),version==1?0:90);
            near(legacy.opacity(.2),1);
            check(Arrays.equals(AlbumMotion.attach(old.array(),null),jpg));
        }
        System.out.println("AlbumTimelineTest passed");
    }
}