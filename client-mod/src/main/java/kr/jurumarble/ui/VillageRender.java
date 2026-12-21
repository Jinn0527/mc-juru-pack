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
import net.minecraft.world.phys.Vec3;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

/** Photon 1.4 in the hide-and-seek village directly below the main board. */
public final class VillageRender {
    private VillageRender() {}
    private static boolean enabled = true, active;
    private static int trialFrames;
    private static long trialReused, trialMain, trialShadow;
    private static VillageTrial trial;
    private enum Request { COMPARE, PROFILE }
    private static Request pending;
    private static int playerCount;
    private static Vec3 origin;
    private static float pitch, yaw;

    static void init() {
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            enabled = true;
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
                else {
                    trialFrames = 0;
                    trialReused = trialMain = trialShadow = 0;
                    trial = new VillageTrial(System.nanoTime());
                }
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
                if (trial != null && trial.optimized()) {
                    trialFrames++;
                    trialReused += VillageDisplays.reused;
                    trialMain += VillageDisplays.mainCulled;
                    trialShadow += VillageDisplays.shadowCulled;
                }
                result = trial != null ? trial.sample(now) : VillageProfile.frame(now);
                if (trial != null && trial.completed()) {
                    enabled = trial.faster();
                    result += "\n프레임당 준비 재사용 " + trialReused / trialFrames
                        + " · 화면 밖 " + trialMain / trialFrames + " · 그림자 밖 " + trialShadow / trialFrames
                        + " · 자동 " + (enabled ? "켜짐" : "꺼짐");
                }
            }
            if (result != null) {
                stopMeasurement();
                report(result);
            }
        }
        boolean apply = connected && village && !SanctuarySky.active()
            && (trial == null ? enabled : trial.optimized());
        if (apply) VillageDisplays.begin(mc);
        else if (active) VillageDisplays.reset();
        active = apply;
    }

    private static void stopMeasurement() {
        pending = null;
        trial = null;
        VillageProfile.stop();
        active = false;
        VillageDisplays.reset();
    }

    private static int request(Request request) {
        Minecraft mc = Minecraft.getInstance();
        if (!connected(mc)) return report("주루마블에서 Photon 1.4를 켜 주세요.");
        if (request == Request.COMPARE && !inVillage(mc.gameRenderer.mainCamera()))
            return report("최적화 비교는 마을에서만 가능해요. 성능 측정은 /jurufps profile");
        stopMeasurement();
        pending = request;
        return report(request == Request.PROFILE
            ? "채팅을 닫고 12초간 시점을 고정하세요. 현재 화질로 렌더링 시간을 측정합니다."
            : "채팅을 닫고 24초간 시점을 고정하세요. 두 차례 비교 후 개선이 확인될 때만 켭니다.");
    }

    private static int toggle(boolean value) {
        enabled = value;
        stopMeasurement();
        return report(value ? "마을 장식 최적화 켜짐" : "마을 장식 최적화 꺼짐 · 측정 종료");
    }

    private static String status() {
        if (VillageProfile.running()) return "렌더링 시간 측정 중";
        if (trial != null) return trial.optimized() ? "최적화 측정 중" : "기본 측정 중";
        return "마을 최적화 " + (active ? "작동 중" : enabled ? "대기" : "꺼짐")
            + " · 화질을 유지하고 측정하려면 /jurufps profile";
    }

    private static int report(String text) {
        var player = Minecraft.getInstance().player;
        if (player != null) player.sendSystemMessage(Component.literal("[주루마블] " + text));
        return 1;
    }
}
