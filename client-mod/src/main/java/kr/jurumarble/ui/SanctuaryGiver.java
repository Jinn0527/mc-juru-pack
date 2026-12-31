package kr.jurumarble.ui;

import java.util.UUID;
import com.mojang.blaze3d.vertex.PoseStack;
import kr.jurumarble.ui.mafia.MafiaHud;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import org.joml.Matrix4f;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;

/** Render a skin projection at the far lip without moving the real player. */
final class SanctuaryGiver {
    private record Cue(UUID id, int tick, int index, int count) implements CustomPacketPayload {
        static final Type<Cue> ID = new Type<>(Identifier.fromNamespaceAndPath("juru","sanctuary_pour_v2"));
        public Type<Cue> type(){return ID;}
        void write(FriendlyByteBuf b){b.writeUUID(id);b.writeByte(tick);b.writeByte(index);b.writeByte(count);}
        static Cue read(FriendlyByteBuf b){return new Cue(b.readUUID(),b.readUnsignedByte(),b.readUnsignedByte(),b.readUnsignedByte());}
    }
    /** 두 명이 같이 붓기: 사람 A, 사람 B(없으면 0), 틱, 몇 번째, 모두 몇 번 */
    private record Pair(UUID a, UUID b, int tick, int index, int count) implements CustomPacketPayload {
        static final Type<Pair> ID = new Type<>(Identifier.fromNamespaceAndPath("juru","sanctuary_pour_v3"));
        public Type<Pair> type(){return ID;}
        void write(FriendlyByteBuf o){o.writeUUID(a);o.writeUUID(b);o.writeByte(tick);o.writeByte(index);o.writeByte(count);}
        static Pair read(FriendlyByteBuf o){return new Pair(o.readUUID(),o.readUUID(),o.readUnsignedByte(),o.readUnsignedByte(),o.readUnsignedByte());}
    }
    private record Trio(UUID a, UUID b, UUID c, int tick, int index, int count) implements CustomPacketPayload {
        static final Type<Trio> ID = new Type<>(Identifier.fromNamespaceAndPath("juru","sanctuary_pour_v4"));
        public Type<Trio> type(){return ID;}
        void write(FriendlyByteBuf o){o.writeUUID(a);o.writeUUID(b);o.writeUUID(c);o.writeByte(tick);o.writeByte(index);o.writeByte(count);}
        static Trio read(FriendlyByteBuf o){return new Trio(o.readUUID(),o.readUUID(),o.readUUID(),o.readUnsignedByte(),o.readUnsignedByte(),o.readUnsignedByte());}
    }
    private static final int DURATION=148;
    /** 둘이 같이 부을 때 모래시계 둘레로 벌어지는 각도 (서버 SceneDebug.PAIR 와 같게) */
    private static final double PAIR=.34, TRIO=.68;
    private static int index,count;
    private static UUID giver, second, third;
    private static long start;
    private static PlayerModel normal, slim;
    static void init(){
        PayloadTypeRegistry.clientboundPlay().register(Cue.ID,CustomPacketPayload.codec(Cue::write,Cue::read));
        ClientPlayNetworking.registerGlobalReceiver(Cue.ID,(cue,ctx)->cue(cue.id,null,null,cue.tick,cue.index,cue.count));
        PayloadTypeRegistry.clientboundPlay().register(Pair.ID,CustomPacketPayload.codec(Pair::write,Pair::read));
        ClientPlayNetworking.registerGlobalReceiver(Pair.ID,(c,ctx)->
            cue(c.a,c.b.getMostSignificantBits()==0 && c.b.getLeastSignificantBits()==0?null:c.b,null,c.tick,c.index,c.count));
        PayloadTypeRegistry.clientboundPlay().register(Trio.ID,CustomPacketPayload.codec(Trio::write,Trio::read));
        ClientPlayNetworking.registerGlobalReceiver(Trio.ID,(c,ctx)->cue(c.a,c.b,c.c,c.tick,c.index,c.count));
    }
    private static void cue(UUID a,UUID b,UUID c,int tick,int i,int n){
        if(tick>=DURATION || n>8 || i>=n)return;
        index=i; count=n;
        long target=System.nanoTime()-tick*50000000L;
        if(tick==0 || !a.equals(giver))start=target;
        else start+=(target-start)/4;
        giver=a; second=b; third=c;
    }
    static SanctuarySky.Pose shot(){
        if(giver==null || count!=4)return null;
        double t=(System.nanoTime()-start)*2.e-8;
        return pourView(index,t);
    }
    // Each 148 tick take has the same duration. Hold a common axis through
    // both close-ups so the grain always travels from the same pair of hands.
    static SanctuarySky.Pose pourView(int pair,double tick){
        double k=ease(tick/148),tip=ease((tick-27)/28)-ease((tick-96)/27);
        return switch(pair){
            case 0 -> GroveShot.aim(-4.27+4.9*k,207-1.62*k,8.41-.84*k,0,199+1.24*k,18);
            case 1 -> GroveShot.aim(2.75-4.6*k,203.27-.36*tip,13.53+1.74*tip,
                -.13-.61*tip,203.35-1.06*tip,20.45);
            case 2 -> GroveShot.aim(-.34+1.62*k,195.57+1.17*k,16.02+.16*k,
                -.43,203.31,20.18);
            default -> {
                double retreat=ease((tick-73)/75);
                double a=Math.toRadians(third==null?22-46*k:10-20*k);
                double r=(third==null?9.5:11.5)+retreat;
                yield GroveShot.aim(r*Math.sin(a),204.58+2.42*retreat,18-r*Math.cos(a),
                    0,201.68-2.68*retreat,18+2.03*(1-retreat));
            }
        };
    }
    static void clear(){giver=second=third=null;normal=slim=null;}
    private static float ease(double v){
        float f=(float)Math.clamp(v,0.,1.);
        return f*f*(3-2*f);
    }
    static void draw(LevelRenderContext ctx){
        if(giver==null)return;
        double t=(System.nanoTime()-start)/50000000.;
        if(t>=DURATION){giver=second=third=null;return;}
        float opacity=ease(t/16)*ease((146-t)/18);
        if(opacity<.01)return;
        if(third!=null){
            draw(ctx,giver,TRIO,t,opacity);
            draw(ctx,second,-TRIO,t,opacity);
            draw(ctx,third,0,t,opacity);
        } else if(second==null) draw(ctx,giver,0,t,opacity);
        else { draw(ctx,giver,PAIR,t,opacity); draw(ctx,second,-PAIR,t,opacity); }
    }
    /** da: 모래시계 둘레로 돌려 세운 각도 */
    private static void draw(LevelRenderContext ctx,UUID giver,double da,double t,float opacity){
        var skin=MafiaHud.skin(giver);
        // Bake a separate vanilla rig. Animation mods must not replace the scripted arm rotations.
        if(normal==null)normal=new PlayerModel(PlayerModel.createMesh(CubeDeformation.NONE,false).getRoot().bake(64,64),false);
        if(slim==null)slim=new PlayerModel(PlayerModel.createMesh(CubeDeformation.NONE,true).getRoot().bake(64,64),true);
        PlayerModel model=skin.model()==PlayerModelType.SLIM?slim:normal;
        var cam=ctx.levelState().cameraRenderState.pos;
        float walk=1-ease(t/30),exit=ease((t-114)/32);
        float yaw=1.16f*(1-ease((t-14)/16))+1.65f*ease((t-106)/15)+(float)da;
        double radius=5.32+.65*(walk+exit),az=.83*walk-.91*exit+da;
        float step=(float)Math.sin(4*Math.PI*t/30)*ease(t/6)*(1-ease((t-23)/7))
            +(float)Math.sin(4*Math.PI*(t-114)/32)*ease((t-114)/6)*(1-ease((t-140)/6));
        float lift=ease((t-28)/16)-ease((t-99)/12);
        float lean=ease((t-39)/13)-ease((t-90)/14);
        float tilt=ease((t-38)/14)-ease((t-90)/13);
        if(t>=54 && t<97)stream(ctx,t,index,count,da);
        int color=((int)(255*opacity)<<24)|0xffffff;
        ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(),
            RenderTypes.entityTranslucent(skin.body().texturePath()),(pose,out)->{
                var stack=new PoseStack();
                stack.last().set(pose);
                stack.translate(radius*Math.sin(az)-cam.x,168+31.43+4.8-cam.y+.15*Math.abs(step),
                    18+radius*Math.cos(az)-cam.z);
                stack.mulPose(new Matrix4f().rotationY(yaw));
                stack.scale(3.2f,-3.2f,3.2f);
                model.resetPose();
                float bend=.43f*lean;
                float dz=-12*(float)Math.sin(bend), dy=12*(1-(float)Math.cos(bend));
                model.body.xRot=bend;
                model.body.z=model.head.z=dz;
                model.body.y=model.head.y=dy;
                model.head.xRot=.16f+.51f*lean-.14f*lift;
                model.head.yRot=-.28f*walk+.24f*tilt+.34f*(ease((t-103)/8)-ease((t-116)/11));
                model.head.zRot=-.1f*tilt;
                model.rightArm.z=model.leftArm.z=dz;
                model.rightArm.y=2+dy+.65f*tilt;
                model.leftArm.y=2+dy-.65f*tilt;
                model.rightArm.xRot=-.82f-.60f*lift+.43f*tilt+.09f*step;
                model.leftArm.xRot=-.82f-.60f*lift-.31f*tilt-.09f*step;
                model.rightArm.yRot=-.20f+.19f*tilt;
                model.leftArm.yRot=.20f+.14f*tilt;
                model.rightArm.zRot=-.10f*tilt;
                model.leftArm.zRot=.14f*tilt;
                model.rightLeg.xRot=.59f*step+.09f*lean;
                model.leftLeg.xRot=-.59f*step-.09f*lean;
                model.renderToBuffer(stack,out,0xf000f0,OverlayTexture.NO_OVERLAY,color);
            });
    }

    // The prop holds its side tilt from ticks 52..90. The pour starts two ticks later
    // to let the server display finish interpolation. Follow the opening, not the pivot.
    private static final Identifier SAND=Identifier.withDefaultNamespace("textures/block/sand.png");
    private static final double TIP=Math.toRadians(128), SPOUT=2.75*7/16;
    private static final double X=-.4-SPOUT*Math.sin(TIP), Y=34.9+SPOUT*Math.cos(TIP), Z=2.21;
    private static void stream(LevelRenderContext ctx,double t,int index,int count,double da){
        double ca=Math.cos(da), sa=Math.sin(da);
        var cam=ctx.levelState().cameraRenderState.pos;
        double fill=(index+ease((t-61)/36))/count;
        double bed=11.045+3.57*Math.cbrt(fill);
        ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(), RenderTypes.entityTranslucent(SAND),(pose,out)->{
            // Deterministic sub-tick emission. A fine core and a few stray specks share a draw call.
            int first=Math.max(0,(int)Math.ceil((t-54-9)*74));
            int end=Math.min(34*74,(int)Math.floor((t-54)*74)+1);
            for(int i=first;i<end;i++){
                double q=(t-54-i/74.)/9.;
                double spread=(.026+.117*q)*(i%11==0?2.05:1);
                double x=X-1.04*q+.72*q*q+spread*Math.sin(i*7.1);
                double z=Z-1.55*q*q+spread*Math.cos(i*17.7);
                double y=Y-.812*q-(Y-bed-.812)*q*q;
                double rx=ca*x+sa*z, rz=-sa*x+ca*z;   // 둘레로 돌려 세운 만큼 줄기도 돌림
                float px=(float)(rx-cam.x), py=(float)(168+y-cam.y), pz=(float)(18+rz-cam.z);
                float r=.017f+.003f*(i%6);
                int tint=switch(i%5){case 0->0xfaffcb69;case 1->0xeaffde8d;default->0xffffeaac;};
                for(int j=0;j<4;j++){
                    int u=j>>1,v=(j==1||j==2)?1:0;
                    out.addVertex(pose,px+(2*u-1)*r,py+(2*v-1)*r,pz)
                       .setColor(tint).setUv(.25f+.25f*u,.25f+.25f*v)
                       .setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xf000f0).setNormal(pose,0,0,-1);
                }
            }
        });
    }
}
