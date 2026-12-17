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
final class SanctuarySky {
    private static final Identifier MAP=Identifier.fromNamespaceAndPath("jurumarble_ui","textures/sanctuary/starpath.png");
    private static volatile long expires;
    private static volatile int mode;
    static boolean active(){return mode!=0 && System.nanoTime()-expires<0;}
    private record Sky(int mode) implements CustomPacketPayload {
        static final Type<Sky> ID=new Type<>(Identifier.fromNamespaceAndPath("juru","sanctuary_sky"));
        public Type<Sky> type(){return ID;}
        void write(FriendlyByteBuf b){b.writeByte(mode);}
        static Sky read(FriendlyByteBuf b){return new Sky(b.readUnsignedByte());}
    }
    private record Ride(boolean on,java.util.List<java.util.UUID> riders) implements CustomPacketPayload {
        static final Type<Ride> ID=new Type<>(Identifier.fromNamespaceAndPath("juru","sanctuary_ride"));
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
        ClientPlayNetworking.registerGlobalReceiver(Ride.ID,(m,c)->kr.jurumarble.ui.mafia.CoasterShow.ride(m.on(),m.riders()));
        PayloadTypeRegistry.clientboundPlay().register(Sky.ID,CustomPacketPayload.codec(Sky::write,Sky::read));
        ClientPlayNetworking.registerGlobalReceiver(Sky.ID,(m,c)->{expires=System.nanoTime()+3500000000L;mode=m.mode();});
        ClientPlayConnectionEvents.DISCONNECT.register((a,b)->{mode=0;expires=0;kr.jurumarble.ui.mafia.CoasterShow.ride(false,java.util.List.of());});
        LevelRenderEvents.COLLECT_SUBMITS.register(SanctuarySky::draw);
    }
    static void draw(LevelRenderContext ctx){
        if(mode!=1 || !active())return;
        double phase=(System.nanoTime()/1e9*.003)%(2*PI);
        float spin=(float)sin(phase),turn=(float)cos(phase);
        ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(),RenderTypes.entityCutoutCull(MAP),(pose,out)->{
            for(int j=0;j<ROWS;j++) for(int i=0;i<COLS;i++) for(int corner=0;corner<4;corner++){
                Point p=MESH[j+(corner>>1)][i+(corner==1||corner==2?1:0)];
                out.addVertex(pose,p.x*turn+p.z*spin,p.y,p.z*turn-p.x*spin).setColor(0xffffffff)
                   .setUv(p.u,p.v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xf000f0).setNormal(pose,0,1,0);
            }
        });
    }
    private static final int COLS=128,ROWS=80;
    private record Point(float x,float y,float z,float u,float v){}
    private static final Point[][] MESH=new Point[ROWS+1][COLS+1];
    static {
        for(int j=0;j<=ROWS;j++) for(int i=0;i<=COLS;i++){
            float u=(float)i/COLS,v=(float)j/ROWS;
            double a=u*2*PI,b=(.5-v)*PI;
            // Project the bottom along view rays so the sky covers the masked support surface.
            double radius=b<0?min(78,1.18/-sin(b)):78;
            MESH[j][i]=new Point((float)(radius*cos(b)*sin(a)),(float)(radius*sin(b)),
                (float)(radius*cos(b)*cos(a)),u,v);
        }
    }
}
