package kr.jurumarble.ui;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;

/** Keep the previous music preference until the user chooses a separate level. */
public final class CutsceneVolume {
    private static final Path FILE=FabricLoader.getInstance().getConfigDir().resolve("juru-cutscene-volume.txt");
    private static int selected=read();
    private static int read(){
        try{
            int n=Integer.parseInt(Files.readString(FILE).trim());
            if(n>=0 && n<=100)return n;
        }catch(IOException | NumberFormatException ignored){}
        return -1;
    }
    private static double level(){
        return selected<0?Minecraft.getInstance().options.getSoundSourceVolume(SoundSource.MUSIC):selected/100.;
    }
    static float effective(){
        return (float)(Minecraft.getInstance().options.getSoundSourceVolume(SoundSource.MASTER)*level());
    }
    public static AbstractSliderButton slider(){
        return new AbstractSliderButton(0,0,310,20,Component.empty(),level()){
            {updateMessage();}
            protected void updateMessage(){
                setMessage(Component.literal("컷씬 음량  "+Math.round(value*100)+"%"+(selected<0?" (음악과 동일)":"")));
            }
            protected void applyValue(){
                int next=(int)Math.round(value*100);
                if(next==selected)return;
                selected=next;
                MemoryScene.adjustVolume();
                try{Files.writeString(FILE,Integer.toString(next));}
                catch(IOException ex){org.slf4j.LoggerFactory.getLogger("jurumarble_ui").warn("컷씬 음량 저장 실패",ex);}
            }
        };
    }
}
