package kr.jurumarble.cabin;

import com.mojang.blaze3d.vertex.*;
import kr.jurumarble.luna.Hull;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.level.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import static java.lang.Math.*;

/** The actual shutter blocks remain responsible for collision, light and save recovery. */
public final class SlidingGates implements ClientModInitializer {
    private static final float[] ROW={0,25,31,49,55,80};
    private static final float[] KEY={0,0,6,6,0,0};
    private static final Identifier EDGE=texture("seal");
    private static Identifier texture(String name){
        return Identifier.fromNamespaceAndPath("luna_glass","textures/block/"+name+".png");
    }
    private static final class Gate {
        final int x,z,w;
        final boolean alongX;
        final Identifier face;
        final BlockPos.MutableBlockPos pos=new BlockPos.MutableBlockPos();
        double start,target;
        long transition;
        boolean known;
        Gate(int[] row){
            x=row[0];z=row[1];alongX=row[2]>0;w=abs(row[2]);face=texture("shutter"+w);
        }
        // Read live collision columns, including partial openings and interrupted motion.
        double measure(Level world,Vec3 offset){
            int count=0;
            for(int i=0;i<w;i++){
                pos.set(x+(int)offset.x+(alongX?i:0),65+(int)offset.y,z+(int)offset.z+(alongX?0:i));
                if(!world.hasChunkAt(pos))return -1;
                if(world.getBlockState(pos).is(Blocks.POLISHED_BLACKSTONE))count++;
            }
            return count*.5;
        }
        double sample(double goal,long now){
            if(!known){known=true;start=target=goal;transition=now;return goal;}
            double t=clamp((now-transition)/100000000.0,0.0,1.0);
            double current=start+(target-start)*t;
            if(goal!=target){
                start=current;target=goal;transition=now;
                if(abs(goal-current)>1.65)start=goal;
                current=start;
            }
            return current;
        }
    }
    private final Gate[] gates=java.util.Arrays.stream(Cabin.LAYOUT).map(Gate::new).toArray(Gate[]::new);
    private static final Identifier SHORT=texture("header6"),LONG=texture("header8");
    private static void lintel(LevelRenderContext ctx,Vec3 eye,double x,double z,int width,boolean axisX,float depth){
        if(eye.distanceToSqr(x,70,z)>95*95)return;
        var stack=ctx.poseStack();
        stack.pushPose();stack.translate(x-eye.x,69-eye.y,z-eye.z);
        ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entityCutoutCull(width==6?SHORT:LONG),
            (pose,out)->{
                float X=axisX?width:depth,Z=axisX?depth:width;
                for(int face=0;face<5;face++){
                    int nx=face==0?-1:face==1?1:0,nz=face==2?-1:face==3?1:0;
                    for(int i=0;i<4;i++){
                        int j=(face==1||face==2)?3-i:i;
                        float u=j==0||j==3?0:1,v=j<2?1:0;
                        float a=nx!=0?(nx<0?0:X):u*X,b=nz!=0?(nz<0?0:Z):face==4?(1-v)*Z:u*Z;
                        boolean main=axisX?nz!=0:nx!=0;
                        out.addVertex(pose,a,face==4?0:(1-v)*2,b).setColor(0xffffffff)
                           .setUv(u,main?v:.71f+v*.27f).setOverlay(OverlayTexture.NO_OVERLAY)
                           .setLight(main?0x2000e0:0x2000a0).setNormal(pose,nx,face==4?-1:0,nz);
                    }
                }
            });
        stack.popPose();
    }
    // Dimensions of the nine painted freight boxes in Luna 2.9, in hull coordinates.
    private static final Identifier CARGO=texture("cargo");
    private static final float[][] CRATES={
        {97.038f,65.7f,80.833f,7.047f,5.0025f},{91.47f,65.7f,85.27f,3.48f,8.7f},
        {96.69f,65.7f,86.662f,6.786f,6.09f},{87.99f,65.7f,84.4f,3.045f,3.045f},
        {95.82f,65.7f,91.36f,3.045f,3.045f},{90.6f,65.7f,70.48f,3.045f,3.045f},
        {98.43f,65.7f,76.483f,3.045f,3.045f},{91.47f,69.1f,83.53f,3.045f,3.045f},
        {95.82f,69.1f,85.27f,3.045f,3.045f}
    };
    private static void freight(LevelRenderContext ctx,Vec3 eye){
        if(eye.distanceToSqr(94,66,82)>48*48)return;
        var stack=ctx.poseStack();
        stack.pushPose();stack.translate(-eye.x,-eye.y,-eye.z);
        ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entityCutoutCull(CARGO),(pose,out)->{
            for(float[] box:CRATES)for(int side=0;side<4;side++){
                int nx=side==0?-1:side==1?1:0,nz=side==2?-1:side==3?1:0;
                float span=nx==0?box[3]:box[4];
                int panels=Math.max(1,Math.round(span/3.2f));
                for(int part=0;part<panels;part++)for(int j=0;j<4;j++){
                    int k=(side==1||side==2)?3-j:j;
                    float u=k==0||k==3?0:1,v=k<2?1:0;
                    float along=span*((part+u)/panels-.5f);
                    float x=box[0]+(nx==0?along:nx*(box[3]*.5f+.012f));
                    float z=box[2]+(nz==0?along:nz*(box[4]*.5f+.012f));
                    out.addVertex(pose,x,box[1]+(.5f-v)*3.39f,z).setColor(0xffffffff)
                       .setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0x2000b0).setNormal(pose,nx,0,nz);
                }
            }
        });
        stack.popPose();
    }
    private Level last;
    private Vec3 lastShift;
    @Override public void onInitializeClient(){LevelRenderEvents.COLLECT_SUBMITS.register(this::submit);}
    private void submit(LevelRenderContext ctx){
        Level world=Minecraft.getInstance().level;
        if(world==null||!Hull.active(world)){last=null;return;}
        Vec3 shift=Hull.offset,eye=ctx.levelState().cameraRenderState.pos.subtract(shift);
        boolean reset=last!=world||!shift.equals(lastShift);
        last=world;lastShift=shift;
        freight(ctx,eye);
        lintel(ctx,eye,97,49.985,6,true,1.02f);
        lintel(ctx,eye,76.99,22,8,false,.4f);
        lintel(ctx,eye,123.61,22,8,false,.4f);
        long now=System.nanoTime();
        for(Gate gate:gates){
            if(reset)gate.known=false;
            if(eye.distanceToSqr(gate.x,66,gate.z)>10000){gate.known=false;continue;}
            double goal=gate.measure(world,shift);
            if(goal<0){gate.known=false;continue;}
            float travel=(float)gate.sample(goal,now);
            if(travel<.0001f)continue;
            var pose=ctx.poseStack();
            pose.pushPose();
            pose.translate(gate.x-eye.x,64-eye.y,gate.z-eye.z);
            ctx.submitNodeCollector().submitCustomGeometry(pose,RenderTypes.entityCutoutCull(gate.face),
                (m,out)->draw(gate,travel,false,m,out));
            if(travel<gate.w*.5f)ctx.submitNodeCollector().submitCustomGeometry(pose,RenderTypes.entityCutoutCull(EDGE),
                (m,out)->draw(gate,travel,true,m,out));
            pose.popPose();
        }
    }
    private static void vertex(Gate g,PoseStack.Pose m,VertexConsumer out,float s,float d,float row,
                               float u,float v,int n,int depth,boolean edge){
        float x=g.alongX?s:d,z=g.alongX?d:s;
        out.addVertex(m,x,5-row/16,z).setColor(edge?0xffa5afbd:0xffffffff).setUv(u,v)
           .setOverlay(OverlayTexture.NO_OVERLAY).setLight(0x2000d0)
           .setNormal(m,g.alongX?n:depth,0,g.alongX?depth:n);
    }
    // A translated interval of the original skin is clipped at the jamb. The
    // mapping has unit slope, so bolts and hazard stripes never grow or stretch.
    private static void draw(Gate g,float travel,boolean edge,PoseStack.Pose m,VertexConsumer out){
        float gap=g.w*.5f-travel;
        for(int leaf=0;leaf<2;leaf++){
            boolean left=leaf==0;
            float translation=left?-gap:gap;
            for(int band=0;band<ROW.length-1;band++){
                float lo=ROW[band],hi=ROW[band+1];
                float a=g.w*.5f+KEY[band]/16+translation,b=g.w*.5f+KEY[band+1]/16+translation;
                if(!left){
                    if(a>=g.w&&b>=g.w)continue;
                    if(a>g.w){lo+=(hi-lo)*(a-g.w)/(a-b);a=g.w;}
                    if(b>g.w){hi-=(hi-lo)*(b-g.w)/(b-a);b=g.w;}
                }
                if(edge){
                    boolean reverse=left==g.alongX;
                    for(int j=0;j<4;j++){
                        int k=reverse?3-j:j;
                        boolean bottom=k<2;
                        float d=k==0||k==3?0:1;
                        vertex(g,m,out,bottom?b:a,d,bottom?hi:lo,d,bottom?hi/80:lo/80,left?1:-1,0,true);
                    }
                }else for(int side=0;side<=1;side++){
                    boolean reverse=(side==0)==g.alongX;
                    for(int j=0;j<4;j++){
                        int k=reverse?3-j:j;
                        boolean bottom=k<2,first=k==0||k==3;
                        float y=bottom?hi:lo;
                        float s=first==left?(left?0:g.w):(bottom?b:a);
                        vertex(g,m,out,s,side,y,(s-translation)/g.w,y/80,0,side==0?-1:1,false);
                    }
                }
            }
        }
    }
}
