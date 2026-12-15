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
		} else if (m0 instanceof MissionsC.Asteroids m) {
			wait(m, 1.5f);
			for (int q = 0; q < 900 && m.hit < (half ? 7 : 20); q++) { int b = -1; for (int i = 0; i < MissionsC.Asteroids.N; i++) if (m.x[i] > 30 && m.x[i] < 285 && m.y[i] > 34 && m.y[i] < 184) b = i; if (b >= 0) { m.press(m.x[b], m.y[b]); m.release(m.mx, m.my); } wait(m, half && m.hit == 7 ? 0.05f : 0.3f); }
		} else if (m0 instanceof MissionsC.Reactor m) {
			for (int q = 0; q < 4000 && !m.isDone(); q++) { m.tick(DT); if (half && m.round == 2 && q % 40 == 20) return; if (!m.show) { int b = m.seq[m.at]; m.press(MissionsC.Reactor.cx(1, b), MissionsC.Reactor.cy(b)); m.release(m.mx, m.my); wait(m, 0.2f); } }
		} else if (m0 instanceof MissionsC.Manifolds m) {
			while (!m.isDone() && (!half || m.next < 5)) for (int i = 0; i < 10; i++) if (m.num[i] == m.next) { m.press(MissionsC.Manifolds.cx(i), MissionsC.Manifolds.cy(i)); m.release(m.mx, m.my); wait(m, 0.2f); break; }
		} else if (m0 instanceof MissionsC.Shields m) {
			for (int i = 0; i < 7; i++) if (!m.on[i]) { m.press(MissionsC.Shields.cx(i), MissionsC.Shields.cy(i)); m.release(m.mx, m.my); wait(m, 0.25f); if (half) return; }
		} else if (m0 instanceof MissionsC.Chart m) {
			m.press(m.x(0), m.y(0));
			for (float q = 0; q <= (half ? 2.4f : 4.001f) && !m.isDone(); q += 0.04f) { m.mouse(m.x(Math.min(q, 4)), m.y(Math.min(q, 4))); m.tick(DT); }
			if (!half) m.release(m.mx, m.my);
		} else if (m0 instanceof MissionsC.Steer m) {
			m.press(m.x, m.y); float sx = m.x, sy = m.y, e = half ? 0.4f : 1;
			for (int i = 1; i <= 30; i++) { m.mouse(sx + (160 - sx) * i / 30 * e, sy + (109 - sy) * i / 30 * e); m.tick(DT); }
			if (!half) m.release(m.mx, m.my);
		} else if (m0 instanceof MissionsC.Trash m) {
			m.press(266, m.ly); for (int i = 0; i <= 20; i++) { m.mouse(266, 62 + i * 5); m.tick(DT); } wait(m, half ? 0.7f : 3);
		} else if (m0 instanceof MissionsC.Distributor m) {
			for (int q = 0; q < 4000 && !m.isDone(); q++) { m.tick(DT); if (half && m.cur == 1) return; if (m.hit()) { m.press(252, MissionsC.Distributor.y(m.cur)); m.release(m.mx, m.my); } }
		} else if (m0 instanceof MissionsD.Divert m) {
			m.press(MissionsD.Divert.x(m.pick), m.y); for (int i = 0; i <= (half ? 8 : 25); i++) { m.mouse(m.mx, 112 - i * 2); m.tick(DT); }
		} else if (m0 instanceof MissionsD.Accept m) {
			wait(m, 0.5f); m.press(160, 109); m.release(160, 109); wait(m, half ? 0.5f : 2);
		} else if (m0 instanceof MissionsD.Data m) {
			m.press(160, 160); m.release(160, 160); wait(m, half ? 5 : 10);
		} else if (m0 instanceof MissionsD.Scan m) {
			wait(m, half ? 6 : 11);
		} else if (m0 instanceof MissionsD.Sample m) {
			m.press(160, 175); m.release(160, 175); wait(m, 13.2f); if (!half) { m.press(MissionsD.Sample.x(m.odd), 175); m.release(m.mx, 175); }
		} else if (m0 instanceof MissionsD.Fuel m) {
			m.press(266, 140); wait(m, half ? 2 : 4);
		} else if (m0 instanceof MissionsD.Align m) {
			m.press(MissionsD.Align.hx(m.v), MissionsD.Align.hy(m.v)); if (half) return; float v = m.v; for (int i = 1; i <= 30; i++) { m.mouse(270, 109 + v * 60 * (1 - i / 30f)); m.tick(DT); } m.release(m.mx, m.my);
		}
	}

	public static void main(String[] a) throws Exception {
		int n = Mission.KINDS.length, w = 340 * K, h = 238 * K;
		BufferedImage sheet = new BufferedImage(w * 5, h * 6, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = sheet.createGraphics();
		for (int i = 0; i < n; i++) {
			int win = 0; float tm = 0;
			for (long seed = 0; seed < 50; seed++) { Mission m = Mission.of(Mission.KINDS[i], seed); solve(m, false); if (m.isDone()) win++; tm += m.time; }
			System.out.printf("%-9s 풀림 %d/50, 봇 평균 %.1f초%n", Mission.KINDS[i], win, tm / 50);
			Mission m = Mission.of(Mission.KINDS[i], 5); solve(m, true);
			g.drawImage(shot(m, -1), i % 5 * w, i / 5 * h, null);
		}
		Mission m = Mission.of("wires", 5); solve(m, false);
		g.drawImage(shot(m, 0.5f), 0, 5 * h, null);
		SkeldMap k = new SkeldMap(true); k.count = new int[]{3, 0, 1, 2, 0, 0, 1, 0, 1, 0, 1, 0, 0, 7};
		g.drawImage(shot(k, -1), w, 5 * h, null);
		k = new SkeldMap(false); k.marks = java.util.List.of(new float[]{121, 64, 0}, new float[]{8, 38, 0}, new float[]{62, 50, 1}); k.me = new float[]{95, 20, 90};
		g.drawImage(shot(k, -1), 2 * w, 5 * h, null);
		javax.imageio.ImageIO.write(sheet, "png", new File(a[0]));
	}
}
