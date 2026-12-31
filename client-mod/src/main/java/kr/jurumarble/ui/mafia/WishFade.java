package kr.jurumarble.ui.mafia;

/** Black opacity on either side of the first star frame, in seconds. */
final class WishFade {
    private WishFade() {}
    private static float smooth(float x) {
        float u = Math.clamp(x, 0f, 1f);
        return u * u * (3f - 2f * u);
    }
    static float out(float remaining) { return smooth((1.15f - remaining) / .95f); }
    static float in(float elapsed) { return 1f - smooth((elapsed - .10f) / 1f); }
}
