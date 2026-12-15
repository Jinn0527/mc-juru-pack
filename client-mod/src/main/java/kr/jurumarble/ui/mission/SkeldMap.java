package kr.jurumarble.ui.mission;

import java.util.ArrayList;
import java.util.List;

/**
 * 우주선 지도 (맵: JuruStarship 곡선 설계). 내 지도 = 내 위치와 할 일 자리, 관리실 지도 = 방마다 몇 명인지.
 * 좌표는 맵 왼쪽 위(서버가 보내는 ox, oz) 기준 칸. 방 순서는 플러그인 Missions.ROOMS 와 같아야 함.
 */
public final class SkeldMap extends Mission {
	public static final String[] ROOM = {"식당", "무기실", "산소실", "항해실", "방패실", "통신실", "창고", "관리실", "전기실", "아래 엔진", "보안실", "원자로", "위 엔진", "의무실"};
	private static final int[][] AT = {{94, 36}, {139, 19}, {125, 42}, {167, 50}, {138, 79}, {118, 97}, {90, 88}, {118, 62}, {62, 72}, {29, 79}, {44, 51}, {11, 51}, {29, 22}, {63, 41}};
	private static final String PLAN = ";;83 22;82 24;81 26;80 28;79 30;78 32;77 34;76 36;75 38;24 11 74 40 134 10;23 13 73 42 133 12;22 15 73 42 132 14;21 17 73 42 131 16;20 19 73 42 130 18"
			+ ";20 19 73 42 129 20;20 19 73 42 129 20;20 19 73 42 129 20;20 129;20 129;20 129;20 129;20 129;20 129;20 129;20 19 55 7 73 42 129 16 147 2;20 19 55 7 73"
			+ " 42 130 15;20 19 55 14 73 42 131 2 135 10;20 19 55 14 73 42 132 1 136 10;21 17 55 12 73 42 136 9;22 15 53 16 73 42 134 10;23 13 52 17 73 42 135 7;24 1"
			+ "1 52 17 73 42 135 12;7 9 26 7 52 17 73 42 135 12;6 11 26 7 52 17 74 40 135 12;5 13 26 7 52 17 75 38 135 12;4 15 26 7 52 17 76 36 118 15 135 12;3 17 26"
			+ " 7 52 17 77 34 117 17 135 12 162 11;2 19 26 7 52 17 78 32 116 31 161 13;2 19 26 7 52 17 79 30 116 31 160 15;2 19 26 7 52 17 80 28 116 31 159 17;2 19 2"
			+ "6 7 40 8 52 17 81 26 116 37 158 19;2 19 26 7 39 10 52 17 82 24 116 37 157 21;2 19 26 7 38 12 52 17 83 22 116 37 156 23;2 19 26 7 38 12 52 23 91 7 116 "
			+ "37 156 23;2 19 26 7 38 12 52 23 91 7 117 36 156 23;2 19 26 7 38 12 52 23 91 7 118 15 140 13 156 23;2 48 52 23 91 7 140 39;2 48 52 23 91 7 145 34;2 48 "
			+ "52 22 91 7 145 34;2 48 52 21 91 7 145 34;2 48 53 19 91 7 145 34;2 48 54 17 91 7 110 16 145 34;2 48 55 15 91 7 109 18 139 40;2 19 26 7 38 12 56 13 91 7"
			+ " 108 20 139 14 156 23;2 19 26 7 38 12 91 7 107 22 139 14 156 23;2 19 26 7 38 12 91 7 107 22 139 14 157 21;2 19 26 7 38 12 91 38 139 14 158 19;2 19 26 "
			+ "7 39 10 91 38 139 14 159 17;2 19 26 7 40 8 55 6 91 38 139 14 160 15;2 19 26 7 55 6 91 38 139 7 161 13;2 19 26 7 55 6 91 38 139 7 162 11;2 19 26 7 55 6"
			+ " 91 38 139 7;3 17 26 7 55 19 82 47 139 7;4 15 26 7 55 18 81 19 107 22 139 7;5 13 26 7 55 17 80 21 107 22 139 7;6 11 24 11 55 16 79 23 107 22 139 7;7 9"
			+ " 23 13 55 15 78 25 108 20 134 12;23 14 64 5 77 27 109 18 133 13;21 17 64 5 76 29 110 16 132 14;20 19 64 5 76 29 131 15;20 19 64 5 76 29 130 15;20 19 5"
			+ "5 14 76 29 129 18;20 19 55 14 76 29 128 20;20 19 55 14 76 29 128 20;20 19 55 14 76 29 128 20;20 19 55 14 76 29 128 20;20 19 55 13 76 29 128 20;20 19 5"
			+ "5 14 76 72;20 19 55 14 76 72;20 19 55 14 76 72;20 19 55 14 76 72;20 19 55 14 76 72;20 19 55 14 76 72;20 19 55 14 76 72;20 19 55 14 76 29 114 7 128 20;"
			+ "20 19 55 5 61 8 76 29 114 7 129 18;21 17 55 5 76 29 114 7 130 16;22 15 55 5 76 29 114 7 132 13;23 13 55 5 76 29 110 15 132 12;24 11 55 5 76 29 109 17 "
			+ "133 10;26 7 55 5 76 29 108 19 134 8;26 79 107 21;26 79 107 21;26 79 107 21;26 79 107 21;26 79 107 21;26 79 107 21;26 79 107 21;77 27 107 21;78 25 107 "
			+ "21;79 23 108 19;80 21 109 17;81 19 110 15;82 17;";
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
