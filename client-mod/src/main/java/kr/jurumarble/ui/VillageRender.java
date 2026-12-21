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
    // The 64-block experiment performed worse on the user's machine. Opt-in only.
    private static boolean enabled;
    private static volatile boolean active, indoor;
    private static VillageTrial trial;
    private enum Request { COMPARE, PROFILE }
    private static Request pending;
    private static int playerCount;
    private static Vec3 origin;
    private static float pitch, yaw;

    static void init() {
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            active = indoor = enabled = false;
            stopMeasurement();
        });
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registry) ->
            dispatcher.register(literal("jurufps")
                .executes(c -> report(status()))
                .then(literal("test").executes(c -> request(Request.COMPARE)))
                .then(literal("profile").executes(c -> request(Request.PROFILE)))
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

    private static boolean connected(Minecraft mc) {
        return mc.player != null && mc.level != null && mc.level.dimension() == Level.OVERWORLD
            && mc.getConnection() != null && ClientPlayNetworking.canSend(JuruUi.Msg.TYPE) && Iris.photon();
    }

    private static boolean inVillage(Camera camera) {
        Vec3 p = camera.position();
        return inside(p.x, p.y, p.z);
    }

    public static void frame() {
        if (!enabled && pending == null && trial == null && !VillageProfile.running()) return;
        Minecraft mc = Minecraft.getInstance();
        Camera camera = mc.gameRenderer.mainCamera();
        boolean village = inVillage(camera);
        boolean connected = (village || pending != null || VillageProfile.running()) && connected(mc);
        if (pending != null && !(mc.gui.screen() instanceof ChatScreen)) {
            if (!connected || (pending == Request.COMPARE && !village)) {
                stopMeasurement();
            } else {
                origin = camera.position();
                pitch = camera.xRot();
                yaw = camera.yRot();
                playerCount = mc.getConnection().getOnlinePlayers().size();
                if (pending == Request.PROFILE) VillageProfile.start();
                else trial = new VillageTrial(System.nanoTime());
                pending = null;
            }
        }
        if (trial != null || VillageProfile.running()) {
            String result;
            if (!connected || (trial != null && !village) || mc.gui.screen() != null || !mc.isWindowActive()
                || camera.position().distanceToSqr(origin) > 0.25 || Math.abs(camera.xRot() - pitch) > 2
                || Math.abs(Mth.wrapDegrees(camera.yRot() - yaw)) > 2) {
                result = "측정 중단 · 같은 자리에서 시점을 고정하고 다시 시도해 주세요.";
            } else if (mc.getConnection().getOnlinePlayers().size() != playerCount) {
                result = "측정 중단 · 접속 인원이 바뀌었어요.";
            } else {
                long now = System.nanoTime();
                result = trial != null ? trial.sample(now) : VillageProfile.frame(now);
            }
            if (result != null) {
                stopMeasurement();
                report(result);
            }
        }
        active = connected && village && (trial == null ? enabled : trial.optimized());
        // Reuse the existing Photon cloud and volumetric fog bypass only under
        // the sealed roof. Keep underwater fog, Space.far and other shaders intact.
        indoor = active && camera.getFluidInCamera() == FogType.NONE
            && mc.level.getBrightness(LightLayer.SKY, camera.blockPosition()) == 0;
    }

    public static boolean indoor() { return indoor; }
    public static float shadowRange(float original) { return active ? Math.min(original, 64f) : original; }

    private static void stopMeasurement() {
        pending = null;
        trial = null;
        VillageProfile.stop();
        active = indoor = false;
    }

    private static int request(Request request) {
        Minecraft mc = Minecraft.getInstance();
        if (!connected(mc)) return report("주루마블에서 Photon 1.4를 켜 주세요.");
        if (request == Request.COMPARE && !inVillage(mc.gameRenderer.mainCamera()))
            return report("거리 제한 비교는 마을에서만 가능해요. 성능 측정은 /jurufps profile");
        stopMeasurement();
        pending = request;
        return report(request == Request.PROFILE
            ? "채팅을 닫고 12초간 시점을 고정하세요. 현재 화질로 렌더링 시간을 측정합니다."
            : "채팅을 닫고 20초간 시점을 고정하세요. 기본 10초 후 이전 거리 제한 10초를 측정합니다.");
    }

    private static int toggle(boolean value) {
        enabled = value;
        stopMeasurement();
        return report(value ? "이전 마을 거리 제한 켜짐" : "이전 마을 거리 제한 꺼짐 · 측정 종료");
    }

    private static String status() {
        if (VillageProfile.running()) return "렌더링 시간 측정 중";
        if (trial != null) return trial.optimized() ? "거리 제한 측정 중" : "기본 측정 중";
        return "이전 거리 제한 " + (active ? "작동 중" : enabled ? "대기" : "꺼짐")
            + " · 화질을 유지하고 측정하려면 /jurufps profile";
    }

    private static int report(String text) {
        var player = Minecraft.getInstance().player;
        if (player != null) player.sendSystemMessage(Component.literal("[주루마블] " + text));
        return 1;
    }
}
