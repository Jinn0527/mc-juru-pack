package kr.jurumarble.ui.mission;

/** 미션: 전선 잇기 · 출입증 긁기 · 술 따르기 · 낙엽 치우기 */
final class MissionsA {
	private MissionsA() {}

	// ───────────── 전선 잇기 ─────────────

	static final class Wires extends Mission {
		private static final int[] COL = {RED, BLUE, YEL, 0xFFD65BE0};
		private static final String[] SYM = {"●", "■", "▲", "★"};
		final int[] left = {0, 1, 2, 3}, right = {0, 1, 2, 3};
		final boolean[] ok = new boolean[4];   // 왼쪽 칸 기준
		private int grab = -1, backI = -1;     // 끄는 중 / 놓쳐서 돌아가는 중
		private float backX, backY, backT;

		Wires(long seed) {
			super("끊어진 전선 잇기", "같은 색끼리 끌어서 이으세요", seed);
			shuffle(left);
			do shuffle(right); while (java.util.Arrays.equals(left, right));
		}

		private void shuffle(int[] a) {
			for (int i = 3; i > 0; i--) {
				int j = rnd.nextInt(i + 1), t = a[i];
				a[i] = a[j];
				a[j] = t;
			}
		}

		static float y(int i) { return 52 + i * 38; }

		int rightOf(int l) {
			for (int i = 0; i < 4; i++) if (right[i] == left[l]) return i;
			return 0;
		}

		@Override protected void down() {
			for (int i = 0; i < 4; i++) if (!ok[i] && mx < 92 && Math.abs(my - y(i)) < 15) {
				grab = i;
				backI = -1;
				click();
			}
		}

		@Override protected void up() {
			if (grab < 0) return;
			int at = -1;
			for (int i = 0; i < 4; i++) if (mx > 230 && Math.abs(my - y(i)) < 17) at = i;
			if (at == rightOf(grab)) {
				ok[grab] = true;
				int n = 0;
				for (boolean b : ok) if (b) n++;
				good(0.9f + n * 0.2f);
				done = n == 4;
			} else {
				if (at >= 0) bad();
				backI = grab;
				backT = 0;
				backX = mx;
				backY = my;
			}
			grab = -1;
		}

		@Override protected void update(float dt) { if (backI >= 0 && (backT += dt * 6) >= 1) backI = -1; }

		private void cable(Pen g, float x1, float y1, float x2, float y2, int c) {
			float k = Math.max(12, Math.abs(x2 - x1) * 0.5f), sag = Math.min(18, Math.abs(x2 - x1) * 0.09f);
			for (int pass = 0; pass < 3; pass++) {
				float px = x1, py = y1, up = pass == 2 ? 2 : 0;
				for (int i = 1; i <= 24; i++) {
					float t = i / 24f, u = 1 - t, a = u * u * u, b = 3 * u * u * t, d = 3 * u * t * t, e = t * t * t;
					float x = a * x1 + b * (x1 + k) + d * (x2 - k) + e * x2, y = a * y1 + b * (y1 + sag) + d * (y2 + sag) + e * y2;
					g.line(px, py - up, x, y - up, pass == 0 ? 11 : pass == 1 ? 8 : 1.6f, pass == 0 ? 0xFF0D0F14 : pass == 1 ? c : Pen.mix(c, 0xFFFFFFFF, 0.5f));
					px = x;
					py = y;
				}
			}
		}

		@Override public void draw(Pen g) {
			g.plate(10, 28, 300, 162, DARK, true);
			for (int i = 0; i < 8; i++) g.rect(88 + i * 19, 32, 1, 154, 0x14FFFFFF);
			for (int sd = 0; sd < 2; sd++) {
				g.plate(sd == 0 ? 12 : 264, 30, 44, 158, 0xFF39414F, false);
				for (int i = 0; i < 4; i++) {
					int c = sd == 0 ? left[i] : right[i];
					boolean lit = false;
					for (int l = 0; l < 4; l++) if (ok[l] && (sd == 0 ? l == i : rightOf(l) == i)) lit = true;
					float x = sd == 0 ? 44 : 244, cap = sd == 0 ? 44 : 258;
					g.rect(x, y(i) - 8, 32, 16, 0xFF0D0F14);
					g.rect(x + 1, y(i) - 7, 30, 14, 0xFFB98A4A);
					g.rect(x + 1, y(i) - 7, 30, 4, 0xFFE0B878);
					g.rect(cap, y(i) - 8, 18, 16, 0xFF0D0F14);
					g.rect(cap + 1, y(i) - 7, 16, 14, COL[c]);
					g.rect(cap + 1, y(i) - 7, 16, 3, Pen.mix(COL[c], 0xFFFFFFFF, 0.4f));
					float sx = sd == 0 ? 28 : 291;
					g.disc(sx, y(i), 11, 0xFF0D0F14);
					g.disc(sx, y(i), 9.5f, lit ? Pen.mix(COL[c], 0xFFFFFFFF, 0.2f) : Pen.shade(COL[c], 0.35f));
					g.text(SYM[c], sx, y(i) - 4, 1, lit ? 0xFFFFFFFF : COL[c], 0);
				}
			}
			for (int i = 0; i < 4; i++) {
				int c = COL[left[i]];
				if (ok[i]) cable(g, 62, y(i), 258, y(rightOf(i)), c);
				else if (grab == i) cable(g, 62, y(i), clamp(mx, 72, 262), clamp(my, 34, 184), c);
				else if (backI == i) cable(g, 62, y(i), backX + (84 - backX) * backT, backY + (y(i) - backY) * backT, c);
				else cable(g, 62, y(i), 84, y(i) + sin(time * 2 + i) * 1.5f, c);
			}
		}
	}

	// ───────────── 출입증 긁기 ─────────────

	static final class Card extends Mission {
		float cx = 84, cy = 158;
		boolean inSlot;
		private boolean grab;
		private float t0, gx, flash;
		private int state;   // 0 대기 1 성공 2 실패
		private String msg = "출입증을 꺼내세요";

		Card(long seed) { super("출입증 긁기", "눌러서 꺼낸 뒤, 알맞은 빠르기로 오른쪽 끝까지 쭉", seed); }

		@Override protected void down() {
			if (!inSlot) {
				if (Math.abs(mx - 84) < 52 && my > 124) {
					inSlot = true;
					msg = "긁어 주세요";
					s("item.book.page_turn", 1, 1.2f);
				}
			} else if (Math.abs(mx - cx) < 36 && Math.abs(my - cy) < 32 && cx < 80) {
				grab = true;
				gx = mx - cx;
				t0 = time;
				click();
			}
		}

		@Override protected void drag() {
			if (!grab) return;
			cx = clamp(Math.max(cx - 4, mx - gx), 58, 262);
			if (cx < 258) return;
			grab = false;
			float t = time - t0;
			if (t < 0.4f) fail("너무 빨라요!");
			else if (t > 1.4f) fail("너무 느려요!");
			else {
				state = 1;
				msg = "확인됐어요";
				good(1.6f);
				done = true;
			}
		}

		@Override protected void up() {
			if (grab && cx > 80) fail("끝까지 긁어 주세요");
			grab = false;
		}

		private void fail(String m) {
			state = 2;
			msg = m;
			flash = 1;
			bad();
		}

		@Override protected void update(float dt) {
			flash -= dt;
			if (state == 2 && flash < 0) state = 0;
			if (inSlot && !grab) {
				cx += (58 - cx) * Math.min(1, dt * 9);
				cy += (82 - cy) * Math.min(1, dt * 12);
			}
		}

		private void card(Pen g, float x, float y) {
			g.rect(x - 33, y - 21, 66, 42, 0xFF0D0F14);
			g.rect(x - 32, y - 20, 64, 40, 0xFFF3EBDD);
			g.rect(x - 32, y - 20, 64, 10, 0xFF2F6FDB);
			g.text("주루 출입증", x, y - 18.5f, 0.8f, 0xFFFFFFFF, 0);
			g.rect(x - 28, y - 7, 18, 22, 0xFFB9D4F2);
			g.rect(x - 23, y - 3, 8, 8, 0xFFE7B58C);
			g.rect(x - 24, y - 5, 10, 3, 0xFF5A3A22);
			g.rect(x - 26, y + 6, 14, 9, 0xFF3C9A5F);
			g.rect(x - 5, y - 4, 32, 2, 0xFF8D8577);
			g.rect(x - 5, y + 1, 24, 2, 0xFFB9B1A2);
			g.rect(x - 5, y + 6, 28, 2, 0xFFB9B1A2);
			g.rect(x + 18, y + 10, 9, 7, 0xFFE8B83A);
		}

		@Override public void draw(Pen g) {
			g.plate(16, 30, 288, 92, 0xFF3A4252, false);
			g.plate(28, 35, 196, 20, 0xFF0E1A14, true);
			g.text(msg, 126, 41, 1, state == 2 ? 0xFFFF6B6B : state == 1 ? 0xFF7CFFA0 : 0xFF8FE0B0, 0);
			for (int i = 0; i < 2; i++) {
				boolean on = state == (i == 0 ? 2 : 1);
				g.disc(246 + i * 26, 45, 9, 0xFF0D0F14);
				g.disc(246 + i * 26, 45, 7, i == 0 ? (on ? 0xFFFF4D4D : 0xFF4A1A1C) : on ? 0xFF4DFF88 : 0xFF17402A);
			}
			g.rect(18, 62, 284, 30, 0xFF0B0D12);
			if (inSlot) card(g, cx, cy);
			g.rect(16, 88, 288, 34, 0xFF12141A);
			g.rect(17, 89, 286, 32, 0xFF4C566A);
			g.rect(17, 89, 286, 2, 0xFF7D8AA3);
			for (int i = 0; i < 5; i++)
				g.text("▶", 108 + i * 26, 101, 1.2f, Pen.mix(0xFF39414F, 0xFFFFD87A, 0.3f + 0.7f * Math.max(0, sin(time * 5 - i * 0.8f))), 0);
			// 지갑
			g.plate(34, 146, 100, 44, 0xFF6B4226, false);
			if (!inSlot) card(g, 84, 150 + sin(time * 3) * 2);
			g.rect(35, 163, 98, 26, 0xFF7B4D2D);
			g.rect(35, 163, 98, 2, 0xFFA06B43);
			for (int i = 0; i < 12; i++) g.rect(39 + i * 8, 168, 4, 1, 0xFFC99A6B);
		}
	}

	// ───────────── 술 따르기 ─────────────

	static final class Pour extends Mission {
		static final float BAND = 0.06f;
		final float[] goal = new float[3], lv = new float[3];
		int cur;
		private float fail, speed;

		Pour(long seed) {
			super("술 따르기", "꾹 눌러 따르다가 노란 띠 안에서 손을 떼세요", seed);
			for (int i = 0; i < 3; i++) goal[i] = 0.45f + rnd.nextFloat() * 0.37f;
		}

		@Override protected void down() { if (fail <= 0) s("item.bucket.empty", 0.5f, 1.5f); }

		@Override protected void up() {
			speed = 0;
			if (cur > 2 || fail > 0 || Math.abs(lv[cur] - goal[cur]) > BAND) return;
			cur++;
			good(1 + cur * 0.2f);
			done = cur == 3;
		}

		@Override protected void update(float dt) {
			if (fail > 0) {
				fail -= dt;
				lv[cur] = fail <= 0 ? 0 : Math.max(0, lv[cur] - dt * 1.6f);
			} else if (held && cur < 3) {
				speed = Math.min(0.6f, speed + dt * 0.5f);
				lv[cur] += speed * dt;
				if (lv[cur] > goal[cur] + BAND) {
					fail = 0.8f;
					speed = 0;
					held = false;
					bad();
					s("entity.generic.splash", 0.5f, 1.5f);
				}
			}
		}

		@Override public void draw(Pen g) {
			g.plate(10, 28, 300, 162, 0xFF3B2A20, true);
			for (int i = 0; i < 6; i++) g.rect(12, 32 + i * 26, 296, 1, 0x30000000);
			g.rect(12, 172, 296, 16, 0xFF8A5A34);
			g.rect(12, 172, 296, 2, 0xFFB98050);
			float top = 90, full = 76, by = 168;
			for (int i = 0; i < 3; i++) {
				float x = 46 + i * 92, w = 46, l = lv[i] * full;
				g.rect(x + w, 104, 17, 46, 0xFF0D0F14);
				g.rect(x + w, 106, 14, 42, 0xFFC9DCE8);
				g.rect(x + w, 112, 8, 30, 0xFF3B2A20);
				g.rect(x - 4, top - 3, w + 8, 86, 0xFF0D0F14);
				g.rect(x - 3, top - 3, w + 6, 84, 0xFFC9DCE8);
				g.rect(x, top - 3, w, by - top + 3, 0xFF27333D);
				g.rect(x, by - l, w, l, 0xFFF0A020);
				g.rect(x, by - l, 8, l, 0xFFFFC65A);
				if (l > 3) {
					for (int b = 0; b < 5; b++) {
						float p = (time * 0.6f + b * 0.23f) % 1;
						if (p * l < l - 4) g.rect(x + 6 + b * 8, by - 2 - p * l, 1.5f, 1.5f, 0xFFFFE6A8);
					}
					float f = i < cur ? 9 : 4;
					g.rect(x, by - l - f + 2, w, f, 0xFFFFF6E0);
					if (i < cur) for (int b = 0; b < 5; b++) g.disc(x + 5 + b * 9, by - l - f + 2, 4, 0xFFFFF6E0);
				}
				if (i >= cur) {
					float gy = by - goal[i] * full;
					g.rect(x - 4, gy - BAND * full, w + 8, BAND * full * 2, i == cur ? 0x90FFE14D : 0x38FFE14D);
					g.rect(x - 11, gy - 1.5f, 7, 3, i == cur ? 0xFFFFE14D : 0xFF8A7A30);
				}
				g.rect(x + 3, top, 3, 66, 0x40FFFFFF);
				if (i < cur) {
					g.line(x + 13, 132, x + 20, 140, 5, 0xFF2E7D46);
					g.line(x + 20, 140, x + 34, 122, 5, 0xFF2E7D46);
				}
			}
			float tx = 69 + Math.min(cur, 2) * 92;   // 꼭지
			if (held && cur < 3 && fail <= 0) {
				float e = by - lv[cur] * full;
				g.rect(tx - 2.5f, 55, 5, e - 55, 0xFFF0A020);
				g.rect(tx - 1.5f, 55, 1.5f, e - 55, 0xFFFFD98A);
			}
			g.rect(12, 30, 296, 7, 0xFF0D0F14);
			g.rect(12, 30, 296, 5, 0xFFB98330);
			g.rect(12, 30, 296, 2, 0xFFFFDE8A);
			g.rect(tx - 14, 30, 28, 19, 0xFF0D0F14);
			g.rect(tx - 13, 31, 26, 17, 0xFFD9A441);
			g.rect(tx - 13, 31, 26, 4, 0xFFFFDE8A);
			g.rect(tx - 5, 48, 10, 9, 0xFF0D0F14);
			g.rect(tx - 4, 48, 8, 8, 0xFFB98330);
			if (fail > 0) {
				g.rect(84, 62, 152, 20, 0xE0200C0C);
				g.text("넘쳤어요! 다시", 160, 67, 1.3f, 0xFFFF8B7B, 0);
			}
		}
	}

	// ───────────── 낙엽 치우기 ─────────────

	static final class Leaves extends Mission {
		static final int N = 7;
		private static final int[] COL = {0xFFE07B2E, 0xFFC94F35, 0xFFD9B23A};
		private static final float[] SHAPE = {3, 7, 11, 13, 12, 9, 5};
		final float[] x = new float[N], y = new float[N];
		private final float[] vx = new float[N], vy = new float[N], rot = new float[N];
		final boolean[] out = new boolean[N];
		private int grab = -1;
		private float gx, gy;

		Leaves(long seed) {
			super("낙엽 치우기", "낙엽을 집어 왼쪽 구멍으로 던지세요", seed);
			for (int i = 0; i < N; i++) {
				x[i] = 110 + rnd.nextFloat() * 175;
				y[i] = 48 + rnd.nextFloat() * 122;
				rot[i] = rnd.nextFloat() * 6;
			}
		}

		@Override protected void down() {
			float best = 20;
			for (int i = 0; i < N; i++) if (!out[i] && dist(mx, my, x[i], y[i]) < best) {
				best = dist(mx, my, x[i], y[i]);
				grab = i;
			}
			if (grab < 0) return;
			gx = x[grab] - mx;
			gy = y[grab] - my;
			s("block.grass.step", 0.8f, 1.2f);
		}

		@Override protected void up() { grab = -1; }

		@Override protected void update(float dt) {
			dt = Math.min(dt, 0.05f);
			int left = 0;
			for (int i = 0; i < N; i++) {
				if (out[i]) continue;
				if (i == grab) {
					float nx = clamp(mx + gx, 18, 300), ny = clamp(my + gy, 40, 178), k = Math.max(dt, 0.004f);
					vx[i] = vx[i] * 0.6f + (nx - x[i]) / k * 0.4f;
					vy[i] = vy[i] * 0.6f + (ny - y[i]) / k * 0.4f;
					x[i] = nx;
					y[i] = ny;
				} else {
					float d = Math.max(20, dist(x[i], y[i], 30, 109));
					if (d < 90) {   // 구멍이 빨아들임
						vx[i] += (30 - x[i]) / d * 420 * dt;
						vy[i] += (109 - y[i]) / d * 420 * dt;
					}
					vx[i] = clamp(vx[i], -700, 700);
					vy[i] = clamp(vy[i], -700, 700);
					x[i] += vx[i] * dt;
					y[i] += vy[i] * dt;
					float f = (float) Math.exp(-dt * 2.2f);
					vx[i] *= f;
					vy[i] *= f;
					rot[i] += vx[i] * dt * 0.04f;
					boolean hole = y[i] > 74 && y[i] < 144;
					if (!hole && x[i] < 66) { x[i] = 66; vx[i] = Math.abs(vx[i]) * 0.5f; }
					if (x[i] > 298) { x[i] = 298; vx[i] *= -0.5f; }
					if (y[i] < 42) { y[i] = 42; vy[i] *= -0.5f; }
					if (y[i] > 176) { y[i] = 176; vy[i] *= -0.5f; }
				}
				if (x[i] < 46 && y[i] > 70 && y[i] < 148) {
					out[i] = true;
					if (grab == i) grab = -1;
					s("entity.item.pickup", 0.7f, 0.8f + i * 0.08f);
				} else left++;
			}
			if (left == 0) {
				done = true;
				good(1.6f);
			}
		}

		private void leaf(Pen g, int i) {
			int c = COL[i % 3], v = Pen.shade(c, 0.58f);
			g.push();
			g.move(x[i], y[i]);
			g.rotate(rot[i]);
			if (i == grab) g.scale(1.15f);
			for (int r = 0; r < 7; r++) g.rect(-SHAPE[r] - 1, -15 + r * 4, SHAPE[r] * 2 + 2, 6, 0xFF3B1E12);
			g.rect(-1.5f, 10, 3, 13, 0xFF3B1E12);
			for (int r = 0; r < 7; r++) g.rect(-SHAPE[r], -14 + r * 4, SHAPE[r] * 2, 4, r < 3 ? Pen.shade(c, 1.15f) : c);
			g.rect(-0.7f, -12, 1.4f, 34, v);
			for (int s = -1; s < 2; s += 2) {
				g.line(0, -2, s * 7, -8, 1.2f, v);
				g.line(0, 6, s * 8, 0, 1.2f, v);
			}
			g.pop();
		}

		@Override public void draw(Pen g) {
			g.plate(10, 28, 300, 162, 0xFF4B5563, true);
			for (int i = 0; i < 9; i++) for (int j = 0; j < 6; j++) {
				g.rect(58 + i * 28, 33 + j * 26, 25, 23, 0xFF3C4552);
				g.rect(58 + i * 28, 33 + j * 26, 25, 1, 0xFF2C333D);
			}
			g.rect(12, 30, 40, 158, 0xFF39414F);
			g.rect(50, 30, 3, 158, 0xFF1B2028);
			g.rect(12, 70, 41, 78, 0xFF0A0C10);
			for (int i = 0; i < 4; i++) g.rect(12, 78 + i * 19, 41, 3, 0xFF171B22);
			for (int i = 0; i < 4; i++) {   // 바람
				float p = (time * 0.8f + i * 0.25f) % 1;
				g.rect(112 - p * 66, 84 + i * 16, 14 * (1 - p) + 4, 1, (int) (130 * (1 - Math.abs(p - 0.5f) * 2)) << 24 | 0xFFFFFF);
			}
			int n = 0;
			for (int i = 0; i < N; i++) if (out[i]) n++; else if (i != grab) leaf(g, i);
			if (grab >= 0) leaf(g, grab);
			g.rect(262, 33, 44, 14, 0xD01B2028);
			g.text(n + " / " + N, 284, 36, 1, 0xFFFFFFFF, 0);
		}
	}
}
