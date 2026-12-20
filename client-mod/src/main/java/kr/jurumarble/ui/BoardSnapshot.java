package kr.jurumarble.ui;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.UUID;

/** 순번은 서버의 턴 순서다. 차례나 쉬는 턴은 클라이언트가 진행시키지 않는다. */
record BoardSnapshot(List<Tile> tiles, List<Pawn> players, int current, int next,
                     int viewer, String state, int targetLaps) {
	private static final Gson JSON = new Gson();
	static final int SIDE = 8, COUNT = (SIDE - 1) * 4;

	record Pawn(UUID id, String name, int tile, int lap, int cups, int skip, boolean online) {}

	enum Tile {
		START("출발", "minecraft:emerald", "출발점을 지나면 한 바퀴"),
		TARGET("지목", "minecraft:target", "한 명을 지목해요"),
		MINIGAME("미니게임", "minecraft:firework_rocket", "함께 미니게임을 해요"),
		WATER("물", "minecraft:water_bucket", "물 한 잔 마시기"),
		SUL("술", "jurumarble:beer_mug", "한 잔 마시기"),
		GOLDEN_KEY("황금열쇠", "jurumarble:golden_key", "황금열쇠 카드 뽑기"),
		SHELTER("쉼터", "minecraft:red_bed", "한 턴 쉬어 가요"),
		TELEPORT("텔레포트", "minecraft:ender_pearl", "짝이 되는 칸으로 이동"),
		ODD_EVEN("홀짝", "jurumarble:dice", "주사위의 홀짝 맞히기"),
		UP_DOWN("업다운", "minecraft:compass", "주사위가 높을지 낮을지 맞히기"),
		RANDOM("랜덤", "minecraft:chest", "무작위 한 명을 뽑아요");

		final String label, model, description;
		Tile(String label, String model, String description) {
			this.label = label;
			this.model = model;
			this.description = description;
		}
	}

	static BoardSnapshot read(JsonObject packet) {
		BoardSnapshot v = JSON.fromJson(packet, BoardSnapshot.class);
		if (v.tiles.size() != COUNT || v.tiles.contains(null) || v.players == null || v.state == null)
			throw new IllegalArgumentException("보드판 상태가 올바르지 않습니다");
		for (Pawn p : v.players)
			if (p == null || p.id == null || p.name == null || p.tile < -1 || p.tile >= COUNT)
				throw new IllegalArgumentException("보드판 참가자 정보가 올바르지 않습니다");
		return v;
	}

	Pawn player(int index) { return index >= 0 && index < players.size() ? players.get(index) : null; }

	String position(int tile) {
		if (tile < 0 || tile >= COUNT) return "위치 미정";
		return tile == 0 ? "출발" : tile + "번 " + tiles.get(tile).label;
	}

	boolean myTurn() { return viewer >= 0 && viewer == current && "TURN_WAIT".equals(state); }

	// 실제 남동쪽 출발 칸에서 서→북→동→남 순서. 각 모서리는 한 번씩만 포함한다.
	static int column(int tile) {
		return switch (tile / 7) { case 0 -> 7 - tile; case 1 -> 0; case 2 -> tile - 14; default -> 7; };
	}
	static int row(int tile) {
		return switch (tile / 7) { case 0 -> 7; case 1 -> 14 - tile; case 2 -> 0; default -> tile - 21; };
	}
}
