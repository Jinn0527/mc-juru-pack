package kr.jurumarble.ui;


import com.mojang.blaze3d.platform.InputConstants;
import java.util.concurrent.*;
import javax.sound.sampled.*;
import net.fabricmc.fabric.api.client.networking.v1.*;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public final class MemoryScene {
    private static final java.util.Map<Integer,Integer> poses=new java.util.HashMap<>();
    public static int pose(int id){return (mode==9||photo())?poses.getOrDefault(id,-1):-1;}
    public static float wave(){return (float)Math.sin(seconds()*8)*.21f;}
    private static final java.util.IdentityHashMap<net.minecraft.client.model.geom.ModelPart,Integer> parts=new java.util.IdentityHashMap<>();
    public static void preparePose(net.minecraft.client.model.player.PlayerModel model,int id){
        if(mode!=3&&mode!=9)return;
        int pose=pose(id);
        parts.put(model.rightArm,pose*3);
        parts.put(model.leftArm,pose*3+1);
        parts.put(model.head,pose*3+2);
    }
    // Resolve after player animation mods have applied the normal idle animation.
    public static void applyPose(net.minecraft.client.model.geom.ModelPart part){
        if(mode!=3&&mode!=9)return;
        int code=parts.getOrDefault(part,-1);
        if(code<0)return;
        int choice=code/3;
        boolean right=code%3==0;
        part.xRot=part.yRot=part.zRot=0;
        if(code%3==2){
            part.zRot=choice==1?.1f:choice==3?-.08f:0;
            return;
        }
        switch(choice){
            case 1 -> {if(right){part.xRot=-2.75f;part.zRot=-.59f+wave();}}
            case 2 -> {part.xRot=-2.95f;part.zRot=right?-.58f:.58f;}
            case 3 -> {if(right){part.xRot=-2.18f;part.yRot=.34f;}}
            case 4 -> {part.xRot=-2.65f;part.zRot=right?.39f:-.39f;}
            case 5 -> part.zRot=right?1.57f:-1.57f;
            case 6 -> {if(right){part.xRot=-2.96f;part.zRot=-.35f;}else part.zRot=-.29f;}
            case 7 -> part.xRot=-1.57f;
            case 8 -> {part.xRot=right?-1.94f:-2.92f;part.zRot=right?1.05f:1.13f;}
            default -> {}
        }
    }
    private record Cue(int value) implements CustomPacketPayload {
        static final Type<Cue> ID=new Type<>(Identifier.parse("juru:memory"));
        public Type<Cue> type(){return ID;}
        void write(FriendlyByteBuf b){b.writeInt(value);}
        static Cue read(FriendlyByteBuf b){return new Cue(b.readInt());}
    }
    private record Boarding(int token,java.util.List<java.util.UUID> riders) implements CustomPacketPayload{
        static final Type<Boarding> ID=new Type<>(Identifier.parse("juru:star_board"));
        public Type<Boarding> type(){return ID;}
        void write(FriendlyByteBuf b){b.writeInt(token);riders.forEach(b::writeUUID);}
        static Boarding read(FriendlyByteBuf b){
            int token=b.readInt();
            var people=new java.util.ArrayList<java.util.UUID>();
            while(b.readableBytes()>=16&&people.size()<9)people.add(b.readUUID());
            return new Boarding(token,people);
        }
    }
    private static int ticket,view;
    private static final int[] trainIds=new int[14];
    private static int ownCar=-1;

    // As with vanilla minecart passenger offsets, keep server positions untouched.
    // Use one interpolated origin for the entire rigid train, including the camera.
    public static void alignTrain(net.minecraft.world.entity.Entity entity,
                                  net.minecraft.client.renderer.entity.state.EntityRenderState state,float partial){
        Whorl.passenger(entity,state);
        if(ownCar<0||(mode!=20&&mode!=5))return;
        var player=Minecraft.getInstance().player;
        if(player==null||!player.isPassenger())return;
        for(int i=0;i<trainIds.length;i++){
            if(trainIds[i]!=entity.getId())continue;
            boolean body=i>=8 && i<=12;
            int car=body?i-8:passengerCar(i);
            state.z=player.getPosition(partial).z+2.25*(ownCar-car)+(body?.27:0);
            return;
        }
    }
    // Slots 8..12 are reserved for coach bodies. The ninth passenger uses 13.
    static int passengerCar(int slot){return slot==13?4:slot/2;}
    private static int perspective(Minecraft mc){
        var type=mc.options.getCameraType();
        return type.isFirstPerson()?1:type==net.minecraft.client.CameraType.THIRD_PERSON_BACK?2:3;
    }
    static boolean releaseTrain(){if(mode!=5&&mode!=20)return false;mode=0;ticket=0;return true;}
    static void init(){
        Whorl.init();
        ReunionFilm.init();
        PayloadTypeRegistry.clientboundPlay().register(Boarding.ID,CustomPacketPayload.codec(Boarding::write,Boarding::read));
        ClientPlayNetworking.registerGlobalReceiver(Boarding.ID,(msg,ctx)->{
            if(mode!=20||ctx.client().player==null||!msg.riders.contains(ctx.client().player.getUUID()))return;
            ticket=msg.token;
            view=perspective(ctx.client());
            kr.jurumarble.ui.mafia.CoasterShow.prepare(msg.riders,view);
        });
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(mc->{
            if(mode==9 && group.active() && group.exposed() && finaleReady && !group.acknowledged
                && ClientPlayNetworking.canSend(Cue.ID)){
                group.acknowledged=true;
                ClientPlayNetworking.send(new Cue(group.receipt()));
            }
            if(mode==FINALE && seconds()>=FinaleStream.SECONDS)start(0);
            if(ticket==0||mode!=5||mc.level==null||mc.player==null||seconds()<1.05)return;
            var pos=mc.player.blockPosition();
            if(Math.abs(pos.getX())>3||pos.getZ()>-60||pos.getZ()<-75)return;
            if(!mc.level.hasChunk(pos.getX()>>4,pos.getZ()>>4)||!mc.level.hasChunk(0,1))return;
            if(kr.jurumarble.ui.mafia.CoasterShow.prepared()&&ClientPlayNetworking.canSend(Cue.ID)){
                ClientPlayNetworking.send(new Cue(ticket));ticket=0;
            }
        });
        PayloadTypeRegistry.clientboundPlay().register(Cue.ID,CustomPacketPayload.codec(Cue::write,Cue::read));
        PayloadTypeRegistry.serverboundPlay().register(Cue.ID,CustomPacketPayload.codec(Cue::write,Cue::read));
        ClientPlayNetworking.registerGlobalReceiver(Cue.ID,(msg,ctx)->{
            if((msg.value&0xf0000000)==0x20000000){
                int slot=msg.value&15,id=(msg.value>>>4)&0xffffff;
                if(mode!=20||slot>=trainIds.length)return;
                trainIds[slot]=id;
                var player=ctx.client().player;
                if((slot<8||slot==13)&&player!=null&&player.getId()==id)ownCar=passengerCar(slot);
                return;
            }
            if((msg.value&0x40000000)!=0){
                int id=(msg.value&0x3fffffff)>>>4, index=msg.value&15;
                if(index==15)poses.remove(id);else if(index<9)poses.put(id,index);
                return;
            }
            if((msg.value&0xf0000000)==GroupPhoto.PREVIEW || msg.value==26){
                if(mode==9)group.reset(msg.value==26?0:msg.value&GroupPhoto.MASK);
                return;
            }
            if(msg.value==24){
                if(mode==9 && group.acknowledged)group.ready=true;
                return;
            }
            if(msg.value!=6){start(msg.value);return;}
            var source=MemoryFile.source();
            var connection=ctx.client().getConnection();
            CompletableFuture.supplyAsync(source::ready).thenAccept(ok->ctx.client().execute(()->{
                if(connection!=null && connection==ctx.client().getConnection() && ClientPlayNetworking.canSend(Cue.ID))
                    ClientPlayNetworking.send(new Cue(ok?7:8));
            }));
        });
        PayloadTypeRegistry.clientboundPlay().register(FinaleShots.Part.ID,CustomPacketPayload.codec(FinaleShots.Part::write,FinaleShots.Part::read));
        ClientPlayNetworking.registerGlobalReceiver(FinaleShots.Part.ID,(msg,ctx)->shots.receive(msg));
        ClientPlayConnectionEvents.DISCONNECT.register((handler,mc)->mc.execute(()->{start(0);shots.clear();}));
    }
    private static final Identifier ID=Identifier.parse("jurumarble:local_memory");
    private static DynamicTexture texture;
    private static int mode,serial,requested;
    private static long since;
    private static boolean snapped,missing;
    private static Clip audio;
    private static CompletableFuture<int[]> pending;
    private static MemoryFile movie;
    static double returnTime(){return seconds()*20;}
    static double forwardTick(){return Math.clamp(320-returnTime(),0,256);}
    private static final int FINALE=21;
    private static FinaleStream finale;
    private static boolean finaleReady;
    private static final GroupPhoto group=new GroupPhoto();
    private static final FinaleShots shots=new FinaleShots();
    private static int decodedFrame;
    public static boolean groupView(){return mode==9 && group.active();}
    static boolean canCapture(){return mode!=1 && mode!=FINALE && mode!=3 && !groupView();}
    public static void afterWorld(){
        Album.afterWorld();
        if(groupView())group.preview();
    }
    public static boolean shutter(int button,int action){
        var mc=Minecraft.getInstance();
        if(button!=InputConstants.MOUSE_BUTTON_LEFT || mc.gui.screen()!=null || mc.player==null || (mode!=9 && mode!=FINALE))return false;
        if(mode==9 && action==InputConstants.PRESS && group.ready && ClientPlayNetworking.canSend(Cue.ID)){
            String name=mc.player.getGameProfile().name();
            if(name.equalsIgnoreCase("kimkc35")||name.equalsIgnoreCase("s0nn3t"))
                ClientPlayNetworking.send(new Cue(group.shutter()));
        }
        return action==InputConstants.PRESS;
    }
    private static void prepareFinale(){
        var mc=Minecraft.getInstance();
        var dir=mc.gameDirectory.toPath().resolve("juru-media");
        int token=serial;
        java.util.function.Consumer<Exception> failed=error->mc.execute(()->{
            if(serial!=token)return;
            org.slf4j.LoggerFactory.getLogger("jurumarble_ui").warn("사진 엔딩을 열 수 없습니다.",error);
            finaleReady=false;
            if(ClientPlayNetworking.canSend(Cue.ID))ClientPlayNetworking.send(new Cue(23));
            if(mode==FINALE)start(0);
        });
        finale=new FinaleStream(dir.resolve("film.jf"),()->{
            // This callback runs on the decoder, before announcing readiness to the server.
            try(var wav=AudioSystem.getAudioInputStream(dir.resolve("music.wav").toFile())){
                if(wav.getFrameLength()!=44100L*FinaleStream.SECONDS || wav.getFormat().getSampleRate()!=44100
                    || wav.getFormat().getChannels()!=2)throw new java.io.IOException("Invalid finale score");
                Clip clip=AudioSystem.getClip();
                try{clip.open(wav);}catch(Exception error){clip.close();throw error;}
                mc.execute(()->{
                    if(token!=serial || mode!=9){clip.close();return;}
                    audio=clip;applied=-1;
                    texture=new DynamicTexture("photo finale",FinaleStream.SIDE,FinaleStream.SIDE,false);
                    mc.getTextureManager().register(ID,texture);
                    finale.read(0,texture.getPixels().getPixelBytes());
                    texture.upload();
                    finaleReady=true;
                    decodedFrame=0;
                });
            }catch(Exception error){failed.accept(error);}
        },failed);
    }
    private static void drawFinale(GuiGraphicsExtractor g,double t){
        int frame=(int)(t*FinaleStream.FPS);
        int decoded=finale.read(frame,texture.getPixels().getPixelBytes());
        if(decoded>=0)decodedFrame=decoded;
        adjustVolume();
        var alternate=shots.frame(frame);
        if(decoded>=0&&!shots.blending(frame))texture.upload();
        var portrait=group.frame(frame,decodedFrame);
        if(portrait!=null)ReunionFilm.portrait(g,portrait,t);
        else if(alternate!=null)shots.draw(g,texture.getTextureView(),FinaleShots.cut(frame)==2?group.frame(0,0):null,t,frame);
        else ReunionFilm.finale(g,texture.getTextureView(),t);
    }
    private static void start(int next){
        if(next==FINALE){
            if(mode==9 && finaleReady && group.exposed() && group.acknowledged){
                if(Minecraft.getInstance().gui.screen() instanceof AlbumScreen)Minecraft.getInstance().gui.setScreen(null);
                mode=FINALE;since=System.nanoTime();
                adjustVolume();
            }
            return;
        }
        group.reset(0);shots.rewind();
        if(finale!=null){finale.close();finale=null;finaleReady=false;}
        if(next!=5){ownCar=-1;java.util.Arrays.fill(trainIds,-1);}
        if(next==0||next==20){
            CloudPass.stop();
            ticket=0;kr.jurumarble.ui.mafia.CoasterShow.cancelPreparation();
        }
        if(next==5){
            CloudPass.begin();SanctuaryTransfer.begin(false);
            view=perspective(Minecraft.getInstance());
            kr.jurumarble.ui.mafia.CoasterShow.perspective(view);
        }
        parts.clear();if(next!=3)poses.clear();
        mode=next;serial++;since=System.nanoTime();snapped=false;requested=-1;missing=false;
        if(audio!=null){audio.stop();audio.close();audio=null;}
        if(pending!=null){pending.cancel(false);pending=null;}
        if(texture!=null){Minecraft.getInstance().getTextureManager().release(ID);texture=null;}
        movie=next==1?MemoryFile.source():null;
        if(next==9)prepareFinale();
        if(next!=1)return;
        int token=serial;
        var source=movie;
        CompletableFuture.runAsync(()->{
            try(var wav=source.sound();var in=AudioSystem.getAudioInputStream(wav)){
                Clip clip=AudioSystem.getClip();clip.open(in);
                Minecraft.getInstance().execute(()->{
                    if(token!=serial){clip.close();return;}
                    audio=clip;applied=-1;
                });
            }catch(Exception ignored){ /* No audio device: keep the visual track playing. */ }
        });
    }
    private static double seconds(){return (System.nanoTime()-since)*1e-9;}
    private static final String[] NAMES={"차렷","손 흔들기","만세","경례","머리 위 하트","양팔 벌리기","한 팔 번쩍","앞으로 나란히","댑"};
    public static boolean choose(int key,int action){
        if(mode!=9||key<InputConstants.KEY_1||key>InputConstants.KEY_9||Minecraft.getInstance().gui.screen()!=null)return false;
        if(action==InputConstants.PRESS&&ClientPlayNetworking.canSend(Cue.ID))
            ClientPlayNetworking.send(new Cue(11+(key-InputConstants.KEY_1)));
        return true;
    }
    public static float tilt(){
        var mc=Minecraft.getInstance();
        if((mode!=20&&mode!=5)||mc.player==null||mc.level!=Whorl.room||!mc.player.isPassenger())return 0;
        double z=mc.player.getPosition(mc.getDeltaTracker().getGameTimeDeltaPartialTick(false)).z-Whorl.station.z;
        return (float)Math.toDegrees(Math.atan(.021*Math.max(0,z-18)));
    }
    static SanctuarySky.Pose camera(){
        var gate=Whorl.camera();if(gate!=null)return gate;
        var mc=Minecraft.getInstance();
        if(mc.player!=null && (mode==20&&seconds()<13 || mode==5&&seconds()<2.25)){
            int type=mode==5?view:perspective(mc);
            if(type==1)return null;
            double z=mc.player.getPosition(mc.getDeltaTracker().getGameTimeDeltaPartialTick(false)).z;
            boolean front=type==3;
            return new SanctuarySky.Pose(Whorl.station.x,Whorl.station.y+3.45+StarPlatform.height(z-Whorl.station.z),z+(front?3.15:-3.15),front?180:0,29+(front?1:-1)*tilt());
        }
        if((mode!=9&&!photo())||mc.player==null)return null;
        double a=mc.player.getX(),b=a,y=mc.player.getY(),z=mc.player.getZ();
        if(mode==3||groupView())for(int id:poses.keySet()){
            var e=mc.level.getEntity(id);if(e==null)continue;
            a=Math.min(a,e.getX());b=Math.max(b,e.getX());
            z=Math.min(z,e.getZ());
            y=Math.min(y,e.getY());
        }
        if(groupView() && a>=-3 && b<=3 && z>=7 && z<11)
            return new SanctuarySky.Pose(0,172.35,.75,0,-11);
        if(mode==3 && a>=-3 && b<=3 && z>=7 && z<11)
            return new SanctuarySky.Pose(0,172.5,1,0,-15);
        if(groupView()){
            double d=Math.max(3.5,(b-a+1.8)*.86);
            return new SanctuarySky.Pose((a+b)/2,y+1.53,z-d,0,3);
        }
        double d=mode==9?3.4:Math.max(3.35,(b-a)*.72);
        return new SanctuarySky.Pose((a+b)/2,y+1.53,z-d,0,mode==9?9:8);
    }
    static boolean photo(){return mode==3&&seconds()<8;}
    static boolean returning(){return mode==2&&seconds()<23.5;}
    private static float applied=-1;
    static void adjustVolume(){
        if((mode!=1 && mode!=FINALE) || audio==null)return;
        double t=seconds()-(mode==FINALE?0:.5);
        if(t<0 || t>=(mode==FINALE?FinaleStream.SECONDS:60))return;
        float volume=CutsceneVolume.effective();
        if(volume==applied)return;
        applied=volume;
        if(volume<=0){audio.stop();return;}
        if(audio.isControlSupported(FloatControl.Type.MASTER_GAIN)){
            var gain=(FloatControl)audio.getControl(FloatControl.Type.MASTER_GAIN);
            gain.setValue(Math.clamp((float)(20*Math.log10(volume)),gain.getMinimum(),gain.getMaximum()));
        }else if(mode!=FINALE)return;
        if(!audio.isRunning()){
            audio.setMicrosecondPosition((long)(t*1e6));audio.start();
        }
    }
    private static void film(GuiGraphicsExtractor g,double t){
        int w=g.guiWidth(),h=g.guiHeight(),n=Math.clamp((int)(t*20),0,1199);
        if(pending!=null&&pending.isDone()){
            var frame=pending.join();pending=null;
            if(frame==null)missing=true;
            else {
                if(texture==null){
                    texture=new DynamicTexture("local memory",960,540,false);
                    Minecraft.getInstance().getTextureManager().register(ID,texture);
                }
                texture.getPixels().getPixelBytes().order(java.nio.ByteOrder.LITTLE_ENDIAN).asIntBuffer().put(frame);
                texture.upload();
            }
        }
        if(!missing&&pending==null&&n!=requested){
            requested=n;
            var source=movie;
            pending=CompletableFuture.supplyAsync(()->{
                try{return source.decode(n);}catch(Exception e){return null;}
            });
        }
        if(t>=0 && audio!=null && t<60)adjustVolume();
        g.fill(0,0,w,h,(int)(255*Math.clamp(1+t*2,0,1))<<24);
        if(t<0)return;
        if(texture!=null)ReunionFilm.memory(g,texture.getTextureView(),t);
        if(missing){
            var mc=Minecraft.getInstance();
            String text="2026. 01. 01   ·   회상 영상 파일 확인 필요";
            g.text(mc.font,text,(w-mc.font.width(text))/2,h/2,0xfff6d498,true);
        }
        g.fill(0,0,w,h,(int)(255*Math.clamp(Math.max(1-t*2,(t-59.4)*2),0,1))<<24);
    }
    static boolean hud(GuiGraphicsExtractor g){
        if(Whorl.overlay(g))return true;
        double t=seconds();
        if(mode==0)return false;
        if(mode==20&&t<10)return true;
        if(mode==5 && t<24){
            CloudPass.draw(g,0);
            return true;
        }
        if(mode==FINALE && t<FinaleStream.SECONDS){drawFinale(g,t);return true;}
        if(mode==1&&t<65){film(g,t-.5);return true;}
        if(returning()){
            double tick=returnTime();
            if(tick>=44&&tick<=343)GardenDial.date(g,forwardTick());
            double fade=Math.max(1-tick/10,(tick-456)/14);
            if(fade>0)g.fill(0,0,g.guiWidth(),g.guiHeight(),(int)(255*Math.clamp(fade,0,1))<<24);
            return true;
        }
        if(mode==9){
            var mc=Minecraft.getInstance();
            if(groupView())group.guides(g);
            int selected=mc.player==null?0:poses.getOrDefault(mc.player.getId(),0);
            int x=g.guiWidth()/2,y=g.guiHeight()-36;
            String hint=NAMES[selected]+"   ·   쉬프트로 고정 해제";
            g.fill(x-103,y-19,x+103,y+20,0xc51a1311);
            g.text(mc.font,hint,x-mc.font.width(hint)/2,y-13,0xffffdfa1,true);
            for(int i=0;i<9;i++){
                int left=x+(i-4)*22;
                g.fill(left-9,y,left+9,y+16,i==selected?0xfffcd371:0x99483529);
                g.text(mc.font,""+(i+1),left-3,y+4,i==selected?0xff251c18:0xfffff0c7,false);
            }
            return true;
        }
        if(photo()){
            var mc=Minecraft.getInstance();
            int w=g.guiWidth(),h=g.guiHeight();
            if(t<2.75){
                int ink=0xffffefd5;
                for(int x:new int[]{10,w-10})for(int y:new int[]{10,h-10}){
                    int dx=x==10?1:-1,dy=y==10?1:-1;
                    g.fill(x,y,x+dx*18,y+dy*2,ink);g.fill(x,y,x+dx*2,y+dy*18,ink);
                }
                // Composition guides clear before the clean capture frame.
                if(t<2.3){
                    int alpha=(int)(60*Math.clamp((2.3-t)/.45,0,1));
                    int grid=(alpha<<24)|0xffefd5;
                    for(int i=1;i<=2;i++){
                        int x=w*i/3,y=h*i/3;
                        g.fill(x,11,x+1,h-11,grid);
                        g.fill(11,y,w-11,y+1,grid);
                    }
                }
                String count=Integer.toString(3-(int)t);
                g.pose().pushMatrix();
                g.pose().translate(w*.5f,h*.15f);
                float scale=2.4f+(float)(.65*(1-t%1));
                g.pose().scale(scale,scale);
                g.text(mc.font,count,-mc.font.width(count)/2,0,ink,true);
                g.pose().popMatrix();
            }else if(t>=3&&!snapped){
                snapped=true;
                int token=serial;
                var target=mc.gameRenderer.mainRenderTarget();
                Screenshot.grab(mc.gameDirectory,"Juru-"+System.currentTimeMillis()+".png",target,1,msg->{});
                Screenshot.takeScreenshot(target,img->mc.execute(()->{
                    if(token!=serial||mode!=3){img.close();return;}
                    texture=new DynamicTexture(()->"Festival photo",img);
                    mc.getTextureManager().register(ID,texture);
                }));
            }
            if(t>=3){
                double u=Math.clamp((t-3.15)/.65,0,1);
                double ease=1-Math.pow(1-u,3);
                if(texture!=null){
                    var pixels=texture.getPixels();
                    g.fill(0,0,w,h,0xff13101b);
                    int a=(int)(w*(1-.16*ease)),b=(int)(h*(1-.16*ease));
                    int left=(w-a)/2,top=(h-b)/2-5;
                    g.fill(left-5,top-5,left+a+5,top+b+18,0xfffffaec);
                    g.blit(RenderPipelines.GUI_TEXTURED,ID,left,top,0f,0f,a,b,pixels.getWidth(),pixels.getHeight(),pixels.getWidth(),pixels.getHeight());
                    String label="주루마블   ·   2027. 01. 01";
                    g.text(mc.font,label,(w-mc.font.width(label))/2,top+b+5,0xff382c20,false);
                }
                // A short flash, then two shutter curtains reveal the print.
                double dt=t-3;
                if(dt<.14)g.fill(0,0,w,h,((int)(255*(1-dt/.14))<<24)|0xfff8ec);
                if(dt>=.06 && dt<.43){
                    double a=Math.clamp(Math.min((dt-.06)/.09,(.43-dt)/.25),0,1);
                    int curtain=(int)Math.ceil(h*.5*a*a*(3-2*a));
                    g.fill(0,0,w,curtain,0xff100e16);
                    g.fill(0,h-curtain,w,h,0xff100e16);
                }
            }
            return true;
        }
        if(mode==4&&t<1){g.fill(0,0,g.guiWidth(),g.guiHeight(),(int)(255*(1-t))<<24);return true;}
        start(0);return false;
    }
}
