package kr.juru.frameprobe;

import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class IntervalsTest {
    public static void main(String[] args) throws Exception {
        var dir = Path.of(args[0]);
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
        try {
            run.save(dir, "sample", "");
            throw new AssertionError("overwrote a capture");
        } catch (FileAlreadyExistsException expected) {
            // expected
        }
    }

    private static void check(boolean value) {
        if (!value) throw new AssertionError();
    }
}
