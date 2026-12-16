package kr.jurumarble.luna;

import java.util.*;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import static java.lang.Math.*;

final class Orbit {
    private record Point(float x,float y,float z,float u,float v,int tint) {}
    private record Layer(Identifier image,Point[] vertices,double turnsPerSecond) {
        void draw(LevelRenderContext ctx,float radius,double seconds) {
            // Each map contains two copies of the same longitude range.
            float offset=(float)((seconds*turnsPerSecond)%1)*.5f;
            ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(),RenderTypes.entityCutoutCull(image),(matrix,out)->{
                for(Point p:vertices)
                    out.addVertex(matrix,p.x*radius,p.y*radius,p.z*radius).setColor(p.tint)
                        .setUv(p.u+offset,p.v).setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(0xf000f0).setNormal(matrix,0,1,0);
            });
        }
    }
    private static Identifier space(String name){
        return Identifier.fromNamespaceAndPath("juru_luna","textures/space/"+name+".png");
    }
    // Test a scaled copy of the projected disk so far clipping cannot hide the sky.
    private record World(Vec3 center,double extent,List<Layer> layers) {
        void draw(LevelRenderContext ctx,float radius,double seconds,float angle){
            var camera=ctx.levelState().cameraRenderState;
            if(camera.cullFrustum!=null){
                Vec3 p=camera.pos.add(center.yRot(angle).scale(12));
                if(!camera.cullFrustum.isVisible(new AABB(p,p).inflate(12*extent)))return;
            }
            for(Layer layer:layers)layer.draw(ctx,radius,seconds);
        }
    }
    private static final List<World> worlds=new ArrayList<>();
    private static final int[] DX={0,0,1,1}, DY={0,1,1,0};
    private static void world(int id,Vec3 direction,double size,double tilt,double period){
        Vec3 d=direction.normalize();
        List<Layer> planets=new ArrayList<>(3);
        worlds.add(new World(d,size*(id==0?2.23:1.04),planets));
        Vec3 east=(abs(d.y)<.96?new Vec3(0,1,0):new Vec3(0,0,1)).cross(d).normalize();
        Vec3 north=d.cross(east);
        Vec3 x=east.scale(cos(tilt)).add(north.scale(sin(tilt)));
        Vec3 y=north.scale(cos(tilt)).subtract(east.scale(sin(tilt)));
        int n=id<2?18:12;
        Point[] mesh=new Point[n*n*4];
        for(int i=0;i<mesh.length;i++){
            double u=((i/4)%n+DX[i%4])/(double)n,v=((i/4)/n+DY[i%4])/(double)n;
            double lon=(u-.5)*PI,lat=(v-.5)*PI;
            double a=cos(lat)*sin(lon),b=sin(lat),c=cos(lat)*cos(lon);
            double light=max(0,-.57*a+.74*b+.25*c);
            int value=(int)min(255,32+215*pow(light,.68)+145*pow(1-c,3));
            mesh[i]=point(d,x,y,size*a,size*b,.87,.125+.25*u,v,0xff000000|value*0x010101);
        }
        planets.add(new Layer(space("world"+id),mesh,1/period));
        // Keep the illuminated limb stationary while the longitude scrolls below it.
        Point[] rim=new Point[64*4];
        int hue=new int[]{0xffe1ad,0x9ff9ff,0xe1baff,0xd1f7ff,0x92ffdc}[id];
        for(int i=0;i<rim.length;i++){
            double angle=(i/4+DY[i%4])*PI/32;
            double a=cos(angle),b=sin(angle),sun=max(0,-.57*a+.74*b);
            double r=size*(DX[i%4]==0?.988:1.003+.012*sun);
            double intensity=.29+.71*sun;
            int tint=0xff000000|((int)((hue>>16)*intensity)<<16)
                |((int)(((hue>>8)&255)*intensity)<<8)|(int)((hue&255)*intensity);
            rim[i]=point(d,x,y,r*a,r*b,.865,.5,.5,tint);
        }
        planets.add(new Layer(WHITE,rim,0));
        if(id==0){
            Point[] rings=new Point[4];
            for(int i=0;i<4;i++)rings[i]=point(d,x,y,size*(DX[i]-.5)*1024/240,size*(DY[i]-.5)*256/240,.86,DX[i],DY[i],-1);
            planets.add(new Layer(space("rings"),rings,0));
        }
    }
    private static Point point(Vec3 d,Vec3 x,Vec3 y,double a,double b,double depth,double u,double v,int tint){
        Vec3 p=d.add(x.scale(a)).add(y.scale(b)).scale(depth);
        return new Point((float)p.x,(float)p.y,(float)p.z,(float)u,(float)v,tint);
    }
    private static Layer particles(int count,boolean dust){
        Random random=new Random(dust?471:634);
        Point[] mesh=new Point[count*4];
        int[] colors=dust?new int[]{0xff9eb4c9}:new int[]{0xffe2f4ff,0xffffdeac,0xffbddeff};
        for(int j=0;j<count;j++){
            double h=random.nextDouble()*2-1,angle=random.nextDouble()*2*PI,r=sqrt(1-h*h);
            Vec3 d=new Vec3(r*cos(angle),h,r*sin(angle));
            Vec3 x=new Vec3(-sin(angle),0,cos(angle)),y=d.cross(x);
            double w=dust?.003:.0007+.0015*random.nextDouble();
            int tint=colors[j%colors.length];
            for(int i=0;i<4;i++)mesh[j*4+i]=point(d,x,y,(DX[i]-.5)*w,(DY[i]-.5)*(dust?.00095:w),1,0,0,tint);
        }
        return new Layer(WHITE,mesh,0);
    }
    private static final Identifier WHITE=Identifier.withDefaultNamespace("textures/block/white_concrete.png");
    private static final Layer stars=particles(760,false),dust=particles(36,true);
    static {
        world(0,new Vec3(.19,.24,-1),.212,.31,185);
        world(1,new Vec3(-.32,-.11,1),.32,-.27,230);
        world(2,new Vec3(-1,.32,.1),.125,0,194);
        world(3,new Vec3(.16,1,.16),.14,0,240);
        world(4,new Vec3(1,.12,.18),.14,0,200);
    }
    private static long origin=Long.MIN_VALUE;
    static void draw(LevelRenderContext ctx,float radius){
        var mc=Minecraft.getInstance();
        long tick=mc.level.getGameTime();
        if(origin==Long.MIN_VALUE||tick<origin)origin=tick;
        double t=(tick-origin+(double)mc.getDeltaTracker().getGameTimeDeltaPartialTick(true))/20;
        var pose=ctx.poseStack();
        pose.pushPose();
        pose.mulPose(new org.joml.Matrix4f().rotationY((float)IEEEremainder(t*.00025,2*PI)));
        Exterior.sky(ctx,radius);
        pose.popPose();
        pose.pushPose();
        pose.mulPose(new org.joml.Matrix4f().rotation((float)IEEEremainder(t*.004,2*PI),0,.8660254f,.5f));
        stars.draw(ctx,radius*.98f,t);
        pose.popPose();
        // Bounded travel keeps the planets in reach of the original windows.
        pose.pushPose();
        float angle=(float)(.13*sin(t*.012));
        pose.mulPose(new org.joml.Matrix4f().rotationY(angle));
        for(World world:worlds)world.draw(ctx,radius,t,angle);
        pose.popPose();
        pose.pushPose();
        pose.mulPose(new org.joml.Matrix4f().rotationY((float)IEEEremainder(t*.095,2*PI)));
        dust.draw(ctx,radius*.82f,t);
        pose.popPose();
    }
}
