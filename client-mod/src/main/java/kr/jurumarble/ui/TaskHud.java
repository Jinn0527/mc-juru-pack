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
 *       할 일 자리가 벽 너머에서도 보이게 줄마다 "y" 와 "n":"출입증", 사보타지를 고치는 자리는 "fix":[{"n","x","y","z"}].
 *       "comms":true = 통신 마비: 보던 목록과 표시가 지지직 깨지고, 풀리면 한 글자씩 돌아옴
 */
public final class TaskHud {
	private record Row(String t, int s, float x, float z) {}

	private record Mark(String n, double x, double y, double z, boolean fix) {}

	private static List<Row> rows = List.of();
	private static List<Mark> spots = List.of(), fixes = List.of();
	private static boolean comms;
	private static long flip;
	/** 벽 너머 할 일 표시를 볼지 (마피아 중 Z). 꺼도 바로 앞의 것과 사보타지 고치는 자리는 보임 */
	private static boolean markers = true;
	private static final double CLOSE = 7;
	private static float bar, shown;
	static float ox, oz;
	private static KeyMapping map;
	/** 지도 키: 마피아 게임 중에는 접속 목록이 안 나오니 Tab (접속 목록 키), 아니면 Z */
	private static KeyMapping key() { return MafiaHud.on() ? Minecraft.getInstance().options.keyPlayerList : map; }

	static void init() {
		map = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.jurumarble.mafia_map", InputConstants.KEY_Z, AdminKey.cat));
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			KeyMapping k = key();
			if (k == map) while (mc.options.keyPlayerList.consumeClick()) {}   // 눌러 둔 것이 나중에 먹지 않게
			else while (map.consumeClick()) if (MafiaHud.playing() && mc.gui.screen() == null) {
				markers = !markers;
				mc.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK.value(), markers ? 1.2f : 0.9f, 0.25f));
			}
			while (k.consumeClick()) if (mc.gui.screen() == null) {
				if (MafiaHud.meeting()) MeetingScreen.open(); else if (!rows.isEmpty() || MafiaHud.playing()) MissionScreen.map();
			}
			shown += (bar - shown) * 0.15f;
		});
		ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> { rows = List.of(); spots = fixes = List.of(); comms = false; flip = 0; });
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("jurumarble", "tasks"), (g, dt) -> { spots(g); draw(g); });
	}

	static void set(JsonObject o) {
		List<Row> n = new ArrayList<>();
		List<Mark> m = new ArrayList<>(), f = new ArrayList<>();
		boolean down = o.has("comms");
		if (down != comms) { comms = down; flip = o.has("list") ? System.currentTimeMillis() : 0; }
		if (o.has("list")) {
			ox = o.get("ox").getAsFloat();
			oz = o.get("oz").getAsFloat();
			bar = o.get("bar").getAsFloat();
			for (JsonElement e : o.getAsJsonArray("list")) {
				JsonObject r = e.getAsJsonObject();
				n.add(new Row(r.get("t").getAsString(), r.get("s").getAsInt(), r.get("x").getAsFloat(), r.get("z").getAsFloat()));
				if (r.has("y") && r.get("s").getAsInt() < 2) m.add(mark(r, false));
			}
			if (o.has("fix")) for (JsonElement e : o.getAsJsonArray("fix")) f.add(mark(e.getAsJsonObject(), true));
		} else bar = shown = 0;
		fixes = f;
		if (down && !rows.isEmpty()) return;   // 깨지는 동안 보여 줄 예전 목록을 그대로 둠
		rows = n;
		spots = m;
	}

	/** 고치는 자리까지 거리 (없으면 -1) */
	public static double toFix(net.minecraft.world.entity.Entity e) {
		double d = -1;
		for (Mark m : fixes) {
			double q = Math.sqrt(e.distanceToSqr(m.x, m.y, m.z));
			if (d < 0 || q < d) d = q;
		}
		return d;
	}

	// ───────────── 통신 마비 ─────────────

	/** 글자가 깨진 정도: 0 멀쩡 ~ 1 다 깨짐 */
	public static float broken() {
		float t = (System.currentTimeMillis() - flip) / 1400f;
		return comms ? Math.min(1, t) : Math.max(0, 1 - t);
	}

	private static final String JUNK = "#%&@$?!/\\<>=+*0179XZK";

	/** 글자를 k 만큼 깨뜨림. 깨질 때는 아무 글자부터, 돌아올 때는 앞 글자부터 */
	public static String scramble(String s, float k, int salt) {
		if (k <= 0) return s;
		long step = System.currentTimeMillis() / 70;
		StringBuilder b = new StringBuilder();
		for (int i = 0; i < s.length(); i++) {
			char c = s.charAt(i);
			float at = comms ? hash(i, salt, 0) : 1 - (i + 1f) / (s.length() + 1);
			if (c == ' ' || k < 1 && at >= k) { b.append(c); continue; }
			float h = hash(i, salt, step / 3 + i % 3);
			if (k >= 1 && h < 0.72f) b.append("  ");           // 다 끊긴 뒤에는 드문드문만 튐
			else if (c >= 0xAC00 && c <= 0xD7A3) b.append((char) (0xAC00 + (int) (hash(i, salt, step) * 11171)));
			else b.append(JUNK.charAt((int) (hash(i, salt, step) * JUNK.length())));
		}
		return b.toString();
	}

	private static float hash(long a, long b, long c) {
		long h = a * 0x9E3779B97F4A7C15L ^ b * 0xC2B2AE3D27D4EB4FL ^ c * 0x165667B19E3779F9L;
		h = (h ^ h >>> 29) * 0xBF58476D1CE4E5B9L;
		return ((h ^ h >>> 32) & 0xFFFFFF) / (float) 0x1000000;
	}

	/** 깨진 글 한 줄: 옆으로 찢기고 빨강 · 하늘색으로 번짐 */
	private static void torn(GuiGraphicsExtractor g, String s, int x, int y, int color, float k, int salt) {
		Minecraft mc = Minecraft.getInstance();
		if (k <= 0) { g.text(mc.font, s, x, y, color, true); return; }
		long step = System.currentTimeMillis() / 70;
		float wild = k < 1 ? 1 : hash(salt, 5, step / 9) < 0.12f ? 1 : 0;   // 다 끊긴 뒤에는 가끔만 크게 튐
		int dx = wild > 0 && hash(salt, 1, step) < 0.45f ? (int) ((hash(salt, 2, step) - 0.5f) * 16) : 0, a = k < 1 ? 0xFF : 0x80;
		s = scramble(s, k, salt);
		if (wild > 0) {
			g.text(mc.font, s, x + dx - 2, y, 0x90FF3048, false);
			g.text(mc.font, s, x + dx + 2, y, 0x9030E0FF, false);
		}
		g.text(mc.font, s, x + dx, y, a << 24 | color & 0xFFFFFF, true);
	}

	private static Mark mark(JsonObject r, boolean fix) {
		return new Mark(r.get("n").getAsString(), r.get("x").getAsDouble(), r.get("y").getAsDouble(), r.get("z").getAsDouble(), fix);
	}

	/** 내가 할 일 · 고칠 곳: 벽 너머에서도 그 자리에 떠 보임. 이름은 가깝거나 쳐다볼 때만 */
	private static void spots(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		float k = broken();
		List<Mark> spots = new ArrayList<>(fixes);
		if (k < 1) spots.addAll(TaskHud.spots);
		if (spots.isEmpty() || mc.player == null || mc.gui.screen() instanceof CamScreen || MafiaHud.on() && !MafiaHud.playing() || MafiaHud.vent) return;
		CameraRenderState cam = mc.gameRenderer.gameRenderState().levelRenderState.cameraRenderState;
		Matrix4f view = new Matrix4f(cam.projectionMatrix).mul(cam.viewRotationMatrix);
		int w = g.guiWidth(), h = g.guiHeight(), look = -1;
		float[][] at = new float[spots.size()][];
		double near = 45;
		for (int i = 0; i < at.length; i++) {
			Mark m = spots.get(i);
			if (m.fix && !MafiaHud.alive) continue;
			if (!m.fix && !markers && MafiaHud.on() && cam.pos.distanceTo(new net.minecraft.world.phys.Vec3(m.x, m.y, m.z)) > CLOSE) continue;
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
			long step = System.currentTimeMillis() / 70;
			float bad = m.fix ? 0 : k;
			if (bad > 0 && hash(i, 7, step) < bad) continue;   // 깜빡이다 꺼짐
			String s = (m.fix ? "🔧" : "❗") + (full ? " " + scramble(m.n, bad, i) : ""), d = Math.round(at[i][2]) + "칸";
			int tw = mc.font.width(s), a = full ? 0xFF : 0xB0;
			g.pose().pushMatrix();
			g.pose().translate(at[i][0] + (bad > 0 ? (hash(i, 8, step) - 0.5f) * 26 * bad : 0), at[i][1] + (bad > 0 ? (hash(i, 9, step) - 0.5f) * 8 * bad : 0));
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
		if (comms) return l;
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
		String tip = "[" + mapKey() + "] " + (MafiaHud.mafia() ? "사보타지 지도" : "지도") + (MafiaHud.on() ? "  [" + map.getTranslatedKeyMessage().getString() + "] 표시 " + (markers ? "끄기" : "켜기") : "");
		w = Math.max(w, mc.font.width(tip) + 10);
		for (Row r : rows) w = Math.max(w, mc.font.width(r.t) + 10);
		right = x + w;
		g.fill(x, y, x + w, y + 15, 0xFF0D0F14);   // 다 같이 채우는 막대
		g.fill(x + 1, y + 1, x + w - 1, y + 14, 0xFF8B97AD);
		g.fill(x + 2, y + 2, x + w - 2, y + 13, 0xFF1E3326);
		float k = broken();
		long step = System.currentTimeMillis() / 70;
		float full = k <= 0 ? Math.min(1, shown) : k < 1 ? hash(1, 2, step) : 0;
		g.fill(x + 2, y + 2, x + 2 + Math.round((w - 4) * full), y + 13, 0xFF3DBB5C);
		torn(g, "전체 작업", x + 5, y + 3, 0xFFFFFFFF, k, 90);
		y += 18;
		g.fill(x, y, x + w, y + (rows.size() + 1) * lh + 5, 0x90202838);
		int top = y;
		g.enableScissor(x, y - 18, x + w, y + (rows.size() + 1) * lh + 5);
		for (int i = 0; i < rows.size(); i++) {
			Row r = rows.get(i);
			torn(g, r.t, x + 5, y + 4, r.s == 2 ? 0xFF55E07A : r.s == 1 ? 0xFFFFE14D : 0xFFFFFFFF, k, i);
			y += lh;
		}
		if (k > 0) {
			int tall = rows.size() * lh;
			for (int i = 0; i < (k < 1 ? 9 : 4); i++) {   // 지나가는 잡음 줄
				int ly = top + (int) (hash(i, 3, step) * tall), lx = x + (int) (hash(i, 4, step) * w * 0.6f);
				g.fill(lx, ly, lx + (int) (w * (0.15f + 0.6f * hash(i, 6, step))), ly + 1, (int) (40 + 90 * hash(i, 5, step)) << 24 | 0xDCE8F0);
			}
			if (comms && k >= 1) {
				String s = "신호 없음";
				int tw = mc.font.width(s), cx = x + w / 2, cy = top + tall / 2 + 3;
				g.fill(cx - tw / 2 - 8, cy - 7, cx + tw / 2 + 8, cy + 7, 0xE0150A0C);
				torn(g, s, cx - tw / 2, cy - 4, System.currentTimeMillis() / 600 % 2 == 0 ? 0xFFFF6A6A : 0xFFB04848, 0, 0);
			}
		}
		g.disableScissor();
		g.text(mc.font, tip, x + 5, y + 4, 0xFF9FB0C8, true);
	}

	private TaskHud() {}
}
