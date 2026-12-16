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
            float offset=(float)(seconds*turnsPerSecond-floor(seconds*turnsPerSecond))*.5f;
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
    // All bodies share one Sun and one observation point. Units and periods are compressed.
    private record World(double orbit,double phase,double period,double size,List<Layer> layers) {
        Vec3 position(double time){
            double theta=phase+time*(2*PI/period);
            return new Vec3(orbit*cos(theta),0,orbit*sin(theta));
        }
    }
    private static boolean visible(LevelRenderContext ctx,Vec3 d,double extent){
        var cam=ctx.levelState().cameraRenderState;
        Vec3 p=cam.pos.add(d.scale(12));
        return cam.cullFrustum==null || cam.cullFrustum.isVisible(new AABB(p,p).inflate(12*extent));
    }
    private static final List<World> worlds=new ArrayList<>();
    private static final int[] DX={0,0,1,1}, DY={0,1,1,0};
    private static void world(double orbit,double phase,double year,double size,double tilt,double period,int hue){
        int id=worlds.size();
        Vec3 d=new Vec3(0,0,1);
        List<Layer> planets=new ArrayList<>(3);
        worlds.add(new World(orbit,phase,year,size,planets));
        Vec3 east=(abs(d.y)<.96?new Vec3(0,1,0):new Vec3(0,0,1)).cross(d).normalize();
        Vec3 north=d.cross(east);
        Vec3 x=east.scale(cos(tilt)).add(north.scale(sin(tilt)));
        Vec3 y=north.scale(cos(tilt)).subtract(east.scale(sin(tilt)));
        int n=id==5||id==6||id==3?20:14;
        Point[] mesh=new Point[n*n*4];
        for(int i=0;i<mesh.length;i++){
            double u=((i/4)%n+DX[i%4])/(double)n,v=((i/4)/n+DY[i%4])/(double)n;
            double lon=(u-.5)*PI,lat=(v-.5)*PI;
            double a=cos(lat)*sin(lon),b=sin(lat),c=cos(lat)*cos(lon);
            double light=max(0,-.57*a+.74*b+.25*c);
            int value=id==0?255:(int)min(255,32+215*pow(light,.68)+145*pow(1-c,3));
            mesh[i]=point(d,x,y,size*a,size*b,.87,.125+.25*u,v,0xff000000|value*0x010101);
        }
        planets.add(new Layer(space("world"+id),mesh,1/period));
        // Keep the illuminated limb stationary while the longitude scrolls below it.
        Point[] rim=new Point[64*4];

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
        if(id==6){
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
        //                    radius, phase, year, angular scale, tilt, spin, limb
        world(0,0,1,.092,0,110,0xffdf78);             // Sun
        world(1.19,.98,126,.028,.01,76,0xd4b39a);    // Mercury
        world(2.18,-1.17,185,.047,.05,-107,0xffda86);// Venus
        world(3.23,.81,262,.070,.41,72,0x8cdeff);    // Earth
        world(4.15,1.30,340,.043,.44,79,0xff935a);   // Mars
        world(5.30,0,850,.245,.06,55,0xffd7ad);      // Jupiter
        world(7.50,.06,1060,.124,.43,77,0xffe1ad);    // Saturn
        world(9.6,.23,1290,.072,1.71,-92,0x92ffdc);   // Uranus
        world(12,.56,1570,.065,.49,84,0x67adff);     // Neptune
        world(.49,1.82,45,.021,.10,45,0xc9d0df);     // Moon relative to Earth
    }
    private static final Vec3 SHIP=new Vec3(5.3,-.81,2.35);
    private static void solarSystem(LevelRenderContext ctx,float radius,double t){
        Vec3 earth=worlds.get(3).position(t);
        var pose=ctx.poseStack();
        for(int i=0;i<worlds.size();i++){
            World w=worlds.get(i);
            Vec3 pos=w.position(t);
            if(i==9)pos=earth.add(pos.x,pos.z*.57,pos.z*.82);
            Vec3 ray=pos.subtract(SHIP).xRot(-.086f);
            double distance=ray.length();
            Vec3 d=ray.normalize();
            double scale=clampScale(sqrt(3.6/distance));
            if(!visible(ctx,d,w.size*scale*(i==6?2.25:1.08)))continue;
            // Put closer disks in front without letting them intersect the sky sphere.
            float depth=(float)(radius*(.68+.30*distance/(distance+4)));
            pose.pushPose();
            pose.mulPose(new org.joml.Matrix4f().rotationY((float)atan2(d.x,d.z))
                .rotateX((float)-asin(d.y)).scale((float)scale,(float)scale,1));
            for(Layer layer:w.layers)layer.draw(ctx,depth,t);
            pose.popPose();
        }
    }
    private static double clampScale(double k){return max(.77,min(1.28,k));}
    private static final Vec3 EVENT=new Vec3(.52,1,-.52).normalize();
    private static final Layer spark=makeSpark();
    private record Flash(double x,double y,double width,double height) {}
    private static Layer makeSpark(){
        Point[] mesh=new Point[48];
        for(int i=0;i<48;i++){
            double a=PI*(i/4+DY[i%4])/6,r=DX[i%4];
            mesh[i]=new Point((float)(r*cos(a)),(float)(r*sin(a)),1,.5f,.5f,
                r==0?0xffffffff:0xff78b4ff);
        }
        return new Layer(WHITE,mesh,0);
    }
    // Inspiral, short blue-white burst and expanding ejecta. No global light change.
    private static void merger(LevelRenderContext ctx,float radius,double t){
        double age=t%100-26;
        if(age>11||!visible(ctx,EVENT,.22))return;
        var pose=ctx.poseStack();
        pose.pushPose();
        pose.mulPose(new org.joml.Matrix4f().rotationY((float)atan2(EVENT.x,EVENT.z))
            .rotateX((float)-asin(EVENT.y)).rotateZ(.54f).scale(radius*.94f));
        var flashes=new ArrayList<Flash>(36);
        if(age<0){
            double r=.069*sqrt(-age/26),a=17*sqrt(1-age)-17;
            for(int sign:new int[]{-1,1})for(int j=0;j<9;j++){
                double q=.008*(1-j*.105)*min(1,(26+age)/3);
                flashes.add(new Flash(sign*r*cos(a+j*.13),sign*r*.62*sin(a+j*.13),q,q));
            }
        }else{
            double decay=exp(-age*.53),s=.031*decay+.004*(1-age/11);
            flashes.add(new Flash(0,0,s,s));
            flashes.add(new Flash(0,0,.003*decay,.15*decay));
            for(int j=0;j<34;j++){
                double a=j*2.39996,r=(.026+age*.018)*(.76+.22*cos(j*7)),q=.0036*(1-age/11);
                flashes.add(new Flash(r*cos(a),r*.71*sin(a),q,q));
            }
        }
        ctx.submitNodeCollector().submitCustomGeometry(pose,RenderTypes.entityCutoutCull(WHITE),(matrix,out)->{
            for(Flash f:flashes)for(Point p:spark.vertices)
                out.addVertex(matrix,(float)(f.x+p.x*f.width),(float)(f.y+p.y*f.height),1)
                    .setColor(p.tint).setUv(.5f,.5f).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(0xf000f0).setNormal(matrix,0,1,0);
        });
        pose.popPose();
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
        solarSystem(ctx,radius,t);
        merger(ctx,radius,t);
        pose.pushPose();
        pose.mulPose(new org.joml.Matrix4f().rotationY((float)IEEEremainder(t*.095,2*PI)));
        dust.draw(ctx,radius*.82f,t);
        pose.popPose();
    }
}
