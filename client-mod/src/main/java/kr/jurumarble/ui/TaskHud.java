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

import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/**
 * 마피아 할 일 목록 (화면 왼쪽 위) + 다 같이 채우는 작업 막대. 마피아 게임 중 Tab (밖에서 미션만 할 때는 Z) = 내 지도 (마피아는 사보타지 지도, 회의 중엔 투표판).
 * 서버: {"op":"tasks","ox":2448,"oz":-244,"bar":0.3,"list":[{"t":"관리실: 출입증 긁기","s":0,"x":1,"z":2}]} (s: 0 안 함 1 하는 중 2 끝).  list 없으면 지움
 *       할 일 자리가 벽 너머에서도 보이게 줄마다 "y" 와 "n":"출입증", 사보타지를 고치는 자리는 "fix":[{"n","x","y","z"}]
 */
public final class TaskHud {
	private record Row(String t, int s, float x, float z) {}

	private record Mark(String n, double x, double y, double z, boolean fix) {}

	private static List<Row> rows = List.of();
	private static List<Mark> spots = List.of();
	private static float bar, shown;
	static float ox, oz;
	private static KeyMapping map;
	/** 지도 키: 마피아 게임 중에는 접속 목록이 안 나오니 Tab (접속 목록 키), 아니면 Z */
	private static KeyMapping key() { return MafiaHud.on() ? Minecraft.getInstance().options.keyPlayerList : map; }

	static void init() {
		map = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.jurumarble.mafia_map", InputConstants.KEY_Z, AdminKey.cat));
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			KeyMapping k = key(), other = k == map ? mc.options.keyPlayerList : map;
			while (other.consumeClick()) {}   // 다른 쪽 키를 눌러 둔 것이 나중에 먹지 않게
			while (k.consumeClick()) if (mc.gui.screen() == null) {
				if (MafiaHud.meeting()) MeetingScreen.open(); else if (!rows.isEmpty() || MafiaHud.playing()) MissionScreen.map();
			}
			shown += (bar - shown) * 0.15f;
		});
		ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> { rows = List.of(); spots = List.of(); });
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("jurumarble", "tasks"), (g, dt) -> { spots(g); draw(g); });
	}

	static void set(JsonObject o) {
		List<Row> n = new ArrayList<>();
		List<Mark> m = new ArrayList<>();
		if (o.has("list")) {
			ox = o.get("ox").getAsFloat();
			oz = o.get("oz").getAsFloat();
			bar = o.get("bar").getAsFloat();
			for (JsonElement e : o.getAsJsonArray("list")) {
				JsonObject r = e.getAsJsonObject();
				n.add(new Row(r.get("t").getAsString(), r.get("s").getAsInt(), r.get("x").getAsFloat(), r.get("z").getAsFloat()));
				if (r.has("y") && r.get("s").getAsInt() < 2) m.add(mark(r, false));
			}
			if (o.has("fix")) for (JsonElement e : o.getAsJsonArray("fix")) m.add(mark(e.getAsJsonObject(), true));
		} else bar = shown = 0;
		rows = n;
		spots = m;
	}

	private static Mark mark(JsonObject r, boolean fix) {
		return new Mark(r.get("n").getAsString(), r.get("x").getAsDouble(), r.get("y").getAsDouble(), r.get("z").getAsDouble(), fix);
	}

	/** 내가 할 일 · 고칠 곳: 벽 너머에서도 그 자리에 떠 보임. 이름은 가깝거나 쳐다볼 때만 */
	private static void spots(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		if (spots.isEmpty() || mc.player == null || mc.gui.screen() instanceof CamScreen || MafiaHud.on() && !MafiaHud.playing() || MafiaHud.vent) return;
		CameraRenderState cam = mc.gameRenderer.gameRenderState().levelRenderState.cameraRenderState;
		Matrix4f view = new Matrix4f(cam.projectionMatrix).mul(cam.viewRotationMatrix);
		int w = g.guiWidth(), h = g.guiHeight(), look = -1;
		float[][] at = new float[spots.size()][];
		double near = 45;
		for (int i = 0; i < at.length; i++) {
			Mark m = spots.get(i);
			if (m.fix && !MafiaHud.alive) continue;
			Vector4f v = view.transform(new Vector4f((float) (m.x - cam.pos.x), (float) (m.y - cam.pos.y), (float) (m.z - cam.pos.z), 1));
			if (v.w < 0.05f || Math.abs(v.x) > v.w * 1.05f || Math.abs(v.y) > v.w * 1.05f) continue;
			at[i] = new float[]{(v.x / v.w + 1) * w / 2, (1 - v.y / v.w) * h / 2, (float) cam.pos.distanceTo(new net.minecraft.world.phys.Vec3(m.x, m.y, m.z))};
			double q = Math.hypot(at[i][0] - w / 2f, at[i][1] - h / 2f);
			if (q < near) { near = q; look = i; }
		}
		for (int pass = 0; pass < 2; pass++) for (int i = 0; i < at.length; i++) {
			if (at[i] == null || (i == look) != (pass == 1)) continue;   // 쳐다보는 것을 맨 위에
			Mark m = spots.get(i);
			boolean full = m.fix || i == look || at[i][2] < 10;
			String s = (m.fix ? "🔧" : "❗") + (full ? " " + m.n : ""), d = Math.round(at[i][2]) + "칸";
			int tw = mc.font.width(s), a = full ? 0xFF : 0xB0;
			g.pose().pushMatrix();
			g.pose().translate(at[i][0], at[i][1]);
			if (!full) g.pose().scale(1.4f, 1.4f);   // 멀면 ❗ 만 크게
			g.fill(-tw / 2 - 3, -6, tw - tw / 2 + 3, full && at[i][2] >= 7 ? 18 : 6, (full ? 0xB0 : 0x60) << 24 | 0x14141C);
			g.text(mc.font, s, -tw / 2, -4, a << 24 | (m.fix ? 0xFF6A6A : 0xFFE14D), true);
			if (at[i][2] >= 7) {
				if (!full) g.pose().scale(1 / 1.4f, 1 / 1.4f);
				g.text(mc.font, d, -mc.font.width(d) / 2, full ? 8 : 10, a << 24 | 0xC8D0DC, true);
			}
			g.pose().popMatrix();
		}
	}

	/** 지도에 찍을 자리 (맵 왼쪽 위 기준) */
	static List<float[]> marks() {
		List<float[]> l = new ArrayList<>();
		for (Row r : rows) if (r.s < 2) l.add(new float[]{r.x - ox, r.z - oz, r.s});
		return l;
	}

	public static String mapKey() { return key().getTranslatedKeyMessage().getString(); }
	public static boolean isMapKey(net.minecraft.client.input.KeyEvent ev) { return key().matches(ev); }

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
