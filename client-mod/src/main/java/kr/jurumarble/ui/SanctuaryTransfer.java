package kr.jurumarble.ui;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.resources.Identifier;

/** One loading screen per theater transfer. Never interfere with loading or its tick. */
public final class SanctuaryTransfer {
    private static long deadline, reveal;
    private static boolean returning;
    private static LevelLoadingScreen covered;

    static void begin(boolean exit) {
        reset();
        returning=exit;
        deadline=System.nanoTime()+(exit?3_000_000_000L:25_000_000_000L);
    }

    // A fast client may finish the transfer without rendering a single loading frame.
    static void boarded() {
        if(!returning && covered==null)reset();
    }

    static void reset() {
        deadline=reveal=0;
        returning=false;
        covered=null;
    }

    public static boolean cover(LevelLoadingScreen screen) {
        if(deadline==0 || System.nanoTime()>=deadline)return false;
        if(covered==null) {
            covered=screen;
            deadline=System.nanoTime()+25_000_000_000L;
        }
        return covered==screen;
    }

    static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(mc->{
            if(deadline==0)return;
            if(System.nanoTime()>=deadline){reset();return;}
            if(mc.gui.screen() instanceof LevelLoadingScreen loading && covered==null)cover(loading);
            if(covered!=null && mc.gui.screen()!=covered) {
                boolean exit=returning;
                reset();
                // Entry already fades in with the train's first rendered frames.
                if(exit && mc.level!=null)reveal=System.nanoTime();
            }
        });
        HudElementRegistry.addLast(Identifier.parse("jurumarble:sanctuary_return"),(g,dt)->{
            if(reveal==0)return;
            float t=Math.clamp((System.nanoTime()-reveal)/650_000_000f,0f,1f);
            if(t>=1){reveal=0;return;}
            g.fill(0,0,g.guiWidth(),g.guiHeight(),Math.round(255*(1-t*t*(3-2*t)))<<24);
        });
    }
}
