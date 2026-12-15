package kr.jurumarble.ui.mission;

/** 스켈드 작업 2: 전력 돌리기/받기 · 자료 받기/올리기 · 신체검사 · 시료 검사 · 연료 · 엔진 정렬 */
final class MissionsD {
	private MissionsD() {}

	// ───────────── 전력 돌리기 (전기실) ─────────────

	static final class Divert extends Mission {
		static final String[] ROOM = {"아래 엔진", "위 엔진", "무기실", "방패실", "항해실", "통신실", "산소실", "보안실"};
		static final float TOP = 66, MID = 112;
		final int pick;
		float y = MID;
		private boolean grab;

		Divert(long seed, String room) {
			super("전력 돌리기", room + " 손잡이를 끝까지 올리세요", seed);
			int p = 0;
			for (int i = 0; i < 8; i++) if (ROOM[i].equals(room)) p = i;
			pick = p;
		}

		static float x(int i) { return 37 + i * 35; }

		@Override protected void down() {
			if (Math.abs(mx - x(pick)) < 17 && Math.abs(my - y) < 16) {
				grab = true;
				click();
			}
		}

		@Override protected void up() { grab = false; }

		@Override protected void drag() {
			if (!grab) return;
			y = clamp(my, TOP, 158);
			if (y > TOP + 1) return;
			done = true;
			s("block.beacon.power_select", 0.6f, 1.5f);
			good(1.6f);
		}

		@Override public void draw(Pen g) {
			g.plate(10, 28, 300, 162, 0xFF333B49, true);
			float up = (MID - y) / (MID - TOP);
			for (int i = 0; i < 8; i++) {
				boolean on = i == pick;
				float ky = on ? y : MID + Math.max(0, up) * 22, p = clamp(on ? 0.5f + up * 0.5f : 0.5f - up * 0.3f, 0, 1);
				g.rect(x(i) - 13, 34, 26, 18, 0xFF0D0F14);   // 전기 물결
				float py = 43;
				for (int k = 1; k <= 12; k++) {
					float v = 43 + sin(k * 1.4f + time * (6 + p * 14)) * 7 * p;
					g.line(x(i) - 13 + k * 2, py, x(i) - 11 + k * 2, v, 1.4f, on ? 0xFFFFE14D : 0xFF8A7A30);
					py = v;
				}
				g.rect(x(i) - 4, 58, 8, 108, 0xFF0D0F14);
				g.rect(x(i) - 2, ky, 4, 164 - ky, on ? 0xFFFFC53D : 0xFF6B5A28);
				g.plate(x(i) - 14, ky - 8, 28, 16, on ? grab ? 0xFFFF8A8A : RED : 0xFF6C7683, false);
				g.rect(x(i) - 9, ky - 1, 18, 2, 0x60000000);
				g.text(ROOM[i], x(i), 174, 0.72f, on ? 0xFFFFE14D : 0xFF8B97AD, 0);
			}
		}
	}

	// ───────────── 전력 받기 (각 방) ─────────────

	static final class Accept extends Mission {
		private float turn = -1;

		Accept(long seed) { super("전력 받기", "가운데 스위치를 눌러 전기를 이으세요", seed); }

		@Override protected void down() {
			if (turn < 0 && dist(mx, my, 160, 109) < 38) {
				turn = 0;
				s("block.lever.click", 0.8f, 0.8f);
			}
		}

		@Override protected void update(float dt) {
			if (turn < 0 || (turn += dt * 2.4f) < 1.5f) return;
			done = true;
			s("block.beacon.power_select", 0.6f, 1.5f);
			good(1.6f);
		}

		@Override public void draw(Pen g) {
			g.plate(10, 28, 300, 162, 0xFF333B49, true);
			float k = clamp(turn, 0, 1), flow = clamp((turn - 1) * 2, 0, 1);
			for (int i = 0; i < 4; i++) {
				float y = 58 + i * 34, b = 109 + (i - 1.5f) * 12;
				for (int pass = 0; pass < 2; pass++) {
					int l = pass == 0 ? 0xFF0D0F14 : YEL, r = pass == 0 ? 0xFF0D0F14 : flow > 0 ? YEL : 0xFF5A4E22;
					float th = pass == 0 ? 8 : 4.5f;
					g.line(12, y, 80, y, th, l);
					g.line(80, y, 122, b, th, l);
					g.line(198, b, 240, y, th, r);
					g.line(240, y, 308, y, th, r);
				}
				float q = (time * 0.9f + i * 0.25f) % 1;
				g.disc(12 + q * 66, y, 3.2f, 0xFFFFFFFF);
				if (flow > 0) g.disc(242 + q * 64, y, 3.2f, 0xFFFFFFFF);
			}
			g.disc(160, 109, 44, 0xFF0D0F14);
			g.disc(160, 109, 41, 0xFF8B97AD);
			g.disc(160, 109, 35, 0xFF59636F);
			g.push();
			g.move(160, 109);
			g.rotate((1 - k) * PI / 2);
			g.rect(-38, -10, 76, 20, 0xFF0D0F14);
			g.rect(-36, -8, 72, 16, k >= 1 ? 0xFFFFE14D : 0xFFC9D3E0);
			g.rect(-36, -8, 72, 4, 0x70FFFFFF);
			g.pop();
		}
	}

	// ───────────── 자료 받기 / 올리기 ─────────────

	static final class Data extends Mission {
		static final float SEC = 8.5f;
		private static final String[] LEFT = {"9일 23시간", "18시간 4분", "3시간 12분", "47분 10초", "2초", "51초", "12초", "5초", "1초"};
		private final boolean up;
		private float t = -1;

		Data(long seed, boolean up) {
			super(up ? "자료 올리기" : "자료 받기", up ? "관리실 서버로 보냅니다. 끝날 때까지 기다리세요" : "단추를 누르고 끝날 때까지 기다리세요", seed);
			this.up = up;
		}

		@Override protected void down() {
			if (t < 0 && Math.abs(mx - 160) < 48 && Math.abs(my - 160) < 15) {
				t = 0;
				click();
			}
		}

		@Override protected void update(float dt) {
			if (t < 0) return;
			if ((int) (t * 3) != (int) ((t + dt) * 3)) s("block.note_block.hat", 0.25f, 1.6f);
			t += dt;
			if (t < SEC) return;
			done = true;
			good(1.6f);
		}

		private static void folder(Pen g, float x, float y, int c, String n) {
			g.rect(x - 30, y - 24, 26, 10, 0xFF0D0F14);
			g.rect(x - 28, y - 22, 22, 10, Pen.shade(c, 0.8f));
			g.rect(x - 30, y - 17, 60, 42, 0xFF0D0F14);
			g.rect(x - 28, y - 15, 56, 38, c);
			g.rect(x - 28, y - 15, 56, 5, Pen.mix(c, 0xFFFFFFFF, 0.35f));
			g.text(n, x, y + 1, 1, 0xFF232833, 0);
		}

		@Override public void draw(Pen g) {
			g.plate(10, 28, 300, 162, 0xFF1D2B3E, true);
			for (int i = 0; i < 8; i++) g.rect(12, 34 + i * 19, 296, 1, 0x148FC8FF);
			if (t >= 0) for (int i = 0; i < 4; i++) {   // 날아가는 종이
				float p = (t * 0.7f + i * 0.25f) % 1, x = 82 + p * 156, y = 76 - sin(p * PI) * 30;
				g.push();
				g.move(x, y);
				g.rotate(sin(p * 6 + i) * 0.3f);
				g.rect(-9, -11, 18, 22, 0xFF0D0F14);
				g.rect(-8, -10, 16, 20, 0xFFF3F7FC);
				for (int k = 0; k < 4; k++) g.rect(-5, -6 + k * 4, 10, 1, 0xFF8B97AD);
				g.pop();
			}
			folder(g, 58, 82, YEL, up ? "태블릿" : "본부");
			folder(g, 262, 82, 0xFF7FB8F0, up ? "본부" : "태블릿");
			if (t < 0) {
				boolean over = Math.abs(mx - 160) < 48 && Math.abs(my - 160) < 15;
				g.plate(112, 145, 96, 30, over ? 0xFF6BE08F : GRN, false);
				g.text(up ? "올리기" : "받기", 160, 154, 1.5f, 0xFF0F2A1B, 0);
			} else {
				float p = clamp(t / SEC, 0, 1);
				g.rect(40, 140, 240, 18, 0xFF0D0F14);
				g.rect(42, 142, 236, 14, 0xFF2A3B52);
				g.rect(42, 142, 236 * p, 14, GRN);
				g.rect(42, 142, 236 * p, 4, 0xFF9CFFBC);
				g.text((int) (p * 100) + "%", 160, 145, 1, 0xFFFFFFFF, 0);
				g.text("남은 시간: " + LEFT[Math.min(LEFT.length - 1, (int) (p * LEFT.length))], 160, 166, 1, 0xFFB9D4F2, 0);
			}
		}
	}

	// ───────────── 신체검사 ─────────────

	static final class Scan extends Mission {
		static final float SEC = 10;
		private final String[] info;

		Scan(long seed, String who) {
			super("신체검사", "가만히 서 계세요. 검사하고 있어요", seed);
			info = new String[]{"이름: " + (who.isEmpty() ? "승무원" : who), "키: " + (110 + rnd.nextInt(80)) + "cm", "몸무게: " + (40 + rnd.nextInt(55)) + "kg",
					"혈액형: " + new String[]{"A형", "B형", "O형", "AB형"}[rnd.nextInt(4)], "술 마신 양: " + (1 + rnd.nextInt(9)) + "잔"};
		}

		@Override protected void update(float dt) {
			if ((int) (time * 2) != (int) ((time - dt) * 2)) s("block.note_block.bit", 0.3f, 1.2f);
			if (time < SEC) return;
			done = true;
			good(1.6f);
		}

		@Override public void draw(Pen g) {
			g.plate(10, 28, 300, 162, 0xFF10241F, true);
			g.plate(20, 36, 108, 146, 0xFF0B3A30, true);
			for (int i = 0; i < 9; i++) g.rect(22, 44 + i * 16, 104, 1, 0x2046FFB0);
			float scan = 44 + (0.5f - 0.5f * cos(time * 1.6f)) * 122;
			float[][] body = {{-13, 50, 26, 26}, {-13, 78, 26, 40}, {-27, 78, 12, 38}, {15, 78, 12, 38}, {-13, 120, 12, 42}, {1, 120, 12, 42}};
			for (float[] b : body) {
				g.rect(74 + b[0] - 1, b[1] - 1, b[2] + 2, b[3] + 2, 0xFF06201A);
				for (float q = 0; q < b[3]; q += 2) g.rect(74 + b[0], b[1] + q, b[2], 2, b[1] + q < scan ? 0xFF4DFFB0 : 0xFF1E7A5C);
			}
			g.rect(67, 60, 4, 4, 0xFF06201A);
			g.rect(77, 60, 4, 4, 0xFF06201A);
			g.rect(22, scan - 1, 104, 2, 0xFFD8FFEF);
			g.rect(22, scan - 7, 104, 6, 0x3046FFB0);
			for (int i = 0; i < info.length; i++) {
				int n = (int) clamp((time - 0.6f - i * 1.5f) * 12, 0, info[i].length());
				if (n > 0) g.text(info[i].substring(0, n), 142, 44 + i * 20, 1.15f, 0xFF9CFFD6, -1);
			}
			float p = clamp(time / SEC, 0, 1);
			g.rect(140, 152, 158, 14, 0xFF06201A);
			g.rect(142, 154, 154 * p, 10, 0xFF4DFFB0);
			g.text("검사 중… " + Math.max(0, (int) Math.ceil(SEC - time)) + "초", 219, 170, 1, 0xFF9CFFD6, 0);
		}
	}

	// ───────────── 시료 검사 ─────────────

	static final class Sample extends Mission {
		static final float FILL = 2.5f, WAIT = 10;
		int phase;   // 0 시작 전 1 채우기 2 기다리기 3 고르기
		int odd;
		private float t, wrong;

		Sample(long seed) {
			super("시료 검사", "시작을 누르고, 빨갛게 변한 시료를 고르세요", seed);
			odd = rnd.nextInt(5);
		}

		static float x(int i) { return 72 + i * 44; }

		@Override protected void down() {
			if (phase == 0 && Math.abs(mx - 160) < 44 && Math.abs(my - 175) < 11) {
				phase = 1;
				t = 0;
				click();
			} else if (phase == 3) for (int i = 0; i < 5; i++) if (Math.abs(mx - x(i)) < 18 && Math.abs(my - 175) < 11) {
				if (i == odd) {
					done = true;
					good(1.6f);
				} else {
					bad();
					wrong = 1;
					phase = 0;
					odd = rnd.nextInt(5);
				}
			}
		}

		@Override protected void update(float dt) {
			wrong -= dt;
			if (phase == 0 || phase == 3) return;
			int b = (int) t;
			t += dt;
			if (phase == 1 && t > FILL) {
				phase = 2;
				t = 0;
			} else if (phase == 2) {
				if ((int) t != b) s("block.note_block.hat", 0.3f, 1.4f);
				if (t > WAIT) {
					phase = 3;
					good(1.2f);
				}
			}
		}

		@Override public void draw(Pen g) {
			g.plate(10, 28, 300, 162, 0xFFB9C4D0, false);
			g.plate(34, 34, 252, 128, 0xFF3F5568, true);
			g.rect(36, 36, 248, 10, 0xFF59636F);
			float head = phase == 1 ? 72 + clamp(t / FILL, 0, 1) * 176 : 72;   // 채우는 바늘
			g.rect(head - 11, 40, 22, 16, 0xFF0D0F14);
			g.rect(head - 9, 42, 18, 12, 0xFFE6ECF5);
			g.rect(head - 1.5f, 54, 3, 10, 0xFF8B97AD);
			for (int i = 0; i < 5; i++) {
				float x = x(i), lv = phase == 0 ? 0 : phase == 1 ? clamp((t / FILL * 4 - i) * 2 + 0.4f, 0, 1) : 1;
				g.rect(x - 11, 70, 22, 78, 0xFF0D0F14);
				g.rect(x - 9, 70, 18, 76, 0xFFD5E6F2);
				int c = phase == 3 && i == odd ? 0xFFE5484D : 0xFF4FA8F0;
				g.rect(x - 9, 146 - 58 * lv, 18, 58 * lv, c);
				if (lv > 0) g.rect(x - 9, 146 - 58 * lv, 18, 3, Pen.mix(c, 0xFFFFFFFF, 0.5f));
				if (phase >= 2) for (int b = 0; b < 3; b++) {
					float p = (time * 0.5f + b * 0.33f + i * 0.17f) % 1;
					g.rect(x - 5 + b * 4, 142 - p * 50, 1.6f, 1.6f, 0xB0FFFFFF);
				}
				g.rect(x - 7, 72, 3, 70, 0x60FFFFFF);
				if (phase == 3) {
					boolean over = Math.abs(mx - x) < 18 && Math.abs(my - 175) < 11;
					g.plate(x - 18, 164, 36, 22, over ? 0xFFFFFFFF : 0xFFE6ECF5, false);
					g.text("고르기", x, 171, 0.9f, 0xFF232833, 0);
				}
			}
			g.rect(34, 150, 252, 10, 0xFF2A3B4A);
			if (phase == 0) {
				g.plate(116, 164, 88, 22, GRN, false);
				g.text(wrong > 0 ? "틀렸어요! 다시" : "시작", 160, 171, 1, 0xFF0F2A1B, 0);
			} else if (phase < 3) g.text(phase == 1 ? "시료를 넣는 중…" : "기다리세요 " + (int) Math.ceil(WAIT - t) + "초", 160, 170, 1.2f, 0xFF232833, 0);
		}
	}

	// ───────────── 연료 ─────────────

	static final class Fuel extends Mission {
		private final boolean engine;
		float lv;

		Fuel(long seed, boolean engine) {
			super(engine ? "엔진에 연료 넣기" : "연료통 채우기", "빨간 단추를 꾹 눌러 가득 채우세요", seed);
			this.engine = engine;
		}

		boolean pushing() { return held && dist(mx, my, 266, 140) < 30; }

		@Override protected void update(float dt) {
			if (!pushing()) return;
			if ((int) (lv * 12) != (int) ((lv + dt * 0.3f) * 12)) s("item.bucket.fill", 0.25f, 0.8f + lv * 0.8f);
			lv += dt * 0.3f;
			if (lv < 1) return;
			lv = 1;
			done = true;
			good(1.6f);
		}

		@Override public void draw(Pen g) {
			g.plate(10, 28, 300, 162, 0xFF3A4252, true);
			boolean on = pushing();
			if (engine) {
				g.plate(36, 50, 168, 122, 0xFF59636F, false);
				for (int i = 0; i < 6; i++) g.rect(46 + i * 26, 56, 14, 4, 0xFF39414D);
				g.plate(56, 70, 128, 88, 0xFF12151B, true);
				g.rect(59, 155 - 82 * lv, 122, 82 * lv, 0xFFE0A52E);
				g.rect(59, 155 - 82 * lv, 122, 3, 0xFFFFDE8A);
				for (int i = 0; i < 3; i++) g.rect(59, 94 + i * 20, 20, 1.5f, 0xFFFFFFFF);
				g.disc(120, 114, 18, 0xFF0D0F14);
				g.disc(120, 114, 16, 0xFF8B97AD);
				for (int i = 0; i < 3; i++) g.line(120, 114, 120 + cos(time * (on ? 9 : 0.6f) + i * 2.1f) * 15, 114 + sin(time * (on ? 9 : 0.6f) + i * 2.1f) * 15, 4, 0xFF39414D);
			} else {
				g.rect(84, 44, 60, 12, 0xFF0D0F14);
				g.rect(86, 46, 56, 10, 0xFFC23A3E);
				g.rect(64, 56, 118, 120, 0xFF0D0F14);
				g.rect(66, 58, 114, 116, RED);
				g.rect(66, 58, 114, 5, 0xFFFF8A8A);
				g.rect(84, 72, 78, 92, 0xFF0D0F14);
				g.rect(86, 74, 74, 88, 0xFF2A1416);
				g.rect(86, 162 - 88 * lv, 74, 88 * lv, 0xFFE0A52E);
				g.rect(86, 162 - 88 * lv, 74, 3, 0xFFFFDE8A);
				for (int i = 1; i < 5; i++) g.rect(86, 74 + i * 17.6f, 14, 1.5f, 0xB0FFFFFF);
			}
			g.line(114, 40, 114, 50, 7, 0xFF0D0F14);
			g.line(114, 40, 114, 50, 4, on ? 0xFFE0A52E : 0xFF59636F);
			g.line(114, 40, 240, 40, 7, 0xFF0D0F14);   // 호스
			g.line(114, 40, 240, 40, 4, on ? 0xFFE0A52E : 0xFF59636F);
			g.line(240, 40, 240, 108, 7, 0xFF0D0F14);
			g.line(240, 40, 240, 108, 4, on ? 0xFFE0A52E : 0xFF59636F);
			g.plate(230, 98, 72, 80, 0xFF59636F, false);
			g.disc(266, 140, 27, 0xFF0D0F14);
			g.disc(266, 140 + (on ? 1.5f : 0), 24, on ? 0xFFB5393D : RED);
			if (!on) g.disc(262, 133, 8, 0x40FFFFFF);
			g.disc(248, 107, 4, lv >= 1 ? 0xFF7CFFA0 : on ? 0xFFFFE14D : 0xFF39414D);
			g.text((int) (lv * 100) + "%", 274, 103, 1, 0xFFFFFFFF, 0);
		}
	}

	// ───────────── 엔진 출력 정렬 ─────────────

	static final class Align extends Mission {
		float v;
		private boolean grab;

		Align(long seed) {
			super("엔진 정렬", "오른쪽 손잡이를 움직여 불꽃을 가운데 선에 맞추세요", seed);
			v = (0.35f + rnd.nextFloat() * 0.6f) * (rnd.nextBoolean() ? 1 : -1);
		}

		static float hy(float v) { return 109 + v * 60; }
		static float hx(float v) { return 270 + v * v * 14; }

		@Override protected void down() {
			if (dist(mx, my, hx(v), hy(v)) < 22) {
				grab = true;
				click();
			}
		}

		@Override protected void drag() { if (grab) v = clamp((my - 109) / 60, -1, 1); }

		@Override protected void up() {
			if (!grab) return;
			grab = false;
			if (Math.abs(v) > 0.06f) return;
			v = 0;
			done = true;
			good(1.6f);
		}

		@Override public void draw(Pen g) {
			g.plate(10, 28, 300, 162, 0xFF141B28, true);
			for (int i = 0; i < 30; i++) g.rect(14 + i * 97 % 220, 32 + i * 59 % 152, 1, 1, 0x70FFFFFF);
			for (int i = 0; i < 14; i++) g.rect(16 + i * 17, 108, 10, 2, 0xFF46C36F);
			g.push();
			g.move(196, 109);
			g.rotate(v * 0.42f);
			boolean ok = Math.abs(v) < 0.06f;
			for (int i = 0; i < 12; i++) {   // 불꽃
				float w = 92 - i * 1, f = (12 - i) * 1.1f + sin(time * 40 + i) * 0.8f;
				g.rect(-58 - i * 9, -f / 2, 10, f, ok ? 0xFF7CFFA0 : Pen.mix(0xFFFFF2B8, 0xFFFF6B3D, i / 12f));
			}
			g.rect(-50, -27, 62, 54, 0xFF0D0F14);
			g.rect(-48, -25, 58, 50, 0xFF7D8AA3);
			g.rect(-48, -25, 58, 8, 0xFFA9B6CC);
			g.rect(-58, -20, 12, 40, 0xFF0D0F14);
			g.rect(-56, -18, 10, 36, 0xFF39414D);
			for (int i = 0; i < 3; i++) g.rect(-38 + i * 15, -12, 8, 28, 0xFF4A5467);
			g.pop();
			for (int i = -10; i <= 10; i++) g.rect(hx(i / 10f) - 2, hy(i / 10f) - 4, 4, 8, i == 0 ? 0xFF46C36F : 0xFF39414D);
			g.disc(hx(v), hy(v), 14, 0xFF0D0F14);
			g.disc(hx(v), hy(v), 12, grab ? 0xFFFF8A8A : RED);
			g.disc(hx(v) - 3, hy(v) - 4, 4, 0x50FFFFFF);
		}
	}
}
