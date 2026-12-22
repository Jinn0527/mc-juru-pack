package kr.jurumarble.ui;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import static java.lang.Math.*;

/** Coordinates in blocks relative to the centre of the boarding track. */
final class StarPlatform {
    private static final int GOLD=0xffffbd55, LIGHT=0xffffedac, BLUE=0xffe09b4c,
        INDIGO=0xff412217, EDGE=0xff91612c, ROSE=0xffffbd75;
    private static final Vec3 X=new Vec3(1,0,0),Y=new Vec3(0,1,0),Z=new Vec3(0,0,1);
    private record Vertex(Vec3 p,int color){}
    private record Star(Vec3 p,double size,int color){}
    private final List<Vertex> mesh=new ArrayList<>();
    private final List<Star> stars=new ArrayList<>();
    private static final StarPlatform DECK=new StarPlatform(), DROP=new StarPlatform();
    private static final Vec3 CLOCK=new Vec3(0,6.6,9.0), DIAL=new Vec3(0,.026,-9);
    private void quad(Vec3 a,Vec3 b,Vec3 c,Vec3 d,int color){
        mesh.add(new Vertex(a,color));mesh.add(new Vertex(b,color));
        mesh.add(new Vertex(c,color));mesh.add(new Vertex(d,color));
    }
    private void line(Vec3 a,Vec3 b,Vec3 normal,double w,int color){
        var n=normal.cross(b.subtract(a)).normalize().scale(w*.5);
        quad(a.add(n),a.subtract(n),b.subtract(n),b.add(n),color);
    }
    private static Vec3 polar(Vec3 center,Vec3 up,double a,double r){
        return center.add(X.scale(r*sin(a))).add(up.scale(r*cos(a)));
    }
    private void arc(Vec3 c,Vec3 up,double r,double w,double a,double b,int color){
        int n=max(2,(int)ceil(abs(b-a)*max(12,4*r)));
        Vec3 inner=polar(c,up,a,r-w),outer=polar(c,up,a,r);
        for(int i=1;i<=n;i++){
            double t=a+(b-a)*i/n;
            var p=polar(c,up,t,r-w);var q=polar(c,up,t,r);
            quad(inner,p,q,outer,color);inner=p;outer=q;
        }
    }
    private void ring(Vec3 c,Vec3 up,double r,double w,int color){
        arc(c,up,r,w,0,PI*2,color);
    }
    private void clock(Vec3 c,Vec3 up,Vec3 front,double r){
        ring(c,up,r,r,INDIGO);
        c=c.add(front.scale(.009));
        ring(c,up,r,.048*r,GOLD);ring(c,up,r*.91,.009*r,LIGHT);
        ring(c,up,r*.71,.012*r,GOLD);ring(c,up,r*.64,.006*r,BLUE);
        for(int j=0;j<60;j++){
            double a=j*PI/30;
            boolean h=j%5==0;
            line(polar(c,up,a,(h?.74:.84)*r),polar(c,up,a,.89*r),front,(h?.028:.009)*r,h?LIGHT:GOLD);
            if(h)stars.add(new Star(polar(c,up,a,.961*r),j%15==0?.18:.083,LIGHT));
            if(j%15==0){
                var tip=polar(c,up,a,.67*r);
                var l=polar(c,up,a-.09,.39*r);var b=polar(c,up,a,.255*r);var v=polar(c,up,a+.09,.39*r);
                quad(tip,l,b,v,0xff427399);
            }
        }
        // The two triangles trace the same hourglass as the carpet.
        c=c.add(front.scale(.01));
        for(int s:new int[]{-1,1}){
            var a=c.add(up.scale(s*.4*r)).add(X.scale(-.26*r));
            var b=a.add(X.scale(.52*r));
            line(a,b,front,.035*r,LIGHT);line(a,c,front,.022*r,GOLD);line(b,c,front,.022*r,GOLD);
        }
        ring(c,up,r*.065,r*.065,LIGHT);
    }
    private void arch(double z,double r,double base,int color){
        Vec3 c=new Vec3(0,base,z);
        arc(c,Y,r,.21,-PI/2,PI/2,INDIGO);
        for(double off:new double[]{0,-.21})
            arc(c.add(0,0,-.018),Y,r+off,.035,-PI/2,PI/2,color);
        for(int k=-12;k<=12;k++){
            double a=k*PI/24;
            line(polar(c,Y,a,r-.19),polar(c,Y,a,r-.01),Z,k%3==0?.075:.015,GOLD);
            if(k%3==0)stars.add(new Star(polar(c,Y,a,r-.1),.19,color));
        }
        for(int s:new int[]{-1,1}){
            for(double off:new double[]{0,-.21}){
                var top=c.add(s*(r+off),0,0);
                line(top,new Vec3(top.x,0,z),Z,.044,color);
            }
        }
    }
    private void platform(){
        clock(DIAL,Z,Y,3.27);
        clock(CLOCK,Y,Z.scale(-1),1.86);
        arch(9,5.92,3.05,GOLD);
        arch(15,4.95,2.85,BLUE);
        arch(21,4.12,2.62,ROSE);
        for(int s:new int[]{-1,1}){
            for(int i=0;i<3;i++){
                double z=-12+i*7;
                for(int j=0;j<2;j++){
                    var from=new Vec3(s*(6.97-.24*j),8.46-j*.5,z);
                    for(int n=1;n<=28;n++){
                        double f=n/28.;
                        var to=new Vec3(s*(6.97-.24*j-(i==2?f:0)),8.46-j*.5-(1.7+j*.6)*4*f*(1-f),z+7*f);
                        line(from,to,X,.028,GOLD);from=to;
                        if(j==1&&n%7==0&&n!=28){
                            var pendant=to.add(0,-.83,0);
                            line(to,pendant,X,.022,LIGHT);
                            stars.add(new Star(pendant,.31,LIGHT));
                        }
                    }
                }
            }
            for(int z=-5;z<=9;z+=7){
                var c=new Vec3(0,3.05,z);
                if(z<9)arc(c,Y,6.9,.069,s*.67,s*1.57,GOLD);
                var end=polar(c,Y,s*.67,z<9?6.9:5.92);
                line(end,end.add(0,-1.85,0),Z,.021,GOLD);
                stars.add(new Star(end.add(0,-1.85,0),.29,BLUE));
            }
            // Constellation rails with a narrow illuminated edge.
            for(double x:new double[]{1.11,2.42}){
                line(new Vec3(s*x,.081,-5),new Vec3(s*x,.081,x>2?11:23),Y,.035,LIGHT);
            }
            for(int z=-5;z<21;z+=2)stars.add(new Star(new Vec3(s*1.11,.095,z),.12,LIGHT));
        }
    }
    private void descent(){
        var rand=new Random(2027);
        for(int i=0;i<6;i++){
            double r=3.7+.72*i;
            var c=new Vec3(0,55-8.8*i,-9);
            Vec3 up=Z;
            var normal=X.cross(up);
            int color=switch(i%3){case 0->BLUE;case 1->GOLD;default->ROSE;};
            ring(c,up,r,.048,color);ring(c,up,r+.38,.019,LIGHT);
            for(int k=0;k<60;k++){
                double a=PI*k/30+i*.38;
                var p=polar(c,up,a,r+.31);
                line(p,polar(c,up,a,r+(k%5==0?.035:.19)),normal,k%5==0?.068:.019,LIGHT);
                if(k%5==0)stars.add(new Star(p,.28,color));
            }
            for(int j=0;j<4;j++){
                double a=i*.81+j*PI/2;
                var p=polar(c,up,a,r+.39);
                var q=polar(c,up,a,r+1.51);
                quad(p,polar(c,up,a-.05,r+.84),q,polar(c,up,a+.05,r+.84),GOLD);
                stars.add(new Star(q,.35,LIGHT));
            }
        }
        for(int i=0;i<620;i++){
            double a=rand.nextDouble()*PI*2,r=1.2+rand.nextDouble()*11;
            stars.add(new Star(new Vec3(r*cos(a),5+rand.nextDouble()*60,r*sin(a)-9),
                .032+.105*rand.nextDouble(),i%4==0?BLUE:LIGHT));
        }
    }
    private static final StarPlatform HALL=new StarPlatform();
    static {DECK.platform();DROP.descent();HALL.buildHall();}
    private void box(double x,double y,double z,double w,double h,double d,int c){
        var a=new Vec3(x-w/2,y-h/2,z-d/2);
        var b=a.add(w,0,0);var e=a.add(0,0,d);var f=b.add(0,0,d);
        var A=a.add(0,h,0);var B=b.add(0,h,0);var E=e.add(0,h,0);var F=f.add(0,h,0);
        int side=shade(c, .84),bottom=shade(c,.69);
        quad(a,A,B,b,c);quad(e,f,F,E,c);quad(a,e,E,A,side);quad(b,B,F,f,side);
        quad(A,E,F,B,c);quad(a,b,f,e,bottom);
    }
    static int shade(int c,double k){return Whorl.col((c>>16&255)*k,(c>>8&255)*k,(c&255)*k);}
    void cog(Vec3 c,Vec3 up,double r,double phase){
        int n=24;ring(c,up,r,r*.13,0xff9b5728);
        ring(c,up,r*.74,.055,GOLD);ring(c,up,r*1.12,.05,GOLD);
        for(int j=0;j<n;j++){
            double a=j*2*PI/n+phase;
            arc(c,up,r*1.18,r*.085,a-.064,a+.064,0xffce883f);
        }
    }
    static double height(double z){return .0105*pow(max(0,z-18),2);}
    // The wall, hoops and ceiling all use the landing dial as their axis.
    // No independent scroll clock: the camera traverses fixed courses in world units.
    private static final double LIP=10.5;
    private static final int COURSES=47;
    private static double radius(double y){
        double shell=(4.4+.62*(55.12-y)/8.8)*1.18+.39;
        return shell-(shell-1.46)*Whorl.ease((y-55.3)/5.1);
    }
    private static Vec3 wall(double a,double y,double inset){
        double r=radius(y)-inset;
        return new Vec3(r*cos(a),y,r*sin(a)-9);
    }
    private void course(double bottom,double top,double inset,int tint,int offset){
        for(int i=0;i<48;i++){
            double a=i*PI/24,b=a+PI/24;
            int color=shade(tint,.88+.12*cos(1.74*i+offset));
            quad(wall(a,bottom,inset),wall(b,bottom,inset),wall(b,top,inset),wall(a,top,inset),color);
        }
    }
    private void shaft(){
        // Short horizontal timber courses with a shadow seam. Match the collar
        // spacing to the six clockwork hoops rather than stretching vertical strips.
        for(int i=0;i<6;i++){
            double y=55.12-8.8*i,r=4.4+.62*i;
            cog(new Vec3(0,y,-9),Z,r,i*.6);
            course(y-.24,y+.24,.155,0xff64391f,i);
            for(double h:new double[]{y-.25,y+.25})
                course(h-.035,h+.035,.17,0xffc88c4e,i);
            for(int k=0;k<12;k++){
                double a=k*PI/6;
                Vec3 a0=wall(a,y,.23);
                line(a0,polar(new Vec3(0,y,-9),Z,PI/2-a,r*1.10),Y,.19,0xff835530);
            }
        }
        for(int j=0;j<COURSES;j++){
            double y=LIP+j*1.1;
            course(y,y+1.1,0,0xff1c110f,j);
            course(y+.022,y+1.078,.022,j%4==0?0xff46291c:0xff372018,j);
            for(int k=0;k<12;k++){
                double a=k*PI/6,w=.17/radius(y);
                quad(wall(a-w,y,.09),wall(a+w,y,.09),wall(a+w,y+1.1,.09),wall(a-w,y+1.1,.09),0xff251711);
            }
        }
        // Connect the round mouth to the rectangular hall with a flush soffit.
        for(int i=0;i<48;i++){
            double a=i*PI/24,b=a+PI/24;
            var p=wall(a,LIP,0);var q=wall(b,LIP,0);
            var c=new Vec3(0,LIP,-9);
            var e=p.subtract(c).scale(10/(radius(LIP)*max(abs(cos(a)),abs(sin(a))))).add(c);
            var f=q.subtract(c).scale(10/(radius(LIP)*max(abs(cos(b)),abs(sin(b))))).add(c);
            quad(p,q,f,e,0xff452118);
        }
        ring(new Vec3(0,LIP-.01,-9),Z,radius(LIP),.16,0xff996336);
    }
    void buildHall(){
        var random=new Random(77);
        shaft();
        for(int s:new int[]{-1,1}){
            for(int i=-20;i<=17;i++){
                box(s*9.6,2.5,i,.5,16,1,shade(0xff51281a,.7+random.nextDouble()*.32));
                if(i%5==0){
                    box(s*9,3.5,i,.9,13,.86,0xff79411d);
                    box(s*8.9,6,i,1.2,.28,1.2,GOLD);
                }
            }
            cog(new Vec3(s*6,6,16.4),Y,2.3,.34);
            box(s*7,5,16.99,6,17,.5,0xff3f2115);
            box(s*6,10.1,8.9,6,.6,16,0xff472319);
        }
        box(0,2,-20,20,17,1,0xff301916);
        box(0,10.8,9,20,.55,16,0xff452118);
        box(0,10,17,11,6,.4,0xff552e19);
        box(0,-2,-1,20,1,39,0xff241516);
        for(int z=0;z<=15;z+=5)box(0,10.24,z,19,.5,.62,0xff89512a);
        for(int z=18;z<62;z++){
            double y=height(z);
            for(int s:new int[]{-1,1}){
                var a=new Vec3(s*1.11,y+.07,z);var b=new Vec3(a.x,height(z+1)+.07,z+1);
                line(a.add(0,-.046,0),b.add(0,-.046,0),Y,.33,INDIGO);
                line(a,b,Y,.15,GOLD);line(a,b,X,.12,LIGHT);
            }
            box(0,y,z,2.48,.075,.105,0xffc48036);
        }
        interior=mesh.size();
        // Sunset horizon.
        for(int j=0;j<40;j++){
            double v=min(1,abs(j-17)/17.);
            int color=Whorl.col(185-136*v,103-58*v,71+30*v);
            for(int i=0;i<40;i++){
                double a=i*PI/20,b=a+PI/20;
                var p=new Vec3(60*cos(a),j*3-45,60*sin(a)+38);
                var q=new Vec3(60*cos(b),j*3-45,60*sin(b)+38);
                quad(p,q,q.add(0,3,0),p.add(0,3,0),color);
            }
        }
        box(0,75,38,125,.4,125,0xff312d65);
        box(0,-45,38,124,.4,124,0xff312d65);
    }
    private int interior;
    // The server transfers after 22 ticks of free fall, at feet height 58.
    // Shorten depth along each sightline below the rim to fit the shop's
    // masked blocks. This preserves perspective, including off-centre views.
    static void belowRug(LevelRenderContext ctx,Vec3 eye){
        var cam=eye.add(0,58+Whorl.drop(1.1),-9);
        double lip=min(LIP+COURSES*1.1,cam.y);
        double compression=min(.33,.85/max(.1,cam.y-lip));
        ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(),RenderTypes.entityCutout(Whorl.SKY),(pose,out)->{
            HALL.emit(pose,out,cam,HALL.interior,lip,compression);
            DROP.emit(pose,out,cam,DROP.mesh.size(),lip,compression);
            DECK.emit(pose,out,cam,DECK.mesh.size(),lip,compression);
            StationPreview.belowRug(pose,out,cam,lip,compression);
        });
    }
    private void emit(PoseStack.Pose pose,VertexConsumer out,Vec3 cam,int count,double lip,double compression){
        for(int i=0;i<count;i++){
            var v=mesh.get(i);
            var a=v.p;
            double k=1/(1+compression*max(0,lip-a.y));
            out.addVertex(pose,(float)((a.x-cam.x)*k),(float)((a.y-cam.y)*k),(float)((a.z-cam.z)*k))
                .setColor(v.color).setUv(.5f,.5f).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(0xf000f0).setNormal(pose,0,1,0);
        }
    }
    static void warm(net.minecraft.client.Minecraft mc){
        // Decode the large dome texture while the entrance is still closed.
        CloudPass.warm();StationFog.warm();mc.getTextureManager().getTexture(SanctuarySky.MAP);
    }
    private void emit(PoseStack.Pose pose,VertexConsumer out,Vec3 cam){
        emit(pose,out,cam,mesh.size(),0,0);
    }
    private void gleam(PoseStack.Pose pose,VertexConsumer out,Vec3 cam,double time){
        int i=0;
        for(var v:stars){
            var a=v.p;
            double scale=.85+.15*sin(2*time+i++*1.217);
            Whorl.billboard(pose,out,cam,a.x,a.y,a.z,v.size*scale,v.color);
        }
    }
    static void draw(LevelRenderContext ctx,double time){
        var cam=ctx.levelState().cameraRenderState.pos.subtract(Whorl.station);

        StationPreview.draw(ctx,cam);
        var c=ctx.submitNodeCollector();var p=ctx.poseStack();
        var hands=new StarPlatform();

        var dial=DIAL.add(0,.052,0);
        var face=CLOCK.add(0,0,-.055);
        for(int i=0;i<3;i++){
            double a=switch(i){case 0->-.93;case 1->.93;default->time*PI/30;};
            double r=i==0?.48:i==1?.64:.87;
            int tint=i==2?0xffff9977:LIGHT;
            double w=i==2?.02:.058;
            hands.line(dial,polar(dial,Z,a,3.27*r),Y,w,tint);
            hands.line(face,polar(face,Y,a,1.86*r),Z,w,tint);
        }
        c.submitCustomGeometry(p,RenderTypes.entityCutout(Whorl.SKY),(pose,out)->{
            HALL.emit(pose,out,cam);DECK.emit(pose,out,cam);hands.emit(pose,out,cam);
            if(cam.z<7)DROP.emit(pose,out,cam);
        });
        c.submitCustomGeometry(p,RenderTypes.entityTranslucentEmissive(Whorl.SPARK),(pose,out)->{
            DECK.gleam(pose,out,cam,time);
            if(cam.z<7)DROP.gleam(pose,out,cam,time);
        });
    }
}
