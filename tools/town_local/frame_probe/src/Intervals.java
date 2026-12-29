package kr.juru.frameprobe;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;

import static java.nio.file.StandardOpenOption.CREATE_NEW;

final class Intervals {
    static final long BUDGET_NS = 1_000_000_000L / 60;
    private final Diagnostics diagnostics;
    private final long[] ns;
    private final long created, readyAt, duration;
    private long start, last;
    private boolean started;
    private int count, warmupFrames;

    Intervals(long now, int warmup, int seconds) {
        this(now, warmup, seconds, null);
    }

    Intervals(long now, int warmup, int seconds, Diagnostics diagnostics) {
        this.diagnostics = diagnostics;
        created = now;
        readyAt = now + warmup * 1_000_000_000L;
        duration = seconds * 1_000_000_000L;
        ns = new long[seconds * 4096];
    }

    boolean measuring() { return started; }

    boolean sample(long now) { return sample(now, true); }

    // The first post-warmup frame establishes the baseline, not an interval.
    boolean sample(long now, boolean focused) {
        if (!started) {
            if (now - readyAt >= 0) {
                start = last = now;
                started = true;
                if (diagnostics != null) diagnostics.baseline();
            } else warmupFrames++;
            return false;
        }
        if (now - last <= 0) return false;
        if (count == ns.length) throw new IllegalStateException("frame buffer full");
        ns[count++] = now - last;
        if (diagnostics != null) diagnostics.sample(count, now - start, now - last, focused);
        last = now;
        return now - start >= duration;
    }

    record Summary(int frames, double seconds, double fps, double p99, double slowPercent) {
        String text() {
            return String.format(Locale.ROOT, "frames=%d%nseconds=%.6f%nfps=%.2f%np99_ms=%.6f%nover_60fps_budget_percent=%.4f%n",
                    frames, seconds, fps, p99, slowPercent);
        }

        String display() {
            return String.format(Locale.ROOT, "%.1f FPS · P99 %.2f ms · 60 FPS 시간 초과 %.1f%%", fps, p99, slowPercent);
        }
    }

    Summary save(Path dir, String name, String settings) throws IOException {
        if (count == 0) throw new IllegalStateException("empty run");
        Files.createDirectories(dir);
        int slow = 0;
        try (var writer = Files.newBufferedWriter(dir.resolve(name + ".csv"), CREATE_NEW)) {
            writer.write("frametime_ms\n");
            for (int i = 0; i < count; i++) {
                if (ns[i] > BUDGET_NS) slow++;
                writer.write(Double.toString(ns[i] / 1_000_000d));
                writer.newLine();
            }
        }
        Arrays.sort(ns, 0, count);
        double seconds = (last - start) / 1_000_000_000d;
        double p99 = ns[(count * 99 + 99) / 100 - 1] / 1_000_000d;
        var summary = new Summary(count, seconds, count / seconds, p99, slow * 100d / count);
        String extra = diagnostics == null ? "diagnostics=false\n" : diagnostics.save(dir, name, last - start);
        Files.writeString(dir.resolve(name + ".txt"), summary.text() + settings
                + "run_status=complete\nwarmup_frames=" + warmupFrames
                + "\nwarmup_elapsed_s=" + (start - created) / 1_000_000_000d + "\n" + extra, CREATE_NEW);
        return summary;
    }
}
