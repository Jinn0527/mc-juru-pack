package kr.jurumarble.ui;

import com.mojang.math.Transformation;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.state.DisplayEntityRenderState;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Display;
import org.joml.Matrix4f;
import java.util.ArrayList;
import java.util.List;
import static java.lang.Math.*;

/** Client-only presentation of the server's display IDs. No entity or world writes. */
public final class SanctuaryMotion {
    private record Packet(byte[] bytes) implements CustomPacketPayload {
        static final Type<Packet> ID=new Type<>(Identifier.parse("juru:sanctuary_motion"));
        public Type<Packet> type(){return ID;}
        void write(FriendlyByteBuf buf){buf.writeBytes(bytes);}
        static Packet read(FriendlyByteBuf buf){
            if(buf.readableBytes()>131072)throw new IllegalArgumentException("Invalid motion packet");
            byte[] data=new byte[buf.readableBytes()];
            buf.readBytes(data);
            return new Packet(data);
        }
    }
    static void init(){
        PayloadTypeRegistry.clientboundPlay().register(Packet.ID,CustomPacketPayload.codec(Packet::write,Packet::read));
        ClientPlayNetworking.registerGlobalReceiver(Packet.ID,(packet,ctx)->receive(ctx.client().level,packet.bytes));
    }
    private static ClientLevel level;
    private static final Int2IntOpenHashMap hands=new Int2IntOpenHashMap(),pieces=new Int2IntOpenHashMap();
    private static double seconds,rate,origin,correction;
    private static long sample;
    private static int reverse=-1;
    private static final float[] yaw=new float[25];
    private static SandBed bed;
    private static double tick,phase;
    private static final Matrix4f relative=new Matrix4f(),absolute=new Matrix4f();
    private static Display.RenderState[] settled;
    private static int rigid;
    static void clearFlip(){
        pieces.clear();bed=null;settled=null;tick=0;
    }
    static void reset(){
        clearFlip();hands.clear();level=null;sample=0;reverse=-1;
    }
    private static void receive(ClientLevel world,byte[] bytes){
        if(world==null || bytes.length<5)return;
        if(level!=world){reset();level=world;}
        var b=java.nio.ByteBuffer.wrap(bytes);
        int type=b.get();
        if(type==1 && bytes.length>=23 && (bytes.length-23)%5==0){
            double current=b.getDouble(),speed=b.getFloat();
            long now=System.nanoTime();
            double delta=live(now)-current;
            correction=sample!=0 && speed==rate && speed>0 && abs(delta)<speed*2?delta:0;
            seconds=current;rate=speed;sample=now;
            reverse=b.getShort();origin=b.getDouble();
            hands.clear();
            while(b.hasRemaining()){
                int id=b.getInt(),turns=b.get();
                if(turns==24 || turns==10 || turns==3)hands.put(id,turns);
            }
        }else if(type==2){
            int n=b.getInt();
            if(n<0 || n>16384 || b.remaining()<4*n || (b.remaining()-4*n)%28!=0)return;
            clearFlip();
            rigid=n;
            for(int i=0;i<n;i++){
                int id=b.getInt();
                if(id!=0)pieces.put(id,i+1);
            }
            var cells=new ArrayList<Matrix4f>();
            while(b.hasRemaining()){
                pieces.put(b.getInt(),++n);
                cells.add(new Matrix4f().translation(b.getFloat(),b.getFloat(),b.getFloat())
                    .scale(b.getFloat(),b.getFloat(),b.getFloat()));
            }
            bed=new SandBed(cells);
            settled=new Display.RenderState[n];
        }
    }
    private static double live(long now){
        double elapsed=(now-sample)*1e-9;
        return seconds+rate*elapsed+correction*exp(-elapsed*.45);
    }
    static float angle(double time,double start,double t,int turns){
        double period=turns==24?60:turns==10?3600:43200;
        double normal=360*(time%period)/period;
        if(t<0)return (float)(180+normal);
        if(t>=330){
            // Choose the return arc once at release, even if the live hand crosses six o'clock.
            double travel=(t-330)*rate*18/period;
            return (float)(180+(IEEEremainder(normal-travel,360)+travel)*ease((t-330)/42));
        }
        double offset=360*(start%period)/period;
        return (float)(180+offset-(offset+360*turns)*GardenDial.progress(t));
    }
    // Sample once per frame, not once per display. All seven parts of a hand use the same yaw.
    public static void beginFrame(){
        if(level==null)return;
        if(level!=Minecraft.getInstance().level){reset();return;}
        long frame=System.nanoTime();
        if(!hands.isEmpty()){
            if(frame-sample>5000000000L)hands.clear();
            double t=SanctuarySky.backTick();
            if(MemoryScene.returning())t=MemoryScene.forwardTick();
            else if(t>=0)t=min(t,256);
            else if(reverse>=0)t=min(256,reverse+(frame-sample)/50000000.);
            double time=live(frame);
            yaw[24]=angle(time,origin,t,24);
            yaw[10]=angle(time,origin,t,10);
            yaw[3]=angle(time,origin,t,3);
        }
        if(bed==null || tick>=126)return;
        tick=max(tick,SanctuarySky.sceneTick());
        if(tick<40)return;
        double lift=3+2*ease((tick-40)/20)-5*ease((tick-100)/26);
        double turn=PI*ease((tick-60)/40);
        // Entity anchors are 16 blocks above the floor. The neck pivots at 16.5.
        absolute.translation(0,(float)(.5+lift),0).rotateZ((float)(PI-turn)).translate(0,-16.5f,0);
        relative.translation(0,(float)(.5+lift),0).rotateZ((float)-turn).translate(0,-3.5f,0);
        phase=ease((tick-61)/46);
        if(phase>0 && phase<1)bed.solve(PI*phase);
    }
    static boolean controls(Display entity){
        return entity.level()==level && (hands.containsKey(entity.getId()) || pieces.containsKey(entity.getId()));
    }
    public static void apply(Display entity,DisplayEntityRenderState state){
        if(level==null || entity.level()!=level || state.renderState==null)return;
        int id=entity.getId();
        int hand=hands.get(id);
        if(hand!=0){state.entityYRot=yaw[hand];return;}
        if(bed==null || tick<40)return;
        int index=pieces.get(id)-1;
        if(index<0)return;
        var base=state.renderState;
        if(settled[index]!=null){
            state.renderState=settled[index];
            return;
        }
        var m=index<rigid || phase==0
            ?new Matrix4f(relative).mul(base.transformation().get(state.interpolationProgress).getMatrix())
            :new Matrix4f(absolute).mul(bed.shape(index-rigid,phase));
        state.renderState=new Display.RenderState(Display.GenericInterpolator.constant(new Transformation(m)),
            base.billboardConstraints(),base.brightnessOverride(),base.shadowRadius(),base.shadowStrength(),base.glowColorOverride());
        if(tick>=126)settled[index]=state.renderState;
    }
    static double ease(double t){t=clamp(t,0,1);return t*t*(3-2*t);}
    static final float SAND_BASE=24.955f;
    static Matrix4f pileColumn(Matrix4f design,double fill,double angle){
        if(angle>=PI)return new Matrix4f(design);
        double r=hypot(design.m30()+design.m00()*.5,design.m32()+design.m22()*.5);
        double h=max(.001,3.57*cbrt(clamp(fill,0,1))-.91*r);
        var shape=new Matrix4f(design).m31((float)(SAND_BASE-h)).m11((float)h);
        if(h<.035)shape.scale((float)clamp((h-.003)*32,.001,1),1,(float)clamp((h-.003)*32,.001,1));
        return shape;
    }
    // Solve a shared free surface in the rotating bowl. A short delay between
    // the free surface and the shell leaves a sliding bank on the low wall.
    static final class SandBed {
        final List<Matrix4f> cells;
        final double volume;
        final double[] depth;
        double gx,gy,span;
        SandBed(List<Matrix4f> cells){
            this.cells=cells;
            volume=cells.stream().mapToDouble(m->m.m00()*m.m11()*m.m22()).sum();
            depth=new double[cells.size()];
        }
        double column(Matrix4f m,double level){
            double x=(m.m30()+m.m00()*.5)*span;
            double top=25, base=m.m31()+.85*(span-1);
            double cut=level-gx*x;
            double range=top-base;
            // Integrate coverage across a grain-width band, including at 90 degrees.
            double low=min(gy*base,gy*top),high=max(gy*base,gy*top);
            double blur=.26+abs(gx)*.23;
            if(cut<=low-blur)return 0;
            if(cut>=high+blur)return range;
            if(high-low<.0001)return range*ease((cut-low+blur)/(2*blur));
            return range*(integral(cut-low,blur)-integral(cut-high,blur))/(high-low);
        }
        static double integral(double x,double b){
            if(x<=-b)return 0;
            if(x>=b)return x;
            double u=(x+b)/(2*b);
            return 2*b*u*u*u*(1-.5*u);
        }
        void solve(double angle){
            gx=sin(angle);gy=-cos(angle);
            span=1+.20*gx*gx;
            double lo=-32,hi=32;
            for(int n=0;n<22;n++){
                double mid=(lo+hi)*.5,total=0;
                for(var m:cells)total+=column(m,mid)*m.m00()*m.m22()*span;
                if(total<volume)lo=mid;else hi=mid;
            }
            for(int i=0;i<depth.length;i++)depth[i]=column(cells.get(i),(lo+hi)*.5);
        }
        Matrix4f shape(int index,double phase){
            Matrix4f m=cells.get(index);
            if(phase>=1)return new Matrix4f(m);
            var pile=pileColumn(m,1,0);
            double move=ease((phase-.035)/.31),rest=ease((phase-.76)/.24);
            double h=depth[index], low=m.m31()+.85*(span-1);
            double y=low+(SAND_BASE-h-low)*ease((.1-gy)/.2);
            double w=1+(span-1)*move*(1-rest);
            double bottom=(pile.m31()*(1-move)+y*move)*(1-rest)+m.m31()*rest;
            double height=(pile.m11()*(1-move)+h*move)*(1-rest)+m.m11()*rest;
            float visible=(float)clamp((height-.003)*30,.001,1);
            return new Matrix4f(m).m30((float)(m.m30()*w)).m31((float)bottom)
                .m00((float)(m.m00()*w)*visible).m11((float)max(.001,height)).m22(m.m22()*visible);
        }
    }
}
