package kr.juru.frameprobe;

import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class IntervalsTest {
    public static void main(String[] args) throws Exception {
        var dir = Path.of(args[0]);
        check(Intervals.BUDGET_NS == 16_666_666L);
        counters(dir);
        longest(dir);
        check(Diagnostics.jvm(false).threadCpuNs() == -1);
        var run = new Intervals(0L, 5, 1);
        check(!run.sample(4_999_999_999L));
        long t = 5_003_000_000L;
        check(!run.sample(t));
        check(!run.sample(t));
        // 100 intervals, three strictly over budget, last nanosecond below the threshold must pass.
        long[] ns = new long[100];
        java.util.Arrays.fill(ns, 9_900_000L);
        ns[0] = 20_000_000;
        ns[1] = 16_666_666;
        ns[99] = 30_000_000;
        ns[2] = 1_000_000;
        ns[3] = 1_000_000;
        ns[4] = 16_666_667;
        ns[5] = 3_133_333;
        for (int i = 0; i < ns.length; i++) check(run.sample(t += ns[i]) == (i == 99));
        var summary = run.save(dir, "sample", "metadata=test\n");
        check(summary.frames() == 100 && summary.p99() == 20 && summary.slowPercent() == 3);
        check(Math.abs(summary.fps() - 100d / 1.009166666d) < 0.001);
        var csv = Files.readAllLines(dir.resolve("sample.csv"));
        check(csv.getFirst().equals("frametime_ms") && csv.size() == 101);
        check(csv.get(1).equals("20.0") && csv.getLast().equals("30.0"));
        check(Files.readString(dir.resolve("sample.txt")).contains("metadata=test"));
        check(!Files.exists(dir.resolve("sample.spikes.tsv")));
        try {
            run.save(dir, "sample", "");
            throw new AssertionError("overwrote a capture");
        } catch (FileAlreadyExistsException expected) {
            // expected
        }
    }

    private static final class Fake implements Diagnostics.Counters {
        long cpu, count, ms;
        public long threadCpuNs() { return cpu; }
        public long gcCount() { return count; }
        public long gcMillis() { return ms; }
    }

    private static void counters(Path dir) throws Exception {
        var fake = new Fake();
        var diag = new Diagnostics(fake);
        var run = new Intervals(0, 1, 1, diag);
        check(!run.sample(500_000_000));
        check(!run.measuring());
        fake.count = 4;
        fake.ms = 100;
        fake.cpu = 40_000_000;
        diag.serverTick(99_000_000); // excluded before baseline
        long t = 1_000_000_000;
        check(!run.sample(t));
        check(run.measuring());
        fake.cpu += 1_000_000;
        check(!run.sample(t += 16_666_666));
        fake.cpu += 2_000_000;
        fake.count++;
        fake.ms += 2;
        diag.clientTick(1_000_000);
        diag.clientTick(2_000_000);
        diag.serverTick(50_000_001);
        diag.serverTick(4_000_000);
        check(!run.sample(t += 16_666_667, false));
        fake.cpu += 3_000_000;
        diag.serverTick(50_000_000);
        check(!run.sample(t += 20_000_000));
        fake.cpu += 4_000_000;
        check(run.sample(t + 946_666_667));
        var summary = run.save(dir, "details", "");
        check(summary.frames() == 4 && summary.seconds() == 1 && summary.slowPercent() == 75);
        var txt = Files.readAllLines(dir.resolve("details.txt"));
        check(txt.contains("warmup_frames=1") && txt.contains("frame_thread_cpu_percent=1.0"));
        check(txt.contains("gc_count=1") && txt.contains("gc_time_ms=2"));
        check(txt.contains("slow_frames_with_client_ticks=1") && txt.contains("unfocused_frames=1"));
        check(txt.contains("slow_frames_with_gc=1") && txt.contains("slow_frames_with_integrated_tick_over_50ms=1"));
        var rows = Files.readAllLines(dir.resolve("details.spikes.tsv"));
        check(rows.size() == 4);
        check(rows.get(1).equals("2\t33.333333\t16.666667\t2.0\t1\t2\t2\t3.0\t50.000001\tfalse"));
        check(rows.get(2).endsWith("\t0\t0\t0\t0.0\t50.0\ttrue"));
        check(rows.get(3).endsWith("\t0\t0\t0\t0.0\t\ttrue"));
    }

    private static void longest(Path dir) throws Exception {
        var fake = new Fake();
        fake.cpu = fake.count = fake.ms = -1;
        var diag = new Diagnostics(fake);
        diag.baseline();
        long elapsed = 0;
        for (int i = 0; i < 512; i++) {
            long duration = 17_000_000 + (i * 89 % 512) * 1000;
            elapsed += duration;
            diag.sample(i + 1, elapsed, duration, true);
        }
        String txt = diag.save(dir, "longest", elapsed);
        check(txt.contains("slow_frames=512\nspikes_rows=256\n"));
        check(txt.contains("frame_thread_cpu_percent=\n") && txt.contains("gc_count=\n"));
        var rows = Files.readAllLines(dir.resolve("longest.spikes.tsv"));
        check(rows.size() == 257);
        int last = 0;
        for (var row : rows.subList(1, rows.size())) {
            var cells = row.split("\t");
            int frame = Integer.parseInt(cells[0]);
            check(frame > last && ((frame - 1) * 89 % 512) >= 256);
            check(cells[3].isEmpty() && cells[4].isEmpty() && cells[5].isEmpty());
            last = frame;
        }
    }

    private static void check(boolean value) {
        if (!value) throw new AssertionError();
    }
}
