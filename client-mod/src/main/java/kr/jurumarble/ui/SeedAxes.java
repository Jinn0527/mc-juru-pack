package kr.jurumarble.ui;

import java.util.Locale;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import static java.lang.Math.*;

import static com.mojang.blaze3d.platform.InputConstants.*;
import net.minecraft.world.level.ClipContext;

public final class SeedAxes extends Screen {
    private record Pose(long session,int action,double x,double y,double z,float yaw) implements CustomPacketPayload {
        static final Type<Pose> ID=new Type<>(Identifier.parse("juru:seed_axes"));
        public Type<Pose> type(){return ID;}
        static Pose read(FriendlyByteBuf b){
            return new Pose(b.readLong(),-1,b.readDouble(),b.readDouble(),b.readDouble(),b.readFloat());
        }
        void write(FriendlyByteBuf b){
            b.writeLong(session).writeByte(action).writeDouble(x).writeDouble(y).writeDouble(z).writeFloat(yaw);
        }
    }
    static void initChannel(){
        var codec=CustomPacketPayload.codec(Pose::write,Pose::read);
        PayloadTypeRegistry.clientboundPlay().register(Pose.ID,codec);
        PayloadTypeRegistry.serverboundPlay().register(Pose.ID,codec);
        ClientPlayNetworking.registerGlobalReceiver(Pose.ID,(p,c)->{
            var mc=Minecraft.getInstance();
            if(mc.player!=null&&mc.level!=null&&ClientPlayNetworking.canSend(Pose.ID)
                    &&(mc.gui.screen()==null||mc.gui.screen() instanceof SeedAxes))
                mc.gui.setScreen(new SeedAxes(p));
        });
    }
    private static final int[] COLOR={0xffff5264,0xff78e473,0xff549cff};
    private static final String[] BUTTONS={"다시 조준","초기화","↶ 15°","15° ↷","취소","저장"};
    private static final int[] WIDTH={57,43,40,40,40,49};
    private static final int BAR=284;
    private final Pose initial;
    private final double[] xyz=new double[3];
    private float yaw;
    private final Arm[] arms=new Arm[3];
    private int axis=-1;
    private double cx,cy,startX,startY,base;
    private Arm held;
    private boolean ended,rotating;
    private Vec3 pivot;
    private float azimuth,elevation;
    private double radius;
    public record View(Vec3 eye,float yaw,float pitch){}
    public static View view(){
        var mc=Minecraft.getInstance();
        if(!(mc.gui.screen() instanceof SeedAxes editor)||mc.level==null||mc.player==null||editor.ended)return null;
        var back=Vec3.directionFromRotation(editor.elevation,editor.azimuth).scale(-1);
        var center=editor.pivot;
        var eye=center.add(back.scale(editor.radius));
        // Start outside the anchor block if the seed is partially buried.
        var start=center;
        for(int i=0;i<16&&mc.level.getBlockState(BlockPos.containing(start)).isSolidRender();i++)
            start=start.add(back.scale(.05));
        if(start.distanceTo(center)<editor.radius){
            var hit=mc.level.clip(new ClipContext(start,eye,ClipContext.Block.VISUAL,ClipContext.Fluid.NONE,mc.player));
            if(hit.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK)
                eye=center.add(back.scale(max(.08,center.distanceTo(hit.getLocation())-.12)));
        }
        if(mc.level.getBlockState(BlockPos.containing(eye)).isSolidRender()){
            if(editor.last!=null)return editor.last;
            return null;
        }
        return editor.last=new View(eye,editor.azimuth,editor.elevation);
    }
    private View last;
    private void center(){pivot=new Vec3(xyz[0],xyz[1]+.26,xyz[2]);}
    private record Arm(double x,double y,double scale,double slope){
        double distance(double dx,double dy){
            double along=dx*x+dy*y;
            return along/max(scale*.2,scale-along*slope);
        }
    }
    private SeedAxes(Pose p){
        super(Component.literal("모코코 위치 편집"));initial=p;reset();
        Vec3 direction=pivot.subtract(Minecraft.getInstance().player.getEyePosition());
        azimuth=(float)toDegrees(atan2(-direction.x,direction.z));
        elevation=(float)clamp(toDegrees(atan2(-direction.y,direction.horizontalDistance())),-85.,85.);
        radius=clamp(direction.length(),.85,1.75);
    }
    private void reset(){
        xyz[0]=initial.x;xyz[1]=initial.y;xyz[2]=initial.z;yaw=initial.yaw;
        axis=-1;center();preview();
    }
    private void preview(){Sprouts.preview(xyz[0],xyz[1],xyz[2],yaw);}
    @Override public void extractBackground(GuiGraphicsExtractor g,int x,int y,float partial){}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void tick(){
        if(!Sprouts.editing()||minecraft.player==null||minecraft.level==null){ended=true;super.onClose();}
    }
    private void finish(int action){
        if(!ended&&Sprouts.editing()&&ClientPlayNetworking.canSend(Pose.ID))
            ClientPlayNetworking.send(new Pose(initial.session,action,xyz[0],xyz[1],xyz[2],yaw));
        ended=true;
        super.onClose();
    }
    @Override public void onClose(){finish(0);}
    @Override public void removed(){
        if(!ended&&Sprouts.editing())Sprouts.preview(initial.x,initial.y,initial.z,initial.yaw);
        super.removed();
    }
    // Project a world-space unit vector as a direction (w=0). Its w term accounts
    // for perspective as an object moves towards or away from the camera.
    private boolean project(){
        var cam=minecraft.gameRenderer.gameRenderState().levelRenderState.cameraRenderState;
        var view=new Matrix4f(cam.projectionMatrix).mul(cam.viewRotationMatrix);
        var p=view.transform(new Vector4f((float)(xyz[0]-cam.pos.x),(float)(xyz[1]+.26-cam.pos.y),(float)(xyz[2]-cam.pos.z),1));
        if(!(p.w>.05f))return false;
        cx=(p.x/p.w+1)*width*.5;cy=(1-p.y/p.w)*height*.5;
        if(cx<0||cy<0||cx>width||cy>height)return false;
        for(int i=0;i<3;i++){
            var d=view.transform(new Vector4f(i==0?1:0,i==1?1:0,i==2?1:0,0));
            double x=(d.x-p.x/p.w*d.w)*width/(2*p.w),y=-(d.y-p.y/p.w*d.w)*height/(2*p.w);
            double len=hypot(x,y);
            if(len>1){x/=len;y/=len;}else{x=.77;y=.638;}
            // A nearly head-on axis can collapse onto another handle.
            for(int j=0;j<i;j++){
                Arm other=arms[j];
                if(x*other.x+y*other.y>.94){
                    double angle=atan2(y,x)+.58;
                    x=cos(angle);y=sin(angle);len=0;
                }
            }
            arms[i]=new Arm(x,y,max(32,len),len<32?0:d.w/p.w);
        }
        return true;
    }
    private int hit(double x,double y){
        int best=-1;double nearest=10;
        for(int i=0;i<3;i++){
            var arm=arms[i];
            double dx=x-cx,dy=y-cy;
            double along=clamp(dx*arm.x+dy*arm.y,12,72);
            double dist=hypot(dx-along*arm.x,dy-along*arm.y);
            if(dist<nearest){nearest=dist;best=i;}
        }
        return best;
    }
    private void arrow(GuiGraphicsExtractor g,int i,boolean selected){
        var a=arms[i];int color=selected?0xffffd361:COLOR[i];
        var pose=g.pose();pose.pushMatrix();pose.translate((float)cx,(float)cy);
        pose.rotate((float)atan2(a.y,a.x));
        g.fill(3,-2,49,2,0xb0141924);
        g.fill(3,-1,49,1,color);
        for(int j=0;j<11;j++){
            int h=6-j/2;
            g.fill(47+j,-h,48+j,h,color);
        }
        pose.popMatrix();
        int x=(int)round(cx+67*a.x),y=(int)round(cy+67*a.y);
        g.fill(x-7,y-7,x+7,y+7,0xe5151b23);
        g.text(font,"XYZ".substring(i,i+1),x-3,y-4,color,false);
    }
    private int button(int x,int y){
        if(y<height-27||y>=height-8)return -1;
        int left=(width-BAR)/2;
        for(int i=0;i<WIDTH.length;i++){
            if(x>=left&&x<left+WIDTH[i])return i;
            left+=WIDTH[i]+3;
        }
        return -1;
    }
    private void caption(GuiGraphicsExtractor g,String s,int y,int color){
        int x=(width-font.width(s))/2;
        g.fill(x-6,y-4,width-x+6,y+13,0xde151b23);
        g.text(font,s,x,y,color,false);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float partial){
        if(minecraft.level==null)return;
        boolean visible=project();
        if(visible){
            int hot=axis>=0?axis:hit(mx,my);
            for(int i=0;i<3;i++)if(i!=hot)arrow(g,i,false);
            if(hot>=0)arrow(g,hot,true);
            int x=(int)cx,y=(int)cy;
            g.fill(x-4,y-4,x+4,y+4,0xff1c212b);g.fill(x-2,y-2,x+2,y+2,0xfffafafa);
        }
        String pos=String.format(Locale.ROOT,"X  %.2f     Y  %.2f     Z  %.2f     |    %.0f°",xyz[0],xyz[1],xyz[2],yaw);
        caption(g,pos,12,0xffffffff);
        caption(g,"우클릭 드래그 회전   ·   휠 확대/축소   ·   휠 클릭 중심 맞춤",31,0xffe4ecf8);
        boolean buried=minecraft.level.getBlockState(BlockPos.containing(xyz[0],xyz[1]+.51,xyz[2])).isSolidRender();
        String tip=!visible?"화면 밖으로 이동했어요 · 휠 클릭으로 중심 맞춤":buried?"잎 끝이 블록 안에 있어요 · 조금 꺼내 주세요":
            axis>=0?String.format(Locale.ROOT,"%c축  %+.2f 블록","XYZ".charAt(axis),xyz[axis]-base):
            "화살표를 끌어 이동   ·   Esc 위치 유지";
        caption(g,tip,height-45,buried||!visible?0xffffc069:0xffe4ecf8);
        int left=(width-BAR)/2,hot=button(mx,my);
        for(int i=0;i<WIDTH.length;i++){
            g.fill(left,height-27,left+WIDTH[i],height-8,i==hot?0xff50607b:i==5?0xff226644:0xe519202c);
            g.text(font,BUTTONS[i],left+(WIDTH[i]-font.width(BUTTONS[i]))/2,height-22,0xffffffff,false);
            left+=WIDTH[i]+3;
        }
    }
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice){
        if(e.button()==MOUSE_BUTTON_RIGHT&&axis<0){rotating=true;return true;}
        if(e.button()==MOUSE_BUTTON_MIDDLE&&axis<0){center();return true;}
        if(e.button()!=MOUSE_BUTTON_LEFT||rotating)return false;
        switch(button((int)e.x(),(int)e.y())){
            case 0 -> finish(3);
            case 1 -> reset();
            case 2,3 -> {yaw=(yaw+(button((int)e.x(),(int)e.y())==2?-15:15))%360;preview();}
            case 4 -> finish(2);
            case 5 -> finish(1);
            default -> {
                if(project()&&(axis=hit(e.x(),e.y()))>=0){
                    startX=e.x();startY=e.y();held=arms[axis];base=xyz[axis];
                }
            }
        }
        return true;
    }
    @Override public boolean mouseDragged(MouseButtonEvent e,double dx,double dy){
        if(rotating&&e.button()==MOUSE_BUTTON_RIGHT){
            azimuth+=dx*.55;
            elevation=(float)clamp(elevation+dy*.55,-88.,88.);
            return true;
        }
        if(axis<0||e.button()!=MOUSE_BUTTON_LEFT)return false;
        double d=held.distance(e.x()-startX,e.y()-startY);
        xyz[axis]=base+round(clamp(d,-32,32)*100)/100.;
        preview();return true;
    }
    @Override public boolean mouseReleased(MouseButtonEvent e){
        if(e.button()==MOUSE_BUTTON_LEFT)axis=-1;
        if(e.button()==MOUSE_BUTTON_RIGHT)rotating=false;
        return true;
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
        if(axis<0)radius=clamp(radius*pow(.84,dy),.62,6.);
        return true;
    }
}
