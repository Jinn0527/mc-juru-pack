package kr.jurumarble.ui;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Display;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;

/** Render the platform from the server's layout while local sections are being meshed. */
final class StationPreview {
    private static final int[] COLORS={0,0xffecdbbe,0xffffba43,0xffffedab,0xff393451,
        0xff110f1b,0xff613620,0xffffcf70,0xffefffff,0xffffdd94,0xff774620,0xffae6129};
    private record Layout(byte[] data) implements CustomPacketPayload {
        static final Type<Layout> ID=new Type<>(Identifier.parse("juru:platform"));
        public Type<Layout> type(){return ID;}
        void write(FriendlyByteBuf b){b.writeBytes(data);}
        static Layout read(FriendlyByteBuf b){
            if(b.readableBytes()>16384){b.skipBytes(b.readableBytes());return new Layout(new byte[0]);}
            byte[] data=new byte[b.readableBytes()];b.readBytes(data);return new Layout(data);
        }
    }
    private record Vertex(float x,float y,float z,int tint){}
    private static StationPreview ready;
    private final ArrayList<Vertex> faces=new ArrayList<>();
    private final ItemStackRenderState train=new ItemStackRenderState();
    private int received;
    static void init(){
        PayloadTypeRegistry.clientboundPlay().register(Layout.ID,CustomPacketPayload.codec(Layout::write,Layout::read));
        ClientPlayNetworking.registerGlobalReceiver(Layout.ID,(l,c)->{
            byte[] b=l.data;
            if(b.length>1 && b[0]==1 && b.length%4==1 && Whorl.opening!=0)
                {StarPlatform.warm(c.client());ready=new StationPreview(c.client(),b);}
        });
    }
    static void clear(){ready=null;}
    private StationPreview(Minecraft mc,byte[] layout){
        for(int i=1;i<layout.length;i+=4){
            int x=layout[i],y=layout[i+1],z=layout[i+2],kind=layout[i+3];
            if(kind<1||kind>=COLORS.length||Math.abs(x)>7||y<0||y>11||z< -16||z>27)continue;
            double w=switch(kind){case 7->.16;case 8,11->.055;default->.5;};
            double h=kind==7?.55:1;
            // The inset keeps the real faces in front as soon as each section arrives.
            box(x,y-1,z,w-.004,h-.018,w-.004,COLORS[kind],y==0);
        }
        for(int sign:new int[]{-1,1})box(sign*1.11,0,11,.045,.034,16,0xffffe3a5,true);
        for(int z=-5;z<=26;z++)box(0,0,z+.05,1.19,.035,.034,0xffffde84,true);
        ItemStack stack=new ItemStack(Items.PAPER);
        stack.set(DataComponents.ITEM_MODEL,Identifier.parse("jurumarble:station_train"));
        mc.getItemModelResolver().updateForTopItem(train,stack,ItemDisplayContext.NONE,mc.level,null,0);
    }
    private void box(double x,double y,double z,double dx,double h,double dz,int color,boolean floor){
        var v=new Vertex[4];
        for(int i=0;i<4;i++){
            v[i]=new Vertex((float)(x+(i==0||i==3?-dx:dx)),(float)(y+h),(float)(z+(i<2?dz:-dz)),color);
            faces.add(v[i]);
        }
        if(floor)return;
        for(int i=0;i<4;i++){
            var a=v[i];var b=v[(i+1)%4];
            int shade=0xff000000|((color&0xfefefe)>>>1);
            faces.add(new Vertex(a.x,(float)y,a.z,shade));faces.add(new Vertex(b.x,(float)y,b.z,shade));
            faces.add(new Vertex(b.x,b.y,b.z,shade));faces.add(new Vertex(a.x,a.y,a.z,shade));
        }
    }
    static void belowRug(PoseStack.Pose pose,VertexConsumer out,Vec3 cam,double lip,double compression){
        if(ready!=null)ready.emit(pose,out,cam,lip,compression);
    }
    private void emit(PoseStack.Pose pose,VertexConsumer out,Vec3 cam,double lip,double compression){
        for(var v:faces){
            double k=1/(1+compression*Math.max(0,lip-v.y));
            out.addVertex(pose,(float)((v.x-cam.x)*k),(float)((v.y-cam.y)*k),(float)((v.z-cam.z)*k))
            .setColor(v.tint).setUv(.5f,.5f).setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(0xf000f0).setNormal(pose,0,1,0);
        }
    }
    static void draw(LevelRenderContext ctx,Vec3 cam){
        var view=ready;
        if(view==null||Whorl.arrival==0||cam.y<9)return;
        var poses=ctx.poseStack();
        ctx.submitNodeCollector().submitCustomGeometry(poses,RenderTypes.entityCutout(Whorl.SKY),
            (pose,out)->view.emit(pose,out,cam,0,0));
        if(view.received==15)return;
        for(var e:Whorl.room.entitiesForRendering()){
            if(!(e instanceof Display.ItemDisplay d)||d.itemRenderState()==null)continue;
            for(int i=0;i<4;i++)if(d.distanceToSqr(Whorl.station.x,Whorl.station.y+.91,Whorl.station.z+6-2.25*i)<.01)view.received|=1<<i;
        }
        for(int i=0;i<4;i++)if((view.received&(1<<i))==0){
            poses.pushPose();
            poses.translate(-cam.x,.91-cam.y,6-2.25*i-cam.z);
            view.train.submit(poses,ctx.submitNodeCollector(),0xf000f0,OverlayTexture.NO_OVERLAY,0);
            poses.popPose();
        }
    }
}
