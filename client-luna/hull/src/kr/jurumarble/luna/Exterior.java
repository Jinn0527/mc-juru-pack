package kr.jurumarble.luna;

import java.util.*;
import static java.lang.Math.*;
import com.mojang.blaze3d.vertex.*;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

final class Exterior {
    private static final Identifier[] SKY=new Identifier[6];
    static {
        for(int i=0;i<6;i++)SKY[i]=Identifier.fromNamespaceAndPath("juru_luna","textures/space/"+i+".png");
    }
    private static final byte[] ROOF=loadRoof();
    private static byte[] loadRoof(){
        try(var in=Exterior.class.getResourceAsStream("/luna/roof.bin")){
            byte[] roof=Objects.requireNonNull(in).readAllBytes();
            if(roof.length!=192*112)throw new IllegalStateException("Incorrect deck profile");
            return roof;
        }catch(java.io.IOException e){throw new java.io.UncheckedIOException(e);}
    }
    // Keep all six sectors at one fog distance and use a common light normal.
    static void sky(LevelRenderContext ctx,float radius){
        for(int i=0;i<6;i++){
            int axis=i/2,sign=(i&1)==0?1:-1;
            boolean reverse=(axis==1)==(sign<0);
            ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(),RenderTypes.entityCutoutCull(SKY[i]),(matrix,out)->{
                int grid=10;
                for(int row=0;row<grid;row++)for(int col=0;col<grid;col++)for(int j=0;j<4;j++){
                    int k=reverse?3-j:j;
                    float u=(col+(k==1||k==2?1f:0f))/grid,v=(row+(k<2?0f:1f))/grid;
                    float scale=radius/(float)sqrt(1+(2*u-1)*(2*u-1)+(2*v-1)*(2*v-1));
                    float a=(2*u-1)*scale,b=(2*v-1)*scale,c=sign*scale;
                    out.addVertex(matrix,axis==0?c:a,axis==1?c:axis==0?a:b,axis==2?c:b)
                        .setColor(0xffffffff).setUv(axis==0?v:u,axis==0?u:v).setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(0xf000f0).setNormal(matrix,0,1,0);
                }
            });
        }
    }
    static boolean inSpace(Vec3 eye){
        if(abs(eye.x-94)>190 || abs(eye.z-53)>160 || eye.y<0 || eye.y>216)return false;
        // The server sends its origin even to players elsewhere in the same world.
        return !Link.remote || (eye.y>=54 && abs(eye.x-94)<=144 && abs(eye.z-53)<=112);
    }
    static void submit(LevelRenderContext ctx,Vec3 eye){
        if(!inSpace(eye))return;
        int x=(int)floor(eye.x),z=(int)floor(eye.z);
        boolean inside=x>=0&&x<192&&z>=0&&z<112&&eye.y>=63&&eye.y<ROOF[x*112+z];
        float far=(float)sqrt(pow(abs(eye.x-82)+106,2)+pow(abs(eye.z-54)+55,2)+pow(abs(eye.y-69)+15,2));
        Orbit.draw(ctx,inside?80:far*1.24f+5);
        if(!inside)drawHull(ctx,eye);
    }
    // All coordinates use the same local deck origin as Hull. This shell is cosmetic.
    private static final int INK=0x10192b, SHADOW=0x23324b, MID=0x465f7d, BLUE=0x7091ac,
        LIGHT=0xb4cfd8, ICE=0xe1e9e4, RED=0xdc4940, RUST=0x842e35,
        GOLD=0xffb341, AQUA=0x54ecff, TEAL=0x19778d;
    private static final Identifier METAL=Identifier.withDefaultNamespace("textures/block/white_concrete.png");
    private record Quad(Vec3 a,Vec3 b,Vec3 c,Vec3 d,Vec3 normal,int color,int light){
        void vertex(PoseStack.Pose pose,VertexConsumer out,Vec3 p,float u,float v){
            out.addVertex(pose,(float)p.x,(float)p.y,(float)p.z).setColor(color)
                .setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(pose,(float)normal.x,(float)normal.y,(float)normal.z);
        }
        void draw(PoseStack.Pose pose,VertexConsumer out,Vec3 eye){
            if(normal.x*(eye.x-a.x)+normal.y*(eye.y-a.y)+normal.z*(eye.z-a.z)<=0)return;
            vertex(pose,out,a,0,0);vertex(pose,out,b,1,0);
            vertex(pose,out,c,1,1);vertex(pose,out,d,0,1);
        }
    }
    private static final List<Quad> shell=new ArrayList<>();
    private static void face(Vec3 a,Vec3 b,Vec3 c,Vec3 d,int rgb){
        Vec3 normal=b.subtract(a).cross(c.subtract(a)).normalize();
        if(normal.lengthSqr()<.5)return;
        boolean lamp=rgb==AQUA||rgb==GOLD;
        double k=lamp?1:.78+.18*normal.y-.09*normal.z-.04*normal.x;
        int color=0xff000000|((int)((rgb>>16&255)*k)<<16)|((int)((rgb>>8&255)*k)<<8)|(int)((rgb&255)*k);
        shell.add(new Quad(a,b,c,d,normal,color,lamp?0xf000f0:0xe000b0));
    }
    private static Vec3[] rim(double x,double z,double y,double w,double h,double cut){
        double l=x-w/2,r=x+w/2,t=z-h/2,b=z+h/2;
        double c=min(cut,min(w,h)*.49);
        return new Vec3[]{new Vec3(l+c,y,t),new Vec3(r-c,y,t),new Vec3(r,y,t+c),new Vec3(r,y,b-c),
            new Vec3(r-c,y,b),new Vec3(l+c,y,b),new Vec3(l,y,b-c),new Vec3(l,y,t+c)};
    }
    private static void band(Vec3[] low,Vec3[] high,int color){
        for(int i=0;i<low.length;i++){
            int j=(i+1)%low.length;
            face(low[i],high[i],high[j],low[j],color);
        }
    }
    private static void cap(Vec3[] a,int color,boolean top){
        for(int i=1;i<a.length-1;i+=2){
            int k=min(i+2,a.length-1);
            if(top)face(a[0],a[k],a[i+1],a[i],color);
            else face(a[0],a[i],a[i+1],a[k],color);
        }
    }
    private static void plate(double x,double z,double y,double w,double h,double depth,double cut,int color){
        var a=rim(x,z,y,w,h,cut);var b=rim(x,z,y+depth,w,h,cut);
        band(a,b,color);cap(b,color,true);cap(a,color,false);
    }
    private static void deck(double x,double z,double y,double w,double h,double cut,int color){
        var a=rim(x,z,y,w,h,cut);
        var b=rim(x,z,y+.55,w,h,cut);
        var c=rim(x,z,y+1.65,w-2.5,h-2.5,cut*.91);
        var d=rim(x,z,y+1.8,w-3.5,h-3.5,cut*.86);
        cap(a,INK,false);band(a,b,INK);band(b,c,MID);band(c,d,LIGHT);cap(d,color,true);
    }
    // A stepped circular collar leaves the dining room observation glass open.
    private static Vec3[] hoop(double x,double z,double y,double r){
        Vec3[] p=new Vec3[32];
        for(int i=0;i<p.length;i++){
            double a=PI*i/16;
            p[i]=new Vec3(x+r*cos(a),y,z+r*sin(a));
        }
        return p;
    }
    private static void hatch(double x,double z,double y,double r,int color){
        var base=hoop(x,z,y,r);var lip=hoop(x,z,y+.4,r);var top=hoop(x,z,y+.95,r*.84);
        band(base,lip,INK);band(lip,top,MID);cap(top,color,true);
    }
    private static void observatory(){
        var bottom=rim(99,28,71.98,56,56,14);
        var skirt=rim(99,28,73.42,56,56,14);
        var shoulder=rim(99,28,75.6,52,52,13);
        var top=rim(99,28,75.85,50,50,12);
        var hole=rim(99,28,75.85,17,17,4);
        band(bottom,skirt,INK);band(skirt,shoulder,BLUE);band(shoulder,top,ICE);
        band(top,hole,LIGHT);band(hole,rim(99,28,71.96,17,17,4),SHADOW);
        var outer=hoop(99,28,75.86,17);
        var edge=hoop(99,28,76.62,16.2);
        var recess=hoop(99,28,76.62,14.9);
        var inner=hoop(99,28,77.76,12.8);
        var rim=hoop(99,28,77.76,10.4);
        band(outer,edge,INK);band(edge,recess,RED);band(recess,inner,RUST);
        band(inner,rim,SHADOW);band(rim,hoop(99,28,75.63,10.4),MID);
        for(int j=0;j<32;j++){
            int k=(j+1)%32;
            if(j%4==0)face(edge[j].add(0,.03,0),recess[j].add(0,.03,0),recess[k].add(0,.03,0),edge[k].add(0,.03,0),ICE);
            if(j%8<5){
                var a=hoop(99,28,77.8,11.6);var b=hoop(99,28,77.8,11.15);
                face(a[j],b[j],b[k],a[k],AQUA);
            }
        }
        for(int s:new int[]{-1,1}){
            plate(99+s*21,28,75.84,3,25,.33,.85,MID);
            for(int j=-2;j<=2;j++)plate(99+s*21,28+4*j,76.16,2,1.36,.22,.34,SHADOW);
            plate(99,28+s*21,75.84,21,4,.35,1.15,BLUE);
            plate(99,28+s*21,76.18,17,2,.15,.42,INK);
            for(int j=-2;j<=2;j++)plate(99+3.2*j,28+s*21,76.32,2.5,.66,.12,.25,AQUA);
        }
    }
    // Axial profiles for the two aft drive housings.
    private static Vec3[] tube(double x,double z,double r){
        var v=new Vec3[16];
        for(int i=0;i<16;i++){
            double a=(i+.5)*PI/8;
            v[i]=new Vec3(x,69+sin(a)*r,z+cos(a)*r);
        }
        return v;
    }
    private static void engine(double z){
        double[][] profile={{-19,0,INK},{-19,3.7,AQUA},{-20,4.5,TEAL},{-20.1,5.3,AQUA},
            {-22,6.2,INK},{-22,7.2,LIGHT},{-21,7.6,MID},{-15,7,SHADOW},{-15,8.6,INK},
            {-14,9,RUST},{-11,9,RED},{-11,9.4,INK},{-9,9.4,LIGHT},{-9,9,SHADOW},
            {1,9,RED},{1,9.45,INK},{3,9.45,RUST},{3,9,INK},{12,9,RED},{13,8.6,RUST},
            {14,8.6,INK},{14,9.2,LIGHT},{16,9.2,ICE},{16,8.6,MID},{22,8.6,RED},
            {26,7,RUST},{29,5,SHADOW},{29,0,INK}};
        Vec3[] prev=null;
        for(var row:profile){
            var next=tube(row[0],z,max(row[1],.01));
            if(prev!=null)band(prev,next,(int)row[2]);
            prev=next;
        }
        for(int j=0;j<12;j++){
            double a=j*PI/6;
            double y=69+7.55*cos(a),zz=z+7.55*sin(a);
            plate(-18.5,zz,y-.48,4.5,1.1,1.05,.28,MID);
        }
        plate(3,z,77.7,17,5,.82,1.5,RUST);
        plate(3,z,78.5,15,3.9,.26,.9,INK);
        for(int i=0;i<6;i++)plate(-2.5+2.2*i,z,78.75,1.3,3,.27,.31,i==0?GOLD:MID);
    }
    private static void radiator(double x,double z,double y,double w,double h,int count){
        plate(x,z,y,w,h,.35,1.55,SHADOW);
        plate(x,z,y+.33,w-1.4,h-1.4,.24,1.05,INK);
        double step=(w-3)/count;
        for(int i=0;i<count;i++)plate(x-w/2+1.5+step*(i+.5),z,y+.55,step*.62,h-3,.45,.45,BLUE);
    }
    private static void build(){
        // Lower keel and split plating.
        plate(91,53,58,151,81,4,17,SHADOW);
        plate(91,53,61.9,154,83,1.07,17,MID);
        plate(99,28,60.1,56,56,2.8,14,SHADOW);
        plate(99,28,62.88,57,57,.25,14,LIGHT);
        plate(96,81,59.4,84,56,3.45,15,MID);
        plate(96,81,62.81,85,57,.28,15,SHADOW);
        plate(18,53,60.6,33,44,2.45,7,MID);
        plate(164,50,60.2,46,31,2.84,11,SHADOW);
        for(int z:new int[]{29,77}){
            plate(37,z,57.1,64,30,4.95,8,MID);
            plate(37,z,61.95,65,31,1.12,8,INK);
            plate(37,z,56.67,52,12,.65,4,INK);
            for(int j=0;j<5;j++)plate(21+j*8,z,56.43,5.8,2,.34,.5,AQUA);
            plate(106,z,57.48,70,18,.68,6,BLUE);
            plate(105,z,57.18,58,5,.49,2,SHADOW);
        }
        plate(89,53,55.85,125,20,2.43,9,INK);
        plate(91,53,55.41,102,15,.56,7,MID);
        for(int x=56;x<130;x+=17)plate(x,53,55.13,12,2,.42,.6,AQUA);
        // Swept outer hull, clear of the four banks of actual windows.
        plate(92,53,62.91,150,64,7.66,16,SHADOW);
        plate(93,53,64.72,150.6,64.6,1.14,16,RED);
        plate(100,82,62.97,82,53,7.04,15,SHADOW);
        plate(100,82,66.42,82.42,53.44,1.09,15,RUST);
        for(int side:new int[]{-1,1}){
            int z=53+side*26;
            engine(z);
            deck(36,z,75.12,43,30,5,RED);
            plate(36,z,76.91,33,24,.38,5,RUST);
            plate(36,z,77.26,31,22,.33,5,RED);
            plate(43,z,77.57,3.6,21,.23,.75,ICE);
            radiator(31,z,77.58,15,12,6);
            plate(31,z+side*8.5,77.57,13,1,.3,.23,GOLD);
            plate(57,z,63.01,24,29,8,4,SHADOW);
            plate(57,z,65.13,24.3,29.4,1.36,4,MID);
            deck(62,z,71.17,34,30,4,BLUE);
            radiator(63,z,72.95,18,12,7);
            for(int x:new int[]{54,62,70})plate(x,z+side*10,72.95,5.6,1.4,.36,.28,ICE);
            // Narrow raised sill and LED brows, leaving y=66..70 open.
            double edge=side<0?14.8:92.2;
            plate(34.5,edge,63.15,18,1.25,2.64,.35,BLUE);
            plate(34.5,edge,70.04,18,1.27,5.15,.37,MID);
            plate(34.5,edge+side*.64,71.05,17,.2,.58,.08,AQUA);
            for(double post:new double[]{28.5,34.5,40.5})
                plate(post,edge,65.74,.88,1.2,4.34,.15,SHADOW);
            deck(142,53+side*25,70.62,36,36,9,LIGHT);
            plate(144,53+side*25,72.39,27,25,.71,6,BLUE);
            plate(144,53+side*25,73.09,24,22,.57,5,SHADOW);
            for(int j=-2;j<=2;j++){
                plate(144,53+side*25+j*3.7,73.65,18-abs(j)*2,2.8,.55,.57,TEAL);
                plate(144,53+side*25+j*3.7,74.18,16-abs(j)*2,.42,.12,.08,AQUA);
            }
        }
        deck(52,53,70.75,57,38,7,BLUE);
        deck(16,53,77.08,31,44,8,LIGHT);
        hatch(16,53,78.87,11,SHADOW);hatch(16,53,79.8,7,TEAL);
        hatch(16,53,80.72,5,AQUA);hatch(16,53,81.65,3,MID);
        for(int z:new int[]{38,68})plate(16,z,78.85,13,2,.32,.4,RED);
        deck(53,53,72.61,37,20,5,LIGHT);
        for(int j=-2;j<=2;j++)plate(53+j*5,53,74.38,2.7,13,.52,.55,MID);
        observatory();
        // Port service pod and the spine between the docking collars.
        deck(63,91,70.08,36,14,4,MID);
        plate(62,91,71.86,25,8,.36,2,BLUE);
        for(int j=-2;j<=2;j++)plate(61+4*j,91,72.2,2.4,5,.32,.53,INK);
        deck(130,96,70.15,26,20,7,MID);
        radiator(130,97,71.93,15,8,5);
        plate(127,51,70.12,22,22,.49,3,SHADOW);
        plate(70,53,69.98,24,17,.65,4,MID);
        deck(102,81,73.18,67,58,14,BLUE);
        deck(100,80,74.99,55,49,12,LIGHT);
        for(int j=0;j<3;j++){
            int x=86+14*j;
            plate(x,80,76.78,13.4,37,.53,3.2,MID);
            plate(x,80,77.3,12.1,35,.44,2.7,ICE);
            plate(x,80,77.72,9,29,.21,1.7,LIGHT);
            plate(x,72,77.92,9,3,.21,.45,RED);
            radiator(x,88,77.91,8,7,3);
        }
        // Forward pressure cabin and a framed viewing slit.
        deck(145,51,70.82,44,27,6,MID);
        deck(147,51,72.64,36,20,6,LIGHT);
        plate(147,51,74.42,29,12,.67,4,RED);
        plate(147,51,75.07,18,3,.45,1,ICE);
        deck(170,50,70.09,34,30,11,ICE);
        plate(171,50,71.88,26,24,.66,9,MID);
        plate(170,50,72.53,22,22,.7,8,TEAL);
        plate(168,50,73.21,21,20,1.44,7,SHADOW);
        plate(168,50,74.64,16,18,.75,6,BLUE);
        for(int i=-1;i<=1;i++)plate(174,50+i*4,75.37,3,2.7,.17,.52,AQUA);
        plate(175,50,62.82,23,26,2.12,9,BLUE);
        plate(175,50,68.04,23,26,2.1,9,BLUE);
        for(int i:new int[]{-1,1}){
            plate(174,50+i*8,64.91,20,10,3.19,4,SHADOW);
            plate(173,50+i*11,65.94,13,6,.66,2,AQUA);
        }
    }
    private static void markings(){
        // A pixel crescent centered on the cargo hatch.
        hatch(100,80,77.98,5.3,SHADOW);
        String[] badge={"  ####  "," ##     ","###   # ","###  ###","###   # "," ###    ","  ####  "};
        for(int j=0;j<badge.length;j++){
            for(int i=0;i<badge[j].length();i++)if(badge[j].charAt(i)=='#'){
                plate(100+(j-3)*.86,80+(i-3.5)*.86,78.92,.86,.86,.13,.04,i>4?GOLD:ICE);
            }
        }
        for(int z:new int[]{27,79}){
            int side=z==27?-1:1;
            plate(17,z+side*9,73.45,15,3,1.65,1.2,SHADOW);
            plate(17,z+side*9,75.09,13,2.5,.52,.75,MID);
            for(int i=-1;i<=1;i++)plate(16+3*i,z+side*9,75.59,2,1,.42,.25,GOLD);
            for(int i=-1;i<=1;i++){
                plate(55+i*6,z+side*14.55,66.65,4,.4,1.92,.12,INK);
                plate(55+i*6,z+side*14.8,67.04,3.34,.16,.95,.07,AQUA);
            }
            for(int j:new int[]{-1,1})for(int x:new int[]{26,38,47})
                plate(x,z+j*9,77.58,1.14,1.14,.28,.3,SHADOW);
            for(int j=0;j<3;j++)plate(25+j*3,z-side*8,77.56,1.7,2.45,.21,.32,ICE);
        }
        for(int j=-3;j<=3;j++){
            plate(100+j*4,107.6,66.2,3.7,1.92,3.3,.65,INK);
            plate(100+j*4,108.53,66.87,2.77,.27,1.94,.1,j==0?GOLD:AQUA);
        }
        for(int j=-1;j<=1;j++){
            plate(105+16*j,108,63.72,12,1.7,.72,.51,BLUE);
            plate(105+16*j,108,70.43,12,1.7,.72,.51,BLUE);
        }
        for(int z:new int[]{39,61}){
            plate(175,z,70.08,9,2,1.84,.8,RED);
            plate(175,z,71.9,4,1.4,.32,.47,GOLD);
        }
    }
    private static void keel(){
        for(int side:new int[]{-1,1}){
            int z=53+side*26;
            plate(42,z,55.96,36,10,.9,3,SHADOW);
            for(int i=-2;i<=2;i++){
                plate(42+6*i,z,55.59,4.4,6.6,.5,.8,BLUE);
                plate(42+6*i,z,55.29,3.3,1.3,.37,.24,AQUA);
            }
            plate(107,z,56.67,68,14,1.1,5,MID);
            for(int i=0;i<4;i++){
                plate(83+16*i,z,56.05,13,10,.71,2,BLUE);
                plate(83+16*i,z,55.42,9,6,.68,1.3,SHADOW);
                plate(83+16*i,z,55.24,6,1,.21,.3,GOLD);
            }
        }
        for(int j=-2;j<=2;j++)plate(96+13*j,53,54.64,10,10,.82,2,MID);
        plate(96,53,54.52,53,2,.34,.72,RED);
        // Segmented window sills on the bow and the mess hall.
        plate(184.78,50,68.22,3,11,.97,.45,INK);
        plate(184.78,50,63.47,3,11,.91,.45,MID);
        for(int side:new int[]{-1,1}){
            plate(184.73,50+3.77*side,64.33,2.5,1.19,4,.45,INK);
            plate(184.75,50+3.78*side,65.61,2.59,1.24,1.4,.44,AQUA);
        }
        plate(98.5,1.49,70.06,26,.97,1.95,.33,SHADOW);
        plate(98.5,1.49,63.37,26,.97,2.54,.33,BLUE);
        for(int j=0;j<4;j++){
            plate(90.5+6*j,.96,70.55,4.42,.21,.38,.08,AQUA);
            plate(90.5+6*j,.96,64.37,4.42,.21,.63,.08,MID);
        }
    }
    static {build();markings();keel();}
    private static void drawHull(LevelRenderContext ctx,Vec3 eye){
        var pose=ctx.poseStack();
        pose.pushPose();pose.translate(-eye.x,-eye.y,-eye.z);
        ctx.submitNodeCollector().submitCustomGeometry(pose,RenderTypes.entityCutoutCull(METAL),(matrix,out)->{
            for(var q:shell)q.draw(matrix,out,eye);
        });
        pose.popPose();
    }
}
