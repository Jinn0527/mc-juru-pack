package kr.jurumarble.ui;

import java.util.Arrays;
import static org.lwjgl.opengl.GL33C.*;

/** GPU timeline spans. Never stall to read a pending result or reuse an in-flight query. */
final class GpuStamps implements AutoCloseable {
    private static final int SLOTS = 6;
    private final int stages;
    private final int[] names;
    private final boolean[] issued;
    private final int[] fence = new int[SLOTS];
    private final long[] totals;
    private final int[] counts;
    private int slot = -1;

    GpuStamps(int stages) {
        this.stages = stages;
        totals = new long[stages];
        counts = new int[stages];
        names = new int[SLOTS * 2 * stages];
        issued = new boolean[names.length];
        Arrays.fill(fence, -1);
        glGenQueries(names);
    }

    void next() {
        slot = -1;
        for (int i = 0; i < SLOTS; i++) {
            int last = fence[i];
            if (last != -1) {
                if (glGetQueryObjecti(names[last], GL_QUERY_RESULT_AVAILABLE) == 0) continue;
                int base = 2 * stages * i;
                for (int j = 0; j < stages; j++) {
                    int start = base + 2 * j;
                    if (!issued[start] || !issued[start + 1]) continue;
                    long ns = glGetQueryObjectui64(names[start + 1], GL_QUERY_RESULT)
                        - glGetQueryObjectui64(names[start], GL_QUERY_RESULT);
                    if (ns >= 0 && ns < 2_000_000_000L) {
                        totals[j] += ns;
                        counts[j]++;
                    }
                }
                Arrays.fill(issued, base, base + 2 * stages, false);
                fence[i] = -1;
            }
            if (slot < 0) slot = i;
        }
    }

    void stamp(int stage, boolean end) {
        if (slot < 0) return;
        int index = (slot * stages + stage) * 2 + (end ? 1 : 0);
        if (issued[index]) return;
        glQueryCounter(names[index], GL_TIMESTAMP);
        issued[index] = true;
        fence[slot] = index;
    }

    int count(int stage) { return counts[stage]; }
    double millis(int stage) { return counts[stage] == 0 ? Double.NaN : totals[stage] / 1e6 / counts[stage]; }

    @Override public void close() { glDeleteQueries(names); }
}
