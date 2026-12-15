package kr.jurumarble.ui.mission;

/** 사보타지 고치기 창: 정전(스위치) · 산소(암호) · 원자로(손바닥). 통신은 MissionsB.Radio 를 그대로 씀 */
final class MissionsE {
	private MissionsE() {}

	// ───────────── 정전: 스위치 다섯 개를 전부 올리기 ─────────────

	static final class Lights extends Mission {
		private final boolean[] on = new boolean[5];
		private final float[] y = new float[5];
		private float glow;

		Lights(long seed) {
			super("불 켜기", "스위치를 눌러 초록불 다섯 개를 모두 켜세요", seed);
			int off = 0;
			for (int i = 0; i < 5; i++) if (!(on[i] = rnd.nextInt(5) < 2)) off++;
			for (int i = 0; off < 3; i++) if (on[i]) { on[i] = false; off++; }
			for (int i = 0; i < 5; i++) y[i] = on[i] ? 1 : 0;
		}

		static float x(int i) { return 52 + i * 54; }

		@Override protected void down() {
			for (int i = 0; i < 5; i++) if (Math.abs(mx - x(i)) < 24 && my > 88 && my < 176) {
				on[i] = !on[i];
				s("block.lever.click", 0.8f, on[i] ? 0.8f : 0.55f);
				boolean all = true;
				for (boolean b : on) all &= b;
				if (all) { done = true; good(1.5f); }
			}
		}

		@Override protected void update(float dt) {
			int n = 0;
			for (int i = 0; i < 5; i++) { y[i] += ((on[i] ? 1 : 0) - y[i]) * Math.min(1, dt * 18); if (on[i]) n++; }
			glow += (n / 5f - glow) * Math.min(1, dt * 6);
		}

		@Override public void draw(Pen g) {
			g.plate(10, 28, 300, 162, 0xFF3A4150, false);
			g.plate(22, 36, 276, 36, 0xFF0E1116, true);
			float f = glow * (0.85f + 0.15f * sin(time * 31) * sin(time * 7));
			for (int i = 0; i < 24; i++) g.rect(28 + i * 11, 42, 8, 24, (int) (40 + 210 * f) << 24 | 0xFFE89A);   // 밝아지는 전구 띠
			for (int i = 0; i < 5; i++) {
				float x = x(i), k = y[i];
				g.disc(x, 84, 5.5f, 0xFF12141A);
				g.disc(x, 84, 4, on[i] ? GRN : 0xFF4A2226);
				g.plate(x - 15, 94, 30, 80, 0xFF20252F, true);
				g.rect(x - 2.5f, 102, 5, 64, 0xFF0B0D11);
				float h = 152 - 36 * k;
				g.rect(x - 11, h - 10, 22, 20, 0xFF0D0F14);
				g.rect(x - 10, h - 9, 20, 18, on[i] ? 0xFFE9EDF5 : 0xFF98A2B5);
				g.rect(x - 10, h - 9, 20, 4, 0x50FFFFFF);
				for (int j = 0; j < 3; j++) g.rect(x - 7, h - 3 + j * 4, 14, 1.4f, 0x60000000);
			}
		}
	}

	// ───────────── 산소: 쪽지에 적힌 암호 누르기 ─────────────

	static final class Code extends Mission {
		private final String code;
		private String typed = "";
		private float wrong;
		private int press = -1;

		Code(long seed) {
			super("산소 암호", "쪽지에 적힌 번호를 누르고 ✔", seed);
			StringBuilder b = new StringBuilder();
			for (int i = 0; i < 5; i++) b.append(rnd.nextInt(10));
			code = b.toString();
		}

		/** 1~9, 10 = 지우기, 11 = 0, 12 = 확인 */
		static float kx(int i) { return 176 + (i - 1) % 3 * 34; }
		static float ky(int i) { return 78 + (i - 1) / 3 * 28; }

		@Override protected void down() {
			for (int i = 1; i <= 12; i++) if (Math.abs(mx - kx(i)) < 15 && Math.abs(my - ky(i)) < 12) {
				press = i;
				if (i == 10) { typed = ""; s("block.note_block.hat", 0.7f, 0.8f); }
				else if (i == 12) {
					if (typed.equals(code)) { done = true; good(1.5f); } else { typed = ""; wrong = 0.7f; bad(); }
				} else if (typed.length() < 5) { typed += i == 11 ? 0 : i; s("block.note_block.bit", 0.5f, 1 + i * 0.05f); }
			}
		}

		@Override protected void up() { press = -1; }
		@Override protected void update(float dt) { wrong = Math.max(0, wrong - dt); }

		@Override public void draw(Pen g) {
			g.plate(10, 28, 300, 162, 0xFF2B4A52, false);
			g.push();
			g.move(76, 108);
			g.rotate(-0.07f);
			g.rect(-44, -34, 92, 72, 0x50000000);
			g.rect(-46, -36, 92, 72, 0xFFF6E58A);
			g.rect(-46, -36, 92, 9, 0xFFE4CF62);
			g.text("오늘의 암호", 0, -20, 0.9f, 0xFF6B5A1A, 0);
			g.text(code, 0, -4, 2, 0xFF33290A, 0);
			g.pop();
			float sh = wrong > 0 ? sin(time * 70) * 3 * wrong : 0;
			g.plate(156, 34, 110, 152, 0xFF1C2129, false);
			g.plate(162 + sh, 40, 98, 22, wrong > 0 ? 0xFF3A0E12 : 0xFF0B1F17, true);
			g.text(wrong > 0 ? "틀렸어요" : typed + (time % 1 < 0.5f && typed.length() < 5 ? "_" : ""), 211 + sh, 46, 1.3f, wrong > 0 ? 0xFFFF6A6A : 0xFF7CFFA0, 0);
			for (int i = 1; i <= 12; i++) {
				float x = kx(i), y = ky(i) + (press == i ? 1.5f : 0);
				g.rect(x - 14.5f, ky(i) - 11, 29, 24, 0xFF0B0D11);
				g.rect(x - 13.5f, y - 11, 27, 21, i == 10 ? 0xFFB03A40 : i == 12 ? 0xFF2F9E55 : 0xFF66738C);
				g.rect(x - 13.5f, y - 11, 27, 3, 0x40FFFFFF);
				g.text(i == 10 ? "✖" : i == 12 ? "✔" : String.valueOf(i == 11 ? 0 : i), x, y - 4.5f, 1.1f, 0xFFFFFFFF, 0);
			}
		}
	}

	// ───────────── 원자로: 손바닥을 대고 있기 (두 곳이 같이여야 풀림, 판정은 서버) ─────────────

	static final class Hands extends Mission {
		private float scan;

		Hands(long seed) { super("원자로 멈추기", "손바닥을 꾹 누르고 있으세요. 반대쪽도 같이 눌러야 해요", seed); }

		@Override public boolean holding() { return held && !done && Math.abs(mx - 160) < 52 && my > 40 && my < 176; }
		@Override public void other(boolean on) { if (on && !twin) good(1.2f); twin = on; }
		private boolean twin;

		@Override protected void update(float dt) {
			scan += dt;
			if (holding() && (int) (scan * 3) != (int) ((scan - dt) * 3)) s("block.note_block.hat", 0.4f, 1.6f);
		}

		@Override public void draw(Pen g) {
			boolean h = holding();
			int c = h ? twin ? 0xFF7CFFA0 : 0xFFFFE14D : 0xFFFF6A6A;
			g.plate(10, 28, 300, 162, 0xFF3A1D24, false);
			g.plate(104, 36, 112, 146, 0xFF100A0E, true);
			for (int i = 0; i < 9; i++) g.rect(108, 46 + i * 15, 104, 1, 0x30FFFFFF);
			g.push();
			g.move(160, 122);
			int s = h ? c : 0xFF7E2A34;
			float[][] f = {{-25, -22, 11, 34, -0.16f}, {-10, -34, 11, 44, -0.04f}, {5, -32, 11, 42, 0.05f}, {20, -20, 10, 32, 0.17f}};   // 손가락 넷
			for (float[] q : f) {
				g.push();
				g.move(q[0] + q[2] / 2, 0);
				g.rotate(q[4]);
				g.rect(-q[2] / 2, q[1] - 14, q[2], q[3] + 6, s);
				g.disc(0, q[1] - 14, q[2] / 2, s);
				g.pop();
			}
			g.rect(-26, -8, 56, 42, s);
			g.disc(-14, 34, 12, s);
			g.disc(18, 34, 12, s);
			g.rect(-14, 34, 32, 12, s);
			g.push();
			g.move(28, 22);
			g.rotate(0.75f);
			g.rect(-5, -32, 12, 34, s);
			g.disc(1, -32, 6, s);
			g.pop();
			g.pop();
			if (h) {
				float y = 42 + 130 * (0.5f + 0.5f * sin(scan * 4));
				g.rect(106, y - 5, 108, 10, 0x40FFFFFF);
				g.rect(106, y - 1, 108, 2, c);
			}
			for (int i = 0; i < 2; i++) {
				float x = i == 0 ? 57 : 263;
				boolean ok = i == 0 ? h : twin;
				g.disc(x, 92, 17, 0xFF100A0E);
				g.disc(x, 92, 14, ok ? 0xFF46C36F : 0xFF5A1C24);
				g.disc(x - 4, 87, 4, 0x50FFFFFF);
				g.text(i == 0 ? "내 손" : "반대쪽", x, 118, 1, 0xFFFFE6E6, 0);
				g.text(ok ? "누르는 중" : "기다리는 중", x, 132, 0.85f, ok ? 0xFF7CFFA0 : 0xFFFF9A9A, 0);
			}
		}
	}
}
