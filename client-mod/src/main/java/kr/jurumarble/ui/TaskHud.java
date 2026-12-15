package kr.jurumarble.ui;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;
import kr.jurumarble.ui.mafia.MafiaHud;
import kr.jurumarble.ui.mafia.MeetingScreen;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;

/**
 * 마피아 할 일 목록 (화면 왼쪽 위) + 다 같이 채우는 작업 막대. Z = 내 지도 (마피아는 사보타지 지도, 회의 중엔 투표판).
 * 서버: {"op":"tasks","ox":2448,"oz":-244,"bar":0.3,"list":[{"t":"관리실: 출입증 긁기","s":0,"x":1,"z":2}]} (s: 0 안 함 1 하는 중 2 끝). list 없으면 지움
 */
public final class TaskHud {
	private record Row(String t, int s, float x, float z) {}

	private static List<Row> rows = List.of();
	private static float bar, shown;
	static float ox, oz;
	static KeyMapping map;

	static void init() {
		map = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.jurumarble.mafia_map", InputConstants.KEY_Z, AdminKey.cat));
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			while (map.consumeClick()) if (mc.gui.screen() == null) {
				if (MafiaHud.meeting()) MeetingScreen.open(); else if (!rows.isEmpty() || MafiaHud.playing()) MissionScreen.map();
			}
			shown += (bar - shown) * 0.15f;
		});
		ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> rows = List.of());
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("jurumarble", "tasks"), (g, dt) -> draw(g));
	}

	static void set(JsonObject o) {
		List<Row> n = new ArrayList<>();
		if (o.has("list")) {
			ox = o.get("ox").getAsFloat();
			oz = o.get("oz").getAsFloat();
			bar = o.get("bar").getAsFloat();
			for (JsonElement e : o.getAsJsonArray("list")) {
				JsonObject r = e.getAsJsonObject();
				n.add(new Row(r.get("t").getAsString(), r.get("s").getAsInt(), r.get("x").getAsFloat(), r.get("z").getAsFloat()));
			}
		} else bar = shown = 0;
		rows = n;
	}

	/** 지도에 찍을 자리 (맵 왼쪽 위 기준) */
	static List<float[]> marks() {
		List<float[]> l = new ArrayList<>();
		for (Row r : rows) if (r.s < 2) l.add(new float[]{r.x - ox, r.z - oz, r.s});
		return l;
	}

	public static String mapKey() { return map.getTranslatedKeyMessage().getString(); }
	public static boolean isMapKey(net.minecraft.client.input.KeyEvent ev) { return map.matches(ev); }

	/** 할 일 판 오른쪽 끝 (경고 글이 안 겹치게) */
	public static int right;

	private static void draw(GuiGraphicsExtractor g) {
		right = 0;
		Minecraft mc = Minecraft.getInstance();
		if (rows.isEmpty() || mc.gui.screen() instanceof CamScreen || MafiaHud.meeting()) return;
		int x = 6, y = 6, w = 150, lh = mc.font.lineHeight + 2;
		for (Row r : rows) w = Math.max(w, mc.font.width(r.t) + 10);
		right = x + w;
		g.fill(x, y, x + w, y + 15, 0xFF0D0F14);   // 다 같이 채우는 막대
		g.fill(x + 1, y + 1, x + w - 1, y + 14, 0xFF8B97AD);
		g.fill(x + 2, y + 2, x + w - 2, y + 13, 0xFF1E3326);
		g.fill(x + 2, y + 2, x + 2 + Math.round((w - 4) * Math.min(1, shown)), y + 13, 0xFF3DBB5C);
		g.text(mc.font, "전체 작업", x + 5, y + 3, 0xFFFFFFFF, true);
		y += 18;
		String tip = "[" + mapKey() + "] " + (MafiaHud.mafia() ? "사보타지 지도" : "지도");
		g.fill(x, y, x + w, y + (rows.size() + 1) * lh + 5, 0x90202838);
		for (Row r : rows) {
			g.text(mc.font, r.t, x + 5, y + 4, r.s == 2 ? 0xFF55E07A : r.s == 1 ? 0xFFFFE14D : 0xFFFFFFFF, true);
			y += lh;
		}
		g.text(mc.font, tip, x + 5, y + 4, 0xFF9FB0C8, true);
	}

	private TaskHud() {}
}
