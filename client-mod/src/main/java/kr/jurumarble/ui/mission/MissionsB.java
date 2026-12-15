package kr.jurumarble.ui.mission;

import java.util.ArrayList;
import java.util.List;

/** 미션: 라디오 맞추기 · 종소리 외우기 · 모기 잡기 · 나사 조이기 */
final class MissionsB {
	private MissionsB() {}

	// ───────────── 라디오 맞추기 ─────────────

	static final class Radio extends Mission {
		static final float KY = 156, HOLD = 1.1f;
		float tf, ta, f, a;
		private float hold, last;
		private int grab = -1;

		Radio(long seed) {
			super("라디오 맞추기", "두 손잡이를 돌려 초록 물결을 흐린 물결에 겹치세요", seed);
			tf = 0.15f + rnd.nextFloat() * 0.7f;
			ta = 0.25f + rnd.nextFloat() * 0.7f;
			f = (tf + 0.5f) % 1;
			a = (ta + 0.45f) % 1;
		}

		static float kx(int i) { return 95 + i * 130; }
		private float ang() { return (float) Math.atan2(my - KY, mx - kx(grab)); }

		@Override protected void down() {
			for (int i = 0; i < 2; i++) if (dist(mx, my, kx(i), KY) < 30) {
				grab = i;
				last = ang();
				click();
			}
		}

		@Override protected void up() { grab = -1; }

		@Override protected void drag() {
			if (grab < 0) return;
			float n = ang(), d = wrap(n - last) / 4.7f;
			last = n;
			if (grab == 0) f = clamp(f + d, 0, 1); else a = clamp(a + d, 0, 1);
		}

		private float off() { return Math.max(Math.abs(f - tf) / 0.03f, Math.abs(a - ta) / 0.07f); }

		@Override protected void update(float dt) {
			if (off() >= 1) {
				hold = Math.max(0, hold - dt * 3);
				return;
			}
			int b = (int) (hold * 4);
			hold += dt;
			if ((int) (hold * 4) != b) s("block.note_block.bit", 0.5f, 1 + hold * 0.5f);
			if (hold > HOLD) {
				done = true;
				good(1.6f);
			}
		}

		private float wave(float x, float fr, float am) { return sin(x * (0.035f + fr * 0.13f) + time * 4) * (5 + am * 27); }

		@Override public void draw(Pen g) {
			g.plate(10, 28, 300, 162, 0xFF7A4B2A, false);
			for (int i = 0; i < 7; i++) g.rect(13, 36 + i * 22, 294, 1, 0x28000000);
			g.plate(22, 34, 276, 82, 0xFF0B1F17, true);
			for (int i = 1; i < 12; i++) g.rect(24 + i * 23, 36, 1, 78, 0x2046C36F);
			for (int i = 1; i < 4; i++) g.rect(24, 35 + i * 20, 272, 1, 0x2046C36F);
			boolean m = off() < 1;
			float noise = clamp(off() - 1, 0, 6) * 0.35f;
			for (int p = 0; p < 2; p++) {
				float py = 0;
				for (int i = 0; i <= 90; i++) {
					float x = 25 + i * 3, y = 75 + (p == 0 ? wave(x, tf, ta) : wave(x, f, a) + sin(i * 12.9f + time * 60) * noise);
					if (i > 0) g.line(x - 3, py, x, y, p == 0 ? 6 : 2, p == 0 ? 0xFF2F6B4C : m ? 0xFFC8FFDC : 0xFF46E07F);
					py = y;
				}
			}
			for (int i = 0; i < 2; i++) {
				float cx = kx(i), an = -PI * 1.25f + (i == 0 ? f : a) * PI * 1.5f;
				for (int k = 0; k <= 10; k++) {
					float q = -PI * 1.25f + k / 10f * PI * 1.5f;
					g.line(cx + cos(q) * 26, KY + sin(q) * 26, cx + cos(q) * 30, KY + sin(q) * 30, 1.6f, 0xFFF1DDB8);
				}
				g.disc(cx, KY, 24, 0xFF1A0F08);
				g.disc(cx, KY, 22, grab == i ? 0xFFF0D79A : 0xFFD9B86A);
				g.disc(cx, KY, 15, 0xFFB58F45);
				g.line(cx + cos(an) * 8, KY + sin(an) * 8, cx + cos(an) * 20, KY + sin(an) * 20, 4.5f, 0xFF3A2412);
				g.text(i == 0 ? "촘촘함" : "크기", cx + 36, KY + 18, 0.9f, 0xFFF1DDB8, -1);
			}
			g.disc(160, 138, 6, 0xFF1A0F08);
			g.disc(160, 138, 4.5f, m ? 0xFF7CFFA0 : 0xFF6A2020);
			g.rect(141, 150, 38, 9, 0xFF1A0F08);
			g.rect(142, 151, 36 * clamp(hold / HOLD, 0, 1), 7, 0xFF7CFFA0);
		}
	}

	// ───────────── 종소리 외우기 ─────────────

	static final class Bells extends Mission {
		private static final int[] COL = {RED, BLUE, YEL, GRN};
		private static final float[] PITCH = {0.8f, 1f, 1.2f, 1.6f}, SHAPE = {6, 9, 11, 12, 13, 15, 19};
		private static final float STEP = 0.5f;
		final int[] seq = new int[5];
		int round, at;
		boolean show = true;
		private float t = -0.7f, litT, wrong;
		private int lit = -1;

		Bells(long seed) {
			super("종소리 외우기", "울린 순서대로 누르세요 (3번)", seed);
			for (int i = 0; i < 5; i++) do seq[i] = rnd.nextInt(4); while (i > 0 && seq[i] == seq[i - 1]);
		}

		int len() { return 3 + round; }
		static float cx(int i) { return 86 + i % 2 * 148; }
		static float cy(int i) { return 69 + i / 2 * 80; }
		private boolean over(int i) { return Math.abs(mx - cx(i)) < 70 && Math.abs(my - cy(i)) < 38; }

		private void ring(int i) {
			lit = i;
			litT = 0.36f;
			s("block.note_block.bell", 1, PITCH[i]);
		}

		@Override protected void update(float dt) {
			if ((litT -= dt) <= 0) lit = -1;
			wrong -= dt;
			if (!show || wrong > 0) return;
			int b = (int) Math.floor(t / STEP);
			t += dt;
			int n = (int) Math.floor(t / STEP);
			if (n == b || n < 0) return;
			if (n < len()) ring(seq[n]);
			else {
				show = false;
				at = 0;
			}
		}

		@Override protected void down() {
			if (show || wrong > 0) return;
			for (int i = 0; i < 4; i++) if (over(i)) {
				if (seq[at] != i) {
					bad();
					wrong = 0.8f;
					show = true;
					t = -0.3f;
					at = 0;
					return;
				}
				ring(i);
				if (++at < len()) return;
				round++;
				if (round == 3) {
					done = true;
					good(1.6f);
				} else {
					show = true;
					t = -0.9f;
				}
				return;
			}
		}

		@Override public void draw(Pen g) {
			g.plate(10, 28, 300, 162, 0xFF2A2438, true);
			for (int i = 0; i < 4; i++) {
				boolean on = lit == i;
				float x = cx(i), y = cy(i);
				g.plate(x - 72, y - 38, 144, 76, wrong > 0 ? 0xFF5A2226 : on ? COL[i] : Pen.shade(COL[i], !show && over(i) ? 0.55f : 0.36f), on);
				g.push();
				g.move(x, y - 20);
				if (on) g.rotate(sin(time * 38) * 0.3f * clamp(litT * 3, 0, 1));
				int m = on ? 0xFFFFF2B8 : 0xFFD9A441;
				g.rect(-3, -6, 6, 6, 0xFF1A1526);
				for (int r = 0; r < 7; r++) g.rect(-SHAPE[r] - 1, r * 5 - 1, SHAPE[r] * 2 + 2, 7, 0xFF1A1526);
				g.disc(0, 38, 4.5f, 0xFF1A1526);
				g.disc(0, 38, 3.5f, 0xFFB98330);
				for (int r = 0; r < 7; r++) {
					g.rect(-SHAPE[r], r * 5, SHAPE[r] * 2, 5, r == 6 ? Pen.shade(m, 1.15f) : m);
					g.rect(-SHAPE[r] + 2, r * 5, 3, 5, 0x70FFFFFF);
				}
				g.pop();
			}
			g.plate(126, 90, 68, 38, 0xFF15111F, false);
			g.text(wrong > 0 ? "틀렸어요" : show ? "잘 들어요" : "누르세요", 160, 96, 1, wrong > 0 ? 0xFFFF6B6B : show ? 0xFFFFD87A : 0xFF8FE0B0, 0);
			for (int i = 0; i < 3; i++) {
				g.disc(146 + i * 14, 117, 4.5f, 0xFF0D0F14);
				g.disc(146 + i * 14, 117, 3.5f, i < round ? 0xFF7CFFA0 : i == round ? 0xFFFFD87A : 0xFF3A3350);
			}
		}
	}

	// ───────────── 모기 잡기 ─────────────

	static final class Mosquito extends Mission {
		static final int NEED = 10, N = 5;
		final float[] x = new float[N], y = new float[N];
		private final float[] tx = new float[N], ty = new float[N], sp = new float[N];
		private final List<float[]> splat = new ArrayList<>();
		int hit;
		private float slap;

		Mosquito(long seed) {
			super("모기 잡기", "모기 10마리를 때려잡으세요", seed);
			for (int i = 0; i < N; i++) spawn(i);
		}

		private void spawn(int i) {
			x[i] = rnd.nextBoolean() ? 0 : 320;
			y[i] = 45 + rnd.nextFloat() * 120;
			aim(i);
		}

		private void aim(int i) {
			tx[i] = 30 + rnd.nextFloat() * 260;
			ty[i] = 48 + rnd.nextFloat() * 118;
			sp[i] = 55 + rnd.nextFloat() * 75;
		}

		@Override protected void down() {
			slap = 0.15f;
			int b = -1;
			float d = 17;
			for (int i = 0; i < N; i++) {
				float q = dist(mx, my, x[i], y[i]);
				if (q < d) { d = q; b = i; }
			}
			if (b < 0) {
				s("entity.player.attack.weak", 0.6f, 1.2f);
				return;
			}
			splat.add(new float[]{x[b], y[b], rnd.nextFloat() * 6});
			hit++;
			s("entity.player.attack.strong", 0.8f, 1.1f + hit * 0.05f);
			spawn(b);
			if (hit >= NEED) {
				done = true;
				good(1.6f);
			}
		}

		@Override protected void update(float dt) {
			slap -= dt;
			for (int i = 0; i < N; i++) {
				float d = dist(x[i], y[i], tx[i], ty[i]);
				if (d < 6) { aim(i); continue; }
				x[i] += (tx[i] - x[i]) / d * sp[i] * dt + sin(time * 9 + i * 2) * 26 * dt;
				y[i] += (ty[i] - y[i]) / d * sp[i] * dt + cos(time * 11 + i) * 30 * dt;
			}
		}

		private void bug(Pen g, int i) {
			float dir = tx[i] < x[i] ? -1 : 1, f = sin(time * 70 + i) * 5;
			g.push();
			g.move(x[i], y[i]);
			g.rotate(dir * -0.25f);
			for (int s = -1; s < 2; s += 2) {
				g.line(0, -2, s * 7, -10 + s * f, 5, 0xFF8A93A6);
				g.line(0, -2, s * 7, -10 + s * f, 3, 0xFFE8F2FF);
			}
			for (int k = -1; k < 2; k++) g.line(k * 4, 2, k * 6, 10, 1, 0xFF22222A);
			g.rect(-7, -2.5f, 14, 5, 0xFF33333B);
			g.rect(-4, -2.5f, 2, 5, 0xFFD9D9E2);
			g.rect(1, -2.5f, 2, 5, 0xFFD9D9E2);
			g.disc(dir * 8, -1, 3.5f, 0xFF22222A);
			g.rect(dir * 9 - 0.7f, -2.2f, 1.6f, 1.6f, 0xFFFF5555);
			g.line(dir * 10, 0, dir * 17, 5, 1.2f, 0xFF22222A);
			g.pop();
		}

		@Override public void draw(Pen g) {
			g.plate(10, 28, 300, 162, 0xFFE9D9B6, true);
			for (int i = 0; i < 12; i++) g.rect(18 + i * 25, 30, 8, 142, 0xFFE0CDA3);
			g.rect(12, 172, 296, 16, 0xFF9A6A40);
			g.rect(12, 172, 296, 2, 0xFF6E4728);
			g.plate(206, 46, 76, 56, 0xFF6E4728, false);
			g.rect(211, 51, 66, 46, 0xFF1B2A4A);
			g.disc(262, 64, 7, 0xFFFFF2B8);
			g.rect(242, 51, 3, 46, 0xFF6E4728);
			g.rect(211, 73, 66, 3, 0xFF6E4728);
			for (float[] p : splat) {
				g.push();
				g.move(p[0], p[1]);
				g.rotate(p[2]);
				g.disc(0, 0, 4.5f, 0xFFB3262C);
				g.disc(6, 3, 2, 0xFFB3262C);
				g.disc(-5, 5, 1.6f, 0xFFB3262C);
				g.rect(-4, -1, 8, 2, 0xFF2A2A30);
				g.line(0, 0, 5, -6, 1, 0xFF2A2A30);
				g.line(0, 0, -6, -4, 1, 0xFF2A2A30);
				g.pop();
			}
			for (int i = 0; i < N; i++) if (x[i] > 22 && x[i] < 298) bug(g, i);
			if (slap > 0) {
				float r = 9 + (0.15f - slap) * 90;
				g.ring(mx, my, r, r - 2, 0xD0FFFFFF);
			}
			g.rect(20, 34, 56, 15, 0xE0302018);
			g.text(hit + " / " + NEED, 48, 38, 1, 0xFFFFE6A8, 0);
		}
	}

	// ───────────── 나사 조이기 ─────────────

	static final class Bolts extends Mission {
		static final float[][] P = {{66, 68}, {254, 68}, {66, 150}, {254, 150}};
		static final float TURNS = 2.5f;
		final float[] tw = new float[4];
		private int grab = -1, notch;
		private float last;

		Bolts(long seed) {
			super("나사 조이기", "나사를 누른 채 시계 방향으로 빙글빙글", seed);
			for (int i = 0; i < 4; i++) tw[i] = rnd.nextFloat() * 0.6f;
		}

		private float ang() { return (float) Math.atan2(my - P[grab][1], mx - P[grab][0]); }

		@Override protected void down() {
			for (int i = 0; i < 4; i++) if (tw[i] < TURNS && dist(mx, my, P[i][0], P[i][1]) < 34) {
				grab = i;
				last = ang();
			}
		}

		@Override protected void up() { grab = -1; }

		@Override protected void drag() {
			if (grab < 0 || dist(mx, my, P[grab][0], P[grab][1]) < 4) return;
			float n = ang(), d = clamp(wrap(n - last), -0.7f, 0.7f);
			last = n;
			tw[grab] = clamp(tw[grab] + d / (2 * PI), 0, TURNS);
			int q = (int) (tw[grab] * 8);
			if (q != notch) {
				notch = q;
				s("block.iron_trapdoor.open", 0.25f, 1.7f);
			}
			if (tw[grab] < TURNS) return;
			int k = 0;
			for (float v : tw) if (v >= TURNS) k++;
			good(0.9f + k * 0.2f);
			s("block.anvil.land", 0.2f, 1.8f);
			grab = -1;
			done = k == 4;
		}

		@Override public void draw(Pen g) {
			g.plate(10, 28, 300, 162, 0xFF2A303B, true);
			float loose = 0;
			for (float v : tw) loose += 1 - v / TURNS;
			g.push();
			g.move(160, 109);
			g.rotate(sin(time * 23) * 0.004f * loose);   // 덜 조이면 판이 덜덜 떨림
			g.plate(-138, -76, 276, 152, 0xFF7D8AA3, false);
			for (int i = 0; i < 17; i++) g.rect(-134, -70 + i * 8.5f, 268, 1, i % 2 == 0 ? 0x14FFFFFF : 0x14000000);
			g.rect(-46, -27, 92, 54, 0xFF12141A);
			for (int i = 0; i < 15; i++) g.rect(-45 + i * 6, -26, 6, 52, i % 2 == 0 ? 0xFFFFC53D : 0xFF23262E);
			g.rect(-38, -13, 76, 26, 0xFF12141A);
			g.text("꽉 조여!", 0, -6, 1.4f, 0xFFFFC53D, 0);
			g.pop();
			for (int i = 0; i < 4; i++) {
				float k = tw[i] / TURNS, x = P[i][0], y = P[i][1], up = (1 - k) * 6;
				boolean ok = k >= 1;
				g.disc(x, y, 26, 0xFF3A4252);
				for (int a = 0; a < 40; a++) {
					float q = -PI / 2 + a / 40f * 2 * PI;
					g.line(x + cos(q) * 26, y + sin(q) * 26, x + cos(q) * 30, y + sin(q) * 30, 3, a / 40f < k ? ok ? 0xFF7CFFA0 : 0xFFFFC53D : 0xFF2A303B);
				}
				g.disc(x + up, y + up, 18, 0x60000000);
				g.push();
				g.move(x - up * 0.4f, y - up);
				g.rotate(tw[i] * 2 * PI);
				g.scale(1 + (1 - k) * 0.12f);
				int c = ok ? 0xFFB9E8C8 : 0xFFC7CFDC;
				for (int p = 0; p < 2; p++) for (int h = 0; h < 3; h++) {
					g.push();
					g.rotate(h * PI / 3);
					if (p == 0) g.rect(-18, -10.5f, 36, 21, 0xFF12141A); else g.rect(-16.5f, -9.5f, 33, 19, c);
					g.pop();
				}
				g.disc(0, 0, 11, Pen.shade(c, 0.8f));
				g.rect(-9, -2, 18, 4, 0xFF2A303B);
				g.rect(-2, -9, 4, 18, 0xFF2A303B);
				g.pop();
			}
		}
	}
}
