package kr.jurumarble.ui;

import java.util.Arrays;
import java.util.Locale;

/** Compare two equal stationary windows, excluding the first two seconds of each. */
final class VillageTrial {
    private static final long WARMUP = 2_000_000_000L, SAMPLE = 8_000_000_000L;
    private final long[] intervals = new long[8192];
    private int count;
    private long start, previous;
    private String baseline;

    VillageTrial(long now) { start = previous = now; }
    boolean optimized() { return baseline != null; }

    String sample(long now) {
        if (now - previous > WARMUP) return "측정 중단 · 긴 지연이 발생했어요.";
        if (previous - start < WARMUP) {
            previous = now;
            return null;
        }
        if (count >= intervals.length)
            return "측정 중단 · 프레임 간격이나 개수가 측정 범위를 벗어났어요.";
        intervals[count++] = now - previous;
        previous = now;
        if (now - start < WARMUP + SAMPLE) return null;
        long total = 0;
        for (int i = 0; i < count; i++) total += intervals[i];
        Arrays.sort(intervals, 0, count);
        double p99 = intervals[(int) Math.ceil(count * 0.99) - 1] / 1e6;
        String result = String.format(Locale.ROOT, "%.1f FPS (p99 %.1f ms)", 1e9 * count / total, p99);
        if (optimized()) return "기본 " + baseline + " → 마을 최적화 " + result;
        baseline = result;
        start = now;
        count = 0;
        return null;
    }
}
