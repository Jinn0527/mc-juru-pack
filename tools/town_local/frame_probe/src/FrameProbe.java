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
    private static FrameProbe run;

    private final Object level;
    private final int width, height;
    private final String settings;
    private final Intervals intervals;

    private FrameProbe(Minecraft mc) {
        level = mc.level;
        width = mc.getWindow().getWidth();
        height = mc.getWindow().getHeight();
        settings = metadata(mc);
        intervals = new Intervals(System.nanoTime(), WARMUP, SECONDS);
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
        run = null;
        notify(mc, "측정 취소 · " + reason);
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
            if (!active.intervals.sample(now)) return;
            run = null;
            if (!active.settings.equals(metadata(mc))) {
                cancel(mc, "렌더링 설정 변경");
                return;
            }
            save(mc, active.intervals, active.settings);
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
