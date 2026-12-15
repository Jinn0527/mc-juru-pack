package kr.jurumarble.ui.mission;

import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayDeque;

/**
 * 마크 없이 미션 그려 보기 + 봇이 실제 마우스 움직임으로 끝까지 풀어 보기.
 * 실행 (client-mod 폴더): javac -encoding UTF-8 -d out src/main/java/kr/jurumarble/ui/mission/*.java ../tools/mission/Preview.java && java -cp out kr.jurumarble.ui.mission.Preview 미리보기.png
 */
public class Preview {
	static final int K = 2;

	static class JPen implements Pen {
		final Graphics2D g; final ArrayDeque<AffineTransform> st = new ArrayDeque<>();
		JPen(Graphics2D g) { this.g = g; }
		public void rect(float x, float y, float w, float h, int c) { if (w <= 0 || h <= 0) return; g.setColor(new Color(c, true)); g.fill(new Rectangle2D.Float(x, y, w, h)); }
		public void text(String s, float x, float y, float size, int c, int a) {
			g.setColor(new Color(c, true));
			g.setFont(new Font("Malgun Gothic", Font.BOLD, 8).deriveFont(8 * size));
			float w = (float) g.getFont().getStringBounds(s, g.getFontRenderContext()).getWidth();
			g.drawString(s, a < 0 ? x : a == 0 ? x - w / 2 : x - w, y + 7.6f * size);
		}
		public void push() { st.push(g.getTransform()); }
		public void pop() { g.setTransform(st.pop()); }
		public void move(float x, float y) { g.translate(x, y); }
		public void rotate(float r) { g.rotate(r); }
		public void scale(float k) { g.scale(k, k); }
		public void sound(String i, float v, float p) {}
	}

	static BufferedImage shot(Mission m, float doneT) {
		BufferedImage im = new BufferedImage(340 * K, 238 * K, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = im.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		g.setColor(new Color(0x2C3A2C)); g.fillRect(0, 0, 340 * K, 238 * K);
		g.scale(K, K); g.translate(10, 10);
		MissionPanel.draw(new JPen(g), m, doneT, false);
		g.dispose();
		return im;
	}

	static final float DT = 1 / 60f;
	static void wait(Mission m, float s) { for (float t = 0; t < s; t += DT) m.tick(DT); }
	static void to(Mission m, float x, float y, float s) { float sx = m.mx, sy = m.my; int n = Math.max(1, Math.round(s / DT)); for (int i = 1; i <= n; i++) { m.mouse(sx + (x - sx) * i / n, sy + (y - sy) * i / n); m.tick(DT); } }
	static void drag(Mission m, float x, float y, float x2, float y2, float s) { m.press(x, y); to(m, x2, y2, s); m.release(x2, y2); }
	static void turn(Mission m, float cx, float cy, float rad) { float a = (float) Math.atan2(m.my - cy, m.mx - cx); int n = Math.max(1, (int) (Math.abs(rad) / 0.15f)); for (int i = 1; i <= n; i++) { float q = a + rad * i / n; m.mouse(cx + (float) Math.cos(q) * 18, cy + (float) Math.sin(q) * 18); m.tick(DT); } }

	/** half = 중간쯤에서 멈춤 (그림용) */
	static void solve(Mission m0, boolean half) {
		if (m0 instanceof MissionsA.Wires m) {
			for (int i = 0; i < (half ? 2 : 4); i++) drag(m, 80, MissionsA.Wires.y(i), 250, MissionsA.Wires.y(m.rightOf(i)), 0.4f);
			if (half) { m.press(80, MissionsA.Wires.y(2)); to(m, 190, 150, 0.3f); }
		} else if (m0 instanceof MissionsA.Card m) {
			m.press(84, 158); m.release(84, 158); wait(m, 0.8f);
			if (half) { m.press(m.cx, m.cy); to(m, m.cx + 90, m.cy, 0.3f); return; }
			drag(m, m.cx, m.cy, m.cx + 210, m.cy, 0.2f);                 // 너무 빠름 → 실패해야 함
			if (m.isDone()) throw new AssertionError("빨라도 통과됨");
			wait(m, 1.2f); drag(m, m.cx, m.cy, m.cx + 210, m.cy, 0.8f);
		} else if (m0 instanceof MissionsA.Pour m) {
			while (m.cur < (half ? 1 : 3)) { int c = m.cur; m.press(160, 100); for (int i = 0; i < 600 && m.lv[c] < m.goal[c]; i++) m.tick(DT); m.release(160, 100); wait(m, 0.1f); }
			if (half) { m.press(160, 100); wait(m, 0.9f); }
		} else if (m0 instanceof MissionsA.Leaves m) {
			for (int i = 0; i < (half ? 3 : 7); i++) if (!m.out[i]) { drag(m, m.x[i], m.y[i], 110, 109, 0.25f); wait(m, 1.5f); }
			if (!half) for (int r = 0; r < 20 && !m.isDone(); r++) for (int i = 0; i < 7; i++) if (!m.out[i]) { drag(m, m.x[i], m.y[i], 40, 109, 0.3f); wait(m, 0.5f); }
		} else if (m0 instanceof MissionsB.Radio m) {
			for (int i = 0; i < 2; i++) { float cx = MissionsB.Radio.kx(i), cy = MissionsB.Radio.KY; m.press(cx + 18, cy); turn(m, cx, cy, ((i == 0 ? m.tf - m.f : m.ta - m.a)) * 4.7f * (half ? 0.8f : 1)); m.release(m.mx, m.my); }
			wait(m, half ? 0.1f : 1.5f);
		} else if (m0 instanceof MissionsB.Bells m) {
			for (int g = 0; g < 3000 && !m.isDone(); g++) { m.tick(DT); if (half && m.show && g > 55) return; if (!m.show) { int b = m.seq[m.at]; m.press(MissionsB.Bells.cx(b), MissionsB.Bells.cy(b)); m.release(m.mx, m.my); wait(m, 0.2f); } }
		} else if (m0 instanceof MissionsB.Mosquito m) {
			wait(m, 1.5f);
			for (int g = 0; g < 200 && m.hit < (half ? 4 : 10); g++) { int b = g % 5; m.press(m.x[b], m.y[b]); m.release(m.mx, m.my); wait(m, 0.4f); }
		} else if (m0 instanceof MissionsB.Bolts m) {
			for (int i = 0; i < (half ? 2 : 4); i++) { float[] p = MissionsB.Bolts.P[i]; m.press(p[0] + 18, p[1]); turn(m, p[0], p[1], (MissionsB.Bolts.TURNS - m.tw[i]) * 6.2832f * (half && i == 1 ? 0.5f : 1) + (half ? 0 : 0.3f)); m.release(m.mx, m.my); }
		}
	}

	public static void main(String[] a) throws Exception {
		int n = Mission.KINDS.length, w = 340 * K, h = 238 * K;
		BufferedImage sheet = new BufferedImage(w * 3, h * 3, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = sheet.createGraphics();
		for (int i = 0; i < n; i++) {
			int win = 0; float tm = 0;
			for (long seed = 0; seed < 50; seed++) { Mission m = Mission.of(Mission.KINDS[i], seed); solve(m, false); if (m.isDone()) win++; tm += m.time; }
			System.out.printf("%-9s 풀림 %d/50, 봇 평균 %.1f초%n", Mission.KINDS[i], win, tm / 50);
			Mission m = Mission.of(Mission.KINDS[i], 5); solve(m, true);
			g.drawImage(shot(m, -1), i % 3 * w, i / 3 * h, null);
		}
		Mission m = Mission.of("wires", 5); solve(m, false);
		g.drawImage(shot(m, 0.5f), 2 * w, 2 * h, null);
		javax.imageio.ImageIO.write(sheet, "png", new File(a[0]));
	}
}
