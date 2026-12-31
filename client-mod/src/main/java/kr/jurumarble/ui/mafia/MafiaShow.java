package kr.jurumarble.ui.mafia;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 마피아 화면 연출. 서버: {"op":"show","k":"role|report|button|killed|eject|win", ...}
 * role 에 warp:true 면 워프 장면을 먼저, win 에 boom:true 면 우주선이 터지는 장면을, air:true 면 산소가 떨어져 떠다니는 장면(lost[] = 떠다니는 사람들)을 먼저 보여 줌 (그리는 것은 Cine).
 * role: role, title, desc, who[] / report·button: u(시체 또는 부른 사람), by(글) / killed: u(나), by(마피아), part / eject: u 또는 "", text, sub / win: ok, title, sub, who[]
 */
public final class MafiaShow {
	static final float WARP = 5.6f, BOOM = 7.4f, EJECT = 9, AIR = 9.4f;
	private static JsonObject cur;
	private static String k = "";
	private static long at;
	private static float len;
	private static int said;
	private static final List<UUID> who = new ArrayList<>();

	private static void sound(String key,float gain,float pitch) {
		kr.jurumarble.ui.SceneSound.play(net.minecraft.resources.Identifier.withDefaultNamespace(key),gain,pitch);
	}

	static void init() {
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("jurumarble", "mafia_show"), (g, dt) -> draw(g));
	}

	public static void play(JsonObject o) {
		cur = o;
		k = Cine.works() && o.has("warp") ? "warp" : Cine.works() && o.has("boom") ? "boom" : Cine.works() && o.has("air") ? "air" : o.get("k").getAsString();
		at = System.currentTimeMillis();
		said = cue = 0;
		who.clear();
		if (o.has("who")) for (JsonElement e : o.getAsJsonArray("who")) who.add(UUID.fromString(e.getAsString()));
		len = switch (k) { case "role" -> 6.5f; case "eject" -> EJECT; case "warp" -> WARP; case "boom" -> BOOM; case "air" -> AIR; case "win" -> 7; case "killed" -> 2.6f; default -> 2.8f; };
		Minecraft mc = Minecraft.getInstance();
		if (mc.gui.screen() != null && !(mc.gui.screen() instanceof PauseScreen)) mc.gui.setScreen(null);
		List<UUID> lost = new ArrayList<>();
		if (o.has("lost")) for (JsonElement e : o.getAsJsonArray("lost")) lost.add(UUID.fromString(e.getAsString()));
		if (k.equals("warp") || k.equals("boom") || k.equals("air") || k.equals("eject")) Cine.start(k, len, id("u"), lost); else Cine.stop();
		switch (k) {
			case "report" -> { sound("entity.elder_guardian.curse", 0.5f, 1.3f); sound("block.bell.use", 1, 0.6f); }
			case "button" -> { sound("block.bell.use", 1, 1.1f); sound("block.note_block.bit", 0.8f, 1.4f); }
			case "killed" -> sound("item.trident.hit", 1, 0.8f);
			case "win" -> {
				boolean ok = o.get("ok").getAsBoolean();
				sound(ok ? "ui.toast.challenge_complete" : "entity.wither.spawn", 0.6f, ok ? 1 : 0.7f);
			}
			default -> { }
		}
	}

	static void stop() {
		if (cur == null || k.equals("win") || k.equals("boom") || k.equals("air")) return;
		cur = null;
		Cine.stop();
	}

	private static String str(String key) { return cur.has(key) ? cur.get(key).getAsString() : ""; }
	private static UUID id(String key) { return str(key).isEmpty() ? null : UUID.fromString(str(key)); }
	private static float ease(float x) { x = Math.max(0, Math.min(1, x)); return 1 - (1 - x) * (1 - x) * (1 - x); }
	private static int alpha(int c, float a) { return (int) ((c >>> 24) * Math.max(0, Math.min(1, a))) << 24 | c & 0xFFFFFF; }

	private static void draw(GuiGraphicsExtractor g) {
		if (cur == null) return;
		float t = (System.currentTimeMillis() - at) / 1000f;
		if (t > len) {
			JsonObject o = cur;
			cur = null;
			Cine.stop();
			if (!k.equals("warp") && !k.equals("boom") && !k.equals("air")) return;
			o.remove(k);
			play(o);
			t = 0;
		}
		int w = g.guiWidth(), h = g.guiHeight();
		switch (k) {
			case "role" -> role(g, t, w, h);
			case "report", "button" -> alarm(g, t, w, h, k.equals("report"));
			case "killed" -> killed(g, t, w, h);
			case "eject" -> eject(g, t, w, h);
			case "warp" -> warp(g, t, w, h);
			case "boom" -> boom(g, t, w, h);
			case "air" -> air(g, t, w, h);
			case "win" -> team(g, t, w, h, cur.get("ok").getAsBoolean() ? 0xFF49A6FF : 0xFFE5242C, str("title"), str("sub"), len);
			default -> { }
		}
	}

	private static void big(GuiGraphicsExtractor g, String s, float x, float y, float size, int c) {
		if (c >>> 24 < 8) return;
		Minecraft mc = Minecraft.getInstance();
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(size, size);
		g.text(mc.font, s, -mc.font.width(s) / 2, 0, c, true);
		g.pose().popMatrix();
	}

	// ───────────── 사람 그림 (스킨 앞면) ─────────────

	/** 부위마다 {x, y, 너비, 높이, 스킨 u, v, 겉옷 u, v}. 가운데 = 몸 가운데. 순서는 Gore.Part */
	private static int[][] parts(boolean slim) {
		int a = slim ? 3 : 4;
		return new int[][]{{-4, -16, 8, 8, 8, 8, 40, 8}, {-4, -8, 8, 12, 20, 20, 20, 36}, {-4 - a, -8, a, 12, 44, 20, 44, 36}, {4, -8, a, 12, 36, 52, 52, 52}, {-4, 4, 4, 12, 4, 20, 4, 36}, {0, 4, 4, 12, 20, 52, 4, 52}};
	}

	/** only: -1 전부, 0~5 그 부위만, 10+부위 = 그 부위 빼고 */
	static void body(GuiGraphicsExtractor g, UUID u, float x, float y, float size, float rot, int only, int tint) {
		PlayerSkin s = MafiaHud.skin(u);
		Identifier id = s.body().texturePath();
		int[][] p = parts(s.model() == PlayerModelType.SLIM);
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().rotate(rot);
		g.pose().scale(size, size);
		for (int i : new int[]{4, 5, 2, 3, 1, 0}) {
			if (only >= 10 ? i == only - 10 : only >= 0 && i != only) continue;
			int[] q = p[i];
			for (int l = 0; l < 2; l++) g.blit(RenderPipelines.GUI_TEXTURED, id, q[0], q[1], (float) q[4 + l * 2], (float) q[5 + l * 2], q[2], q[3], q[2], q[3], 64, 64, tint);
		}
		g.pose().popMatrix();
	}

	// ───────────── 역할 공개 / 승패 ─────────────

	private static void role(GuiGraphicsExtractor g, float t, int w, int h) {
		if (t < 1.7f) {
			g.fill(0, 0, w, h, 0xFF000000);
			big(g, "쉿...", w / 2f, h / 2f - 12, 3, alpha(0xFFFFFFFF, Math.min(ease(t / 0.5f), (1.7f - t) / 0.3f)));
			return;
		}
		if (said++ == 0) sound(str("role").equals("MAFIA") ? "entity.wither.spawn" : "block.beacon.activate", 0.5f, str("role").equals("MAFIA") ? 1.5f : 1.2f);
		int c = switch (str("role")) { case "MAFIA" -> 0xFFE5242C; case "POLICE" -> 0xFF49A6FF; case "DOCTOR" -> 0xFF46C36F; default -> 0xFF8CFFFB; };
		team(g, t - 1.7f, w, h, c, str("title"), str("desc"), len - 1.7f);
	}

	/** 어둠 속에서 부채꼴 빛이 펼쳐지고 편이 나란히 서 있음 */
	private static void team(GuiGraphicsExtractor g, float t, int w, int h, int c, String title, String sub, float dur) {
		float out = Math.min(1, (dur - t) / 0.5f), open = ease(t / 0.9f);
		g.fill(0, 0, w, h, alpha(0xFF000000, out));
		int n = 46;
		for (int i = 0; i < n; i++) {   // 바닥 쪽이 밝은 빛
			float y = i / (float) n, half = w * (0.12f + 0.42f * y) * open, a = 0.04f + 0.5f * y * y;
			g.fill(Math.round(w / 2f - half), h * i / n, Math.round(w / 2f + half), h * (i + 1) / n, alpha(c, a * out));
		}
		float s = Math.min(h / 85f, w / (who.size() * 18f + 30));
		for (int i = who.size() - 1; i >= 0; i--) {
			int side = i == 0 ? 0 : i % 2 == 1 ? -1 : 1, rank = (i + 1) / 2;
			float in = ease((t - 0.25f - rank * 0.12f) / 0.6f), size = s * (1 - 0.06f * Math.min(rank, 5)), x = w / 2f + side * rank * 17 * s * in, y = h * 0.64f + (1 - in) * 30 - rank * 3;
			g.fill(Math.round(x - size * 8), Math.round(y + size * 15.4f), Math.round(x + size * 8), Math.round(y + size * 17), alpha(0x70000000, in * out));
			int shade = Math.max(120, 255 - rank * 26);
			body(g, who.get(i), x, y, size, 0, -1, (int) (255 * Math.max(0, Math.min(in, out))) << 24 | shade << 16 | shade << 8 | shade);
		}
		float p = ease((t - 0.15f) / 0.35f);
		big(g, title, w / 2f, h * 0.1f, 3.4f + (1 - p) * 1.6f, alpha(c, p * out));
		big(g, sub, w / 2f, h * 0.1f + 34, 1.2f, alpha(0xFFE6ECF5, Math.min((t - 0.6f) / 0.4f, out)));
	}

	// ───────────── 시체 발견 / 긴급 회의 ─────────────

	private static void alarm(GuiGraphicsExtractor g, float t, int w, int h, boolean body) {
		float in = ease(t / 0.22f), out = Math.min(1, (len - t) / 0.25f), k = Math.min(in, out);
		if (t < 0.12f) g.fill(0, 0, w, h, alpha(0xFFFFFFFF, 1 - t / 0.12f));
		g.fill(0, 0, w, h, alpha(0xB0000000, k));
		int main = body ? 0xFFD0141E : 0xFFE07A10, dark = body ? 0xFF6E060C : 0xFF8A3E06;
		g.pose().pushMatrix();
		g.pose().translate(w / 2f, h / 2f);
		g.pose().rotate(-0.07f);
		int half = Math.round(h * 0.2f * k);
		for (int x = -w; x < w; x += 14) {   // 톱니가 달린 띠
			int z = (int) ((Math.sin(x * 1.7) * 0.5 + 0.5) * 16 * k);
			g.fill(x, -half - z, x + 14, half + (int) (16 * k) - z, dark);
			g.fill(x, -half - z + 5, x + 14, half + (int) (16 * k) - z - 5, main);
		}
		for (int i = 0; i < 12; i++) {   // 빠르게 지나가는 줄
			int x = (int) ((i * 97 + t * 900) % (w * 2)) - w, y = -half + i * half / 6;
			g.fill(x, y, x + 70, y + 2, 0x40FFFFFF);
		}
		g.pose().popMatrix();
		float shake = t < 0.5f ? (float) Math.sin(t * 90) * (0.5f - t) * 14 : 0, s = h / 85f;
		UUID u = id("u");
		if (u != null) {
			float x = w * (body ? 0.15f : 0.22f) + (1 - in) * -w * 0.4f + shake;
			if (out < 1) x -= (1 - out) * w * 0.5f;
			if (body) {   // 쓰러진 몸과 떨어져 나간 머리
				g.fill(Math.round(x - 17 * s), Math.round(h / 2f + 5 * s), Math.round(x + 24 * s), Math.round(h / 2f + 8 * s), 0xFF3A0205);
				body(g, u, x, h / 2f + 2 * s, s, 1.5708f, 10, -1);
				body(g, u, x + 25 * s, h / 2f + 10 * s, s, 0.6f, 0, -1);
			} else body(g, u, x, h / 2f, s, 0, -1, -1);
		}
		big(g, body ? "시체 발견!" : "긴급 회의!", w * 0.65f - shake, h / 2f - 20, 3 * (1 + (1 - in) * 0.8f), alpha(0xFFFFFFFF, k));
		big(g, str("by"), w * 0.65f, h / 2f + 14, 1.2f, alpha(0xFFFFE9C0, k));
	}

	// ───────────── 찔린 사람만 보는 장면 ─────────────

	private static void killed(GuiGraphicsExtractor g, float t, int w, int h) {
		float out = Math.min(1, (len - t) / 0.7f);
		g.fill(0, 0, w, h, alpha(0xFF050203, out));
		int band = Math.round(h * 0.26f * ease(t / 0.15f));
		g.fill(0, h / 2 - band, w, h / 2 + band, alpha(0xFF5A0A10, out));
		g.fill(0, h / 2 - band, w, h / 2 - band + 3, alpha(0xFFE5242C, out));
		g.fill(0, h / 2 + band - 3, w, h / 2 + band, alpha(0xFFE5242C, out));
		UUID me = id("u"), by = id("by");
		if (me == null || by == null) return;
		int part = Gore.Part.valueOf(str("part")).ordinal(), white = (int) (255 * out) << 24 | 0xFFFFFF;
		float s = h / 78f, cut = Math.max(0, t - 0.55f), lunge = ease(t / 0.5f), mx = w * 0.62f, my = h / 2f;
		body(g, by, w * 0.1f + w * 0.28f * lunge, h / 2f, s, 0.14f * lunge, -1, white);
		if (cut <= 0) body(g, me, mx, my, s, 0, -1, white);
		else if (part == 1) body(g, me, mx + ease(cut / 0.6f) * 26, my + cut * cut * 20, s, Math.min(1.5f, cut * cut * 2.2f), -1, white);
		else {
			body(g, me, mx + cut * 10, my + cut * cut * 26, s, Math.min(1.4f, cut * cut * 1.6f), 10 + part, white);
			body(g, me, mx + cut * 70, my - cut * 90 + cut * cut * 150, s, cut * 1.4f, part, white);
		}
		if (t > 0.42f && t < 0.75f) {   // 칼이 지나간 자리
			float a = 1 - (t - 0.42f) / 0.33f;
			g.pose().pushMatrix();
			g.pose().translate(mx, my - (part == 0 ? 8 * s : part >= 4 ? -8 * s : 2 * s));
			g.pose().rotate(-0.35f);
			g.fill(-w / 3, -5, w / 3, 5, alpha(0x80FF4040, a));
			g.fill(-w / 2, -2, w / 2, 2, alpha(0xFFFFFFFF, a));
			g.pose().popMatrix();
		}
		if (cut > 0) for (int i = 0; i < 70; i++) {   // 튀는 피
			double a = Gore.noise(i * 1.7, 3, 5) * 3.4 - 2.6, v = 60 + 230 * Gore.noise(i * 2.3, 8, 6);
			float x = (float) (mx + Math.cos(a) * v * cut), y = (float) (my - 4 * s + Math.sin(a) * v * cut + 170 * cut * cut);
			int r = 1 + i % 3;
			g.fill(Math.round(x) - r, Math.round(y) - r, Math.round(x) + r, Math.round(y) + r, alpha(0xFFC01018, out));
		}
	}

	// ───────────── 우주 장면 (그림은 Cine, 여기서는 소리와 글) ─────────────

	/** 때가 되면 한 번씩 나는 소리 {때, 소리, 크기, 높이} */
	private static final Object[][] EJECT_S = {{0f, "block.iron_door.open", 0.8f, 0.6f}, {0.05f, "entity.breeze.wind_burst", 0.7f, 0.7f}, {3.1f, "block.portal.trigger", 0.28f, 0.5f}, {5.4f, "entity.warden.heartbeat", 0.9f, 0.7f}, {6.3f, "entity.warden.heartbeat", 1f, 0.6f}, {7.35f, "entity.warden.sonic_boom", 0.5f, 0.5f}},
			BOOM_S = {{0f, "entity.warden.sonic_charge", 1f, 1f}, {0.1f, "block.beacon.deactivate", 0.8f, 0.5f}, {1.5f, "block.anvil.land", 0.25f, 0.5f}, {2.0f, "block.anvil.land", 0.35f, 0.6f}, {2.4f, "entity.iron_golem.damage", 0.7f, 0.5f}, {2.65f, "block.respawn_anchor.deplete", 0.8f, 0.5f},
					{3.0f, "entity.generic.explode", 1f, 0.5f}, {3.0f, "entity.lightning_bolt.thunder", 0.8f, 0.5f}, {3.15f, "entity.dragon_fireball.explode", 0.8f, 0.5f}, {3.9f, "entity.warden.sonic_boom", 0.5f, 0.5f}, {4.6f, "entity.generic.explode", 0.35f, 0.6f}, {5.3f, "entity.generic.explode", 0.2f, 0.5f}},
			WARP_S = {{0.1f, "block.beacon.activate", 0.7f, 0.6f}, {0.9f, "block.portal.trigger", 0.4f, 1.3f}, {1.6f, "block.beacon.power_select", 0.6f, 0.6f}, {2.5f, "entity.warden.sonic_charge", 0.6f, 1.4f}, {3.5f, "entity.warden.sonic_boom", 0.5f, 1.2f}, {3.5f, "entity.firework_rocket.large_blast_far", 0.8f, 0.6f}, {4.1f, "block.beacon.ambient", 1f, 0.7f}};
	/** 불이 하나씩 꺼지고, 숨과 심장 소리가 느려지다 멎음. 그 뒤로는 조용함 */
	private static final Object[][] AIR_S = {{0.35f, "block.copper_bulb.turn_off", 0.7f, 0.6f}, {0.35f, "block.beacon.deactivate", 0.4f, 0.7f}, {0.9f, "block.copper_bulb.turn_off", 0.9f, 0.5f}, {1.5f, "block.copper_bulb.turn_off", 1f, 0.5f}, {1.5f, "block.beacon.deactivate", 0.7f, 0.5f},
			{1.75f, "entity.player.breath", 0.7f, 0.6f}, {2.6f, "entity.warden.heartbeat", 0.9f, 0.8f}, {3.7f, "entity.warden.heartbeat", 0.7f, 0.7f}, {5.2f, "entity.warden.heartbeat", 0.45f, 0.6f}, {6.5f, "block.glass.hit", 0.12f, 0.5f}, {7.3f, "block.chain.hit", 0.15f, 0.5f}};
	private static int cue;

	private static void cues(Object[][] l, float t) {
		while (cue < l.length && t >= (float) l[cue][0]) {
			sound((String) l[cue][1], (float) l[cue][2], (float) l[cue][3]);
			cue++;
		}
	}

	private static boolean space(GuiGraphicsExtractor g, int w, int h) {
		g.fill(0, 0, w, h, 0xFF000000);
		return Cine.draw(g);
	}

	private static void warp(GuiGraphicsExtractor g, float t, int w, int h) {
		cues(WARP_S, t);
		space(g, w, h);
		g.fill(0, 0, w, h, alpha(0xFF000000, Math.max(1 - t / 0.5f, (t - len + 0.45f) / 0.4f)));
	}

	private static void boom(GuiGraphicsExtractor g, float t, int w, int h) {
		cues(BOOM_S, t);
		space(g, w, h);
		g.fill(0, 0, w, h, alpha(0xFF000000, (t - len + 0.8f) / 0.7f));
	}

	private static void air(GuiGraphicsExtractor g, float t, int w, int h) {
		cues(AIR_S, t);
		space(g, w, h);
		g.fill(0, 0, w, h, alpha(0xFF000000, (t - len + 1.1f) / 1f));
	}

	/** 추방: 블랙홀로 떨어짐. 글은 장면이 멀어진 뒤 한 글자씩 */
	private static void eject(GuiGraphicsExtractor g, float t, int w, int h) {
		if (id("u") != null) cues(EJECT_S, t);
		space(g, w, h);
		g.fill(0, 0, w, h, alpha(0xFF000000, Math.max(1 - t / 0.35f, (t - len + 0.5f) / 0.45f)));
		float a = Math.min(1, (len - t) / 0.5f), y = h * 0.80f, from = 3.5f;
		String s = str("text");
		int n = Math.max(0, Math.min(s.length(), (int) ((t - from) * 9)));
		if (n > said) {
			said = n;
			sound("block.note_block.hat", 0.5f, 1.3f);
		}
		big(g, s.substring(0, n), w / 2f, y, 2, alpha(0xFFFFFFFF, a));
		if (n == s.length()) big(g, str("sub"), w / 2f, y + 24, 1.2f, alpha(0xFFFF9A7A, Math.min(a, (t - from - n / 9f) / 0.5f)));
	}

	private MafiaShow() {}
}
