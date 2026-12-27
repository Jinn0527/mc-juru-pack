package kr.jurumarble.ui;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import static java.lang.Math.*;

/** The clock for the closed capsule is relative to the end of its lid motion.
 * Only the camera moves. A stream stops before any interactive book or photo. */
final class GroveShot {
    private record Marker(int shot,int tick,int x,int y,int z) implements CustomPacketPayload {
        static final Type<Marker> ID=new Type<>(Identifier.parse("juru:grove_shot"));
        public Type<Marker> type(){return ID;}
        void write(FriendlyByteBuf b){
            b.writeByte(shot);
            if(shot!=0)b.writeShort(tick).writeInt(x).writeInt(y).writeInt(z);
        }
        static Marker read(FriendlyByteBuf b){
            int code=b.readUnsignedByte();
            if(code==0)return new Marker(0,0,0,0,0);
            if(code>3 || b.readableBytes()!=14)throw new IllegalArgumentException("Invalid grove camera");
            return new Marker(code,b.readShort(),b.readInt(),b.readInt(),b.readInt());
        }
    }
    private static Marker marker;
    private static long sample;
    private static double skew;
    private static ClientLevel level;
    static void init(){
        PayloadTypeRegistry.clientboundPlay().register(Marker.ID,CustomPacketPayload.codec(Marker::write,Marker::read));
        ClientPlayNetworking.registerGlobalReceiver(Marker.ID,(m,c)->{
            if(m.shot==0){clear();return;}
            long now=System.nanoTime();
            double error=marker!=null && marker.shot==m.shot && level==c.client().level?time(now)-m.tick:0;
            skew=abs(error)<7?error:0;
            marker=m;sample=now;level=c.client().level;
        });
    }
    static void clear(){marker=null;level=null;}
    static boolean active(){
        if(marker==null)return false;
        if(level!=Minecraft.getInstance().level || System.nanoTime()-sample>800_000_000L){clear();return false;}
        return true;
    }
    private static double time(long now){
        double dt=(now-sample)*2.e-8;
        return marker.tick+dt+skew*exp(-dt/9);
    }
    private static double ease(double t){return Whorl.ease(t);}
    static SanctuarySky.Pose aim(double x,double y,double z,double a,double b,double c){
        return new SanctuarySky.Pose(x,y,z,(float)toDegrees(atan2(x-a,c-z)),
            (float)toDegrees(atan2(y-b,hypot(x-a,c-z))));
    }
    static SanctuarySky.Pose camera(){
        if(!active())return null;
        Marker m=marker;
        double t=time(System.nanoTime());
        // Each capsule faces the same aisle. Stay on its inner side: two
        // existing cherry crowns hang over the far corners of the platform.
        double sign=m.shot==3 || (m.shot==1 && m.x<0)?1:-1;
        double dx=sign*4.65,dz=16.6,h=8.45,target=7.85;
        if(m.shot==1){
            double close=1-ease((t+40)/69), arc=1-ease((t-6)/144);
            dx-=sign*3.5*arc;
            dz-=4.8*close+1.5*sin(PI*arc);
            h+=2.05*close+1.75*sin(PI*arc);
            target-=3.32*close;
        }else{
            double dip=ease(t/57),bloom=ease((t-58)/83);
            dx-=sign*(1.7*dip+2.45*bloom);
            dz-=5.22*dip-2.7*bloom;
            h-=5.32*dip-4.7*bloom;
            target-=6.94*dip-4.32*bloom;
        }
        return aim(m.x+dx,m.y+h,m.z+dz,m.x,m.y+target,m.z);
    }
    static Vec3 blossom(){
        if(!active() || marker.shot==1)return null;
        return new Vec3(marker.x,marker.y,marker.z);
    }
    static double tick(){return marker==null?0:time(System.nanoTime());}
}
