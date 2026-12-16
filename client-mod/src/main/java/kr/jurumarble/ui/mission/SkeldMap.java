package kr.jurumarble.ui.mission;

import java.util.ArrayList;
import java.util.List;

/**
 * 우주선 지도 (맵: JuruStarship 루나 2.6). 내 지도 = 내 위치와 할 일 자리, 관리실 지도 = 방마다 몇 명인지.
 * 좌표는 맵 왼쪽 위(서버가 보내는 ox, oz) 기준 칸. 방 순서는 플러그인 Missions.ROOMS 와 같아야 함.
 */
public final class SkeldMap extends Mission {
	public static final String[] ROOM = {"식당", "무기실", "산소실", "항해실", "방패실", "통신실", "창고", "관리실", "전기실", "아래 엔진", "보안실", "원자로", "위 엔진", "의무실"};
	private static final int[][] AT = {{96, 25}, {138, 23}, {123, 44}, {171, 48}, {138, 81}, {116, 95}, {90, 83}, {117, 63}, {65, 70}, {28, 77}, {45, 49}, {10, 51}, {28, 26}, {65, 43}};
	private static final String PLAN = ";;82 25;81 27;80 29;79 31;78 33;77 35;76 37;75 39;74 41;73 43;73 44 128 11;73 45 128 12;73 46 128 13;22 16 73 47 128 14;21 17 73 47 128 15;2"
			+ "0 18 73 47 128 16;19 19 73 47 128 17;18 20 73 47 128 18;18 129;18 130;18 130;18 130;18 130;18 130;18 130;18 130;18 20 58 7 73 47 128 20;18 2"
			+ "0 58 7 73 47 128 20;18 20 58 7 73 47 129 19;18 20 52 18 73 47 130 18;18 20 52 18 73 47 131 17;18 20 52 18 73 47 132 16;7 6 18 20 52 18 73 47"
			+ " 135 7;6 7 18 20 52 18 73 47 135 7;5 8 18 20 52 18 73 47 135 7;3 10 25 7 52 18 73 47 123 8 135 7;2 11 25 7 43 4 52 18 73 46 122 30 163 9;1 1"
			+ "2 25 7 42 6 52 18 74 44 121 31 163 10;1 12 25 7 41 8 52 18 75 42 120 32 163 11;1 19 25 7 40 10 52 18 76 40 119 33 163 13;1 19 25 7 39 12 52 "
			+ "18 77 38 118 34 163 14;1 19 25 7 39 12 52 19 78 36 117 35 163 15;1 19 25 7 39 12 52 20 79 34 116 63;1 19 25 7 39 12 52 21 80 32 116 63;1 19 "
			+ "25 7 39 12 52 22 81 30 116 15 145 34;1 50 52 23 82 28 116 15 145 34;1 50 52 24 83 26 116 15 145 34;1 50 52 25 93 6 116 15 145 34;1 50 52 26 "
			+ "93 6 116 15 145 34;1 50 53 25 93 6 116 15 145 34;1 50 54 24 93 6 135 17 163 15;1 50 55 23 93 6 135 17 163 14;1 50 56 22 93 35 135 17 163 13;"
			+ "1 19 25 7 39 12 93 35 135 17 163 11;1 19 25 7 39 12 93 35 135 17 163 10;1 19 25 7 39 12 93 35 135 17 163 9;1 19 25 7 39 12 93 35 135 17;1 19"
			+ " 25 7 39 12 55 20 93 35 135 7;1 19 25 7 39 12 55 20 93 35 135 7;1 12 25 7 55 20 93 35 135 7;1 12 25 7 55 20 93 6 107 21 135 7;2 11 25 7 55 2"
			+ "0 93 6 107 21 135 7;3 10 25 7 55 20 84 19 107 21 135 7;5 8 25 7 55 19 83 20 107 21 135 7;6 7 18 20 55 18 82 21 107 21 135 7;7 6 18 20 55 17 "
			+ "81 22 107 21 135 7;18 20 55 16 80 23 107 21 135 7;18 20 55 15 79 24 107 20 135 7;18 20 55 15 78 25 107 19 132 16;18 20 55 15 77 26 107 18 13"
			+ "1 17;18 20 55 15 77 26 107 17 130 18;18 34 55 15 77 26 129 19;18 34 55 15 77 26 128 20;18 34 55 15 77 71;18 34 55 15 77 71;18 34 55 14 77 71"
			+ ";18 34 55 13 77 71;18 34 55 12 77 71;18 34 55 11 77 71;18 20 45 7 55 10 77 71;18 20 45 7 55 6 77 71;18 20 45 7 55 6 77 26 117 6 128 19;19 19"
			+ " 45 7 55 6 77 26 117 6 128 18;20 18 45 58 117 6 128 17;21 17 45 58 117 6 128 16;22 16 45 58 105 22 128 15;45 58 105 22 128 14;45 58 105 22 1"
			+ "28 13;45 58 105 22 128 12;45 58 105 22 128 11;45 58 105 22 128 10;77 26 105 22;78 25 105 22;79 24 105 22;80 23 105 22;81 22 105 22;82 21 105"
			+ " 22;83 20 106 20;84 19 107 18;85 18 108 16;86 17 109 14;;;;";
	private static final List<int[]> RUN = new ArrayList<>();
	static {
		String[] rows = PLAN.split(";", -1);
		for (int z = 0; z < rows.length; z++) {
			if (rows[z].isEmpty()) continue;
			String[] a = rows[z].split(" ");
			for (int i = 0; i < a.length; i += 2) RUN.add(new int[]{Integer.parseInt(a[i]), z, Integer.parseInt(a[i + 1])});
		}
	}

	/** 서버가 준 것: 방마다 사람 수 / 할 일 자리 {x, z, 진행 중이면 1} / 내 위치 {x, z, 방향(도)} */
	public int[] count;
	public List<float[]> marks = List.of();
	public float[] me;
	public final boolean admin;

	/** 마피아의 사보타지 단추 (지도에 겹쳐 나옴). key: lights oxygen reactor comms door<방 번호> */
	public interface Sab {
		float ready();
		boolean shut(int room);
		void use(String key);
	}
	private static final String[] BIG = {"lights", "oxygen", "reactor", "comms"}, BIG_NAME = {"정전", "산소", "폭발", "통신"};
	private static final int[] BIG_AT = {8, 2, 11, 5}, DOOR = {0, 6, 8, 9, 10, 12, 13};
	public Sab sab;

	/** 단추 가운데 {x, y}. i < 4 큰 사보타지, 그 뒤는 문 */
	private static float[] spot(int i) {
		int r = i < 4 ? BIG_AT[i] : DOOR[i - 4];
		boolean both = i == 0 || i >= 4 && DOOR[i - 4] == 8;   // 전기실은 정전과 문이 같이 있음
		return new float[]{X0 + AT[r][0] * K + (both ? i == 0 ? -15 : 15 : 0), Y0 + AT[r][1] * K + (i < 4 ? 13 : 12)};
	}

	private int over() {
		for (int i = 0; i < BIG.length + DOOR.length; i++) {
			float[] p = spot(i);
			if (Math.abs(mx - p[0]) < 14 && Math.abs(my - p[1]) < 8) return i;
		}
		return -1;
	}

	@Override protected void down() {
		if (sab == null) return;
		int i = over();
		if (i < 0) return;
		if (sab.ready() < 1 || i >= 4 && sab.shut(DOOR[i - 4])) { bad(); return; }
		s("block.note_block.bit", 0.8f, 0.6f);
		sab.use(i < 4 ? BIG[i] : "door" + DOOR[i - 4]);
	}

	public SkeldMap(boolean admin) {
		this(admin, null);
	}

	public SkeldMap(boolean admin, Sab sab) {
		super(admin ? "관리실 지도" : sab != null ? "사보타지" : "내 지도", admin ? "방마다 지금 몇 명 있는지 보여줘요 (누구인지는 몰라요)" : sab != null ? "빨간 단추 = 고장 내기, 회색 단추 = 그 방 문 닫기" : "노란 표시가 지금 할 일이에요", 0);
		this.admin = admin;
		this.sab = sab;
	}

	private static final float K = 1.5f, X0 = 25, Y0 = 29;

	@Override public void draw(Pen g) {
		g.plate(6, 26, 308, 170, admin ? 0xFF0C2A22 : sab != null ? 0xFF2A0E14 : 0xFF0F2238, true);
		int edge = admin ? 0xFF4DFFB0 : sab != null ? 0xFFFF7A80 : 0xFF8FC8FF, floor = admin ? 0xFF1C6B50 : sab != null ? 0xFF7A2630 : 0xFF2C5F96;
		g.push();
		g.move(X0, Y0);
		g.scale(K);
		for (int[] r : RUN) g.rect(r[0] - 0.9f, r[1] - 0.9f, r[2] + 1.8f, 2.8f, edge);
		for (int[] r : RUN) g.rect(r[0], r[1], r[2], 1.05f, floor);
		g.pop();
		float bad = admin || sab != null ? 0 : kr.jurumarble.ui.TaskHud.broken();   // 통신 마비: 방 이름이 깨짐 (마피아의 사보타지 지도는 멀쩡)
		for (int i = 0; i < ROOM.length; i++) {
			float x = X0 + AT[i][0] * K, y = Y0 + AT[i][1] * K;
			String name = kr.jurumarble.ui.TaskHud.scramble(ROOM[i], bad, 40 + i);
			g.text(name, x + 0.6f, y - 3.4f, 0.8f, 0xC0000000, 0);
			g.text(name, x, y - 4, 0.8f, 0xFFFFFFFF, 0);
			if (admin && count != null && i < count.length) for (int k = 0; k < Math.min(12, count[i]); k++) {   // 사람 = 작은 승무원
				int in = Math.min(6, count[i] - k / 6 * 6);
				float px = x + (k % 6 - (in - 1) / 2f) * 8, py = y + 9 + k / 6 * 10;
				g.rect(px - 3, py - 4, 6, 8, 0xFF06201A);
				g.rect(px - 2.2f, py - 3.2f, 4.4f, 6.4f, 0xFFFFE14D);
				g.rect(px - 1, py - 2, 3, 1.8f, 0xFFD8F4FF);
			}
		}
		if (admin) return;
		float p = 0.5f + 0.5f * sin(time * 5);
		if (bad >= 1) g.text("신호 없음", X0 + 24, 182, 0.9f, sin(time * 5) > 0 ? 0xFFFF6A6A : 0xFFB04848, 0);
		if (bad < 0.5f) for (float[] m : marks) {
			float x = X0 + m[0] * K, y = Y0 + m[1] * K;
			g.disc(x, y, 5.5f + p * 2, 0x60FFC53D);
			g.disc(x, y, 5, 0xFF0D0F14);
			g.disc(x, y, 4, m[2] > 0 ? 0xFFFFE14D : YEL);
			g.text("!", x + 0.3f, y - 3.2f, 0.85f, 0xFF232833, 0);
		}
		if (sab != null) {
			float r = sab.ready();
			int o = over();
			for (int i = 0; i < BIG.length + DOOR.length; i++) {
				float[] q = spot(i);
				boolean shut = i >= 4 && sab.shut(DOOR[i - 4]), ok = r >= 1 && !shut;
				g.rect(q[0] - 14, q[1] - 7, 28, 14, 0xFF0D0F14);
				g.rect(q[0] - 13, q[1] - 6, 26, 12, ok && o == i ? 0xFFFFFFFF : i < 4 ? ok ? 0xFFD0222C : 0xFF5E2A30 : shut ? 0xFFE07A10 : ok ? 0xFF6C7A92 : 0xFF3C4452);
				if (!ok && !shut) g.rect(q[0] - 13, q[1] + 4, 26 * r, 2, 0xFFFFE14D);
				g.text(i < 4 ? BIG_NAME[i] : shut ? "닫힘" : "문", q[0], q[1] - 3.4f, 0.8f, ok && o == i ? 0xFF12141A : 0xFFFFFFFF, 0);
			}
		}
		if (me == null) return;
		g.push();
		g.move(X0 + me[0] * K, Y0 + me[1] * K);
		g.rotate((me[2] + 90) * PI / 180);
		for (int k = 0; k < 8; k++) g.rect(-6 + k * 1.7f, -6 + k * 0.75f, 2.2f, 12 - k * 1.5f, 0xFF0D0F14);
		for (int k = 0; k < 7; k++) g.rect(-4.8f + k * 1.5f, -4.4f + k * 0.62f, 1.8f, 8.8f - k * 1.24f, 0xFFFF6E6E);
		g.pop();
	}
}
