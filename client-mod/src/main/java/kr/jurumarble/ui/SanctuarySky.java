package kr.jurumarble.ui;

import net.fabricmc.fabric.api.client.networking.v1.*;
import net.fabricmc.fabric.api.client.rendering.v1.level.*;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import static java.lang.Math.*;

/** Participant-only celestial sphere. Nothing is placed in the level. */
public final class SanctuarySky {
    static final Identifier MAP=Identifier.fromNamespaceAndPath("jurumarble_ui","textures/sanctuary/starpath.png");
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
    // Slew small network timing errors over time instead of stepping the camera and hands.
    private static final class Timeline {
        long sample;
        double tick,offset;
        double at(long now){
            double dt=(now-sample)/50000000.;
            return tick+dt+offset*exp(-dt/12);
        }
        void sync(long now,int target,boolean reset){
            double error=at(now)-target;
            offset=reset || abs(error)>12?0:error;
            sample=now;
            tick=target;
        }
    }
    private static final Timeline orbitTime=new Timeline(),backTime=new Timeline();
    private static long skyStart;
    private static boolean filming;
    private static long approachStart;
    private static boolean approaching;
    private static void sync(int scene,int tick){
        long now=System.nanoTime();
        if(scene!=2){layers=null;SanctuaryMotion.clearFlip();}
        if(scene!=1)SanctuaryGiver.clear();
        boolean near=scene==1 && tick==0;
        if(near && (!approaching || !active()))approachStart=now;
        approaching=near;
        if(scene==2 && tick>=0){
            orbitTime.sync(now,tick,!filming || !active() || tick==0);
        }
        filming=scene==2 && tick>=0;
    }
    public static boolean shadowFree(){
        return active();
    }
    public static boolean approaching(){return approaching && active() && mode==1;}
    // Ease back to the exact first orbit pose without moving the player off the bridge.
    public static Pose approach(float partial){
        var eye=net.minecraft.client.Minecraft.getInstance().player.getEyePosition(partial);
        double k=ramp((System.nanoTime()-approachStart)/1300000000.);
        var shot=SanctuaryGiver.shot();
        if(shot!=null && k>=1)return shot;
        double x=eye.x+(10.5*sin(toRadians(-24))-eye.x)*k;
        double z=eye.z-.65+(18-10.5*cos(toRadians(-24))-eye.z+.65)*k;
        double y=eye.y+(207-eye.y)*k;
        return new Pose(x,y,z,(float)toDegrees(atan2(x,18-z)),
            (float)toDegrees(atan2(y-184-15*k,hypot(x,18-z))));
    }
    public static boolean scriptedCamera(){
        return orbiting() || approaching() || GroveShot.active() || backTick()>=0 || MemoryScene.returning();
    }
    public static boolean canGrade(){return orbiting() || approaching() || GroveShot.active();}
    public static boolean filming(){return filming && active() && mode==2;}
    public record Pose(double x,double y,double z,float yaw,float pitch){}
    private static double ramp(double t){
        t=clamp(t,0.,1.);
        return t*t*(3-2*t);
    }
    public static double sceneTick(){return orbitTime.at(System.nanoTime());}
    private static int buildTicks(){return layers==null?280:layers.length-1;}
    // Keep the fade shader's local clock centred on the switch back to first person.
    public static double fadeTick(){return sceneTick()+280-buildTicks();}
    public static boolean orbiting(){return filming() && fadeTick()<520;}
    // Align to the rotation axis before the turn. Switch cameras under black after the roof settles.
    private static byte[] layers;
    // Triangular smoothing across adjacent layers keeps the tracking shot continuous.
    static double rise(double t){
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
            double settle=ramp(elapsed/28);
            angle-=toRadians(12*(1-settle));
            double distance=10.5+27.5*settle+2*ease;
            height-=8*(1-settle);
            return new Pose(distance*sin(angle),168+height,18-distance*cos(angle),(float)toDegrees(angle),
                (float)toDegrees(atan2((8+19.5*settle)*(1-ease),distance)));
        }
        double tick=elapsed-20;
        double push=ramp((tick-80)/34), fall=clamp((tick-108)/52,0.,1.);
        // Reframe the near walkway before widening to the full orbit.
        double reveal=ramp((tick-154)/38), wide=ramp((tick-196)/50);
        double rise=rise(elapsed-180),turn=ramp((tick-174)/(buildTicks()+16.));
        double crown=buildTicks()==160?ramp((elapsed-308)/65):0;
        double sweep=buildTicks()==160?ramp((elapsed-239)/102):0;
        double angle=toRadians(-2*push-12*reveal-13*wide+(buildTicks()==160?86:243)*turn+9*crown);
        double radius=40-34.25*push+50.25*reveal+30*wide+10*crown;
        double grain=17.94-(17.94-8.15)*fall*fall;
        double height=5*(1-ramp((elapsed-100)/26))+16.5+(grain-16.5)*push+(13-grain)*reveal+(11+25*rise+16*sweep)*wide;
        double bottom=atan2(height,radius-45), top=atan2(height-max(20,37*rise),radius+45);
        double pitch=toRadians(11)*reveal*(1-wide)+(bottom+top)*.5*wide;
        // The last lift holds the lantern on the axis of the completed dome.
        pitch+=(atan2(height-19,radius)-pitch)*crown;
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
    private record Audio(int id,float volume,float pitch) implements CustomPacketPayload {
        static final Type<Audio> ID=new Type<>(Identifier.fromNamespaceAndPath("juru","sanctuary_audio"));
        public Type<Audio> type(){return ID;}
        void write(FriendlyByteBuf b){b.writeByte(id);b.writeFloat(volume);b.writeFloat(pitch);}
        static Audio read(FriendlyByteBuf b){return new Audio(b.readUnsignedByte(),b.readFloat(),b.readFloat());}
        private static final String[] SCORE={"wish","pour","turn","foundation","vault","leaves","keep","air","pass"};
        void play(){
            Identifier sound;
            if(id>=5 && id<5+SCORE.length)sound=Identifier.parse("jurumarble_ui:shore."+SCORE[id-5]);
            else if(id==14 || id==15)sound=Identifier.parse("jurumarble:garden.clock."+(id==14?"rewind":"stop"));
            else {
            var event=switch(id){
                case 0 -> SoundEvents.WOODEN_TRAPDOOR_OPEN;
                case 1 -> SoundEvents.SAND_PLACE;
                case 2 -> SoundEvents.WOODEN_TRAPDOOR_CLOSE;
                case 3 -> SoundEvents.BELL_BLOCK;
                case 4 -> SoundEvents.AMETHYST_BLOCK_CHIME;
                default -> null;
            };
            if(event==null)return;
            sound=event.location();
            }
            if(!(volume>0 && volume<=1 && pitch>=.5f && pitch<=2))return;
            // Relative playback follows the listener through camera cuts, without world falloff.
            net.minecraft.client.Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(
                sound,SoundSource.MASTER,volume,pitch,SoundInstance.createUnseededRandom(),
                false,0,SoundInstance.Attenuation.NONE,0,0,0,true));
        }
    }
    private record Back(int tick,int x,int y,int z) implements CustomPacketPayload {
        static final Type<Back> ID=new Type<>(Identifier.parse("juru:garden_rewind"));
        public Type<Back> type(){return ID;}
        void write(FriendlyByteBuf b){
            b.writeShort(tick);
            if(tick>=0)b.writeInt(x).writeInt(y).writeInt(z);
        }
        static Back read(FriendlyByteBuf b){
            int t=b.readShort();
            return t<0?new Back(-1,0,0,0):new Back(t,b.readInt(),b.readInt(),b.readInt());
        }
    }
    private static Back back;
    private static long backAt,revealAt;
    private static net.minecraft.client.multiplayer.ClientLevel gardenLevel;
    static double backTick(){
        if(back==null)return -1;
        long age=System.nanoTime()-backAt;
        if(age>900000000L || gardenLevel!=net.minecraft.client.Minecraft.getInstance().level){
            back=null;gardenLevel=null;return -1;
        }
        return min(back.tick+16.,backTime.at(System.nanoTime()));
    }
    public static boolean gardenHud(net.minecraft.client.gui.GuiGraphicsExtractor g){
        if(MemoryScene.hud(g) || GroveShot.active())return true;
        double t=backTick();
        if(t<0)return false;
        GardenDial.date(g,t);
        double opacity=max(1-ramp(t/8),ramp((t-553)/9));
        if(opacity>0)g.fill(0,0,g.guiWidth(),g.guiHeight(),(int)(255*opacity)<<24);
        return true;
    }
    public static Pose gardenView(){
        var photo=MemoryScene.camera();if(photo!=null)return photo;
        var grove=GroveShot.camera();
        if(grove!=null)return grove;
        if(MemoryScene.returning()){
            double f=MemoryScene.returnTime();
            double begin=1-ramp(f/48), end=ramp((f-326)/52);
            double x=4.5*begin-2.4*end, z=-10*begin-14*end;
            double y=30-21*begin-15*end;
            return new Pose(x,168+y,18+z,(float)(180+toDegrees(atan2(6.5*begin-8.6*end,25+z+end))),
                (float)(90-88*begin-86*end));
        }
        double t=backTick();
        if(t<0 || t>=563)return null;
        double travel=ramp((t-288)/56), widen=ramp((t-416)/75);
        double x=4.5*travel, y=30-21*travel+3*widen, z=-10*travel+5*widen;
        return new Pose(back.x+x,back.y+y,back.z+z,(float)(180+toDegrees(atan2(6.5*travel,25+z))),
            (float)(90-88*travel-6*widen));
    }
    static void init(){
        SanctuaryMotion.init();
        WishLights.init();
        GroveShot.init();
        MemoryScene.init();
        net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.addLast(
            Identifier.parse("jurumarble:garden_transition"),(g,dt)->{
                double t=backTick();
                double opacity=t>=0?max(1-ramp(t/8),ramp((t-553)/9)):
                    revealAt==0?0:1-ramp((System.nanoTime()-revealAt)/600000000.);
                if(opacity>0)g.fill(0,0,g.guiWidth(),g.guiHeight(),(int)(255*opacity)<<24);
            });
        PayloadTypeRegistry.clientboundPlay().register(Back.ID,CustomPacketPayload.codec(Back::write,Back::read));
        ClientPlayNetworking.registerGlobalReceiver(Back.ID,(m,c)->{
            long now=System.nanoTime();
            if(m.tick<0 && back!=null && back.tick>=560)revealAt=now;
            if(m.tick==0)revealAt=0;
            backTime.sync(now,m.tick,back==null || m.tick<=0);
            back=m.tick<0?null:m;
            gardenLevel=back==null?null:c.client().level;
            backAt=System.nanoTime();
        });
        PayloadTypeRegistry.clientboundPlay().register(Audio.ID,CustomPacketPayload.codec(Audio::write,Audio::read));
        ClientPlayNetworking.registerGlobalReceiver(Audio.ID,(m,c)->m.play());
        SanctuaryGiver.init();
        SanctuaryTransfer.init();
        PayloadTypeRegistry.clientboundPlay().register(Ride.ID,CustomPacketPayload.codec(Ride::write,Ride::read));
        ClientPlayNetworking.registerGlobalReceiver(Ride.ID,(m,c)->{
            if(m.on()){
                boolean fromTunnel=MemoryScene.releaseTrain();
                skyStart=System.nanoTime();
                beforeRide=fromTunnel?null:net.minecraft.client.Minecraft.getInstance().options.getCameraType();
            }
            else camera(false);
            kr.jurumarble.ui.mafia.CoasterShow.ride(m.on(),m.riders());
        });
        PayloadTypeRegistry.clientboundPlay().register(Heights.ID,CustomPacketPayload.codec(Heights::write,Heights::read));
        ClientPlayNetworking.registerGlobalReceiver(Heights.ID,(m,c)->layers=m.levels());
        PayloadTypeRegistry.clientboundPlay().register(Sky.ID,CustomPacketPayload.codec(Sky::write,Sky::read));
        ClientPlayNetworking.registerGlobalReceiver(Sky.ID,(m,c)->{
            if(m.mode()==3 || (m.mode()==0 && mode!=0))SanctuaryTransfer.begin(m.mode()==0);
            else if(m.mode()==0)SanctuaryTransfer.reset();
            else if(m.mode()==1)SanctuaryTransfer.boarded();
            if(m.mode()==3 || m.mode()==0)kr.jurumarble.ui.mafia.CoasterShow.entrance(m.mode()==3);
            if(m.mode()==3)return;
            sync(m.mode(),m.tick());expires=System.nanoTime()+3500000000L;mode=m.mode();if(mode==0)camera(true);});
        ClientPlayConnectionEvents.DISCONNECT.register((a,b)->{GroveShot.clear();SanctuaryMotion.reset();revealAt=0;back=null;gardenLevel=null;SanctuaryTransfer.reset();SanctuaryGiver.clear();camera(true);approaching=false;filming=false;mode=0;expires=0;kr.jurumarble.ui.mafia.CoasterShow.ride(false,java.util.List.of());});
        LevelRenderEvents.COLLECT_SUBMITS.register(SanctuarySky::draw);
    }
    static void draw(LevelRenderContext ctx){
        if(active() && mode==1)SanctuaryGiver.draw(ctx);
        if(filming())SanctuaryWave.draw(ctx,sceneTick()-180);
        double replay=backTick();
        boolean station=Whorl.atStation(ctx.levelState().cameraRenderState.pos);
        if(station || (!active() && replay<0))return;
        // Same steady sidereal drift as the original dome. Only the initial bearing is cued
        // to the ride, so the new star at atlas X=1006 passes over the entry around the reveal.
        double seconds=station?Whorl.elapsed(Whorl.stationStart):(System.nanoTime()-skyStart)/1e9;
        double phase=((seconds-75)*.003-1006.5*2*PI/4096)%(2*PI);
        float spin=(float)sin(phase),turn=(float)cos(phase);
        // The raised camera must see the player and the bottom of the floating glass.
        Point[][] sky=SPHERE;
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
    private static final Point[][] SPHERE=new Point[ROWS+1][COLS+1];
    static {
        for(int j=0;j<=ROWS;j++) for(int i=0;i<=COLS;i++){
            float u=(float)i/COLS,v=(float)j/ROWS;
            double a=u*2*PI,b=(.5-v)*PI;
            SPHERE[j][i]=new Point((float)(78*cos(b)*sin(a)),(float)(78*sin(b)),
                (float)(78*cos(b)*cos(a)),u,v);
        }
    }
}
