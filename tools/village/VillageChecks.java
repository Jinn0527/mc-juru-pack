package kr.jurumarble.ui;

/** Offline regression checks. No rendering or client startup. */
public final class VillageChecks {
    private static void check(boolean condition) {
        if (!condition) throw new AssertionError();
    }
    public static void main(String[] args) {
        check(VillageRender.inside(2020.158, 72.96323, -435.49));
        check(VillageRender.inside(1998, 56, -457));
        check(VillageRender.inside(2078.99, 94.99, -376.001));
        check(!VillageRender.inside(1997.99, 64, -417));
        check(!VillageRender.inside(2079, 64, -417));
        check(!VillageRender.inside(2038, 55.99, -417));
        check(!VillageRender.inside(2038, 95, -417));
        check(!VillageRender.inside(2038, 64, -457.01));
        check(!VillageRender.inside(2038, 64, -376));
        check(VillageRender.shadowRange(128f) == 128f);
        VillageTrial trial = new VillageTrial(0);
        for (long t = 20; t <= 10_000; t += 20) {
            check(!trial.optimized());
            check(trial.sample(t * 1_000_000L) == null);
        }
        String result = null;
        for (long t = 10_010; t <= 20_000; t += 10) {
            check(trial.optimized() && result == null);
            result = trial.sample(t * 1_000_000L);
        }
        check("기본 50.0 FPS (p99 20.0 ms) → 마을 최적화 100.0 FPS (p99 10.0 ms)".equals(result));
        check(new VillageTrial(0).sample(3_000_000_000L).startsWith("측정 중단"));
        // A large gap straddling warmup must not lower the reported FPS.
        VillageTrial gap = new VillageTrial(0);
        result = null;
        for (int t = 10; t <= 20_000; t += 10) {
            if (t > 1100 && t < 2100) continue;
            result = gap.sample(t * 1_000_000L);
        }
        check(result != null && result.startsWith("기본 100.0 FPS"));
        System.out.println("Village bounds, disabled pass-through and synthetic frame timing OK");
    }
}
