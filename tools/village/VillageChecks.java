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
        String result = compare(true, 20, 10, 10, 20, 0);
        check("기본 50.0 → 최적화 100.0 FPS · 최대 p99 20.0 → 10.0 ms · 개선 확인".equals(result));
        compare(false, 20, 20, 20, 20, 0);
        compare(false, 10, 20, 20, 10, 0);
        compare(false, 20, 10, 21, 20, 0); // 평균은 개선되지만 후반은 느려진 경우
        compare(false, 51, 50, 50, 51, 0); // 정확히 2% 상승
        compare(true, 20, 10, 10, 20, 21); // p99 악화 5% 허용
        compare(false, 20, 10, 10, 20, 22);
        // 유리한 시간 변동만으로 켜지면 안 된다. 준비 중에만 처리된 경우도 마찬가지다.
        check(compare(false, 20, 10, 10, 20, 0, 0).endsWith("처리 없음"));
        compare(false, 20, 10, 10, 20, 0, 1);
        compare(false, 20, 10, 10, 20, 0, 2);
        check(VillageTrial.average(0, 100).equals("0"));
        check(VillageTrial.average(1, 100).equals("1 미만"));
        VillageTrial stalled = new VillageTrial(0);
        check(stalled.sample(3_000_000_000L).startsWith("측정 중단"));
        check(!stalled.completed() && !stalled.faster());
        System.out.println("Village bounds, ABBA timing, paired FPS and p99 checks OK");
    }

    private static String compare(boolean expected, int a, int b, int c, int d, int spike) {
        return compare(expected, a, b, c, d, spike, 3);
    }

    private static String compare(boolean expected, int a, int b, int c, int d, int spike, int workMask) {
        VillageTrial trial = new VillageTrial(0);
        long now = 0;
        String result = null;
        int[] frames = {a, b, c, d};
        for (int phase = 0; phase < frames.length; phase++) {
            check(!trial.completed() && !trial.faster());
            boolean optimized = phase == 1 || phase == 2;
            check(trial.optimized() == optimized);
            long start = now;
            // 준비 종료 시각을 가로지르는 긴 프레임이 평균과 p99에 섞이면 안 된다.
            VillageDisplays.reused = 200;
            check(trial.sample((now += 1_100) * 1_000_000L) == null);
            check(trial.sample((now += 1_000) * 1_000_000L) == null);
            VillageDisplays.reused = optimized && (workMask & phase) != 0 ? 1 : 0;
            VillageDisplays.candidates = 120;
            VillageDisplays.mounted = 110;
            for (int n = 0; now - start < 6_000; n++) {
                check(result == null && trial.optimized() == optimized);
                long ns = now * 1_000_000L;
                trial.beginPrep(ns);
                trial.endPrep(ns + 1_000_000L);
                trial.beginPrep(ns + 2_000_000L);
                trial.endPrep(ns + (optimized ? 2_500_000L : 3_000_000L));
                now += phase == 2 && spike > 0 && n < 6 ? spike : frames[phase];
                result = trial.sample(now * 1_000_000L);
            }
            check(trial.completed() == (phase == 3));
            check((result != null) == trial.completed());
        }
        check(!trial.optimized() && trial.faster() == expected);
        check(result.endsWith(workMask == 0 ? "처리 없음" : expected ? "개선 확인" : "개선 미확인"));
        check(trial.details().contains("장식 120 (연결 110)"));
        check(trial.details().contains("엔티티 준비 2.00 → 1.50 ms"));
        if (workMask == 0) check(trial.details().contains("재사용 0 ·"));
        if (workMask == 3) check(trial.details().contains("재사용 1 ·"));
        return result;
    }
}
