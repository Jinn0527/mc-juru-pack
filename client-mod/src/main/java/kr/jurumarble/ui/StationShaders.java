package kr.jurumarble.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import java.util.Optional;

/** Iris is optional. Only the rider who has actually landed starts a countdown. */
final class StationShaders {
    private static final long DELAY=3_000_000_000L;
    private static long since;
    private static boolean waiting;

    static boolean pending(){return waiting;}
    static void cancel(){waiting=false;}

    static void landed(long now){
        if(waiting)return;
        try{
            if(enabled())return;
            if(!hasPack()){
                notice("선택된 셰이더팩이 없습니다. 영상 설정에서 선택해 주세요.");
                return;
            }
            notice("3초 뒤 셰이더가 켜집니다.");
            since=now;
            waiting=true;
        }catch(ClassNotFoundException absent){
            // No Iris installed. Leave vanilla rendering intact.
        }catch(ReflectiveOperationException | LinkageError | RuntimeException error){
            failed(error);
        }
    }

    static void tick(boolean atStation,long now){
        if(!atStation){cancel();return;}
        if(!waiting || now-since<DELAY)return;
        cancel();
        try{
            if(enabled() || !hasPack())return;
            configType().getMethod("setShadersEnabledAndApply",boolean.class).invoke(config(),true);
            if(!(boolean)apiType().getMethod("isShaderPackInUse").invoke(api()))
                notice("셰이더를 켜지 못했습니다. 셰이더팩을 확인해 주세요.");
        }catch(ReflectiveOperationException | LinkageError | RuntimeException error){
            failed(error);
        }
    }

    private static Class<?> apiType() throws ClassNotFoundException{
        return Class.forName("net.irisshaders.iris.api.v0.IrisApi");
    }
    private static Class<?> configType() throws ClassNotFoundException{
        return Class.forName("net.irisshaders.iris.api.v0.IrisApiConfig");
    }
    private static Object api() throws ReflectiveOperationException{
        return apiType().getMethod("getInstance").invoke(null);
    }
    private static Object config() throws ReflectiveOperationException{
        return apiType().getMethod("getConfig").invoke(api());
    }
    private static boolean enabled() throws ReflectiveOperationException{
        return (boolean)configType().getMethod("areShadersEnabled").invoke(config());
    }
    private static boolean hasPack() throws ReflectiveOperationException{
        var config=Class.forName("net.irisshaders.iris.Iris").getMethod("getIrisConfig").invoke(null);
        return ((Optional<?>)config.getClass().getMethod("getShaderPackName").invoke(config)).isPresent();
    }
    private static void notice(String text){
        Minecraft.getInstance().gui.hud.setOverlayMessage(Component.literal(text),false);
    }
    private static void failed(Throwable error){
        org.slf4j.LoggerFactory.getLogger("jurumarble_ui").warn("승강장 셰이더 전환 실패",error);
        notice("셰이더 설정을 확인해 주세요.");
    }
}
