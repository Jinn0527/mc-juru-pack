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
    private static long orbitStart,skyStart;
    private static boolean filming;
    private static long approachStart;
    private static boolean approaching;
    private static void sync(int scene,int tick){
        long now=System.nanoTime();
        if(scene!=2)layers=null;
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
    public static Pose approach(float partial){
        var eye=net.minecraft.client.Minecraft.getInstance().player.getEyePosition(partial);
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
    private static int buildTicks(){return layers==null?280:layers.length-1;}
    // Keep the fade shader's local clock centred on the switch back to first person.
    public static double fadeTick(){return sceneTick()+280-buildTicks();}
    public static boolean orbiting(){return filming() && fadeTick()<520;}
    // Align to the rotation axis before the turn. Switch cameras under black after the roof settles.
    private static byte[] layers;
    // Triangular smoothing across adjacent layers keeps the tracking shot continuous.
    private static double layerRise(double t){
        if(layers==null)return ramp((t-68)/212);
        double sum=0,weight=0;
        for(int k=(int)floor(t)-11;k<=(int)floor(t)+12;k++){
            double w=max(0,12-abs(t-k));
            sum+=w*layers[clamp(k,0,layers.length-1)];
            weight+=w;
        }
        return sum/(weight*37);
    }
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
        double reveal=ramp((tick-154)/38), wide=ramp((tick-196)/50);
        double rise=layerRise(elapsed-180),turn=ramp((tick-186)/(buildTicks()+12.));
        double angle=toRadians(-2*push-12*reveal-13*wide+(buildTicks()==160?148:243)*turn);
        double radius=40-34.25*push+50.25*reveal+38*wide;
        double grain=17.1-8.95*fall*fall;
        double height=5*(1-ramp((elapsed-100)/26))+16.5+(grain-16.5)*push+(13-grain)*reveal+(10+41*rise)*wide;
        double bottom=atan2(height,radius-45), top=atan2(height-max(20,37*rise),radius+45);
        double pitch=toRadians(11)*reveal*(1-wide)+(bottom+top)*.5*wide;
        return new Pose(radius*sin(angle),168+height,18-radius*cos(angle),
            (float)toDegrees(angle),(float)toDegrees(pitch));
    }
    private record Heights(byte[] levels) implements CustomPacketPayload {
        static final Type<Heights> ID=new Type<>(Identifier.fromNamespaceAndPath("juru","sanctuary_heights"));
        public Type<Heights> type(){return ID;}
        void write(FriendlyByteBuf b){b.writeBytes(levels);}
        static Heights read(FriendlyByteBuf b){
            if(b.readableBytes()!=161 && b.readableBytes()!=281)throw new IllegalArgumentException("Invalid layer count");
            byte[] curve=new byte[b.readableBytes()];
            b.readBytes(curve);
            for(byte y:curve)if(y<0 || y>37)throw new IllegalArgumentException("Invalid layer height");
            return new Heights(curve);
        }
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
            if(m.on()){
                skyStart=System.nanoTime();
                beforeRide=net.minecraft.client.Minecraft.getInstance().options.getCameraType();
            }
            else camera(false);
            kr.jurumarble.ui.mafia.CoasterShow.ride(m.on(),m.riders());
        });
        PayloadTypeRegistry.clientboundPlay().register(Heights.ID,CustomPacketPayload.codec(Heights::write,Heights::read));
        ClientPlayNetworking.registerGlobalReceiver(Heights.ID,(m,c)->layers=m.levels());
        PayloadTypeRegistry.clientboundPlay().register(Sky.ID,CustomPacketPayload.codec(Sky::write,Sky::read));
        ClientPlayNetworking.registerGlobalReceiver(Sky.ID,(m,c)->{
            if(m.mode()==3 || m.mode()==0)kr.jurumarble.ui.mafia.CoasterShow.entrance(m.mode()==3);
            if(m.mode()==3)return;
            sync(m.mode(),m.tick());expires=System.nanoTime()+3500000000L;mode=m.mode();if(mode==0)camera(true);});
        ClientPlayConnectionEvents.DISCONNECT.register((a,b)->{camera(true);approaching=false;filming=false;mode=0;expires=0;kr.jurumarble.ui.mafia.CoasterShow.ride(false,java.util.List.of());});
        LevelRenderEvents.COLLECT_SUBMITS.register(SanctuarySky::draw);
    }
    static void draw(LevelRenderContext ctx){
        if(filming())SanctuaryWave.draw(ctx,sceneTick()-180);
        if(!active())return;
        // Same steady sidereal drift as the original dome. Only the initial bearing is cued
        // to the ride, so the new star at atlas X=1006 passes over the entry around the reveal.
        double seconds=(System.nanoTime()-skyStart)/1e9;
        double phase=((seconds-75)*.003-1006.5*2*PI/4096)%(2*PI);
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
