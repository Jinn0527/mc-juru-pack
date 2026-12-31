package kr.jurumarble.ui;
import net.minecraft.client.Minecraft;
import net.fabricmc.fabric.api.client.networking.v1.*;
import com.mojang.blaze3d.vertex.*;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import static java.lang.Math.*;
public final class Whorl {
    public static boolean descending(){return fall!=0||arrival!=0;}
    private record Gate(int kind,int tick,int actor,double x,double y,double z)
            implements net.minecraft.network.protocol.common.custom.CustomPacketPayload {
        static final Type<Gate> ID=new Type<>(Identifier.parse("juru:whorl_v2"));
        public Type<Gate> type(){return ID;}
        static Gate read(net.minecraft.network.FriendlyByteBuf b){
            return new Gate(b.readInt(),b.readInt(),b.readInt(),b.readDouble(),b.readDouble(),b.readDouble());
        }
        void write(net.minecraft.network.FriendlyByteBuf b){
            b.writeInt(kind).writeInt(tick).writeInt(actor).writeDouble(x).writeDouble(y).writeDouble(z);
        }
    }
    static final Map<Integer,Long> falling=new HashMap<>();
    static Vec3 station=Vec3.ZERO;
    static Vec3 center=Vec3.ZERO, eyes=Vec3.ZERO;
    static long opening,fall,arrival,beacon;
    static Vec3 signal=Vec3.ZERO;
    static boolean unfolding;
    static long stationStart;
    static boolean atStation(Vec3 pos){
        return stationStart!=0 && room==Minecraft.getInstance().level
            && abs(pos.x-station.x)<24 && abs(pos.z-station.z)<75;
    }
    static net.minecraft.client.multiplayer.ClientLevel room;
    static double elapsed(long since){return (System.nanoTime()-since)/1e9;}
    static double ease(double value){
        double u=max(0,min(1,value));return u*u*(3-2*u);
    }
    static void clear(){
        StationShaders.cancel();
        kr.jurumarble.ui.mafia.Cine.requestCoasterWarmup(false);
        beacon=stationStart=opening=fall=arrival=0;unfolding=false;room=null;falling.clear();
    }
    static void init(){
        StationPreview.init();
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(mc->{
            if(StationShaders.pending())StationShaders.tick(mc.player!=null && atStation(mc.player.position()),System.nanoTime());
        });
        net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay().register(Gate.ID,
            net.minecraft.network.protocol.common.custom.CustomPacketPayload.codec(Gate::write,Gate::read));
        ClientPlayNetworking.registerGlobalReceiver(Gate.ID,(g,c)->{
            var mc=c.client();long now=System.nanoTime();
            switch(g.kind){
                case 0 -> {SanctuaryTransfer.closeCarpet(false);clear();StationPreview.clear();}
                case 1 -> {
                    clear();StationPreview.clear();room=mc.level;center=new Vec3(g.x,g.y,g.z);
                    opening=now-50000000L*g.tick;unfolding=g.tick>=27;
                }
                case 2 -> {
                    if(mc.player!=null&&mc.player.getId()==g.actor){
                        eyes=mc.player.getEyePosition();fall=now;
                        SanctuaryTransfer.enterCarpet();
                    }
                    falling.put(g.actor,now);
                }
                case 3 -> {SanctuaryTransfer.closeCarpet(true);clear();station=new Vec3(g.x,g.y,g.z);arrival=stationStart=now;room=mc.level;}
                case 4 -> {
                    if(arrival!=0 && room==mc.level && mc.player!=null && atStation(mc.player.position()))
                        StationShaders.landed(now);
                    arrival=0;StationPreview.clear();
                }
                case 5 -> unfolding=true;
                case 7 -> {
                    room=mc.level;
                    signal=new Vec3(g.x,g.y,g.z);
                    beacon=now-50_000_000L*g.tick;
                }
                case 6 -> {
                    StarPlatform.warm(mc);
                    if(opening==0 && stationStart==0 && !descending())
                        kr.jurumarble.ui.mafia.Cine.requestCoasterWarmup(true);
                }
            }
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler,client)->client.execute(()->{clear();StationPreview.clear();}));
        net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.COLLECT_SUBMITS.register(Whorl::draw);
    }
    static double drop(double t){return min(23,3.9*t*t);}
    static void passenger(net.minecraft.world.entity.Entity entity, net.minecraft.client.renderer.entity.state.EntityRenderState state){
        if(falling.isEmpty()||entity.level()!=room)return;
        if(entity==Minecraft.getInstance().player && fall!=0){state.y-=80;return;}
        Long stamp=falling.get(entity.getId());if(stamp==null||entity.getY()>center.y+10)return;
        double t=elapsed(stamp), f=ease(t/.52);
        state.x+=(center.x-state.x)*f; state.z+=(center.z-state.z)*f;
        state.y-=drop(t);
    }
    static SanctuarySky.Pose camera(){
        var mc=Minecraft.getInstance();var p=mc.player;
        if(p==null)return null;
        if(fall!=0&&room==mc.level&&elapsed(fall)<8){
            double t=elapsed(fall),u=ease(t/.58);
            Vec3 at=eyes.lerp(center.add(0,1.62,0),u);
            float pitch=(float)min(89,p.getXRot()+(68-p.getXRot())*.48*ease(t/.55)*(1-ease((t-.6)/.5)));
            return new SanctuarySky.Pose(at.x,at.y-drop(t),at.z,p.getYRot(),pitch);
        }
        return null;
    }
    static boolean overlay(net.minecraft.client.gui.GuiGraphicsExtractor g){
        if(fall==0 && arrival==0)return false;
        if((fall!=0 && elapsed(fall)>8)||(arrival!=0 && elapsed(arrival)>6)){clear();return false;}
        // Only suppress the event HUD. Keep world rendering and the hand visible.
        return true;
    }

    // Four original face vertices in display space, with the baked pack UVs.
    record Patch(float[] v,int nx,int nz){
        static double length(float[] v,int j){
            return hypot(hypot(v[j]-v[0],v[j+1]-v[1]),v[j+2]-v[2]);
        }
        static Patch read(String[] a){
            float[] v=new float[20];
            for(int i=0;i<20;i++)v[i]=Float.parseFloat(a[i+1]);
            return new Patch(v,max(1,(int)ceil(length(v,5)*12)),max(1,(int)ceil(length(v,15)*12)));
        }
        double point(int i,double u,double w){
            return v[i]+(v[i+5]-v[i])*u+(v[i+15]-v[i])*w;
        }
    }
    static final Map<Identifier,List<Patch>> rug=new LinkedHashMap<>();
    static void loadRug(){
        try(var in=Whorl.class.getResourceAsStream("/assets/jurumarble_ui/whorl/rug.txt");
            var lines=new java.io.BufferedReader(new java.io.InputStreamReader(in,java.nio.charset.StandardCharsets.UTF_8))){
            for(String line:lines.lines().toList()){
                var a=line.split(" ");
                var id=Identifier.withDefaultNamespace("textures/block/"+a[0]+".png");
                rug.computeIfAbsent(id,k->new ArrayList<>()).add(Patch.read(a));
            }
        }catch(java.io.IOException ex){throw new java.io.UncheckedIOException(ex);}
    }
    // The same radial profile drives cloth, boards and the two gold seams.
    // Coordinates are measured in blocks relative to the centre of the rug.
    static Vec3 surface(double x,double z,double t,boolean fabric){
        double r=hypot(x/2.5,z), a=atan2(z,x/2.5);
        double pull=fabric?ease((t-1.36-1.67*r)/1.93):0;
        double crest=sin(PI*pull), ripple=sin(a*5-6*r+2.1*t);
        double lift=fabric?.042*sin(10*r-4*t)*sin(PI*ease((t-1.35)/1.25))
                     +crest*(.165+.088*ripple):0;
        r*=1-pull*.997;
        double k=max(0,1-r), open=ease((t-1.54-.53*r)/3.05);
        double bend=k*k*open;
        a-=3.42*bend+pull*1.57;
        double lip=r+.43*bend;
        double y=-1.85*bend*k+.035*bend*sin(5*a+3*k);
        // The throat becomes rounder below the lip, inside the hidden floor.
        double width=1+1.12*ease(-y/1.17);
        return new Vec3(2.5*lip*cos(a),y+lift-.45*pull*pull,width*lip*sin(a));
    }
    static void cloth(PoseStack.Pose pose,VertexConsumer out,Vec3 cam,List<Patch> patches,double t,int rugLight){
        for(var patch:patches){
            int nx=patch.nx,nz=patch.nz;
            for(int i=0;i<nx;i++)for(int j=0;j<nz;j++)for(int q=0;q<4;q++){
                double u=(i+((q==1||q==2)?1:0))/(double)nx,v=(j+(q<2?1:0))/(double)nz;
                double x=patch.point(0,u,v),z=patch.point(2,u,v);
                Vec3 at=surface(x,z,t,true);
                double shade=1-.74*ease(-at.y/1.55);
                out.addVertex(pose,(float)(at.x-cam.x),(float)(at.y+patch.point(1,u,v)-cam.y),(float)(at.z-cam.z))
                   .setColor(col(255*shade,255*shade,255*shade)).setUv((float)patch.point(3,u,v),(float)patch.point(4,u,v))
                   .setOverlay(OverlayTexture.NO_OVERLAY).setLight(rugLight).setNormal(pose,0,1,0);
            }
        }
    }
    // The eight points seen above the lake settle over the rug in the same order.
    // Before anyone steps in, each one touches the fabric and opens its own ripple.
    private static final int[] WISH_TINT={0xffacdbff,0xffffbd7e,0xffb6ffd0,0xffffacc5,
        0xffd6bcff,0xffffe192,0xffacdbff,0xffffbd7e};
    static Vec3 wish(int i,double time){
        double n=i-3.5,k=n/3.5;
        double t=time-.067*i,down=ease((t-.54)/.86);
        double spin=ease((t-1.77)/2.81);
        double a=PI*i/4+spin*4.86;
        double x=1.98*k-.18*(1-down),z=.26*k*k-.11*sin(4.2*n);
        // Preserve the last polar angle when the spiral has faded inside the throat.
        double r=max(1e-5,.82*(1-ease((t-2.63)/1.95))),orbit=ease((t-1.77)/1.17);
        x+=(2.5*r*cos(a)-x)*orbit;
        z+=(r*sin(a)-z)*orbit;
        double h=(1.01-.29*k*k+.15*sin(4.2*n))*(1-down);
        return surface(x,z,time,false).add(0,.115+h+.34*sin(PI*spin),0);
    }
    private static void homecoming(PoseStack.Pose pose,VertexConsumer out,Vec3 cam,double time,boolean bloom){
        if(time>5.1)return;
        for(int i=0;i<8;i++){
            double t=time-.067*i,show=ease(t/.45)*(1-ease((t-4.03)/.49));
            if(show<=0)continue;
            Vec3 p=wish(i,time);
            double age=t-1.4,hit=exp(-age*age*48.);
            if(bloom){
                flare(pose,out,cam,p,show*(.17+.11*hit),WISH_TINT[i]);
                flare(pose,out,cam,p,show*.066,0xfffffbe8);
                for(int j=1;j<=5;j++)
                    flare(pose,out,cam,wish(i,time-.041*j),show*(6-j)*.013,WISH_TINT[i]);
            }else if(age>0 && age<.79){
                double a=age/.79,rad=.042+.36*(1-(1-a)*(1-a));
                Vec3 last=p.add(rad,0,0);
                for(int j=1;j<=24;j++){
                    double angle=PI*j/12;
                    Vec3 point=p.add(rad*cos(angle),0,rad*sin(angle));
                    strand(pose,out,cam,last,point,.014*(1-ease(a)),WISH_TINT[i]);
                    last=point;
                }
            }
        }
    }
    // Two halves of the woven hourglass, then a pair of counterposed spirals.
    static void threads(PoseStack.Pose pose,VertexConsumer out,Vec3 cam,double t,boolean bloom){
        homecoming(pose,out,cam,t,bloom);
        for(int side:new int[]{-1,1}){
            Vec3 last=null;
            if(t<4.92)for(int i=0;i<=96;i++){
                double u=i/96.,v=min(1,min(u,1-u)*3);
                double x=side*.98*v,z=side*.54*(u<1./3?-v:u>2./3?v:6*u-3);
                var pt=surface(x,z,t,true).add(0,.112,0);
                double progress=ease((t-.08)/1.48);
                if(last!=null&&u<=progress){
                    double glow=(.35+.65*exp(-pow((progress-u)*10,2)))*(1-ease(-pt.y/1.8));
                    if(bloom)flare(pose,out,cam,pt,.082*glow,0xfff9ad35);
                    else strand(pose,out,cam,last,pt,.012*glow,0xffffc24d);
                }
                last=pt;
            }
            if(t<1.42)continue;
            last=null;
            for(int i=0;i<=128;i++){
                double u=i/128.,r=.94-.89*u,angle=4.7*u+.44*t;
                var pt=surface(side*2.5*r*cos(angle),side*r*sin(angle),t,false)
                    .add(0,.052+.015*sin(12*u-t*3),0);
                double flow=.5+.5*cos(14*u-3.4*t);
                double f=ease((t-1.84-1.5*u)/.82)*sin(PI*u)*(.42+.58*flow);
                if(last!=null&&f>.01){
                    if(bloom)flare(pose,out,cam,pt,.051*f,0xffffa435);
                    else strand(pose,out,cam,last,pt,.009*f,0xffefaa38);
                }
                last=pt;
            }
        }
    }
    static void strand(PoseStack.Pose pose,VertexConsumer out,Vec3 cam,Vec3 a,Vec3 b,double w,int color){
        if(w<.0002)return;
        var n=b.subtract(a).cross(cam.subtract(a)).normalize().scale(w);
        for(int i=0;i<4;i++){
            Vec3 p=(i<2?a:b).subtract(cam).add(i==0||i==3?n:n.scale(-1));
            out.addVertex(pose,(float)p.x,(float)p.y,(float)p.z).setColor(color).setUv(.5f,.5f)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xf000f0).setNormal(pose,0,1,0);
        }
    }
 static Identifier sprite(String id){return Identifier.fromNamespaceAndPath("jurumarble_ui","whorl/"+id+".png");}
 static final Identifier WOOD=Identifier.withDefaultNamespace("textures/block/spruce_planks.png");
 static final Identifier GLOW=sprite("glow"), SPARK=sprite("spark"), SKY=sprite("night");
 record V(float x,float y,float z,float u,float v,int c,int light,float ox,float oy,float oz){
    V(float x,float y,float z,float u,float v,int c,int light){this(x,y,z,u,v,c,light,x,y,z);}
 }
 static final List<V> boards=new ArrayList<>();
 static int col(double r,double g,double b){return 0xff000000|((int)min(r,255)<<16)|((int)min(g,255)<<8)|(int)min(b,255);}
 // A continuous grid keeps the edges fixed at exact block boundaries.
 static boolean tinyOpening(int x,int z){return x>=28&&x<32&&z>=15&&z<17;}
 static void floor(){
  for(int j=0;j<32;j++)for(int i=0;i<60;i++){
   if(tinyOpening(i,j))continue;
   for(int q=0;q<4;q++){
    int dx=q==1||q==2?1:0,dz=q<2?1:0;
    double x=(i+dx)/12.-2.5,z=(j+dz)/16.-1;
    var p=surface(x,z,5.3,false);
    double f=ease(-p.y/2.6);
    int tint=col(255-215*f,234-194*f,205-188*f);
    boards.add(new V((float)p.x,(float)p.y,(float)p.z,(i%12+dx)/12f,(j%16+dz)/16f,
        tint,0xc000c0,(float)x,0,(float)z));
   }
  }
 }
 static void build(){
  loadRug();floor();
  initTracks();
 }
 static void emit(PoseStack.Pose pose,VertexConsumer out,Vec3 cam,List<V> vs,double t){
  boolean moving=vs==boards&&t<5.2;
  for(var v:vs){
    double x=v.x,y=v.y,z=v.z;
    if(moving){
        var p=surface(v.ox,v.oz,t,false);x=p.x;y=p.y;z=p.z;
    }
    out.addVertex(pose,(float)(x-cam.x),(float)(y-cam.y-.006),(float)(z-cam.z))
      .setColor(moving?col(255-215*ease(-y/2.6),234-182*ease(-y/2.6),205-120*ease(-y/2.6)):v.c)
      .setUv(v.u,v.v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(v.light).setNormal(pose,0,1,0);
  }
 }
 // Fixed seeds and curves. Rendering only interpolates neighbouring samples.
 record Track(double phase,double angle,double height,double scale,int color,int arm,int index){}
 static final Track[] inner=new Track[5*124],rim=new Track[5*74];
 static final int SAMPLES=1024;
 static final double[] depth=new double[SAMPLES+1];
 static void initTracks(){
  var rnd=new Random(501);
  for(int k=0;k<5;k++)for(int i=0;i<124;i++)
   inner[k*124+i]=new Track((i+rnd.nextDouble())/124,k*PI*.4-2.4+rnd.nextGaussian()*.046,rnd.nextGaussian()*.035,.25+1.25*rnd.nextDouble(),k%2==0?0xffedba70:0xffefad62,k,i);
  for(int k=0;k<5;k++)for(int i=0;i<74;i++)
   rim[k*74+i]=new Track((i+rnd.nextDouble())/74,k*PI*.4+rnd.nextGaussian()*.037,.11+.39*pow(rnd.nextDouble(),2),.029+rnd.nextDouble()*.086,0xffffdba0,k,i);
  for(int i=0;i<=SAMPLES;i++){
   double u=i/(double)SAMPLES;
   depth[i]=2.36*exp(u*3.25);
  }
 }
 static double lut(double[] a,double f){
  double p=f*SAMPLES;int i=(int)p;return a[i]+(p-i)*(a[i+1]-a[i]);
 }
 static void glint(PoseStack.Pose pose,VertexConsumer out,Vec3 cam,double x,double y,double z,double size,int color){
  billboard(pose,out,cam,x*.714286,y,z*.48,size*.53,color);
 }
 static void flare(PoseStack.Pose pose,VertexConsumer out,Vec3 cam,Vec3 at,double size,int color){
  billboard(pose,out,cam,at.x,at.y,at.z,size,color);
 }
 static void billboard(PoseStack.Pose pose,VertexConsumer out,Vec3 cam,double x,double y,double z,double size,int color){
  x-=cam.x;y-=cam.y;z-=cam.z;
  double h2=x*x+z*z,d2=h2+y*y;
  if(size*size<.000002*d2 || d2<1e-6)return;
  double inv=1/sqrt(max(1e-12,h2)),nx=-z*inv,nz=x*inv,scale=size/sqrt(d2);
  double vx=-nz*y*scale,vy=h2*inv*scale,vz=nx*y*scale;
  for(int q=0;q<4;q++){
   int i=(q==1||q==2)?1:0,j=q<2?1:0;
   double dx=i==1?size:-size,dy=j==1?1:-1;
   out.addVertex(pose,(float)(x+dx*nx+dy*vx),(float)(y+dy*vy),(float)(z+dx*nz+dy*vz))
    .setColor(color).setUv(i,j).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xf000f0).setNormal(pose,0,1,0);
  }
 }
 private static void drawSignal(LevelRenderContext ctx){
  if(beacon==0)return;
  double t=elapsed(beacon);
  if(t>=5 || Minecraft.getInstance().level!=room){beacon=0;return;}
  var cam=ctx.levelState().cameraRenderState.pos.subtract(signal);
  double reach=ease(t/.48),fade=ease((5-t)/.55);
  double width=fade*ease(t/.16)*(.97+.03*sin(6*t));
  if(width<.002)return;
  ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(),RenderTypes.entityTranslucentEmissive(GLOW),(pose,out)->{
   Vec3 bottom=new Vec3(0,.035,0),top=new Vec3(0,.04+260*reach,0);
   strand(pose,out,cam,bottom,top,.64*width,0x22ffbc56);
   strand(pose,out,cam,bottom,top,.33*width,0x68ffd677);
   strand(pose,out,cam,bottom,top,.16*width,0xfffff9dc);
   for(int i=0;i<48;i++){
    double progress=(i*.61803399+t*.26)%1,a=i*2.4+t*2.1,r=(.45+.25*sin(9*progress))*width;
    Vec3 point=new Vec3(cos(a)*r,.08+progress*18*reach,sin(a)*r);
    flare(pose,out,cam,point,width*.14*sin(PI*progress),0xffffdf8e);
   }
   flare(pose,out,cam,bottom.add(0,.2,0),width*1.4,0xb0fff2bc);
  });
 }
 static void draw(LevelRenderContext ctx){
  drawSignal(ctx);
  if(atStation(ctx.levelState().cameraRenderState.pos)){StarPlatform.draw(ctx,elapsed(stationStart));return;}
  if(opening==0||Minecraft.getInstance().level!=room)return;
  var cam=ctx.levelState().cameraRenderState.pos.subtract(center);
  if(cam.lengthSqr()>1200)return;
  if(boards.isEmpty())build();
  var c=ctx.submitNodeCollector();var p=ctx.poseStack();double time=elapsed(opening);
  int light=net.minecraft.util.LightCoordsUtil.getLightCoords(room,net.minecraft.core.BlockPos.containing(center.add(-2.5,0,0)));
  if(unfolding && time<5.58)rug.forEach((id,patches)->c.submitCustomGeometry(p,RenderTypes.entityCutout(id),(pose,out)->cloth(pose,out,cam,patches,time,light)));
  c.submitCustomGeometry(p,RenderTypes.entityCutout(SKY),(pose,out)->threads(pose,out,cam,time,false));
  c.submitCustomGeometry(p,RenderTypes.entityTranslucentEmissive(GLOW),(pose,out)->threads(pose,out,cam,time,true));
  if(time<.65)return;
  c.submitCustomGeometry(p,RenderTypes.entityCutout(WOOD),(pose,out)->emit(pose,out,cam,boards,time));
  if(time>1.54 && cam.lengthSqr()<144)StarPlatform.belowRug(ctx,cam);
  if(time<2.65)return;
  for(int pass=0;pass<2;pass++){
   boolean cross=pass==1;
   c.submitCustomGeometry(p,RenderTypes.entityTranslucentEmissive(cross?SPARK:GLOW),(pose,out)->{
    if(!cross){

     for(var t:inner){
      double u=(t.phase+time*.067)%1,d=lut(depth,u),a=t.angle-5.4*u;
      if(d>9)continue;
      double r=(1.26+.035*(d-2))*(.87+.1*sin(11*u+t.arm)+t.height);
      double size=(.019+.0028*d)*t.scale*ease((9-d)/5)*ease((cam.y+3.1)/2.3);
      glint(pose,out,cam,r*cos(a),-d,r*sin(a),size,u<.5?t.color:0xffefad62);
     }
    }
    for(var t:rim){
      if(cross!=(t.index%16==0))continue;
      double f=(t.phase+time*.166)%1,r=.93-.88*f,a=t.angle+2.9*f+.36*time;
      var at=surface(r*2.5*cos(a),r*sin(a),time,false).add(0,t.height*(.34+.66*f),0);
      double size=t.scale*(.72+.28*cos(time*2+t.index))*sin(PI*f)*ease((time-2.65)/1.7);
      flare(pose,out,cam,at,cross?size*1.75:size*.53,cross?0xffffe6a0:t.color);
    }
   });
  }
 }
}
