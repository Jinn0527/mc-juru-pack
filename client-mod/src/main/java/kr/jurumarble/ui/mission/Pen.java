package kr.jurumarble.ui.mission;

/** 미션 그리기 도구. 마크(MissionScreen)와 미리보기(tools/mission)가 각각 구현. 좌표는 판 기준 320×218, 색은 ARGB */
public interface Pen {
	void rect(float x, float y, float w, float h, int c);
	/** size 1 = 글자 높이 8. align: -1 왼쪽, 0 가운데, 1 오른쪽 */
	void text(String s, float x, float y, float size, int c, int align);
	void push();
	void pop();
	void move(float x, float y);
	void rotate(float rad);
	void scale(float k);
	void sound(String id, float vol, float pitch);

	default void disc(float cx, float cy, float r, int c) { ring(cx, cy, r, 0, c); }

	/** 도트 느낌 원 (안쪽 반지름 in 은 비움) */
	default void ring(float cx, float cy, float r, float in, int c) {
		float st = r > 12 ? 1 : 0.5f;
		for (float y = -r + st / 2; y < r; y += st) {
			float o = (float) Math.sqrt(Math.max(0, r * r - y * y)), i = in > Math.abs(y) ? (float) Math.sqrt(in * in - y * y) : 0;
			o = Math.round(o / st) * st;
			i = Math.round(i / st) * st;
			if (i <= 0) rect(cx - o, cy + y - st / 2, o * 2, st, c);
			else {
				rect(cx - o, cy + y - st / 2, o - i, st, c);
				rect(cx + i, cy + y - st / 2, o - i, st, c);
			}
		}
	}

	/** 꼭짓점이 위아래인 육각형 */
	default void hex(float cx, float cy, float r, int c) {
		for (float y = -r; y < r; y++) {
			float w = r * 0.866f * Math.min(1, (r - Math.abs(y + 0.5f)) * 2 / r);
			rect(cx - w, cy + y, w * 2, 1.05f, c);
		}
	}

	default void line(float x1, float y1, float x2, float y2, float th, int c) {
		float dx = x2 - x1, dy = y2 - y1;
		push();
		move(x1, y1);
		rotate((float) Math.atan2(dy, dx));
		rect(-th * 0.2f, -th / 2, (float) Math.sqrt(dx * dx + dy * dy) + th * 0.4f, th, c);
		pop();
	}

	/** 볼록(in = 오목)한 판 */
	default void plate(float x, float y, float w, float h, int c, boolean in) {
		rect(x, y, w, h, 0xFF12141A);
		rect(x + 1, y + 1, w - 2, h - 2, shade(c, in ? 0.6f : 1.35f));
		rect(x + 2, y + 2, w - 3, h - 3, shade(c, in ? 1.2f : 0.6f));
		rect(x + 2, y + 2, w - 4, h - 4, c);
	}

	static int shade(int c, float k) {
		int r = Math.min(255, (int) ((c >> 16 & 255) * k)), g = Math.min(255, (int) ((c >> 8 & 255) * k)), b = Math.min(255, (int) ((c & 255) * k));
		return c & 0xFF000000 | r << 16 | g << 8 | b;
	}

	static int mix(int a, int b, float t) {
		int o = 0;
		for (int s = 0; s < 32; s += 8) {
			int x = a >>> s & 255, y = b >>> s & 255;
			o |= (int) (x + (y - x) * t) << s;
		}
		return o;
	}
}
