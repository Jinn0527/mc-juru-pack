package kr.jurumarble.ui;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/** Only explicitly scripted sounds follow the camera and the cutscene slider. */
public class SceneSound extends AbstractTickableSoundInstance {
    public SceneSound(Identifier key,float gain,float speed){
        super(SoundEvent.createVariableRangeEvent(key),SoundSource.MASTER,RandomSource.create());
        relative=true;
        attenuation=Attenuation.NONE;
        volume=gain;
        pitch=speed;
    }

    @Override public float getVolume(){return CutsceneVolume.scale(super.getVolume());}
    @Override public boolean canStartSilent(){return true;}
    @Override public void tick(){} // The engine reads getVolume every tick until the sample ends.

    public static void play(Identifier key,float gain,float speed){
        Minecraft.getInstance().getSoundManager().play(new SceneSound(key,gain,speed));
    }

    private record Cue(float gain,float speed,String key) implements CustomPacketPayload {
        static final Type<Cue> ID=new Type<>(Identifier.parse("juru:scene_sfx"));
        public Type<Cue> type(){return ID;}
        void write(FriendlyByteBuf b){b.writeFloat(gain).writeFloat(speed).writeUtf(key,192);}
        static Cue read(FriendlyByteBuf b){return new Cue(b.readFloat(),b.readFloat(),b.readUtf(192));}
    }

    static void init(){
        PayloadTypeRegistry.clientboundPlay().register(Cue.ID,CustomPacketPayload.codec(Cue::write,Cue::read));
        ClientPlayNetworking.registerGlobalReceiver(Cue.ID,(cue,ctx)->{
            if(!(cue.gain>0 && cue.gain<=16 && cue.speed>0 && cue.speed<=4))return;
            var id=Identifier.tryParse(cue.key);
            if(id!=null)play(id,cue.gain,cue.speed);
        });
    }
}
