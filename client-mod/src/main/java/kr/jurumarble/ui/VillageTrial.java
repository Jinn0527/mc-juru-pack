package kr.jurumarble.ui;

import java.util.Arrays;
import java.util.Locale;

/** 기본 → 최적화 → 최적화 → 기본으로 비교해 시간에 따른 성능 변화의 영향을 줄인다. */
final class VillageTrial {
    private static final long WARMUP = 2_000_000_000L, SAMPLE = 4_000_000_000L;
    private final long[] intervals = new long[8192];
    private final double[] fps = new double[4];
    private final long[] p99 = new long[4];
    private final boolean[] worked = new boolean[4];
    private final long[] prepNanos = new long[2];
    private final int[] prepFrames = new int[2];
    private int phase, count;
    private long start, previous, total, prepStart, framePrep;
    private int frames;
    private long candidates, mounted, prepared, requests, reused, mainCulled, shadowCulled;

    VillageTrial(long now) { start = previous = now; }
    boolean optimized() { return phase == 1 || phase == 2; }
    boolean completed() { return phase == 4; }

    // Both the main and Iris entity loops contribute to the same frame.
    void beginPrep(long now) { prepStart = now; }
    void endPrep(long now) {
        if (prepStart != 0) framePrep += now - prepStart;
        prepStart = 0;
    }

    private void recordFrame() {
        if (framePrep > 0) {
            int mode = optimized() ? 1 : 0;
            prepNanos[mode] += framePrep;
            prepFrames[mode]++;
        }
        if (!optimized()) return;
        frames++;
        candidates += VillageDisplays.candidates;
        mounted += VillageDisplays.mounted;
        prepared += VillageDisplays.prepared;
        requests += VillageDisplays.shadowRequests;
        reused += VillageDisplays.reused;
        mainCulled += VillageDisplays.mainCulled;
        shadowCulled += VillageDisplays.shadowCulled;
        worked[phase] |= VillageDisplays.reused + VillageDisplays.mainCulled + VillageDisplays.shadowCulled > 0;
    }

    static String average(long sum, int frames) {
        if (frames == 0) return "–";
        return sum > 0 && sum < frames ? "1 미만" : Long.toString(sum / frames);
    }

    String details() {
        String prep = prepFrames[0] > 0 && prepFrames[1] > 0
            ? String.format(Locale.ROOT, "\n엔티티 준비 %.2f → %.2f ms (화면+그림자)",
                prepNanos[0] / 1e6 / prepFrames[0], prepNanos[1] / 1e6 / prepFrames[1])
            : "";
        return prep + "\n프레임당 장식 " + average(candidates, frames) + " (연결 " + average(mounted, frames)
            + ") · 후보 " + average(prepared, frames) + " · 그림자 요청 " + average(requests, frames)
            + "\n재사용 " + average(reused, frames) + " · 화면 밖 " + average(mainCulled, frames)
            + " · 그림자 밖 " + average(shadowCulled, frames);
    }

    boolean faster() {
        return completed() && worked[1] && worked[2] && fps[1] > fps[0] && fps[2] > fps[3]
            && fps[1] + fps[2] > (fps[0] + fps[3]) * 1.02
            && p99[1] * 100 <= p99[0] * 105 && p99[2] * 100 <= p99[3] * 105;
    }

    String sample(long now) {
        long dt = now - previous;
        if (dt < 0 || dt > WARMUP) return "측정 중단 · 긴 지연이 발생했어요.";
        // 준비 구간과 측정 구간에 걸친 프레임은 제외한다.
        if (previous - start >= WARMUP) {
            if (dt == 0 || count >= intervals.length)
                return "측정 중단 · 프레임 간격이나 개수가 측정 범위를 벗어났어요.";
            intervals[count++] = dt;
            total += dt;
            recordFrame();
        }
        prepStart = framePrep = 0;
        previous = now;
        if (now - start < WARMUP + SAMPLE) return null;

        Arrays.sort(intervals, 0, count);
        fps[phase] = 1e9 * count / total;
        p99[phase] = intervals[(int) Math.ceil(count * 0.99) - 1];
        phase++;
        start = now;
        count = 0;
        total = 0;
        if (!completed()) return null;

        return String.format(Locale.ROOT, "기본 %.1f → 최적화 %.1f FPS · 최대 p99 %.1f → %.1f ms · %s",
            (fps[0] + fps[3]) / 2, (fps[1] + fps[2]) / 2,
            Math.max(p99[0], p99[3]) / 1e6, Math.max(p99[1], p99[2]) / 1e6,
            !worked[1] && !worked[2] ? "처리 없음" : faster() ? "개선 확인" : "개선 미확인");
    }
}
