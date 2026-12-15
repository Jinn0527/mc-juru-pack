package kr.jurumarble.ui.mission;

/** 미션 창 틀: 테두리 + 제목 + 설명 + 완료 도장 */
public final class MissionPanel {
	public static final int W = 320, H = 218;
	private MissionPanel() {}

	/** doneT = 완료 뒤 지난 시간(초), 아직이면 -1 */
	public static void draw(Pen g, Mission m, float doneT, boolean closeHover) {
		g.rect(-5, -3, W + 10, H + 6, 0xFF0A0C10);
		g.rect(-3, -5, W + 6, H + 10, 0xFF0A0C10);
		g.rect(-3, -3, W + 6, H + 6, 0xFF8B97AD);
		g.rect(-1, -1, W + 4, H + 4, 0xFF333B49);
		g.rect(-1, -1, W + 2, H + 2, 0xFF4A5467);
		g.rect(0, 0, W, 24, 0xFF1C212B);
		g.rect(0, 23, W, 1, 0xFFFFC53D);
		g.rect(6, 6, 3, 12, 0xFFFFC53D);
		g.text(m.title, 14, 6, 1.5f, 0xFFFFFFFF, -1);
		g.rect(W - 20, 5, 14, 14, closeHover ? 0xFFE5484D : 0xFF39414F);
		g.line(W - 16, 9, W - 10, 15, 1.6f, 0xFFFFFFFF);
		g.line(W - 10, 9, W - 16, 15, 1.6f, 0xFFFFFFFF);
		m.draw(g);
		g.text(m.hint, W / 2f, 200, 1, 0xFFE6ECF5, 0);
		if (doneT < 0) return;
		float k = Math.min(1, doneT / 0.18f);
		g.rect(0, 24, W, H - 24, (int) (130 * k) << 24 | 0x08120C);
		g.push();   // 도장이 쾅
		g.move(W / 2f, 108);
		g.rotate(-0.09f);
		g.scale(1 + (1 - k) * 1.6f);
		g.rect(-84, -24, 168, 48, 0xFF0A1C12);
		g.rect(-81, -21, 162, 42, 0xFF46C36F);
		g.rect(-78, -18, 156, 36, 0xFF0F2A1B);
		g.text("미션 완료!", 0, -10, 2.4f, 0xFF9CFFBC, 0);
		g.pop();
	}

	public static boolean onClose(float x, float y) { return x > W - 22 && x < W - 4 && y > 3 && y < 21; }
}
