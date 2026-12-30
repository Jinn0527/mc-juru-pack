package kr.jurumarble.ui;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.*;
import net.fabricmc.fabric.api.client.networking.v1.*;
import net.fabricmc.fabric.api.client.rendering.v1.level.*;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.*;
import static java.lang.Math.*;

/** Shared mesh for the hunt. The server owns discovery and the private editor preview. */
public final class Sprouts {
    private static final Identifier SKIN=Identifier.parse("jurumarble_ui:textures/seed.png");
    private record Update(int id,double x,double y,double z,float yaw) implements CustomPacketPayload {
        static final Type<Update> ID=new Type<>(Identifier.parse("juru:seeds"));
        public Type<Update> type(){return ID;}
        static Update read(FriendlyByteBuf b){
            int id=b.readInt();
            return id<0?new Update(id,0,0,0,0):new Update(id,b.readDouble(),b.readDouble(),b.readDouble(),b.readFloat());
        }
        void write(FriendlyByteBuf b){
            b.writeInt(id);
            if(id>=0)b.writeDouble(x).writeDouble(y).writeDouble(z).writeFloat(yaw);
        }
    }
    private static boolean boxes;
    private record Boxes(boolean enabled) implements CustomPacketPayload {
        static final Type<Boxes> ID=new Type<>(Identifier.parse("juru:seed_boxes"));
        public Type<Boxes> type(){return ID;}
        static Boxes read(FriendlyByteBuf b){return new Boxes(b.readBoolean());}
        void write(FriendlyByteBuf b){b.writeBoolean(enabled);}
    }
    private static final Map<Integer,Plant> plants=new HashMap<>();
    private static final class Plant {
        final Vec3 foot;
        final AABB bounds;
        final org.joml.Quaternionf rotation;
        boolean low;
        Plant(Update p){
            foot=new Vec3(p.x,p.y,p.z);
            bounds=new AABB(p.x-.37,p.y,p.z-.37,p.x+.37,p.y+.56,p.z+.37);
            double a=toRadians(-p.yaw);
            rotation=new org.joml.Quaternionf().rotationY((float)a);
        }
    }
    static boolean editing(){return plants.containsKey(0);}
    static void preview(double x,double y,double z,float yaw){
        if(editing())plants.put(0,new Plant(new Update(0,x,y,z,yaw)));
    }
    // Spectators do not send normal right-click interactions. The server
    // still selects the nearest visible seed and checks editor permissions.
    private record Use(boolean shift) implements CustomPacketPayload {
        static final Type<Use> ID=new Type<>(Identifier.parse("juru:seed_use"));
        public Type<Use> type(){return ID;}
        static Use read(FriendlyByteBuf b){return new Use(b.readBoolean());}
        void write(FriendlyByteBuf b){b.writeBoolean(shift);}
    }
    private record Pick(int id,boolean shift,Vec3 point) implements CustomPacketPayload {
        static final Type<Pick> ID=new Type<>(Identifier.parse("juru:seed_pick"));
        public Type<Pick> type(){return ID;}
        static Pick read(FriendlyByteBuf b){
            return new Pick(b.readInt(),b.readBoolean(),new Vec3(b.readDouble(),b.readDouble(),b.readDouble()));
        }
        void write(FriendlyByteBuf b){
            b.writeInt(id).writeBoolean(shift).writeDouble(point.x).writeDouble(point.y).writeDouble(point.z);
        }
    }
    // Pick against the whole Interaction volume before vanilla chooses an NPC or decoration.
    private static boolean consumed;
    public static boolean use(){
        var mc=Minecraft.getInstance();
        var player=mc.player;
        // Holding the button after a find must not trigger the object behind it.
        if(consumed&&mc.options.keyUse.isDown())return true;
        if(player==null||mc.level==null||plants.isEmpty()||editing()||mc.gui.screen()!=null
                ||!ClientPlayNetworking.canSend(Pick.ID))return false;
        Vec3 eye=player.getEyePosition(),end=eye.add(player.getLookAngle().scale(4.00001));
        double nearest=Double.POSITIVE_INFINITY;
        Pick choice=null;
        for(var e:plants.entrySet()){
            if(e.getKey()<=0||e.getValue().foot.distanceToSqr(eye)>25)continue;
            AABB box=e.getValue().bounds;
            Vec3 point=box.contains(eye)?eye:box.clip(eye,end).orElse(null);
            if(point==null)continue;
            double d=eye.distanceToSqr(point);
            if(d<nearest){
                nearest=d;
                choice=new Pick(e.getKey(),mc.options.keyShift.isDown(),point);
            }
        }
        if(choice==null)return false;
        var block=mc.level.clip(new net.minecraft.world.level.ClipContext(eye,choice.point(),
            net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,player));
        if(block.getType()!=HitResult.Type.MISS&&eye.distanceToSqr(block.getLocation())+.00001<nearest)return false;
        consumed=mc.options.keyUse.isDown();
        ClientPlayNetworking.send(choice);
        return true;
    }
    private static boolean held;
    private static void spectatorUse(Minecraft mc){
        boolean down=mc.options.keyUse.isDown();
        if(!down)consumed=false;
        boolean pressed=down&&!held;
        held=down;
        if(!pressed||plants.isEmpty()||ClientPlayNetworking.canSend(Pick.ID)||editing()||mc.player==null||!mc.player.isSpectator()
                ||mc.gui.screen()!=null||!ClientPlayNetworking.canSend(Use.ID))return;
        ClientPlayNetworking.send(new Use(mc.options.keyShift.isDown()));
    }
    static void init(){
        PayloadTypeRegistry.serverboundPlay().register(Pick.ID,CustomPacketPayload.codec(Pick::write,Pick::read));
        PayloadTypeRegistry.serverboundPlay().register(Use.ID,CustomPacketPayload.codec(Use::write,Use::read));
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(Sprouts::spectatorUse);
        PayloadTypeRegistry.clientboundPlay().register(Boxes.ID,CustomPacketPayload.codec(Boxes::write,Boxes::read));
        ClientPlayNetworking.registerGlobalReceiver(Boxes.ID,(p,c)->boxes=p.enabled());
        SeedAxes.initChannel();
        SeedCard.init();
        PayloadTypeRegistry.clientboundPlay().register(Update.ID,CustomPacketPayload.codec(Update::write,Update::read));
        ClientPlayNetworking.registerGlobalReceiver(Update.ID,(p,c)->{
            if(p.id==Integer.MIN_VALUE){plants.clear();boxes=false;}
            else if(p.id<0)plants.remove(~p.id);
            else if(plants.size()<257||plants.containsKey(p.id))plants.put(p.id,new Plant(p));
        });
        ClientPlayConnectionEvents.DISCONNECT.register((h,c)->c.execute(()->{plants.clear();boxes=consumed=held=false;}));
        LevelRenderEvents.COLLECT_SUBMITS.register(Sprouts::draw);
    }

    // Model sections in source texture pixels: x, top, bottom, half thickness.
    private static final int[][] POD={
        {33,291,291,0},{36,268,318,21},{42,256,332,33},{52,245,344,48},
        {65,230,354,59},{81,225,362,67},{100,224,366,71},{118,223,366,72},
        {135,218,364,71},{150,208,360,67},{166,192,355,61},{182,176,344,55},
        {195,163,331,47},{207,160,314,38},{217,160,292,30},{224,165,265,22},
        {228,175,248,15},{230,209,209,0}};
    private static final int[][] SHORT={
        {67,143,143,0},{91,119,140,6},{115,104,148,10},{139,102,153,12},
        {163,108,151,11},{187,125,151,7},{199,146,157,5},{208,155,169,4}};
    private static final int[][] LONG={
        {203,149,168,5},{206,116,159,7},{220,77,146,11},{248,49,126,15},
        {276,35,109,16},{304,33,91,14},{332,37,70,10},{346,41,58,6},{365,44,44,0}};
    private record Vertex(float x,float y,float z,float u,float v,float nx,float ny,float nz){}
    private static Vertex vertex(int[][] shape,int i,double angle){
        int[] s=shape[i];
        double x=s[0],y=(s[1]+s[2]+(s[2]-s[1])*cos(angle))*.5;
        double z=s[3]*sin(angle)+(shape==POD?0:(x-205)*.32);
        int[] a=shape[max(0,i-1)],b=shape[min(shape.length-1,i+1)];
        double dx=b[0]-a[0];
        double slope=(b[1]-a[1]+b[2]-a[2]+(b[2]-a[2]-b[1]+a[1])*cos(angle))*.5/dx;
        double nx=-slope*cos(angle)-(b[3]-a[3])/dx*sin(angle)*sin(angle);
        double len=sqrt(nx*nx+1),k=.52/334;
        double v=y+min(4,(s[2]-s[1])*.16)*-cos(angle);
        return new Vertex((float)((x-150)*k),(float)((367-y)*k),(float)(z*k),
            (float)(x/400),(float)(v/400),(float)(nx/len),(float)(-cos(angle)/len),(float)(sin(angle)/len));
    }
    private static Vertex[] mesh(boolean low){
        List<Vertex> out=new ArrayList<>();
        for(int[][] shape:List.of(POD,SHORT,LONG)){
            int sides=shape==POD?(low?6:12):(low?4:8);
            int step=low?2:1;
            for(int i=0;i<shape.length-1;i+=step){
                int end=min(i+step,shape.length-1);
                for(int j=0;j<sides;j++){
                    double a=2*PI*j/sides,b=2*PI*(j+1)/sides;
                    out.add(vertex(shape,i,a));out.add(vertex(shape,end,a));
                    out.add(vertex(shape,end,b));out.add(vertex(shape,i,b));
                }
            }
        }
        return out.toArray(Vertex[]::new);
    }
    private static final Vertex[] NEAR=mesh(false),FAR=mesh(true);
    private static void emit(PoseStack.Pose pose,VertexConsumer out,Vertex[] vertices,int light){
        for(Vertex v:vertices)out.addVertex(pose,v.x,v.y,v.z).setColor(-1).setUv(v.u,v.v)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose,v.nx,v.ny,v.nz);
    }

    // Cull only when one entire opaque layer covers the cone to the whole bounding box.
    // A ray to the centre would discard leaves protruding above a wall or floor.
    private static boolean blocked(ClientLevel level,Vec3 cam,Vec3 foot){
        double dx=foot.x-cam.x,dz=foot.z-cam.z;
        boolean alongX=abs(dx)>abs(dz);
        double origin=alongX?cam.x:cam.z,side=alongX?cam.z:cam.x;
        double delta=alongX?dx:dz,cross=alongX?dz:dx;
        double dist=abs(delta),dy=foot.y+.265-cam.y;
        if(dist<1.4)return false;
        int dir=delta>0?1:-1;
        var pos=new BlockPos.MutableBlockPos();
        for(int i=(int)floor(origin+delta)-dir;dir*(i+.5-origin)>.01;i-=dir){
            double t=abs(i+.5-origin)/dist;
            if(t>=1-.37/dist)continue;
            double r=t*.37/(dist-.37);
            double horizontal=t*.37+r*(abs(cross)+.37),vertical=t*.265+r*(abs(dy)+.265);
            int left=(int)floor(side+t*cross-horizontal),right=(int)floor(side+t*cross+horizontal);
            int bottom=(int)floor(cam.y+t*dy-vertical),top=(int)floor(cam.y+t*dy+vertical);
            boolean solid=true;
            for(int u=left;u<=right&&solid;u++)for(int y=bottom;y<=top;y++){
                pos.set(alongX?i:u,y,alongX?u:i);
                if(!level.getBlockState(pos).isSolidRender()){solid=false;break;}
            }
            if(solid)return true;
        }
        return false;
    }
    private static void outline(PoseStack.Pose pose,VertexConsumer out){
        for(int axis=1;axis<=4;axis<<=1){
            for(int i=0;i<8;i++)if((i&axis)==0){
                corner(pose,out,i,axis);
                corner(pose,out,i|axis,axis);
            }
        }
    }
    private static void corner(PoseStack.Pose pose,VertexConsumer out,int bits,int axis){
        out.addVertex(pose,(bits&1)==0?-.37f:.37f,(bits&2)==0?0f:.56f,(bits&4)==0?-.37f:.37f)
            .setColor(0xffa4ff60).setNormal(pose,axis==1?1:0,axis==2?1:0,axis==4?1:0).setLineWidth(2f);
    }
    private static void draw(LevelRenderContext ctx){
        if(plants.isEmpty())return;
        var level=Minecraft.getInstance().level;
        if(level==null)return;
        var camera=ctx.levelState().cameraRenderState;
        var stack=ctx.poseStack();
        for(var entry:plants.entrySet()){
            Plant p=entry.getValue();
            Vec3 f=p.foot,cam=camera.pos;
            double d=f.distanceToSqr(cam);
            if(entry.getKey()!=0&&d>400)continue;
            if(camera.cullFrustum!=null&&!camera.cullFrustum.isVisible(p.bounds))continue;
            if(blocked(level,cam,f))continue;
            p.low=d>(p.low?7.6*7.6:8.4*8.4);
            Vertex[] model=p.low?FAR:NEAR;
            int light=LightCoordsUtil.max(LightCoordsUtil.getLightCoords(level,BlockPos.containing(f.x,f.y+.515,f.z)),LightCoordsUtil.pack(11,0));
            stack.pushPose();
            stack.translate(f.x-cam.x,f.y-cam.y,f.z-cam.z);
            if(boxes)ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.lines(),Sprouts::outline);
            stack.rotate(p.rotation);
            ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entityCutout(SKIN),
                (pose,out)->emit(pose,out,model,light));
            stack.popPose();
        }
    }
}
