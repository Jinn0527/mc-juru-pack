package kr.jurumarble.ui;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Frame intervals at the same extraction boundary. Every mode visits each position once. */
public final class GlassMeter {
    private static final int[] ORDER = {0,1,2, 1,2,0, 2,0,1};
    private static final List<List<Long>> samples = List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
    private static int base;
    private static int index = -1, previous, warm;
    private static long started, last;
    private static Object level;

    public static boolean running() { return index >= 0; }
    public static void start() {
        var mc = Minecraft.getInstance();
        if (running() || mc.level == null) return;
        level = mc.level;
        previous = GlassHud.mode;
        samples.forEach(List::clear);
        index = 0;
        next();
        mc.gui.hud.setOverlayMessage(Component.literal("프레임 비교 시작 · 약 45초 동안 같은 곳을 바라보세요"), false);
    }
    private static void next() {
        GlassHud.mode(ORDER[index]);
        base = samples.get(ORDER[index]).size();
        started = System.nanoTime();
        warm = 0;
        last = 0;
    }
    private static void stop() {
        GlassHud.mode(previous);
        index = -1;
        level = null;
    }
    public static void frame() {
        ChatGlass.beginFrame();
        if (!running()) return;
        var mc = Minecraft.getInstance();
        if (mc.level != level || mc.player == null) { stop(); return; }
        long now = System.nanoTime();
        if (last == 0) {
            if (++warm >= 3 && now-started >= 900_000_000L) last = started = now;
            return;
        }
        int id = ORDER[index];
        var data = samples.get(id);
        data.add(now-last);
        last = now;
        if (now-started < 4_000_000_000L) return;
        int frames = data.size() - base;
        System.out.printf(Locale.ROOT,"JURU_SAMPLE %d %d %d %d%n",index,id,frames,now-started);
        if (++index < ORDER.length) { next(); return; }
        stop();
        var msg = new StringBuilder("[HUD] ");
        for (int i=0;i<3;i++) {
            var list = samples.get(i);
            list.sort(null);
            long sum = list.stream().mapToLong(Long::longValue).sum();
            double fps = list.size()*1e9/sum;
            double p95 = list.get((int)Math.ceil(list.size()*.95)-1)/1e6;
            System.out.printf(Locale.ROOT,"JURU_RESULT %d %d %d %.3f %.3f%n",i,list.size(),sum,fps,p95);
            msg.append(String.format(Locale.ROOT,"%s %.1f FPS (p95 %.1f ms)  ",GlassHud.NAMES[i],fps,p95));
        }
        mc.gui.hud.getChat().addClientSystemMessage(Component.literal(msg.toString()));
    }
}
