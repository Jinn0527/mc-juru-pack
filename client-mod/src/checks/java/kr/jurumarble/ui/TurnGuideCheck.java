package kr.jurumarble.ui;

import static kr.jurumarble.ui.TurnGuide.*;
import static kr.jurumarble.ui.TurnGuide.Hint.*;

public final class TurnGuideCheck {
    private static void check(boolean pass) {
        if (!pass) throw new AssertionError();
    }
    public static void main(String[] args) {
        var phases = new String[]{"TURN_WAIT", "ROLLING", "MOVING", "EVENT", null, "IDLE", "UNKNOWN"};
        var expected = new Hint[]{ROLL, ROLLING, MOVING, EVENT, NONE, NONE, NONE};
        for (int i = 0; i < phases.length; i++) {
            String phase = phases[i];
            check(hint(true, phase, "a", "a", null) == expected[i]);
            check(hint(true, phase, "b", "a", "b") == (expected[i] == NONE ? NONE : NEXT));
            check(hint(true, phase, "c", "a", "b") == NONE);
            check(hint(false, phase, "a", "a", "b") == NONE);
            check(hint(false, phase, "b", "a", "b") == NONE);
            check(hint(true, phase, "a", null, "a") == NONE);
        }
        check(glint(-1,false) == 0 && glint(0,false) == 0 && glint(1400,false) == 0);
        for (int i = 1; i <= 1400; i++) {
            check(glint(i,true) == 0);
            check(glint(i,false) >= 0 && glint(i,false) <= 72);
            check(i <= 240 ? glint(i,false) >= glint(i-1,false) : glint(i,false) <= glint(i-1,false));
        }
        for (int x=0; x<640; x++) for (int y=0; y<360; y++) {
            check(!scrollRoster(false,x,y));
            check(scrollRoster(true,x,y) == (x >= 399 && x <= 618 && y >= 55 && y <= 321));
        }
        System.out.println("TurnGuideCheck OK");
    }
}
