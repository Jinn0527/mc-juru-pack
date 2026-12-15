package kr.jurumarble.ui.mission;

import java.util.ArrayList;
import java.util.List;

/** 스켈드 작업 1: 운석 · 원자로 시동 · 번호 누르기 · 방패 · 항로 · 조종간 · 쓰레기 · 배전기 */
final class MissionsC {
	private MissionsC() {}

	// ───────────── 운석 파괴 ─────────────

	static final class Asteroids extends Mission {
		static final int NEED = 20, N = 6;
		final float[] x = new float[N], y = new float[N];
		private final float[] vx = new float[N], vy = new float[N], r = new float[N], rot = new float[N];
		private final List<float[]> boom = new ArrayList<>();
		int hit;
		private float aimX = 160, aimY = 109, shot;

		Asteroids(long seed) {
			super("운석 파괴", "날아오는 운석을 눌러 쏘세요", seed);
			for (int i = 0; i < N; i++) {
				spawn(i);
				x[i] -= rnd.nextFloat() * 200;
			}
		}

		private void spawn(int i) {
			x[i] = 325 + rnd.nextFloat() * 60;
			y[i] = 46 + rnd.nextFloat() * 124;
			vx[i] = -60 - rnd.nextFloat() * 75;
			vy[i] = (109 - y[i]) * 0.2f * (rnd.nextFloat() - 0.3f);
			r[i] = 8 + rnd.nextFloat() * 7;
		}

		@Override protected void down() {
			if (my < 28 || my > 190) return;
			aimX = mx;
			aimY = my;
			shot = 0.14f;
			s("entity.blaze.shoot", 0.25f, 1.9f);
			for (int i = 0; i < N; i++) if (dist(mx, my, x[i], y[i]) < r[i] + 5) {
				boom.add(new float[]{x[i], y[i], r[i], 0});
				s("entity.generic.explode", 0.25f, 1.6f);
				spawn(i);
				if (++hit >= NEED) {
					done = true;
					good(1.6f);
				}
				return;
			}
		}

		@Override protected void update(float dt) {
			shot -= dt;
			for (int i = 0; i < N; i++) {
				x[i] += vx[i] * dt;
				y[i] += vy[i] * dt;
				rot[i] += dt * (i % 2 == 0 ? 1.3f : -0.9f);
				if (x[i] < -5) spawn(i);
			}
			boom.removeIf(b -> (b[3] += dt * 3) > 1);
		}

		@Override public void draw(Pen g) {
			g.plate(10, 28, 300, 162, 0xFF0B2A1C, true);
			for (int i = 0; i < 40; i++) g.rect(14 + i * 73 % 290, 32 + i * 47 % 152, 1, 1, 0x80B8FFD6);
			for (int i = 1; i < 10; i++) g.rect(10 + i * 30, 30, 1, 158, 0x1846FF9A);
			for (int i = 1; i < 6; i++) g.rect(12, 28 + i * 27, 296, 1, 0x1846FF9A);
			for (int i = 0; i < N; i++) {
				if (x[i] < 26 || x[i] > 294) continue;
				g.push();
				g.move(x[i], y[i]);
				g.rotate(rot[i]);
				for (int p = 0; p < 2; p++) {
					float q = r[i] - p * 1.6f;
					int c = p == 0 ? 0xFF052013 : 0xFF2F8A5C;
					g.disc(0, 0, q, c);
					g.disc(q * 0.45f, -q * 0.4f, q * 0.72f, c);
					g.disc(-q * 0.5f, q * 0.35f, q * 0.68f, c);
				}
				g.disc(-r[i] * 0.2f, -r[i] * 0.2f, r[i] * 0.28f, 0xFF1B5C3B);
				g.disc(r[i] * 0.4f, r[i] * 0.25f, r[i] * 0.2f, 0xFF1B5C3B);
				g.pop();
			}
			for (float[] b : boom) {
				int a = (int) (255 * (1 - b[3])) << 24;
				g.ring(b[0], b[1], b[2] * (1 + b[3] * 1.6f), b[2] * b[3] * 2, a | 0xE8FFD0);
				for (int k = 0; k < 6; k++) g.disc(b[0] + cos(k * 1.05f) * b[3] * 26, b[1] + sin(k * 1.05f) * b[3] * 26, 2.5f * (1 - b[3]) + 0.6f, a | 0x7CFFB0);
			}
			if (shot > 0) {
				g.line(14, 188, aimX, aimY, 2.5f, 0xFFB8FFD6);
				g.line(306, 188, aimX, aimY, 2.5f, 0xFFB8FFD6);
			}
			float ax = clamp(aimX, 14, 306), ay = clamp(aimY, 32, 186);
			g.rect(12, ay, 296, 1, 0x7046FF9A);
			g.rect(ax, 30, 1, 158, 0x7046FF9A);
			g.ring(ax, ay, 13, 11, 0xFF7CFFB0);
			g.rect(16, 33, 70, 14, 0xD0052013);
			g.text("파괴 " + hit + " / " + NEED, 51, 36.5f, 1, 0xFFB8FFD6, 0);
		}
	}

	// ───────────── 원자로 시동 ─────────────

	static final class Reactor extends Mission {
		static final float STEP = 0.42f;
		static final int ROUNDS = 5;
		final int[] seq = new int[ROUNDS];
		int round, at;
		boolean show = true;
		private float t = -0.8f, litT, wrong;
		private int lit = -1, press = -1;

		Reactor(long seed) {
			super("원자로 시동", "왼쪽에 켜진 순서대로 오른쪽 단추를 누르세요", seed);
			for (int i = 0; i < ROUNDS; i++) do seq[i] = rnd.nextInt(9); while (i > 0 && seq[i] == seq[i - 1]);
		}

		static float cx(int sd, int i) { return (sd == 0 ? 43 : 197) + i % 3 * 40; }
		static float cy(int i) { return 82 + i / 3 * 40; }

		@Override protected void update(float dt) {
			if ((litT -= dt) <= 0) {
				lit = -1;
				press = -1;
			}
			wrong -= dt;
			if (!show || wrong > 0) return;
			int b = (int) Math.floor(t / STEP);
			t += dt;
			int n = (int) Math.floor(t / STEP);
			if (n == b || n < 0) return;
			if (n <= round) {
				lit = seq[n];
				litT = 0.3f;
				s("block.note_block.bit", 0.7f, 0.7f + lit * 0.12f);
			} else {
				show = false;
				at = 0;
			}
		}

		@Override protected void down() {
			if (show || wrong > 0) return;
			for (int i = 0; i < 9; i++) if (Math.abs(mx - cx(1, i)) < 19 && Math.abs(my - cy(i)) < 19) {
				press = i;
				litT = 0.2f;
				if (seq[at] != i) {
					bad();
					wrong = 0.8f;
					round = 0;
					show = true;
					t = -0.4f;
					return;
				}
				s("block.note_block.bit", 0.7f, 0.7f + i * 0.12f);
				if (++at <= round) return;
				if (++round == ROUNDS) {
					done = true;
					good(1.6f);
				} else {
					show = true;
					t = -0.7f;
				}
				return;
			}
		}

		@Override public void draw(Pen g) {
			g.plate(10, 28, 300, 162, 0xFF59636F, false);
			for (int sd = 0; sd < 2; sd++) {
				float x0 = sd == 0 ? 18 : 172;
				g.plate(x0, 34, 130, 150, 0xFF39414D, true);
				for (int i = 0; i < ROUNDS; i++) {
					g.disc(x0 + 25 + i * 20, 48, 6, 0xFF12151B);
					boolean on = sd == 0 ? i < round || i == round && show : i < (show ? 0 : at);
					g.disc(x0 + 25 + i * 20, 48, 4.6f, on ? 0xFF6BFF8E : 0xFF1E4A2B);
				}
				for (int i = 0; i < 9; i++) {
					float x = cx(sd, i), y = cy(i);
					if (sd == 0) {
						g.rect(x - 18, y - 18, 36, 36, 0xFF0A0D12);
						g.rect(x - 16, y - 16, 32, 32, lit == i ? 0xFF59B8FF : 0xFF10161E);
						if (lit == i) g.rect(x - 11, y - 11, 22, 22, 0xFFB6E2FF);
					} else {
						int c = wrong > 0 ? 0xFFC23A3E : show ? 0xFF6C7683 : press == i ? 0xFF59B8FF : 0xFFC4CDD8;
						g.plate(x - 18, y - 18, 36, 36, c, press == i);
						if (!show && press != i && Math.abs(mx - x) < 18 && Math.abs(my - y) < 18) g.rect(x - 16, y - 16, 32, 32, 0x40FFFFFF);
					}
				}
			}
		}
	}

	// ───────────── 번호 순서대로 누르기 ─────────────

	static final class Manifolds extends Mission {
		final int[] num = new int[10];
		int next = 1;
		private float wrong;

		Manifolds(long seed) {
			super("원자로 번호판", "1부터 10까지 순서대로 누르세요", seed);
			for (int i = 0; i < 10; i++) num[i] = i + 1;
			for (int i = 9; i > 0; i--) {
				int j = rnd.nextInt(i + 1), t = num[i];
				num[i] = num[j];
				num[j] = t;
			}
		}

		static float cx(int i) { return 52 + i % 5 * 54; }
		static float cy(int i) { return 80 + i / 5 * 58; }

		@Override protected void update(float dt) { wrong -= dt; }

		@Override protected void down() {
			if (wrong > 0) return;
			for (int i = 0; i < 10; i++) if (Math.abs(mx - cx(i)) < 25 && Math.abs(my - cy(i)) < 27 && num[i] >= next) {
				if (num[i] != next) {
					bad();
					wrong = 0.6f;
					next = 1;
					return;
				}
				s("block.note_block.bit", 0.7f, 0.7f + next * 0.1f);
				if (++next > 10) {
					done = true;
					good(1.6f);
				}
				return;
			}
		}

		@Override public void draw(Pen g) {
			g.plate(10, 28, 300, 162, 0xFF2C3440, true);
			g.plate(18, 42, 284, 134, 0xFF49545F, false);
			for (int i = 0; i < 10; i++) {
				boolean ok = num[i] < next, over = !ok && wrong <= 0 && Math.abs(mx - cx(i)) < 25 && Math.abs(my - cy(i)) < 27;
				g.plate(cx(i) - 25, cy(i) - 27, 50, 54, wrong > 0 ? 0xFFB5393D : ok ? 0xFF2E8B57 : over ? 0xFF8FC4EE : 0xFF6BA4D4, ok);
				g.text("" + num[i], cx(i) + 1, cy(i) - 11, 3, 0x60000000, 0);
				g.text("" + num[i], cx(i), cy(i) - 12, 3, ok ? 0xFFB5FFCF : 0xFFFFFFFF, 0);
			}
		}
	}

	// ───────────── 방패 켜기 ─────────────

	static final class Shields extends Mission {
		final boolean[] on = new boolean[7];

		Shields(long seed) {
			super("방패 켜기", "빨간 칸을 눌러 전부 하얗게 켜세요", seed);
			java.util.Arrays.fill(on, true);
			int n = 3 + rnd.nextInt(3);
			while (n > 0) {
				int i = rnd.nextInt(7);
				if (on[i]) {
					on[i] = false;
					n--;
				}
			}
		}

		static float cx(int i) { return i == 0 ? 160 : 160 + cos((i - 1) * PI / 3 + PI / 6) * 49; }
		static float cy(int i) { return i == 0 ? 109 : 109 + sin((i - 1) * PI / 3 + PI / 6) * 49; }

		@Override protected void down() {
			for (int i = 0; i < 7; i++) if (dist(mx, my, cx(i), cy(i)) < 24) {
				on[i] = !on[i];
				s(on[i] ? "block.beacon.activate" : "block.beacon.deactivate", 0.5f, 1.8f);
				int n = 0;
				for (boolean b : on) if (b) n++;
				if (n == 7) {
					done = true;
					good(1.6f);
				}
				return;
			}
		}

		@Override public void draw(Pen g) {
			g.plate(10, 28, 300, 162, 0xFF1B2230, true);
			for (int i = 0; i < 30; i++) g.rect(14 + i * 97 % 290, 32 + i * 59 % 152, 1, 1, 0x70FFFFFF);
			g.ring(160, 109, 80, 77, 0xFF3B4A66);
			for (int i = 0; i < 7; i++) {
				float p = 0.75f + 0.25f * sin(time * 5 + i);
				g.hex(cx(i), cy(i), 29, 0xFF0C1018);
				g.hex(cx(i), cy(i), 26, on[i] ? 0xFFBFD9F5 : Pen.mix(0xFF7A1D22, 0xFFE5484D, p));
				g.hex(cx(i), cy(i), 20, on[i] ? 0xFFEAF5FF : Pen.mix(0xFF9A2A30, 0xFFFF6E6E, p));
			}
		}
	}

	// ───────────── 항로 설정 ─────────────

	static final class Chart extends Mission {
		final float[] px = new float[5], py = new float[5];
		float t;
		private boolean grab;

		Chart(long seed) {
			super("항로 설정", "우주선을 끌어 점선을 따라 끝까지 가세요", seed);
			for (int i = 0; i < 5; i++) {
				px[i] = 38 + i * 61;
				do py[i] = 56 + rnd.nextFloat() * 106; while (i > 0 && Math.abs(py[i] - py[i - 1]) < 25);
			}
		}

		float x(float t) {
			int i = Math.min(3, (int) t);
			return px[i] + (px[i + 1] - px[i]) * (t - i);
		}

		float y(float t) {
			int i = Math.min(3, (int) t);
			return py[i] + (py[i + 1] - py[i]) * (t - i);
		}

		@Override protected void down() {
			if (dist(mx, my, x(t), y(t)) < 18) {
				grab = true;
				click();
			}
		}

		@Override protected void up() { grab = false; }

		@Override protected void drag() {
			if (!grab) return;
			for (int k = 0; k < 60; k++) {   // 길 위에서 마우스 쪽으로 조금씩 앞으로만
				float n = Math.min(4, t + 0.02f);
				if (dist(mx, my, x(n), y(n)) >= dist(mx, my, x(t), y(t))) break;
				if ((int) n > (int) t) s("block.note_block.bit", 0.6f, 0.9f + n * 0.2f);
				t = n;
				if (t >= 3.99f) {
					done = true;
					good(1.6f);
					return;
				}
			}
			if (dist(mx, my, x(t), y(t)) > 34) grab = false;
		}

		@Override public void draw(Pen g) {
			g.plate(10, 28, 300, 162, 0xFF10315A, true);
			for (int i = 1; i < 15; i++) g.rect(10 + i * 20, 30, 1, 158, 0x1C8FC8FF);
			for (int i = 1; i < 8; i++) g.rect(12, 28 + i * 20, 296, 1, 0x1C8FC8FF);
			for (int i = 0; i < 24; i++) g.rect(14 + i * 89 % 290, 32 + i * 61 % 152, 1.5f, 1.5f, 0x90DDEEFF);
			for (float q = 0; q < 4; q += 0.1f) {
				boolean gone = q < t;
				g.line(x(q), y(q), x(q + 0.055f), y(q + 0.055f), 2.2f, gone ? 0xFF7CFFA0 : 0xFFB8D8F5);
			}
			for (int i = 0; i < 5; i++) {
				g.disc(px[i], py[i], 8, 0xFF0A1E38);
				g.ring(px[i], py[i], 7, 4.5f, i <= t ? 0xFF7CFFA0 : 0xFFDCEBFA);
				if (i == 4) g.ring(px[i], py[i], 11 + sin(time * 5) * 1.5f, 9.5f + sin(time * 5) * 1.5f, 0xFFFFC53D);
			}
			int i = Math.min(3, (int) t);
			g.push();
			g.move(x(t), y(t));
			g.rotate((float) Math.atan2(py[i + 1] - py[i], px[i + 1] - px[i]));
			if (grab) g.scale(1.2f);
			for (int k = 0; k < 12; k++) g.rect(-9 + k * 1.7f, -8 + k * 0.65f - 1, 2.6f, 18 - k * 1.3f, 0xFF0A1E38);
			for (int k = 0; k < 11; k++) g.rect(-7.5f + k * 1.5f, -6.5f + k * 0.58f, 1.8f, 13 - k * 1.16f, 0xFFF3F7FC);
			g.rect(-11, -3, 4, 6, sin(time * 30) > 0 ? 0xFFFFA63D : 0xFFFF6B3D);
			g.pop();
		}
	}

	// ───────────── 조종간 맞추기 ─────────────

	static final class Steer extends Mission {
		float x, y;
		private float gx, gy;
		private boolean grab;

		Steer(long seed) {
			super("조종간 맞추기", "조준점을 끌어 한가운데에 놓으세요", seed);
			float a = rnd.nextFloat() * 2 * PI;
			x = 160 + cos(a) * 62;
			y = 109 + sin(a) * 56;
		}

		@Override protected void down() {
			if (dist(mx, my, x, y) > 26) return;
			grab = true;
			gx = x - mx;
			gy = y - my;
			click();
		}

		@Override protected void drag() {
			if (!grab) return;
			x = clamp(mx + gx, 88, 232);
			y = clamp(my + gy, 37, 181);
		}

		@Override protected void up() {
			if (!grab) return;
			grab = false;
			if (dist(x, y, 160, 109) > 5) return;
			x = 160;
			y = 109;
			done = true;
			good(1.6f);
		}

		@Override public void draw(Pen g) {
			g.plate(10, 28, 300, 162, 0xFF222B38, true);
			g.disc(160, 109, 79, 0xFF0B1220);
			g.disc(160, 109, 76, 0xFF123A66);
			for (int i = 1; i < 4; i++) g.ring(160, 109, i * 20, i * 20 - 1, 0x608FC8FF);
			g.rect(84, 108.5f, 152, 1, 0x608FC8FF);
			g.rect(159.5f, 33, 1, 152, 0x608FC8FF);
			boolean near = dist(x, y, 160, 109) < 5;
			int c = near ? 0xFF7CFFA0 : 0xFFFFFFFF;
			float w = (float) Math.sqrt(Math.max(0, 76 * 76 - (y - 109) * (y - 109))), h = (float) Math.sqrt(Math.max(0, 76 * 76 - (x - 160) * (x - 160)));
			g.rect(160 - w, y - 0.7f, w * 2, 1.4f, c);
			g.rect(x - 0.7f, 109 - h, 1.4f, h * 2, c);
			g.ring(x, y, 13, 10.5f, c);
			g.disc(x, y, 3, near ? c : 0xFFFF5A5F);
		}
	}

	// ───────────── 쓰레기 비우기 ─────────────

	static final class Trash extends Mission {
		static final float TOP = 62, BOT = 158;
		float ly = TOP;
		private final float[][] junk = new float[16][];
		private float hold;
		private boolean grab;

		Trash(long seed) {
			super("쓰레기 비우기", "손잡이를 아래로 당긴 채 기다리세요", seed);
			for (int i = 0; i < junk.length; i++) junk[i] = new float[]{48 + rnd.nextFloat() * 140, 174 - i / 5 * 18 - rnd.nextFloat() * 8, rnd.nextFloat() * 6, rnd.nextInt(4), 0};
		}

		@Override protected void down() {
			if (Math.abs(mx - 266) < 32 && Math.abs(my - ly) < 20) {
				grab = true;
				s("block.lever.click", 0.6f, 0.8f);
			}
		}

		@Override protected void drag() { if (grab) ly = clamp(my, TOP, BOT); }
		@Override protected void up() { grab = false; }

		@Override protected void update(float dt) {
			if (!grab) ly += (TOP - ly) * Math.min(1, dt * 10);
			if (ly < BOT - 6) return;
			if ((int) (hold * 6) != (int) ((hold + dt) * 6)) s("block.gravel.break", 0.5f, 0.7f + rnd.nextFloat() * 0.4f);
			hold += dt;
			for (int i = 0; i < junk.length; i++) if (hold > i * 0.09f) {
				junk[i][4] += 420 * dt;
				junk[i][1] += junk[i][4] * dt;
				junk[i][2] += dt * 4;
			}
			if (hold > 2.2f) {
				done = true;
				good(1.6f);
			}
		}

		@Override public void draw(Pen g) {
			g.plate(10, 28, 300, 162, 0xFF4A5467, false);
			g.plate(24, 36, 190, 150, 0xFF141922, true);
			boolean open = ly > BOT - 6;
			for (float[] j : junk) {
				if (j[1] > 178) continue;
				g.push();
				g.move(j[0], j[1]);
				g.rotate(j[2]);
				switch ((int) j[3]) {
					case 0 -> { g.rect(-9, -9, 18, 18, 0xFF2E7D46); g.rect(-7, -7, 14, 5, 0xFF56B876); }
					case 1 -> { g.rect(-5, -10, 10, 20, 0xFFB8C2CF); g.rect(-5, -4, 10, 8, 0xFFE5484D); }
					case 2 -> { g.disc(0, 0, 8, 0xFF8A5A34); g.disc(-2, -2, 4, 0xFFB98050); }
					default -> { g.rect(-11, -6, 22, 12, 0xFFE9E2CF); g.rect(-8, -3, 14, 1.5f, 0xFF9A9280); g.rect(-8, 1, 10, 1.5f, 0xFF9A9280); }
				}
				g.pop();
			}
			float o = open ? Math.min(1, hold * 6) * 84 : 0;   // 바닥 문
			for (int sd = 0; sd < 2; sd++) {
				float x = sd == 0 ? 26 - o : 119 + o;
				float a = Math.max(26, x), b = Math.min(212, x + 93);
				for (float q = a; q < b; q += 6) g.rect(q, 180, Math.min(6, b - q), 5, (int) (q / 6) % 2 == 0 ? 0xFFFFC53D : 0xFF23262E);
			}
			g.plate(236, 40, 60, 138, 0xFF2A303B, true);
			g.rect(261, 52, 10, 114, 0xFF0C0F14);
			g.rect(262, 62, 8, Math.max(0, ly - 62), 0xFF8B97AD);
			g.plate(240, ly - 9, 52, 18, grab ? 0xFFFF6E6E : RED, false);
			g.rect(246, ly - 3, 40, 2, 0x60FFFFFF);
			g.rect(40, 40, 158 * clamp(hold / 2.2f, 0, 1), 3, 0xFF7CFFA0);
		}
	}

	// ───────────── 배전기 맞추기 ─────────────

	static final class Distributor extends Mission {
		private static final int[] COL = {YEL, BLUE, 0xFF5AD1C8};
		final float[] a = new float[3];
		int cur;
		private float wrong;

		Distributor(long seed) {
			super("배전기 맞추기", "돌아가는 점이 오른쪽 홈에 올 때 단추를 누르세요", seed);
			for (int i = 0; i < 3; i++) a[i] = 1 + rnd.nextFloat() * 4;
		}

		static float y(int i) { return 57 + i * 52; }

		@Override protected void update(float dt) {
			wrong -= dt;
			for (int i = cur; i < 3; i++) a[i] = (a[i] + dt * (2.2f + i * 0.5f)) % (2 * PI);
		}

		boolean hit() { return cur < 3 && Math.abs(wrap(a[cur])) < 0.38f; }

		@Override protected void down() {
			if (cur > 2 || wrong > 0 || Math.abs(mx - 252) > 34 || Math.abs(my - y(cur)) > 18) return;
			if (!hit()) {
				bad();
				wrong = 0.4f;
				cur = 0;
				return;
			}
			a[cur] = 0;
			cur++;
			good(0.9f + cur * 0.2f);
			done = cur == 3;
		}

		@Override public void draw(Pen g) {
			g.plate(10, 28, 300, 162, 0xFF3A4252, true);
			for (int i = 0; i < 3; i++) {
				boolean ok = i < cur, now = i == cur;
				int c = wrong > 0 ? RED : COL[i];
				g.disc(80, y(i), 24, 0xFF0D0F14);
				g.disc(80, y(i), 22, Pen.shade(c, 0.45f));
				g.ring(80, y(i), 19, 13, ok || now ? c : Pen.shade(c, 0.6f));
				g.disc(80, y(i), 7, 0xFF1A1F28);
				g.disc(80 + cos(a[i]) * 16, y(i) + sin(a[i]) * 16, 6, 0xFF0D0F14);
				g.disc(80 + cos(a[i]) * 16, y(i) + sin(a[i]) * 16, 4.5f, 0xFFFFFFFF);
				g.rect(101, y(i) - 6, 12, 12, 0xFF0D0F14);
				g.rect(102, y(i) - 5, 10, 10, ok ? 0xFF7CFFA0 : 0xFFB98A4A);
				g.rect(112, y(i) - 2, 84, 4, ok ? c : 0xFF1A1F28);
				g.rect(124, y(i) - 9, 62, 18, 0xFF0D0F14);
				float fill = ok ? 1 : now ? 0.25f + 0.75f * Math.max(0, 1 - Math.abs(wrap(a[i])) / 2.2f) : 0.1f;
				g.rect(126, y(i) - 7, 58 * fill, 14, c);
				g.plate(218, y(i) - 16, 68, 32, ok ? 0xFF2E8B57 : now ? 0xFFE6ECF5 : 0xFF59636F, ok);
				g.text(ok ? "✔" : "누르기", 252, y(i) - 4, 1, ok ? 0xFFB5FFCF : 0xFF232833, 0);
			}
		}
	}
}
