package kr.jurumarble.ui.mission;

import java.util.ArrayList;
import java.util.List;

/**
 * 스켈드 지도 (맵: gff4 "The Skeld"). 내 지도 = 내 위치와 할 일 자리, 관리실 지도 = 방마다 몇 명인지.
 * 좌표는 맵 왼쪽 위(서버가 보내는 ox, oz) 기준 칸. 방 순서는 플러그인 Missions.ROOMS 와 같아야 함.
 */
public final class SkeldMap extends Mission {
	public static final String[] ROOM = {"식당", "무기실", "산소실", "항해실", "방패실", "통신실", "창고", "관리실", "전기실", "아래 엔진", "보안실", "원자로", "위 엔진", "의무실"};
	private static final int[][] AT = {{94, 36}, {138, 18}, {125, 42}, {169, 50}, {137, 80}, {117, 97}, {90, 90}, {117, 64}, {63, 72}, {29, 80}, {43, 51}, {11, 51}, {29, 22}, {62, 40}};
	private static final String PLAN = ";;81 2 84 23 108 2;80 31;79 33;78 35;77 37;76 39;75 41;74 43;74 43;74 43;28 3 35 2 74 43 134 6;25 12 74 43 135 6;24 13 74 43 135 7;23 14 74 43 130 2 135 8;22 15 74 43 130"
			+ " 3 134 10;22 15 74 43 130 15;22 15 74 43 130 16;23 14 74 43 130 17;24 4 33 4 39 8 48 8 57 8 66 6 74 43 119 9 130 17;33 111;33 111;33 111 145 2;33 114;33 109 144 3;33 4 39"
			+ " 8 48 8 57 8 66 6 74 43 119 9 130 12 145 2;33 4 58 5 74 43 130 2 135 7 145 1;33 4 58 5 74 43 135 7 145 2;24 13 57 7 74 43 135 7 145 2;23 14 57 7 74 43 136 5;22 15 51 19 7"
			+ "4 43 136 5;21 16 51 19 74 43 135 7;21 16 52 17 74 43 135 7;24 10 52 17 74 43 135 7;27 5 52 17 74 43 136 5;7 5 27 5 51 19 74 43 135 7;6 6 26 7 51 19 74 43 135 7;6 6 26 7 5"
			+ "1 19 75 41 122 3 128 2 132 13 146 6;5 7 26 7 52 17 76 39 122 30;4 8 26 7 52 17 77 37 120 1 122 30 167 6;2 10 27 5 52 17 78 35 119 33 167 7;2 10 26 7 51 19 79 33 118 34 16"
			+ "7 8;2 17 26 7 41 5 51 20 80 31 117 35 167 9;2 17 26 7 40 7 51 19 81 29 116 14 132 3 136 5 142 9 167 10;2 17 26 7 41 7 51 21 93 5 115 15 145 7 167 11;2 17 27 5 41 7 51 22 "
			+ "93 5 115 15 145 10 156 3 160 3 165 13;2 2 5 14 26 7 40 8 51 23 92 7 117 5 124 4 145 32;2 2 5 14 26 12 40 8 51 25 92 7 117 5 124 4 145 33;6 42 51 25 92 7 117 5 124 4 146 3"
			+ "2;6 42 52 23 92 7 145 33;6 42 53 22 93 5 145 33;6 42 54 21 92 7 145 10 156 3 160 3 165 13;6 42 55 20 92 7 145 7 167 11;2 2 5 14 21 12 40 8 56 19 92 7 101 6 109 5 124 3 13"
			+ "5 6 142 9 167 10;2 2 5 14 26 7 40 8 93 21 116 1 119 1 121 1 124 4 135 17 167 9;2 17 27 5 40 8 92 36 135 17 167 8;2 17 26 7 40 8 92 36 135 17 167 7;2 17 26 7 40 8 92 36 13"
			+ "5 17 167 6;2 17 26 7 93 35 135 17;2 10 26 7 56 7 65 1 68 1 92 7 101 6 109 19 136 9 146 6;2 10 27 5 56 16 92 7 109 19 135 7;4 8 26 7 56 20 92 7 109 19 135 7;5 7 26 7 56 20"
			+ " 93 5 109 19 135 7;6 6 26 7 56 19 93 5 109 19 136 5;6 6 26 7 56 18 82 21 109 19 135 7;7 5 27 5 56 17 82 21 109 18 135 7;27 5 56 16 82 21 109 17 135 7;24 10 56 15 79 24 10"
			+ "9 16 136 5;21 16 64 7 78 25 109 15 136 5;22 15 64 7 78 25 109 14 135 12;22 15 64 7 77 26 135 12;23 14 64 7 77 26 135 7;24 4 33 4 56 15 77 12 96 7 135 7;33 4 56 15 77 12 9"
			+ "6 7 134 9;33 4 56 15 77 12 96 7 133 10;33 4 39 12 56 15 77 8 96 7 133 11;33 18 56 15 77 8 96 7 105 11 117 11 130 14;33 18 56 15 77 6 96 48;33 18 56 14 77 6 96 48;33 18 56"
			+ " 13 77 8 96 48;33 18 56 12 77 8 95 49;24 13 39 12 56 11 77 8 95 48;23 14 44 7 56 7 77 8 95 8 105 11 117 11 130 13;22 15 44 7 56 7 77 8 95 8 119 5 133 10;21 16 44 7 56 7 7"
			+ "7 11 95 8 119 5 133 9;22 15 45 5 56 7 77 11 95 8 118 7 134 8;23 14 44 7 57 5 77 13 92 11 118 7 135 7;24 13 44 7 57 5 77 13 92 11 118 7 130 11;25 12 44 9 54 12 67 8 77 26 "
			+ "118 7 130 10;28 3 35 2 44 59 119 5 131 8;44 59 119 5 135 3;44 59 113 1 115 12;44 57 109 18;44 57 109 18;44 9 54 12 67 8 77 23 109 18;77 23 109 18;78 22 109 18;79 1 83 20 "
			+ "110 16;83 20 110 16;82 3 90 13 110 16;82 1 90 13 110 16;90 13 111 14;90 13 112 12;90 13 113 4 120 3;;";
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
		for (int i = 0; i < ROOM.length; i++) {
			float x = X0 + AT[i][0] * K, y = Y0 + AT[i][1] * K;
			g.text(ROOM[i], x + 0.6f, y - 3.4f, 0.8f, 0xC0000000, 0);
			g.text(ROOM[i], x, y - 4, 0.8f, 0xFFFFFFFF, 0);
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
		for (float[] m : marks) {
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
