package kr.jurumarble.ui;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import org.lwjgl.system.MemoryUtil;
import java.util.ArrayList;
import java.util.List;

/** Server time drives the start. The PC's time zone and the game tick rate do not affect the film. */
final class MidnightShow {
    private static final Identifier VIDEO=Identifier.parse("jurumarble_ui:newyear_frame");
    private record Play(long run, int delayMs) implements CustomPacketPayload {
        static final Type<Play> ID=new Type<>(Identifier.parse("juru:ny2027"));
        public Type<Play> type(){return ID;}
        void write(FriendlyByteBuf b){b.writeLong(run).writeInt(delayMs);}
        static Play read(FriendlyByteBuf b){return new Play(b.readLong(),b.readInt());}
    }
    private record Cue(double time, SoundEvent sound,float pitch,float gain){}
    private static final Cue[] CUES={
        new Cue(0,SoundEvent.createVariableRangeEvent(Identifier.parse("jurumarble_ui:newyear_2027")),1f,1f),
        new Cue(21.16,SoundEvents.FIREWORK_ROCKET_LAUNCH,1.13f,.53f),
        new Cue(21.55,SoundEvents.FIREWORK_ROCKET_LARGE_BLAST,1f,.54f),
        new Cue(21.73,SoundEvents.FIREWORK_ROCKET_TWINKLE,1.02f,.37f),
        new Cue(22.07,SoundEvents.FIREWORK_ROCKET_BLAST,.94f,.39f),
        new Cue(22.30,SoundEvents.FIREWORK_ROCKET_TWINKLE_FAR,.90f,.32f)
    };
    private final List<SceneSound> audio=new ArrayList<>();
    private MidnightFrames frames;
    private DynamicTexture texture;
    private long run, scheduled, start;
    private int cue;

    static void init(){
        var show=new MidnightShow();
        PayloadTypeRegistry.clientboundPlay().register(Play.ID,CustomPacketPayload.codec(Play::write,Play::read));
        ClientPlayNetworking.registerGlobalReceiver(Play.ID,(msg,ctx)->show.arm(msg));
        HudElementRegistry.addLast(Play.ID.id(),(g,dt)->{
            if(show.frames!=null && Minecraft.getInstance().gui.screen()==null)show.draw(g);
        });
        // A player waiting in chat, inventory or the pause menu still sees the film.
        ScreenEvents.AFTER_INIT.register((client,screen,w,h)->ScreenEvents.afterExtract(screen)
            .register((s,g,x,y,dt)->{if(show.frames!=null)show.draw(g);}));
        ClientPlayConnectionEvents.DISCONNECT.register((h,mc)->{show.stop();show.run=0;});
    }
    private void arm(Play msg){
        if(msg.run==0 || msg.delayMs<0 || msg.delayMs>10000)return;
        long deadline=System.nanoTime()+msg.delayMs*1_000_000L;
        if(msg.run==run){
            // Keep the earliest arrival estimate. Never restart from a second sync packet.
            if(start==0 && frames!=null)scheduled=Math.min(scheduled,deadline);
            return;
        }
        stop();
        run=msg.run;
        scheduled=deadline;
        frames=new MidnightFrames(Minecraft.getInstance().gameDirectory.toPath().resolve("juru-media/newyear.jf"));
    }
    private void stop(){
        if(frames!=null)frames.close();
        frames=null;start=0;cue=0;
        var mc=Minecraft.getInstance();
        for(var s:audio)mc.getSoundManager().stop(s);
        audio.clear();
        if(texture!=null){mc.getTextureManager().release(VIDEO);texture=null;}
    }
    private void draw(GuiGraphicsExtractor g){
        var mc=Minecraft.getInstance();
        if(frames.failure!=null){
            org.slf4j.LoggerFactory.getLogger("jurumarble_ui").warn("새해 영상 로딩 실패",frames.failure);
            stop();
            if(mc.player!=null)mc.player.sendOverlayMessage(Component.literal("새해 영상 파일을 읽을 수 없어요. 런처에서 업데이트해 주세요."));
            return;
        }
        if(start==0){
            if(!frames.primed())return;
            if(texture==null){
                texture=new DynamicTexture("Juru Midnight",MidnightFrames.W,MidnightFrames.H,false);
                mc.getTextureManager().register(VIDEO,texture);
            }
            long now=System.nanoTime();
            if(now<scheduled)return;
            start=now;
        }
        double t=(System.nanoTime()-start)/1.e9;
        if(t>=29||texture.getPixels()==null){stop();return;}
        try(var f=frames.next((int)(t*MidnightFrames.FPS))){
            if(f!=null){
                MemoryUtil.memCopy(MemoryUtil.memAddress(f.pixels()),texture.getPixels().getPointer(),MidnightFrames.W*MidnightFrames.H*4L);
                texture.upload();
            }
        }
        while(cue<CUES.length&&t>=CUES[cue].time){
            var a=CUES[cue++];
            if(a.time>0&&t-a.time>.42)continue;
            var sound=new SceneSound(a.sound.location(),a.gain,a.pitch);
            mc.getSoundManager().play(sound);
            audio.add(sound);
        }
        int w=g.guiWidth(),h=g.guiHeight(),vh=Math.min(h,w/2),vw=vh*2;
        g.fill(0,0,w,h,0xff000000);
        g.blit(RenderPipelines.GUI_TEXTURED,VIDEO,(w-vw)/2,(h-vh)/2,0f,0f,vw,vh,
            MidnightFrames.W,MidnightFrames.H,MidnightFrames.W,MidnightFrames.H);
    }
}
