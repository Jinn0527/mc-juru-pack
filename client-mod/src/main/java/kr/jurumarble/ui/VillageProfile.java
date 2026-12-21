package kr.jurumarble.ui;

import com.mojang.blaze3d.systems.RenderSystem;
import java.lang.management.ManagementFactory;
import java.util.Arrays;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.DisplayEntityRenderState;
import net.minecraft.client.renderer.entity.state.ItemDisplayEntityRenderState;
import net.minecraft.client.renderer.entity.state.BlockDisplayEntityRenderState;
import net.minecraft.client.renderer.entity.state.TextDisplayEntityRenderState;
import org.lwjgl.opengl.GL;

/** User-requested profile. No identifiers, network output, forced synchronization or graphics changes. */
public final class VillageProfile {
    private VillageProfile() {}

    // Parent spans include children, e.g. SHADOW includes LPV and SOLID includes solid features.
    public static final int RENDER = 0, WORLD = 1, SHADOW = 2, LPV = 3, DEFERRED = 4, POST = 5,
        SOLID = 6, TRANSPARENT = 7, FEATURES = 8, SHADOW_TERRAIN = 9, SHADOW_MODELS = 10,
        SHADOW_ENTITIES = 11, EXTRACT = 12, ENTITY_PREP = 13;
    private static final String[] LABELS = {"렌더", "월드", "그림자", "유색광", "광원·구름", "후처리",
        "불투명", "반투명", "불투명 모델", "그림자 지형 준비", "그림자 모델 그리기",
        "그림자 엔티티 준비", "화면 준비", "엔티티 준비"};
    private static final long SECOND = 1_000_000_000L;
    private static Session session;
    private static Session current;

    static void start() { session = new Session(); }
    static boolean running() { return session != null; }

    static void stop() {
        current = null;
        Session s = session;
        session = null;
        if (s != null && s.gpu != null) s.gpu.close();
    }

    /** Called at extract HEAD. Warm up for two seconds, then record 10 seconds of frame intervals. */
    static String frame(long now) {
        current = null;
        Session s = session;
        if (now - s.last > 2 * SECOND) return "측정 중단 · 긴 지연이 발생했어요.";
        if (s.last - s.start >= 2 * SECOND) {
            if (s.n >= s.intervals.length) return "측정 중단 · 프레임 수가 측정 범위를 넘었어요.";
            s.intervals[s.n++] = now - s.last;
        }
        s.last = now;
        if (now - s.start >= 12 * SECOND) return s.summary();
        // Timestamp only one frame in six. Unsampled frames incur no GL calls.
        if (now - s.start >= 2 * SECOND && s.n % 6 == 0) {
            if (s.gpu != null) s.gpu.next();
            current = s;
            begin(EXTRACT);
        }
        return null;
    }

    public static void begin(int id) {
        if (id == ENTITY_PREP || id == SHADOW_ENTITIES) VillageRender.beginPrep();
        Session s = current;
        if (s == null || s.begun[id] != 0) return;
        if (s.gpu != null && id < SHADOW_ENTITIES) s.gpu.stamp(id, false);
        s.allocatedBefore[id] = s.allocated();
        s.begun[id] = System.nanoTime();
    }

    public static void end(int id) {
        if (id == ENTITY_PREP || id == SHADOW_ENTITIES) VillageRender.endPrep();
        Session s = current;
        if (s == null || s.begun[id] == 0) return;
        s.nanos[id] += System.nanoTime() - s.begun[id];
        s.bytes[id] += s.allocated() - s.allocatedBefore[id];
        s.samples[id]++;
        s.begun[id] = 0;
        if (s.gpu != null && id < SHADOW_ENTITIES) s.gpu.stamp(id, true);
        if (id == RENDER) {
            s.reused += VillageDisplays.reused;
            s.mainCulled += VillageDisplays.mainCulled;
            s.shadowCulled += VillageDisplays.shadowCulled;
            current = null;
        }
    }

    public static void extracted() {
        if (current == null) return;
        end(EXTRACT);
        var state = Minecraft.getInstance().gameRenderer.gameRenderState().levelRenderState;
        current.entities += state.entityRenderStates.size();
        current.blocks += state.blockEntityRenderStates.size();
        for (var e : state.entityRenderStates) {
            if (e instanceof DisplayEntityRenderState) current.displays++;
            if (e instanceof BlockDisplayEntityRenderState) current.blockDisplays++;
            else if (e instanceof ItemDisplayEntityRenderState) current.items++;
            else if (e instanceof TextDisplayEntityRenderState) current.text++;
        }
    }

    private static GpuStamps openGpu() {
        if (!RenderSystem.isOnRenderThread()) return null;
        try {
            var backend = Class.forName("net.irisshaders.iris.pipeline.GraphicsBackend");
            if (!Boolean.TRUE.equals(backend.getMethod("isOpenGL").invoke(null))
                || !GL.getCapabilities().OpenGL33) return null;
            return new GpuStamps(SHADOW_ENTITIES);
        } catch (ReflectiveOperationException | LinkageError | IllegalStateException e) { return null; }
    }

    private static final class Session {
        final long[] intervals = new long[16384];
        final long[] begun = new long[LABELS.length], nanos = new long[LABELS.length];
        final long[] allocatedBefore = new long[LABELS.length], bytes = new long[LABELS.length];
        final int[] samples = new int[LABELS.length];
        final GpuStamps gpu = openGpu();
        final com.sun.management.ThreadMXBean memory =
            ManagementFactory.getThreadMXBean() instanceof com.sun.management.ThreadMXBean t
                && t.isThreadAllocatedMemorySupported() && t.isThreadAllocatedMemoryEnabled() ? t : null;
        final long start = System.nanoTime();
        long last = start;
        int n, entities, blocks, displays, blockDisplays, items, text;
        long reused, mainCulled, shadowCulled;

        long allocated() { return memory == null ? 0 : memory.getCurrentThreadAllocatedBytes(); }

        String summary() {
            if (n == 0 || samples[RENDER] == 0) return "측정 실패 · 유효한 렌더 프레임이 없어요.";
            long total = 0;
            for (int i = 0; i < n; i++) total += intervals[i];
            Arrays.sort(intervals, 0, n);
            var out = new StringBuilder(String.format(Locale.ROOT, "%.1f FPS · p99 %.1f ms · %d프레임",
                1e9 * n / total, intervals[(int)Math.ceil(n * 0.99) - 1] / 1e6, n));
            int cnt = Math.max(1, samples[EXTRACT]);
            out.append("\n화면 엔티티 ").append(entities / cnt).append(" (디스플레이 ").append(displays / cnt)
                .append(") · 블록 엔티티 ").append(blocks / cnt);
            int frames = samples[RENDER];
            out.append("\n장식 · 블록 ").append(blockDisplays / cnt).append(" 아이템 ").append(items / cnt)
                .append(" 글자 ").append(text / cnt);
            if (VillageRender.active()) {
                out.append("\n재사용 ").append(VillageTrial.average(reused, frames))
                    .append(" · 화면 밖 ").append(VillageTrial.average(mainCulled, frames))
                    .append(" · 그림자 밖 ").append(VillageTrial.average(shadowCulled, frames));
            } else out.append("\n기본 렌더링 · 마을 비교 /jurufps test");
            out.append("\n구간별 경과 / GPU (ms) · 상위 구간은 하위 포함");
            for (int i = 0; i < LABELS.length; i++) {
                if (samples[i] == 0) continue;
                double cpu = nanos[i] / 1e6 / samples[i];
                String g = gpu != null && i < SHADOW_ENTITIES && gpu.count(i) > 0
                    ? String.format(Locale.ROOT, "%.2f", gpu.millis(i)) : "–";
                out.append(String.format(Locale.ROOT, "\n%s %.2f / %s", LABELS[i], cpu, g));
                if (memory != null) out.append(" · ").append(bytes[i] / samples[i] / 1024).append(" KiB");
            }
            out.append("\n표본 ").append(samples[RENDER]).append(" · GPU ").append(gpu == null ? 0 : gpu.count(RENDER))
                .append(" · KiB는 임시 할당량");
            return out.toString();
        }
    }
}
