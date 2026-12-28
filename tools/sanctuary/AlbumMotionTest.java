package kr.jurumarble.ui;

import java.nio.ByteBuffer;
import java.util.Arrays;

// Compile with AlbumMotion.java and run with -ea.
class AlbumMotionTest {
    public static void main(String[] args){
        byte[] raw={(byte)255,(byte)216,(byte)255,(byte)217};
        var old=ByteBuffer.allocate(40).put(raw).putInt(0x4a4d3031);
        for(float f:new float[]{.5f,.5f,1,.25f,.25f,.5f,1,-1})old.putFloat(f);
        var base=AlbumMotion.read(old.array());
        assert base!=null&&base.effects().type()==0&&base.tracks().get(0).keys().getFirst().ease().bias()==1&&base.tracks().get(1).keys().getFirst().ease().bias()==-1;
        assert AlbumMotion.read(raw)==null;
        for(int effect=0;effect<AlbumMotion.Effects.NAMES.length;effect++){
            var angles=base.tracks().get(AlbumMotion.TURN)
                .put(new AlbumMotion.Key(0,-360,0,AlbumMotion.Ease.old(1)))
                .put(new AlbumMotion.Key(AlbumMotion.END,360,0,AlbumMotion.Ease.SMOOTH));
            var m=base.set(AlbumMotion.TURN,angles).with(new AlbumMotion.Effects(effect,48));
            var bytes=AlbumMotion.attach(old.array(),m);
            assert bytes.length==raw.length+AlbumMotion.bytes(m);
            assert Arrays.equals(bytes,AlbumMotion.attach(raw,AlbumMotion.read(bytes)));
            assert Arrays.equals(bytes,AlbumMotion.attach(bytes,m));
            assert Arrays.equals(raw,AlbumMotion.attach(bytes,null));
            assert m.effects().duration(37)==36;
            assert m.angle(0)==-360&&m.angle(1)==360;
            for(int i=0;i<203;i++){
                double t=i/202.;
                var v=m.at(t);
                double r=Math.toRadians(m.angle(t));
                double c=Math.cos(r),s=Math.sin(r),k=v.size()/(Math.abs(c)+Math.abs(s));
                for(double x:new double[]{-.5,.5})for(double y:new double[]{-.5,.5}){
                    assert Math.abs(v.x()+k*(x*c+y*s)-.5)<.500001;
                    assert Math.abs(v.y()+k*(y*c-x*s)-.5)<.500001;
                }
            }
        }
        assert new AlbumMotion.Effects(255,-100).type()==0;
        System.out.println("Legacy, effects, duration, camera coverage OK");
    }
}
