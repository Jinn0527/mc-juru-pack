package kr.jurumarble.ui;

import net.fabricmc.fabric.api.client.networking.v1.*;
import net.fabricmc.fabric.api.client.rendering.v1.level.*;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import static java.lang.Math.*;

/** Participant-only celestial sphere. Nothing is placed in the level. */
public final class SanctuarySky {
    private static final Identifier MAP=Identifier.fromNamespaceAndPath("jurumarble_ui","textures/sanctuary/starpath.png");
    private static volatile long expires;
    private static volatile int mode;
    private static net.minecraft.client.CameraType beforeRide;
    private static void camera(boolean restore){
        var options=net.minecraft.client.Minecraft.getInstance().options;
        if(beforeRide==null)return;
        if(!restore)options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
        else {
            if(options.getCameraType().isFirstPerson())options.setCameraType(beforeRide);
            beforeRide=null;
        }
    }
    static boolean active(){return mode!=0 && System.nanoTime()-expires<0;}
    private static long orbitStart;
    private static boolean filming;
    private static long approachStart;
    private static boolean approaching;
    private static void sync(int scene,int tick){
        long now=System.nanoTime();
        boolean near=scene==1 && tick==0;
        if(near && (!approaching || !active()))approachStart=now;
        approaching=near;
        if(scene==2 && tick>=0){
            long desired=now-tick*50000000L;
            if(!filming || !active() || tick==0)orbitStart=desired;
            else orbitStart+=(desired-orbitStart)/5;
        }
        filming=scene==2 && tick>=0;
    }
    public static boolean approaching(){return approaching && active() && mode==1;}
    // Ease back to the exact first orbit pose without moving the player off the bridge.
    public static Pose approach(){
        var eye=net.minecraft.client.Minecraft.getInstance().player.getEyePosition();
        double k=ramp((System.nanoTime()-approachStart)/1300000000.);
        double x=eye.x+(38*sin(toRadians(-12))-eye.x)*k;
        double z=eye.z-.65+(18-38*cos(toRadians(-12))-eye.z+.65)*k;
        double y=eye.y+(215-eye.y)*k;
        return new Pose(x,y,z,(float)toDegrees(atan2(x,18-z)),
            (float)toDegrees(atan2(y-184-3.5*k,hypot(x,18-z))));
    }
    public static boolean filming(){return filming && active() && mode==2;}
    public record Pose(double x,double y,double z,float yaw,float pitch){}
    private static double ramp(double t){
        t=clamp(t,0.,1.);
        return t*t*(3-2*t);
    }
    public static double sceneTick(){return (System.nanoTime()-orbitStart)/50000000.;}
    public static boolean orbiting(){return filming() && sceneTick()<520;}
    // Align to the rotation axis before the turn. Both cameras switch under black at tick 520.
    public static Pose orbit(){
        double elapsed=sceneTick();
        if(elapsed<100){
            double ease=ramp((elapsed-28)/32);
            double angle=toRadians(-12*(1-ease)), height=47-27.5*ease+2*ramp((elapsed-40)/20);
            double distance=38+2*ease;
            return new Pose(distance*sin(angle),168+height,18-distance*cos(angle),(float)toDegrees(angle),
                (float)toDegrees(atan2(27.5*(1-ease),distance)));
        }
        double tick=elapsed-20;
        double push=ramp((tick-80)/34), fall=clamp((tick-108)/52,0.,1.);
        // Reframe the near walkway before widening to the full orbit.
        double reveal=ramp((tick-154)/38), wide=ramp((tick-196)/58);
        double rise=ramp((tick-180)/260),turn=ramp((tick-186)/292);
        double angle=toRadians(-2*push-12*reveal-13*wide+243*turn);
        double radius=40-34.25*push+50.25*reveal+38*wide;
        double grain=17.1-8.95*fall*fall;
        double height=5*(1-ramp((elapsed-100)/26))+16.5+(grain-16.5)*push+(13-grain)*reveal+(20+31*rise)*wide;
        double bottom=atan2(height,radius-45), top=atan2(height-37*rise,radius+45);
        double pitch=toRadians(11)*reveal*(1-wide)+(bottom+top)*.5*wide;
        return new Pose(radius*sin(angle),168+height,18-radius*cos(angle),
            (float)toDegrees(angle),(float)toDegrees(pitch));
    }
    private record Sky(int mode,int tick) implements CustomPacketPayload {
        static final Type<Sky> ID=new Type<>(Identifier.fromNamespaceAndPath("juru","sanctuary_sky"));
        public Type<Sky> type(){return ID;}
        void write(FriendlyByteBuf b){b.writeByte(mode);if(tick>=0)b.writeShort(tick);}
        static Sky read(FriendlyByteBuf b){return new Sky(b.readUnsignedByte(),b.readableBytes()>=2?b.readUnsignedShort():-1);}
    }
    private record Ride(boolean on,java.util.List<java.util.UUID> riders) implements CustomPacketPayload {
        static final Type<Ride> ID=new Type<>(Identifier.fromNamespaceAndPath("juru","sanctuary_duo"));
        public Type<Ride> type(){return ID;}
        void write(FriendlyByteBuf b){b.writeBoolean(on);riders.forEach(b::writeUUID);}
        static Ride read(FriendlyByteBuf b){
            boolean on=b.readBoolean();
            var ids=new java.util.ArrayList<java.util.UUID>();
            while(b.readableBytes()>=16 && ids.size()<9)ids.add(b.readUUID());
            return new Ride(on,ids);
        }
    }
    static void init(){
        PayloadTypeRegistry.clientboundPlay().register(Ride.ID,CustomPacketPayload.codec(Ride::write,Ride::read));
        ClientPlayNetworking.registerGlobalReceiver(Ride.ID,(m,c)->{
            if(m.on())beforeRide=net.minecraft.client.Minecraft.getInstance().options.getCameraType();
            else camera(false);
            kr.jurumarble.ui.mafia.CoasterShow.ride(m.on(),m.riders());
        });
        PayloadTypeRegistry.clientboundPlay().register(Sky.ID,CustomPacketPayload.codec(Sky::write,Sky::read));
        ClientPlayNetworking.registerGlobalReceiver(Sky.ID,(m,c)->{sync(m.mode(),m.tick());expires=System.nanoTime()+3500000000L;mode=m.mode();if(mode==0)camera(true);});
        ClientPlayConnectionEvents.DISCONNECT.register((a,b)->{camera(true);approaching=false;filming=false;mode=0;expires=0;kr.jurumarble.ui.mafia.CoasterShow.ride(false,java.util.List.of());});
        LevelRenderEvents.COLLECT_SUBMITS.register(SanctuarySky::draw);
    }
    static void draw(LevelRenderContext ctx){
        if(filming())SanctuaryWave.draw(ctx,sceneTick()-180);
        if(!active())return;
        double phase=(System.nanoTime()/1e9*.003)%(2*PI);
        float spin=(float)sin(phase),turn=(float)cos(phase);
        // The raised camera must see the player and the bottom of the floating glass.
        Point[][] sky=mode==2 || approaching()?SPHERE:MESH;
        // Keep the skydome beyond the far rim even at the widest orbit.
        float radiusScale=mode==2?(float)max(1,(ctx.levelState().cameraRenderState.pos.distanceTo(
            new net.minecraft.world.phys.Vec3(0,184,18))+52)/78):1;
        ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(),RenderTypes.entityCutoutCull(MAP),(pose,out)->{
            for(int j=0;j<ROWS;j++) for(int i=0;i<COLS;i++) for(int corner=0;corner<4;corner++){
                Point p=sky[j+(corner>>1)][i+(corner==1||corner==2?1:0)];
                out.addVertex(pose,(p.x*turn+p.z*spin)*radiusScale,p.y*radiusScale,(p.z*turn-p.x*spin)*radiusScale).setColor(0xffffffff)
                   .setUv(p.u,p.v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xf000f0).setNormal(pose,0,1,0);
            }
        });
    }
    private static final int COLS=128,ROWS=80;
    private record Point(float x,float y,float z,float u,float v){}
    private static final Point[][] MESH=new Point[ROWS+1][COLS+1];
    private static final Point[][] SPHERE=new Point[ROWS+1][COLS+1];
    static {
        for(int j=0;j<=ROWS;j++) for(int i=0;i<=COLS;i++){
            float u=(float)i/COLS,v=(float)j/ROWS;
            double a=u*2*PI,b=(.5-v)*PI;
            // Project the bottom along view rays so the sky covers the masked support surface.
            double radius=b<0?min(108,5.1/-sin(b)):108;
            SPHERE[j][i]=new Point((float)(78*cos(b)*sin(a)),(float)(78*sin(b)),
                (float)(78*cos(b)*cos(a)),u,v);
            MESH[j][i]=new Point((float)(radius*cos(b)*sin(a)),(float)(radius*sin(b)),
                (float)(radius*cos(b)*cos(a)),u,v);
        }
    }
}
