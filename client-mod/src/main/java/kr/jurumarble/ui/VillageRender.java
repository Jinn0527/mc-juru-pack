package kr.jurumarble.ui;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

/** Photon 1.4 in the hide-and-seek village directly below the main board. */
public final class VillageRender {
    private VillageRender() {}
    private static boolean enabled = true;
    private static volatile boolean active, indoor;
    private static VillageTrial trial;
    private static boolean pending;
    private static Vec3 origin;
    private static float pitch, yaw;

    static void init() {
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            pending = active = indoor = false;
            trial = null;
        });
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registry) ->
            dispatcher.register(literal("jurufps")
                .executes(c -> report(status()))
                .then(literal("test").executes(c -> compare()))
                .then(literal("on").executes(c -> toggle(true)))
                .then(literal("off").executes(c -> toggle(false)))));
    }

    // HideSeekManager uses inclusive block coordinates. The board starts at Y=95.
    static boolean inside(double x, double y, double z) {
        return x >= 1998 && x < 2079 && y >= 56 && y < 95 && z >= -457 && z < -376;
    }

    private static final class Iris {
        static final MethodHandle NAME = lookup();
        private static MethodHandle lookup() {
            try {
                return MethodHandles.publicLookup().findStatic(Class.forName("net.irisshaders.iris.Iris"),
                    "getCurrentPackName", MethodType.methodType(String.class));
            } catch (ReflectiveOperationException | LinkageError ignored) { return null; }
        }
        static boolean photon() {
            if (NAME == null) return false;
            try {
                String name = (String) NAME.invokeExact();
                return "photon_v1.4.zip".equals(name) || "photon_v1.4_juru.zip".equals(name);
            } catch (Throwable ignored) { return false; }
        }
    }

    private static boolean eligible(Minecraft mc, Camera camera) {
        if (mc.player == null || mc.level == null || mc.level.dimension() != Level.OVERWORLD) return false;
        Vec3 pos = camera.position();
        return inside(pos.x, pos.y, pos.z) && mc.getConnection() != null
            && ClientPlayNetworking.canSend(JuruUi.Msg.TYPE) && Iris.photon();
    }

    public static void frame() {
        Minecraft mc = Minecraft.getInstance();
        Camera camera = mc.gameRenderer.mainCamera();
        boolean here = (enabled || pending || trial != null) && eligible(mc, camera);
        if (pending && (!here || !(mc.gui.screen() instanceof ChatScreen))) {
            pending = false;
            if (here) {
                origin = camera.position();
                pitch = camera.xRot();
                yaw = camera.yRot();
                trial = new VillageTrial(System.nanoTime());
            }
        }
        if (trial != null) {
            if (!here || mc.gui.screen() != null || !mc.isWindowActive()
                || camera.position().distanceToSqr(origin) > 0.25
                || Math.abs(camera.xRot() - pitch) > 2 || Math.abs(Mth.wrapDegrees(camera.yRot() - yaw)) > 2) {
                trial = null;
                report("측정 중단 · 같은 자리에서 시점을 고정하고 다시 시도해 주세요.");
            } else {
                String result = trial.sample(System.nanoTime());
                if (result != null) {
                    trial = null;
                    report(result);
                }
            }
        }
        active = here && (trial == null ? enabled : trial.optimized());
        // Reuse the existing Photon cloud and volumetric fog bypass only under
        // the sealed roof. Keep underwater fog, Space.far and other shaders intact.
        indoor = active && camera.getFluidInCamera() == FogType.NONE
            && mc.level.getBrightness(LightLayer.SKY, camera.blockPosition()) == 0;
    }

    public static boolean indoor() { return indoor; }
    public static float shadowRange(float original) { return active ? Math.min(original, 64f) : original; }

    private static int compare() {
        Minecraft mc = Minecraft.getInstance();
        Camera camera = mc.gameRenderer.mainCamera();
        if (!eligible(mc, camera)) return report("주루마블 마을 안에서 Photon 1.4를 켜 주세요.");
        trial = null;
        pending = true;
        return report("채팅을 닫고 20초간 시점을 고정하세요. 기본 10초 후 최적화 10초를 측정합니다.");
    }

    private static int toggle(boolean value) {
        enabled = value;
        pending = false;
        trial = null;
        return report(value ? "마을 자동 최적화 켜짐" : "마을 자동 최적화 꺼짐");
    }

    private static String status() {
        if (trial != null) return trial.optimized() ? "최적화 측정 중" : "기본 측정 중";
        if (!enabled) return "마을 최적화 꺼짐 · /jurufps on";
        if (!active) return "대기 중 · 주루마블 마을과 Photon 1.4에서 작동합니다.";
        return "마을 최적화 중 · 그림자 최대 64칸" + (indoor ? " · 실내 모드" : "") + " · /jurufps test";
    }

    private static int report(String text) {
        var player = Minecraft.getInstance().player;
        if (player != null) player.sendSystemMessage(Component.literal("[주루마블] " + text));
        return 1;
    }
}
