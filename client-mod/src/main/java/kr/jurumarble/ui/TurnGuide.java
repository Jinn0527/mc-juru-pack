package kr.jurumarble.ui;

/** 서버가 보낸 진행 단계에만 반응한다. 클라이언트에서 턴을 예측하거나 주사위를 던지지 않는다. */
final class TurnGuide {
    enum Hint {
        NONE(""), ROLL("주사위 들고 우클릭 꾹 눌렀다 떼기"), ROLLING("주사위 굴리는 중"),
        MOVING("말 이동 중"), EVENT("칸 이벤트 진행 중"), NEXT("다음은 내 차례");

        final String label;
        Hint(String label) { this.label = label; }
    }

    static Hint hint(boolean enabled, String phase, String me, String current, String next) {
        if (!enabled || phase == null || current == null || me == null) return Hint.NONE;
        Hint active = switch (phase) {
            case "TURN_WAIT" -> Hint.ROLL;
            case "ROLLING" -> Hint.ROLLING;
            case "MOVING" -> Hint.MOVING;
            case "EVENT" -> Hint.EVENT;
            default -> Hint.NONE;
        };
        if (me.equals(current)) return active;
        return active != Hint.NONE && me.equals(next) ? Hint.NEXT : Hint.NONE;
    }

    // 초반에만 은은하게 밝아졌다가 원래 색으로 돌아온다.
    static int glint(long elapsed, boolean still) {
        if (still || elapsed <= 0 || elapsed >= 1400) return 0;
        return (int) (72 * Math.min(elapsed / 240f, (1400 - elapsed) / 1160f));
    }

    static boolean scrollRoster(boolean multiple, int x, int y) {
        return multiple && x >= 399 && x < 619 && y >= 55 && y < 322;
    }

    private TurnGuide() {}
}
