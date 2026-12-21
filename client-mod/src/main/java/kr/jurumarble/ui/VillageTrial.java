package kr.jurumarble.ui;

import java.util.Arrays;
import java.util.Locale;

/** 기본 → 최적화 → 최적화 → 기본으로 비교해 시간에 따른 성능 변화의 영향을 줄인다. */
final class VillageTrial {
    private static final long WARMUP = 2_000_000_000L, SAMPLE = 4_000_000_000L;
    private final long[] intervals = new long[8192];
    private final double[] fps = new double[4];
    private final long[] p99 = new long[4];
    private int phase, count;
    private long start, previous, total;

    VillageTrial(long now) { start = previous = now; }
    boolean optimized() { return phase == 1 || phase == 2; }
    boolean completed() { return phase == 4; }

    boolean faster() {
        return completed() && fps[1] > fps[0] && fps[2] > fps[3]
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
        }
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
            faster() ? "개선 확인" : "개선 미확인");
    }
}
