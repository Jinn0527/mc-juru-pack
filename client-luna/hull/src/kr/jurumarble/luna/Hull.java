package kr.jurumarble.luna;

import java.io.*;
import java.nio.file.Files;
import java.util.*;
import static java.lang.Math.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.*;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import com.mojang.blaze3d.vertex.*;

public final class Hull implements ClientModInitializer {
    public static volatile Vec3 offset=Vec3.ZERO;
    public static boolean inside(int x,int y,int z){
        var o=offset;
        return x-o.x>=4&&x-o.x<184&&z-o.z>=2&&z-o.z<109&&y-o.y>=59&&y-o.y<77;
    }
    private static final Map<Long,List<Hit>> hitmap=new HashMap<>();
    private static final List<Part> parts=new ArrayList<>();
    private static volatile Level local,integrated;
    private static Level last;
    private static boolean marked(MinecraftServer s){
        return s!=null && s.isSingleplayer() && Files.isRegularFile(s.getWorldPath(LevelResource.ROOT).resolve("luna.marker"));
    }
    public static boolean active(Level l){return l!=null && (l==local || l==integrated);}
    private record Hit(AABB bounds,VoxelShape shape){}
    private static long key(int x,int z){return (long)x<<32 | (z&0xffffffffL);}
    private static void hit(double a,double b,double c,double x,double y,double z){
        var box=new AABB(a,b,c,x,y,z);
        var h=new Hit(box,Shapes.create(box));
        for(int i=(int)floor(a/4);i<=(int)floor(x/4);i++)
            for(int j=(int)floor(c/4);j<=(int)floor(z/4);j++)
                hitmap.computeIfAbsent(key(i,j),k->new ArrayList<>()).add(h);
    }
    public static List<VoxelShape> contacts(AABB box,List<VoxelShape> prev){
        var shift=offset;box=box.move(-shift.x,-shift.y,-shift.z);if(box.maxY<63.8 || box.minY>77 || box.maxX<4 || box.minX>184 || box.maxZ<4 || box.minZ>111)return prev;
        List<VoxelShape> out=prev;
        int x0=max(0,(int)floor(box.minX/4)),z0=max(0,(int)floor(box.minZ/4));
        for(int i=x0;i<=min(46,(int)floor(box.maxX/4));i++)
            for(int j=z0;j<=min(28,(int)floor(box.maxZ/4));j++){
                var hits=hitmap.get(key(i,j));if(hits==null)continue;
                for(var h:hits){
                    if(!h.bounds.intersects(box))continue;
                    if(i!=max(x0,(int)floor(h.bounds.minX/4)) || j!=max(z0,(int)floor(h.bounds.minZ/4)))continue;
                    if(out==prev)out=new ArrayList<>(prev);
                    out.add(shift==Vec3.ZERO?h.shape:h.shape.move(shift.x,shift.y,shift.z));
                }
            }
        return out;
    }
    private record Part(AABB bounds,List<Face> faces,Identifier skin) {}
    private record Face(Vec3 a,Vec3 b,Vec3 c,Vec3 d,Vec3 normal,int color,int light,float[] uv) {
        void vertex(VertexConsumer out,PoseStack.Pose pose,Vec3 p,float u,float v){
            out.addVertex(pose,(float)p.x,(float)p.y,(float)p.z).setColor(color==0xff551113?(recording?0xffff1414:0xff321d21):color).setUv(u,v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(color==0xff551113&&recording?0xf000f0:light)
                .setNormal(pose,(float)normal.x,(float)normal.y,(float)normal.z);
        }
        void draw(VertexConsumer out,PoseStack.Pose pose){
            vertex(out,pose,a,uv[0],uv[1]);vertex(out,pose,b,uv[2],uv[3]);
            vertex(out,pose,c,uv[4],uv[5]);vertex(out,pose,d,uv[6],uv[7]);
        }
    }
    // Only cull if one opaque plane covers every ray from the camera cell to the part.
    private static byte[] solid;
    private static Part[] nearParts=new Part[0];
    private static long lastCell=Long.MIN_VALUE;
    private static boolean hidden(double x,double z,double a,double b,double c,double d,boolean swapped){
        boolean forward=a>x+1;
        if(!forward && b>=x)return false;
        double delta=forward?1:-1;
        for(double plane=x+(forward?1.5:-.5);forward?plane<a:plane>b;plane+=delta){
            double f=(plane-x)/(forward?a-x:b-x),g=(plane-x-1)/(forward?b-x-1:a-x-1);
            double lo=min(f,g),hi=max(f,g);
            int first=(int)floor(z+(c-z)*(c<z?hi:lo)-.001);
            int end=(int)floor(z+1+(d-z-1)*(d>z+1?hi:lo)+.001);
            int col=(int)floor(plane);
            if(first<0||end>=192||col<0||col>=192)continue;
            int j=first;
            for(;j<=end;j++)if(solid[swapped?j*192+col:col*192+j]==0)break;
            if(j>end)return true;
        }
        return false;
    }
    private static Part[] nearby(Vec3 eye){
        int x=(int)floor(eye.x),z=(int)floor(eye.z),y=(int)floor(eye.y);
        long cell=BlockPos.asLong(x,y,z);
        if(cell==lastCell)return nearParts;
        var list=new ArrayList<Part>();
        for(var p:parts){
            var b=p.bounds;
            if(b.distanceToSqr(eye)>3600)continue;
            if(y>=64&&y<69&&b.minY>=64&&b.maxY<=69&&
                (hidden(x,z,b.minX,b.maxX,b.minZ,b.maxZ,false)||hidden(z,x,b.minZ,b.maxZ,b.minX,b.maxX,true)))continue;
            list.add(p);
        }
        lastCell=cell;
        return nearParts=list.toArray(Part[]::new);
    }



    public static boolean spaceCamera(){
        var mc=net.minecraft.client.Minecraft.getInstance();
        return local!=null && local==mc.level && mc.gameRenderer!=null
            && Exterior.inSpace(mc.gameRenderer.mainCamera().position().subtract(offset));
    }
    private static boolean recording;
    private static void submit(LevelRenderContext ctx){
        if(local==null)return;
        recording=Link.watching&&(local.getGameTime()%16<8);var camera=ctx.levelState().cameraRenderState;
        var shift=offset;var eye=camera.pos.subtract(shift);
        Exterior.submit(ctx,eye);
        Map<Identifier,List<Part>> visible=new HashMap<>();
        for(var part:nearby(eye)){
            var b=part.bounds;
            if(b.distanceToSqr(eye)>58*58)continue;
            if(camera.cullFrustum!=null&&!camera.cullFrustum.isVisible(b.move(shift)))continue;
            visible.computeIfAbsent(part.skin,k->new ArrayList<>()).add(part);
        }
        if(visible.isEmpty())return;
        var pose=ctx.poseStack();pose.pushPose();
        pose.translate(-eye.x,-eye.y,-eye.z);
        for(var batch:visible.entrySet())ctx.submitNodeCollector().submitCustomGeometry(pose,RenderTypes.entityCutoutCull(
            batch.getKey()),(matrix,out)->{
            for(var part:batch.getValue()) for(var f:part.faces)if(f.normal.x*(eye.x-f.a.x)+f.normal.y*(eye.y-f.a.y)+f.normal.z*(eye.z-f.a.z)>=-.001)f.draw(out,matrix);
        });
        pose.popPose();
    }
    // Indexed by the original tessellation, applied once at mesh construction.
    private static int sourceFace, totalFaces;
    private static double[][] patches;
    private static void readTrim() throws IOException {
        sourceFace=0;
        try(var input=new DataInputStream(new java.util.zip.GZIPInputStream(
                Objects.requireNonNull(Hull.class.getResourceAsStream("/luna/trim.gz"))))){
            totalFaces=input.readInt();
            patches=new double[totalFaces][];
            for(int i=input.readInt();i>0;i--){
                int index=input.readInt();
                var p=new double[input.readInt()*12];
                for(int k=0;k<p.length;k++)p[k]=input.readDouble();
                patches[index]=p;
            }
            if(input.read()!=-1)throw new IOException("Invalid Luna mesh");
        }
    }
    private static void endTrim(){
        if(sourceFace!=totalFaces)throw new IllegalStateException("Luna scene and geometry mismatch");
        patches=null;
    }

    public void onInitializeClient(){
        try(var reader=new BufferedReader(new InputStreamReader(Hull.class.getResourceAsStream("/luna/ship.scene")))){
            readTrim();
            for(String row;(row=reader.readLine())!=null;)new Builder(row);
            endTrim();
        }catch(IOException ex){throw new UncheckedIOException(ex);}
        try(var stream=Hull.class.getResourceAsStream("/luna/solid.bin")){solid=stream.readAllBytes();}catch(IOException err){throw new UncheckedIOException(err);} hitmap.clear();
        try(var in=new DataInputStream(new java.util.zip.GZIPInputStream(Hull.class.getResourceAsStream("/luna/shapes.gz")))){
            while(in.available()>0)hit(in.readDouble(),in.readDouble(),in.readDouble(),in.readDouble(),in.readDouble(),in.readDouble());
        }catch(IOException ex){throw new UncheckedIOException(ex);}
        Link.init(); ServerPlayConnectionEvents.JOIN.register((handler,sender,s)->{
            if(!marked(s))return;
            integrated=s.overworld();
            var p=handler.player;
            if(p.addTag("native_ship_start")){
                p.teleportTo(s.overworld(),99,64,44,Set.of(),180,-5,false);
                p.sendSystemMessage(net.minecraft.network.chat.Component.literal("루나 2.9 · 식당 99 64 44 | 의무실 65 64 44 | 전기실 62 64 82"));
            }
        });
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(s->integrated=null);
        ClientTickEvents.END_CLIENT_TICK.register(mc->{
            if(mc.getSingleplayerServer()==null){
                if(Link.remote&&mc.level!=null&&System.nanoTime()-Link.received>6500000000L)Link.clear();
                local=Link.remote?mc.level:null;
                if(local!=null&&Link.dirty){Link.dirty=false;mc.levelExtractor.allChanged();}
                // Remote recording is managed by the server.
                return;
            } if(active(mc.level)){Link.update();kr.jurumarble.ui.LunaDesk.tick(mc);} if(last==mc.level)return;
            last=mc.level;
            local=last!=null&&last.dimension()==Level.OVERWORLD&&marked(mc.getSingleplayerServer())?last:null;
            if(local!=null)System.out.println("Luna loaded "+parts.size()+" components");
        });
        LevelRenderEvents.COLLECT_SUBMITS.register(Hull::submit);
    }
    private static final class Builder {
        final double x,y,z;final int color,light;final Identifier skin;final boolean luminous;
        final ArrayList<Face> faces=new ArrayList<>();
        double left=1e6,right=-1e6,bottom=1e6,top=-1e6,near=1e6,far=-1e6;
        Builder(String row){
            String[] p=row.split(" ");
            double[] v=Arrays.stream(p).skip(2).mapToDouble(Double::parseDouble).toArray();
            x=v[0];y=v[1];z=v[2];
            String material=p[1];
            boolean led=material.startsWith("led");
            boolean paint=material.startsWith("coat");
            boolean medical=x>=55.9&&x<=82.2&&z>=32.8&&z<=57.3;
            boolean storage=x>=80&&x<107&&z>66&&z<106;
            boolean panel=x>59&&x<78&&z>=61&&z<74;
            luminous=led||material.equals("sea_lantern");
            boolean cafe=x>77 && x<124 && z<51;
            boolean wire=p[0].equals("T")||p[0].equals("W")||p[0].equals("C");
            boolean round=p[0].equals("R");
            String texture=switch(material){
                case "recordLamp" -> "white_concrete";
                case "gray_concrete" -> panel&&!wire?"white_concrete":"gray_concrete";
                case "black_concrete" -> "black_concrete";
                case "light_blue_concrete" -> cafe?"white_concrete":"light_blue_concrete";
                case "blue_concrete" -> wire?"white_concrete":"blue_concrete";

                case "cyan_concrete" -> "white_concrete";
                case "red_concrete" -> "red_concrete";
                case "yellow_concrete" -> "yellow_concrete";
                case "red_terracotta" -> wire||p[0].equals("M")?"white_concrete":"red_terracotta";
                case "nether_bricks" -> "gray_concrete";
                case "diamond_block" -> "white_concrete";
                case "copper_block" -> "orange_terracotta";
                case "warped_planks" -> "cyan_terracotta";
                case "spruce_planks" -> "gray_concrete";
                case "redstone_block" -> "red_concrete";
                case "purple_terracotta" -> "purple_terracotta";
                case "iron_block", "white_concrete" -> "quartz_block_bottom";
                case "smooth_stone","polished_andesite" -> "quartz_block_bottom";
                case "polished_deepslate" -> "gray_concrete";
                case "emerald_block" -> "lime_wool";
                case "sea_lantern" -> "white_concrete";
                default -> paint||led?"white_concrete":material;
            };
            skin=Identifier.withDefaultNamespace("textures/block/"+texture+".png");
            color=0xff000000 | (led?Integer.parseInt(material.substring(3),16):paint?Integer.parseInt(material.substring(4),16):
                 material.equals("recordLamp")?0x551113:
                 wire&&material.equals("red_terracotta")?0xba3334:
                 wire&&material.equals("blue_concrete")?0x356abe:
                 panel&&material.equals("gray_concrete")&&!wire?0x91a5a7:
                 cafe&&material.equals("light_blue_concrete")?0x539bdb:
                 medical&&material.equals("iron_block")?0xaac5d9:
                 material.equals("cyan_concrete")?(cafe?0x37b5c8:p[0].equals("M")?0x43858d:0x338f93):
                 material.equals("polished_andesite")?0x8899a3:
                 material.equals("smooth_stone")?0xa8b7c1:
                 material.equals("diamond_block")?0x76d8da:
                 material.equals("nether_bricks")?0x8c6971:
                 material.equals("red_terracotta")&&p[0].equals("M")?0xc0473c:
                 material.equals("iron_block")?0xb1c0c6:
                 material.equals("polished_deepslate")?0x959ca8:
                 material.equals("gray_concrete")&&!wire?0x90989e:
                 texture.equals("polished_blackstone")?0x88919b:
                 material.equals("sea_lantern")?0xc8ffff:0xffffff);
            light=luminous?0xf000f0:0x2000d0;
            switch(p[0]){
                case "D" -> {
                    for(int i=3;i<v.length;i+=8)
                        quad(new Vec3(v[i],y,v[i+1]),new Vec3(v[i+2],y,v[i+3]),
                             new Vec3(v[i+4],y,v[i+5]),new Vec3(v[i+6],y,v[i+7]));
                }
                case "R","M"->ring(v,p[0].equals("M"));
                case "W","C","T"->cable(v,p[0].equals("C"),p[0].equals("T"));
                default->box(v,p[0].charAt(1));
            }
            if(!faces.isEmpty())parts.add(new Part(new AABB(left,bottom,near,right,top,far),faces,skin));
        }
        void quad(Vec3 a,Vec3 b,Vec3 c,Vec3 d){
            var n=c.subtract(a).cross(d.subtract(b)).normalize();
            if(n.lengthSqr()<.5)return;
            for(var p:List.of(a,b,c,d)){
                left=min(left,p.x);right=max(right,p.x);bottom=min(bottom,p.y);top=max(top,p.y);near=min(near,p.z);far=max(far,p.z);
            }
            double nx=abs(n.x),ny=abs(n.y),nz=abs(n.z);
            int axis=ny>=nx&&ny>=nz?1:nx>=nz?0:2;
            var fragments=patches[sourceFace++];
            if(fragments==null)emit(a,b,c,d,n,axis);
            else for(int j=0;j<fragments.length;j+=12)
                emit(corner(fragments,j),corner(fragments,j+3),corner(fragments,j+6),corner(fragments,j+9),n,axis);
        }
        private static Vec3 corner(double[] data,int j){return new Vec3(data[j],data[j+1],data[j+2]);}
        private void emit(Vec3 a,Vec3 b,Vec3 c,Vec3 d,Vec3 n,int axis){
            float[] uv=new float[8];int offset=0;
            for(Vec3 point:new Vec3[]{a,b,c,d}){
                uv[offset++]=(float)(axis==0?point.z:point.x);
                uv[offset++]=(float)(axis==1?point.z:-point.y);
            }
            double shade=luminous?1:n.y<-.6?.62:n.y>.6?1:axis==0?.81:.9;
            int rgb=color==0xff551113?color:0xff000000|((int)(((color>>16)&255)*shade)<<16)|((int)(((color>>8)&255)*shade)<<8)|(int)((color&255)*shade);
            faces.add(new Face(a,b,c,d,n,rgb,light,uv));
        }
        void sides(Vec3[] p,boolean capA,boolean capB,boolean inner){
            if(inner)quad(p[0],p[4],p[6],p[2]);
            quad(p[1],p[3],p[7],p[5]);quad(p[0],p[1],p[5],p[4]);quad(p[2],p[6],p[7],p[3]);
            if(capA)quad(p[0],p[2],p[3],p[1]);
            if(capB)quad(p[4],p[5],p[7],p[6]);
        }
        void box(double[] v,char axis){
            Vec3[] p=new Vec3[8];
            for(int i=0;i<8;i++){
                var a=new Vec3(v[3]*((i&1)-.5),v[4]*((i>>1&1)-.5),v[5]*((i>>2)-.5));
                float t=(float)v[6]; if(v.length>7)a=a.zRot((float)v[7]);
                p[i]=(axis=='x'?a.xRot(-t):axis=='z'?a.zRot(t):a.yRot(-t)).add(x,y,z);
            }
            sides(p,true,true,true);
            if(top>64.32 && (v[4]>.23 || min(v[3],v[5])>.65) && bottom<70 && v[3]>.12 && v[5]>.12)
                hit(left,bottom,near,right,top,far);
        }
        void ring(double[] v,boolean motor){
            double ri=v[3],ro=v[4],half=v[5]*.5,span=v[7]-v[6];
            boolean closed=span>6.2831;
            int count=max(3,(int)round(span/(2*PI)*(ro<.5?12:ro<1.3?16:ro<3?28:44)));
            for(int k=0;k<count;k++){
                var points=new Vec3[8];
                for(int i=0;i<8;i++){
                    double a=v[6]+span*(k+(i>>2))/count,r=(i&1)==0?ri:ro,h=(i&2)==0?-half:half;
                    points[i]=motor?new Vec3(x+h,y+r*sin(a),z+r*cos(a)):new Vec3(x+r*cos(a),y+h,z+r*sin(a));
                }
                sides(points,!closed&&k==0,!closed&&k==count-1,ri>.001);
            }
            if(top<64.32 || half<.035)return;
            // Sample the same radii at 1/16 block intervals for collision.
            if(closed && (ri==0 || motor)){
                int steps=(int)ceil(32*ro);
                for(int j=0;j<steps;j++){
                    double lo=ro*(2.0*j/steps-1),hi=ro*(2.0*(j+1)/steps-1);
                    double length=sqrt(max(0,ro*ro-pow((lo+hi)/2,2)));
                    if(motor)hit(left,y+lo,z-length,right,y+hi,z+length);
                    else hit(x-length,bottom,z+lo,x+length,top,z+hi);
                }
            }else if(!motor){
                int slices=(int)ceil(span*ro*16);
                for(int j=0;j<slices;j++){
                    double a=v[6]+span*j/slices,b=v[6]+span*(j+1)/slices;
                    double ax=x+ri*cos(a),az=z+ri*sin(a),bx=x+ro*cos(b),bz=z+ro*sin(b);
                    hit(min(min(ax,bx),min(x+ri*cos(b),x+ro*cos(a))),bottom,
                        min(min(az,bz),min(z+ri*sin(b),z+ro*sin(a))),
                        max(max(ax,bx),max(x+ri*cos(b),x+ro*cos(a))),top,
                        max(max(az,bz),max(z+ri*sin(b),z+ro*sin(a))));
                }
            }
        }
        void cable(double[] v,boolean hanging,boolean spatial){
            List<Vec3> path=new ArrayList<>();
            double radius=hanging?v[5]:v[3];
            if(hanging){
                for(int i=0;i<=40;i++){
                    double t=i/40.,s=sin(PI*t);
                    path.add(new Vec3(x+t*v[3],y-v[4]*s,z+v[6]*s));
                }
            }else{
                List<Vec3> knots=new ArrayList<>();
                knots.add(new Vec3(x,y,z));
                // W follows a flat deck. T uses XYZ knots so cables can pass over one another.
                if(spatial){
                    if((v.length-4)%3!=0)throw new IllegalArgumentException("Incomplete cable point");
                    for(int i=4;i<v.length;i+=3)knots.add(new Vec3(v[i],v[i+1],v[i+2]));
                }else for(int i=4;i<v.length;i+=2)knots.add(new Vec3(v[i],y,v[i+1]));
                for(int i=0;i<knots.size()-1;i++){
                    var a=knots.get(max(0,i-1));var b=knots.get(i);
                    var c=knots.get(i+1);var d=knots.get(min(i+2,knots.size()-1));
                    int n=max(5,(int)ceil(b.distanceTo(c)*4));
                    for(int k=0;k<n;k++){
                        double t=(double)k/n,t2=t*t,t3=t*t2;
                        path.add(b.scale(1-2.5*t2+1.5*t3).add(c.scale(.5*t+2*t2-1.5*t3))
                            .add(a.scale(-.5*t+t2-.5*t3)).add(d.scale((t3-t2)*.5)));
                    }
                }
                path.add(knots.getLast());
            }
            Vec3[] prev=null;
            Vec3 lastSide=null;
            for(int i=0;i<path.size();i++){
                var forward=path.get(min(i+1,path.size()-1)).subtract(path.get(max(0,i-1))).normalize();
                var side=forward.cross(hanging?new Vec3(0,0,1):new Vec3(0,1,0)).normalize();
                // Transport the cross section along 3D bends. A fixed Y axis
                // collapses on vertical spans and flips at their endpoints.
                if(spatial){
                    if(lastSide!=null)side=lastSide.subtract(forward.scale(lastSide.dot(forward))).normalize();
                    if(side.lengthSqr()<.5)side=forward.cross(abs(forward.y)>.9?new Vec3(0,0,1):new Vec3(0,1,0)).normalize();
                    lastSide=side;
                }
                var up=forward.cross(side);
                Vec3[] next=new Vec3[6];
                for(int j=0;j<6;j++){
                    double a=2*PI*j/6;
                    next[j]=path.get(i).add(side.scale(radius*cos(a))).add(up.scale(radius*sin(a)));
                }
                if(prev!=null)for(int j=0;j<6;j++)quad(prev[j],prev[(j+1)%6],next[(j+1)%6],next[j]);
                prev=next;
            }
        }
    }
}
