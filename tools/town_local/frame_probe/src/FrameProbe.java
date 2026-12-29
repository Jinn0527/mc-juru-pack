package kr.juru.frameprobe;

import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.loader.api.FabricLoader;
import net.irisshaders.iris.Iris;
import net.irisshaders.iris.api.v0.IrisApi;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public final class FrameProbe {
    private static final String PREFIX = "juru.frameProbe.";
    private static final int WARMUP = Math.clamp(Integer.getInteger(PREFIX + "warmup", 5), 0, 120);
    private static final int SECONDS = Math.clamp(Integer.getInteger(PREFIX + "seconds", 30), 1, 120);
    private static boolean auto = Boolean.getBoolean(PREFIX + "auto");
    private static final boolean ALLOW_UNFOCUSED = Boolean.getBoolean(PREFIX + "allowUnfocused");
    private static final boolean DIAGNOSTICS = Boolean.parseBoolean(System.getProperty(PREFIX + "diagnostics", "true"));
    private static final boolean CPU = Boolean.parseBoolean(System.getProperty(PREFIX + "cpu", "true"));
    private static volatile Diagnostics server;
    private static FrameProbe run;

    private final Object level;
    private final int width, height;
    private final String settings;
    private final Intervals intervals;
    private final Diagnostics diagnostics;

    private FrameProbe(Minecraft mc) {
        level = mc.level;
        width = mc.getWindow().getWidth();
        height = mc.getWindow().getHeight();
        settings = metadata(mc);
        diagnostics = DIAGNOSTICS ? new Diagnostics(Diagnostics.jvm(CPU)) : null;
        intervals = new Intervals(System.nanoTime(), WARMUP, SECONDS, diagnostics);
    }

    public static long clientStart() {
        return run != null && run.diagnostics != null && run.intervals.measuring() ? System.nanoTime() : 0;
    }

    public static void clientEnd(long start) {
        if (start != 0 && run != null && run.diagnostics != null && run.intervals.measuring())
            run.diagnostics.clientTick(System.nanoTime() - start);
    }

    public static long serverStart() {
        return server == null ? 0 : System.nanoTime();
    }

    public static void serverEnd(long start) {
        var target = server;
        if (start != 0 && target != null) target.serverTick(System.nanoTime() - start);
    }

    private static String shader() {
        if (!FabricLoader.getInstance().isModLoaded("iris")) return "no Iris";
        try {
            if (!IrisApi.getInstance().isShaderPackInUse()) return "off";
            // Iris API v0 reports active state but has no name accessor.
            String pack = Iris.getCurrentPackName().replace('\\', '/');
            return pack.substring(pack.lastIndexOf('/') + 1).replaceAll("\\p{Cntrl}", "");
        } catch (RuntimeException | LinkageError incompatibleIris) {
            return "unknown";
        }
    }

    private static String metadata(Minecraft mc) {
        var device = RenderSystem.getDevice().getDeviceInfo();
        var size = mc.getWindow().queryFramebufferSize();
        return "source=Minecraft.renderFrame TAIL\nrenderer=" + device.name() + "\nbackend=" + device.backendName()
                + "\nshader=" + shader() + "\nframebuffer=" + size.width() + "x" + size.height()
                + "\nrender_distance=" + mc.options.renderDistance().get()
                + "\neffective_render_distance=" + mc.options.getEffectiveRenderDistance()
                + "\nvsync=" + mc.options.enableVsync().get() + "\nfps_limit=" + mc.options.framerateLimit().get()
                + "\nmode=" + (mc.hasSingleplayerServer() ? "integrated" : "remote")
                + "\nwarmup_s=" + WARMUP + "\nallow_unfocused=" + ALLOW_UNFOCUSED + "\n";
    }

    private static boolean ready(Minecraft mc) {
        return mc.level != null && mc.player != null && mc.gui.screen() == null && mc.gui.overlay() == null
                && !mc.isPaused() && (ALLOW_UNFOCUSED || mc.isWindowActive());
    }

    private static void notify(Minecraft mc, String message) {
        if (mc.player != null) mc.gui.hud.getChat().addClientSystemMessage(Component.literal("[FrameProbe] " + message));
    }

    private static void cancel(Minecraft mc, String reason) {
        String phase = run == null ? "설정" : run.intervals.measuring() ? "측정" : "준비";
        server = null;
        run = null;
        System.out.println("[FrameProbe] cancelled " + phase + " · " + reason);
        notify(mc, phase + " 중 취소 · " + reason);
    }

    public static boolean toggle(Minecraft mc) {
        if (run != null) {
            cancel(mc, "Ctrl+F8");
        } else if (ready(mc)) {
            auto = false;
            try {
                run = new FrameProbe(mc);
                notify(mc, WARMUP + "초 준비 후 " + SECONDS + "초 측정 · Ctrl+F8 취소");
            } catch (RuntimeException | LinkageError error) {
                cancel(mc, "환경 확인 실패");
            }
        } else {
            return false;
        }
        return true;
    }

    public static void frame(Minecraft mc) {
        var active = run;
        if (active == null) {
            if (auto && ready(mc)) toggle(mc);
            return;
        }
        long now = System.nanoTime();
        if (!ready(mc) || active.level != mc.level || active.width != mc.getWindow().getWidth()
                || active.height != mc.getWindow().getHeight()) {
            cancel(mc, "화면 또는 월드 변경");
            return;
        }
        try {
            boolean wasMeasuring = active.intervals.measuring();
            boolean complete = active.intervals.sample(now, mc.isWindowActive());
            if (!wasMeasuring && active.intervals.measuring() && mc.hasSingleplayerServer())
                server = active.diagnostics;
            if (!complete) return;
            server = null;
            if (!active.settings.equals(metadata(mc))) {
                cancel(mc, "렌더링 설정 변경");
                return;
            }
            save(mc, active.intervals, active.settings);
            run = null;
        } catch (RuntimeException | LinkageError error) {
            cancel(mc, "측정 오류 " + error.getClass().getSimpleName());
        }
    }

    private static void save(Minecraft mc, Intervals samples, String settings) {
        var dir = mc.gameDirectory.toPath().resolve("frame-probe");
        var name = LocalDateTime.now().format(DateTimeFormatter.ofPattern("uuuuMMdd-HHmmss-SSS"));
        Thread.startVirtualThread(() -> {
            try {
                var result = samples.save(dir, name, settings);
                System.out.println("[FrameProbe] saved " + name + " " + result.display());
                mc.execute(() -> notify(mc, result.display() + " · frame-probe/" + name + ".csv"));
            } catch (IOException | RuntimeException error) {
                System.err.println("[FrameProbe] save failed " + error.getClass().getSimpleName());
                mc.execute(() -> notify(mc, "저장 실패 · frame-probe 폴더 확인"));
            }
        });
    }
}
