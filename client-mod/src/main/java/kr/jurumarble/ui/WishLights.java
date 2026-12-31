package kr.jurumarble.ui;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import static java.lang.Math.*;

/** The points above the lake, now in the world. Keep a short history in world
 * coordinates so turning the camera cannot drag a streak across the screen. */
final class WishLights {
    private static final int SEATS=9, SAMPLES=11;
    // star.fsh tint() warmed with the gold of lake_wishes.glsl, in display space.
    private static final int[] TINT={0x9bd7ff,0xffb268,0xa4ffcb,0xff98bf,0xd4aaff,0xffdf80};
    private record Point(Vec3 pos,float size) {}
    private record Frame(int id,int mask,Point[] points) implements CustomPacketPayload {
        static final Type<Frame> ID=new Type<>(Identifier.parse("juru:wish_lights"));
        public Type<Frame> type(){return ID;}
        static Frame read(FriendlyByteBuf b){
            int id=b.readInt();
            // Each point occupies 16 bytes. Old servers use a one-byte seat mask.
            int mask=b.readableBytes()%16==2?b.readUnsignedShort():b.readUnsignedByte();
            if(mask>=(1<<SEATS))throw new IllegalArgumentException("Invalid wish seat");
            if(b.readableBytes()!=16*Integer.bitCount(mask))throw new IllegalArgumentException("Invalid wish frame");
            Point[] points=new Point[SEATS];
            for(int i=0;i<SEATS;i++)if((mask&(1<<i))!=0){
                Vec3 at=new Vec3(b.readFloat(),b.readFloat(),b.readFloat());
                float size=b.readFloat();
                if(Double.isFinite(at.lengthSqr()) && size>0 && size<2)points[i]=new Point(at,size);
            }
            return new Frame(id,mask,points);
        }
        void write(FriendlyByteBuf b){
            b.writeInt(id);
            if(mask>255)b.writeShort(mask);else b.writeByte(mask);
            for(Point s:points)if(s!=null)
                b.writeFloat((float)s.pos.x).writeFloat((float)s.pos.y).writeFloat((float)s.pos.z).writeFloat(s.size);
        }
    }
    static void init(){
        PayloadTypeRegistry.clientboundPlay().register(Frame.ID,CustomPacketPayload.codec(Frame::write,Frame::read));
        ClientPlayNetworking.registerGlobalReceiver(Frame.ID,(f,c)->receive(f,c.client().level));
        ClientPlayConnectionEvents.DISCONNECT.register((a,c)->reset());
        LevelRenderEvents.COLLECT_SUBMITS.register(WishLights::draw);
    }

    private static ClientLevel world;
    private static int stream;
    private static boolean bloom;
    // Photon clips the transparent fringe and adds bloom of its own. Check
    // once per flight, keeping the same soft falloff when Iris is inactive.
    private static boolean shaderActive(){
        try{
            Class<?> iris=Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            return (boolean)iris.getMethod("isShaderPackInUse").invoke(iris.getMethod("getInstance").invoke(null));
        }catch(ReflectiveOperationException | LinkageError ignored){return false;}
    }
    private static long last;
    // A fresh snapshot for each submission. Never mutate a trail that the
    // render thread may still be drawing.
    private static Point[][] paths;
    private static void reset(){paths=null;world=null;last=0;}
    private static void receive(Frame f,ClientLevel level){
        if(f.mask==0){
            if(stream==f.id)reset();
            return;
        }
        long now=System.nanoTime();
        if(stream!=f.id || world!=level || now-last>500_000_000L)reset();
        if(paths==null)bloom=shaderActive();
        Point[][] next=new Point[SEATS][];
        for(int i=0;i<SEATS;i++){
            Point head=f.points[i];
            if(head==null)continue;
            Point[] prev=paths==null?null:paths[i];
            // A camera cut can also move the rig from a dial to a tree.
            if(prev!=null && head.pos.distanceToSqr(prev[0].pos)>64)prev=null;
            int n=prev==null?0:min(SAMPLES-1,prev.length);
            next[i]=new Point[n+1];
            next[i][0]=head;
            if(n!=0)System.arraycopy(prev,0,next[i],1,n);
        }
        world=level;stream=f.id;paths=next;last=now;
    }
    private static int tint(int rgb,double opacity){
        return ((int)round(clamp(opacity,0.,1.)*255)<<24)|rgb;
    }
    private static void draw(LevelRenderContext ctx){
        var stars=paths;
        Vec3 tree=GroveShot.blossom();
        double growth=GroveShot.tick();
        double height=SanctuarySky.filming()?SanctuarySky.sceneTick()-180:-1;
        boolean crown=height>61 && height<202;
        if(stars==null && tree==null && !crown)return;
        long now=System.nanoTime();
        double age=(now-last)*1e-9;
        if(stars!=null && (world!=Minecraft.getInstance().level || age>.5)){reset();return;}
        var camera=ctx.levelState().cameraRenderState;
        var view=new View(camera.pos,bloom,new Vector3f(1,0,0).rotate(camera.orientation),
            new Vector3f(0,1,0).rotate(camera.orientation));
        double u=clamp(age*10,0.,1.),fade=1-Whorl.ease((age-.19)/.31);
        for(int pass=0;pass<2;pass++){
            boolean cross=pass==1;
            // The eyes pipeline is unlit, with depth testing but no depth writes.
            // Per-face lighting would dim a billboard as the view turns.
            var type=RenderTypes.eyes(cross?Whorl.SPARK:Whorl.GLOW);
            ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(),type,(pose,out)->{
                if(!cross && tree!=null)petals(pose,out,view,tree,growth);
                if(!cross && crown)lanterns(pose,out,view,height);
                if(stars==null)return;
                for(int i=0;i<SEATS;i++)if(stars[i]!=null)
                    light(pose,out,view,stars[i],i,u,now*1e-9,fade,cross);
            });
        }
    }
    // Small accents ride up the wall in eight groups. Each traces the real
    // layer curve, then folds towards the same spot as the travelling lights.
    private static void lanterns(PoseStack.Pose pose,VertexConsumer out,View view,double t){
        double fade=Whorl.ease((t-61)/14)*Whorl.ease((202-t)/29);
        double roof=Whorl.ease((t-146)/46);
        double y=170+37*SanctuarySky.rise(t);
        for(int i=0;i<128;i++){
            double v=i%16/15.,a=PI*(i/16)/4+.24*(v-.5)+.54*roof;
            double r=(46.4+sin(PI*v)*2.2)*(1-roof);
            double l=fade*(.56+.42*cos(i*36.+t*.22));
            Vec3 p=new Vec3(r*cos(a),y+1.8+4*sin(PI*roof)-4*v,18+r*sin(a));
            view.flare(pose,out,p,view.bloom?.89:2.25,tint(i%3==0?0xffcd78:0xfffbe9,l));
            if(i%16==0)view.flare(pose,out,p,view.bloom?2:8,tint(0xffac58,fade*.33));
        }
    }
    // Birth follows the eight branch and lantern positions in CapsuleGarden.
    // The wind bends each falling petal independently in world coordinates.
    private static void petals(PoseStack.Pose pose,VertexConsumer out,View view,Vec3 tree,double t){
        for(int i=0;i<8;i++){
            double a=PI*i/4,age=t-110-3*i;
            if(age<0)continue;
            double k=Whorl.ease(age/8)*Whorl.ease((158-t)/13);
            Vec3 bud=tree.add(4.89*cos(a),5.82+i%3*.68,4.89*sin(a));
            view.flare(pose,out,bud,view.bloom?.6:1.8,tint(TINT[i%6],.8*k));
            for(int j=0;j<14;j++){
                double u=(age-j*1.4)/35,seed=12.73*i+8.3*j;
                if(u<0 || u>=1)continue;
                Vec3 p=bud.add(.69*sin(seed+4*u)+1.35*u,1.9*u-4.5*u*u+.31*cos(seed),
                    .6*cos(seed+3*u)+.47*u);
                double pulse=(.61+.39*cos(11*u+seed))*sin(PI*u);
                view.flare(pose,out,p,(view.bloom?.086:.175)*(1+.37*sin(seed+5*u)),
                    tint(j%3==0?0xffde89:0xffb9da,k*pulse));
            }
        }
    }
    private static Vec3 sample(Point[] path,int j,double u){
        return path[min(path.length-1,j+1)].pos.lerp(path[j].pos,u);
    }
    private record View(Vec3 cam,boolean bloom,Vector3f right,Vector3f up) {
        // Screen axes also work directly above the dial, where world up and
        // the view ray are parallel. Keep the winding towards the camera.
        void flare(PoseStack.Pose pose,VertexConsumer out,Vec3 at,double radius,int color){
            if((color>>>24)<2)return;
            float x=(float)(at.x-cam.x),y=(float)(at.y-cam.y),z=(float)(at.z-cam.z);
            for(int q=0;q<4;q++){
                int u=q==1||q==2?1:0,v=q<2?1:0;
                float a=(float)(u==1?radius:-radius),b=(float)(v==1?-radius:radius);
                out.addVertex(pose,x+a*right.x+b*up.x,y+a*right.y+b*up.y,z+a*right.z+b*up.z)
                    .setColor(color).setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(0xf000f0).setNormal(pose,0,1,0);
            }
        }
    }
    private static void light(PoseStack.Pose pose,VertexConsumer out,View view,Point[] path,
                              int i,double u,double time,double fade,boolean cross){
        Vec3 cam=view.cam,p=sample(path,0,u);
        double d=p.distanceTo(cam);
        if(d>155 || d<.1)return;
        double size=path[0].size;
        if(path.length>1)size=path[1].size+(size-path[1].size)*u;
        double phase=i*2.4+.7;
        double power=fade*Whorl.ease(size/.16)*Whorl.ease((d-.1)/.95);
        double r=(size*.30+d*.0019)*(.95+.095*sin(time*2.77+phase));
        int color=TINT[i%TINT.length];
        if(cross){
            double twinkle=.70+.30*cos(phase+time*3.53);
            view.flare(pose,out,p,r*(4.2+2.8*twinkle),tint(0xfff8e9,power*(.58+.42*twinkle)));
            return;
        }
        double shine=power*(.90+.095*sin(phase+time*5.2));
        ribbon(pose,out,cam,path,u,view.bloom?r*.53:r,color,shine);
        // Several loose, slowly rising sparks detach behind the leading light.
        // At rest they still orbit it, without extending the path into a rod.
        for(int j=0;j<12;j++){
            double seed=phase+7.66*j,age=time*.98+seed*.317;
            age-=floor(age);
            double lag=age*min(8,path.length-1);
            int k=(int)lag;
            Vec3 at=sample(path,k,u).lerp(sample(path,min(k+1,path.length-1),u),lag-k);
            double spread=r*(.68+3.4*age);
            at=at.add(spread*sin(seed*1.41+age),spread*(.32+.75*cos(seed+age*1.6)),spread*cos(seed*2.72+age));
            double pulse=sin(PI*age)*(.61+.39*sin(seed+time*6.26));
            view.flare(pose,out,at,r*(view.bloom?.52:1.)*(.96+1.05*pulse),tint(j%3==0?0xfff6dc:color,shine*pulse));
        }
        if(view.bloom)r*=.34;
        view.flare(pose,out,p,r*16,tint(color,.41*shine));
        view.flare(pose,out,p,r*8.6,tint(color,.83*shine));
        view.flare(pose,out,p,r*5.6,tint(0xfffdf4,power));
    }

    // Camera-facing strip through successive samples, with shared edges and
    // a tapered core. The glow sprite's centre column is its falloff profile.
    private static void ribbon(PoseStack.Pose pose,VertexConsumer out,Vec3 cam,Point[] path,
                               double u,double r,int color,double power){
        if(path.length<2)return;
        Vec3 a=sample(path,0,u).subtract(cam),edge=null;
        double alpha=power;
        for(int j=1;j<path.length;j++){
            Vec3 b=sample(path,j,u).subtract(cam);
            Vec3 normal=a.cross(b);
            double len=normal.length();
            if(len<.00001 || a.distanceToSqr(b)<.0001)continue;
            double k=1.-j/(double)(path.length-1);
            Vec3 next=normal.scale(r*(.27+.73*k)/len);
            if(edge==null)edge=normal.scale(r/len);
            if(next.dot(edge)<0)edge=edge.scale(-1);
            double end=power*k*k;
            strip(pose,out,a,b,edge,next,2.64,tint(color,.43*alpha),tint(color,.43*end));
            strip(pose,out,a,b,edge,next,1.03,tint(0xfff9e6,.72*alpha),tint(0xfff9e6,.72*end));
            edge=next;a=b;alpha=end;
        }
    }
    private static void strip(PoseStack.Pose pose,VertexConsumer out,Vec3 a,Vec3 b,
                              Vec3 left,Vec3 right,double width,int start,int end){
        for(int q=0;q<4;q++){
            boolean first=q==0 || q==3;
            Vec3 p=first?a:b,side=first?left:right;
            double w=q<2?width:-width;
            out.addVertex(pose,(float)(p.x+w*side.x),(float)(p.y+w*side.y),(float)(p.z+w*side.z))
                .setColor(first?start:end).setUv(.5f,q<2?.23f:.77f)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xf000f0).setNormal(pose,0,1,0);
        }
    }
}
