package kr.juru.frameprobe;

import java.io.IOException;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.concurrent.atomic.AtomicLong;

import static java.nio.file.StandardOpenOption.CREATE_NEW;

/** Per-run counters and a bounded sample of slow intervals. Only the server maximum crosses threads. */
final class Diagnostics {
    private static final int LIMIT = 256;

    interface Counters {
        long threadCpuNs();
        long gcCount();
        long gcMillis();
    }

    static Counters jvm(boolean readCpu) {
        var collectors = ManagementFactory.getGarbageCollectorMXBeans().toArray(GarbageCollectorMXBean[]::new);
        ThreadMXBean threads = ManagementFactory.getThreadMXBean();
        boolean enabled = readCpu && threads.isCurrentThreadCpuTimeSupported() && threads.isThreadCpuTimeEnabled();
        return new Counters() {
            public long threadCpuNs() {
                return enabled ? threads.getCurrentThreadCpuTime() : -1;
            }
            private long sum(boolean time) {
                long total = 0;
                for (var gc : collectors) {
                    long value = time ? gc.getCollectionTime() : gc.getCollectionCount();
                    if (value < 0) return -1;
                    total += value;
                }
                return collectors.length == 0 ? -1 : total;
            }
            public long gcCount() { return sum(false); }
            public long gcMillis() { return sum(true); }
        };
    }

    private static final class Spike {
        int frame, ticks;
        long elapsed, wall, cpu, gc, gcMillis, tickNs, serverNs;
        boolean focused;
    }

    private final Counters counters;
    private final Spike[] heap = new Spike[LIMIT];
    private final AtomicLong serverMax = new AtomicLong();
    private int size, slow, unfocused, slowWithGc, slowWithLongServer, slowWithTicks;
    private long cpuBase, countBase, millisBase, cpuTotal, gcTotal, millisTotal, slowCpu, slowWall;
    private long maxServer, clientNs;
    private int clientTicks;

    Diagnostics(Counters counters) {
        this.counters = counters;
        Arrays.setAll(heap, i -> new Spike());
    }

    void baseline() {
        cpuBase = counters.threadCpuNs();
        countBase = counters.gcCount();
        millisBase = counters.gcMillis();
        clientTicks = 0;
        clientNs = 0;
        serverMax.set(0);
    }

    void clientTick(long nanos) {
        clientTicks++;
        clientNs += nanos;
    }

    void serverTick(long nanos) {
        serverMax.accumulateAndGet(nanos, Math::max);
    }

    private static long delta(long now, long last) {
        return last >= 0 && now >= last ? now - last : -1;
    }

    private static long add(long total, long value) {
        return total < 0 || value < 0 ? -1 : total + value;
    }

    void sample(int frame, long elapsed, long wall, boolean focused) {
        long cpuNow = counters.threadCpuNs();
        long countNow = counters.gcCount();
        long millisNow = counters.gcMillis();
        long cpu = delta(cpuNow, cpuBase);
        long gc = delta(countNow, countBase);
        long gcMillis = delta(millisNow, millisBase);
        cpuBase = cpuNow;
        countBase = countNow;
        millisBase = millisNow;
        long server = serverMax.getAndSet(0);
        maxServer = Math.max(maxServer, server);
        cpuTotal = add(cpuTotal, cpu);
        gcTotal = add(gcTotal, gc);
        millisTotal = add(millisTotal, gcMillis);
        if (!focused) unfocused++;
        if (wall > Intervals.BUDGET_NS) {
            slow++;
            slowWall += wall;
            slowCpu = add(slowCpu, cpu);
            if (gc > 0) slowWithGc++;
            if (server > 50_000_000L) slowWithLongServer++;
            if (clientTicks != 0) slowWithTicks++;
            var row = slot(wall);
            if (row != null) {
                row.frame = frame;
                row.elapsed = elapsed;
                row.cpu = cpu;
                row.gc = gc;
                row.gcMillis = gcMillis;
                row.ticks = clientTicks;
                row.tickNs = clientNs;
                row.serverNs = server;
                row.focused = focused;
            }
        }
        clientNs = 0;
        clientTicks = 0;
    }

    // A fixed min-heap retains the longest intervals without allocating on the render path.
    private Spike slot(long wall) {
        if (size == LIMIT && wall <= heap[0].wall) return null;
        Spike row;
        int index;
        if (size < LIMIT) {
            index = size++;
            row = heap[index];
            while (index > 0 && heap[(index - 1) / 2].wall > wall) {
                heap[index] = heap[(index - 1) / 2];
                index = (index - 1) / 2;
            }
        } else {
            index = 0;
            row = heap[0];
            while (index * 2 + 1 < size) {
                int child = index * 2 + 1;
                if (child + 1 < size && heap[child + 1].wall < heap[child].wall) child++;
                if (wall <= heap[child].wall) break;
                heap[index] = heap[child];
                index = child;
            }
        }
        heap[index] = row;
        row.wall = wall;
        return row;
    }

    private static String value(long n) { return n < 0 ? "" : Long.toString(n); }
    private static String ms(long ns) { return ns < 0 ? "" : Double.toString(ns / 1_000_000d); }
    private static String percent(long ns, long wall) {
        return ns < 0 || wall == 0 ? "" : Double.toString(100d * ns / wall);
    }

    String save(Path dir, String name, long duration) throws IOException {
        Arrays.sort(heap, 0, size, Comparator.comparingInt(s -> s.frame));
        try (var out = Files.newBufferedWriter(dir.resolve(name + ".spikes.tsv"), CREATE_NEW)) {
            out.write("frame\telapsed_ms\tframetime_ms\tframe_thread_cpu_ms\tgc_count\tgc_time_ms"
                    + "\tclient_ticks\tclient_tick_wall_ms\tintegrated_tick_max_ms\tfocused\n");
            for (int i = 0; i < size; i++) {
                var s = heap[i];
                out.write(s.frame + "\t" + ms(s.elapsed) + "\t" + ms(s.wall) + "\t" + ms(s.cpu)
                        + "\t" + value(s.gc) + "\t" + value(s.gcMillis) + "\t" + s.ticks
                        + "\t" + ms(s.tickNs) + "\t" + (s.serverNs > 0 ? ms(s.serverNs) : "") + "\t" + s.focused + "\n");
            }
        }
        return "diagnostics=true\nslow_frames=" + slow + "\nspikes_rows=" + size
                + "\nframe_thread_cpu_percent=" + percent(cpuTotal, duration)
                + "\nslow_frame_thread_cpu_percent=" + percent(slowCpu, slowWall)
                + "\ngc_count=" + value(gcTotal) + "\ngc_time_ms=" + value(millisTotal)
                + "\nslow_frames_with_gc=" + (gcTotal < 0 ? "" : slowWithGc)
                + "\nslow_frames_with_client_ticks=" + slowWithTicks
                + "\nintegrated_tick_max_ms=" + (maxServer > 0 ? ms(maxServer) : "")
                + "\nslow_frames_with_integrated_tick_over_50ms=" + (maxServer > 0 ? slowWithLongServer : "")
                + "\nunfocused_frames=" + unfocused + "\n";
    }
}
