package kr.jurumarble.ui.mafia;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.resources.Identifier;
import kr.jurumarble.ui.SceneSound;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 다 같이 앉아 별똥별을 보는 장면 (그림은 Cine + shaders/core/star.fsh, 여기서는 글과 소리).
 * 서버: {"op":"sky", "who":[사람들], "plan":[첫 별, 간격, 쏟아지는 때, 앞에서 몇 명이 별을 받는지], "len":초, "lines":[{"t":언제,"d":얼마나,"s":글,"c":색}]} / {"op":"sky","stop":true}
 */
public final class StarShow {
	private StarShow() {}

	private record Line(float t, float d, String s, int c, boolean name) {}
	private record Cue(float t, String id, float vol, float pitch) {}

	private static boolean on, reveal;
	private static long cutAt;
	public static void intro(int ticks) {
		if (on) return;
		Cine.prepareStars();
		cutAt = System.nanoTime() + Math.clamp(ticks, 20, 100) * 50_000_000L;
	}
	private static long at;
	private static float len;
	private static int cue;
	private static final List<Line> lines = new ArrayList<>();
	private static final List<Cue> cues = new ArrayList<>();
	private static final List<SceneSound> playing = new ArrayList<>();

	static void init() {
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((h, mc) ->
			mc.execute(() -> { cutAt = 0; reveal = false; }));
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("jurumarble", "star_show"), (g, dt) -> draw(g));
	}

	public static void set(JsonObject o) {
		stopEffects();
		reveal = cutAt != 0 && !o.has("stop");
		cutAt = 0;
		if (o.has("stop")) {
			if (on) Cine.stop();
			on = false;
			return;
		}
		List<UUID> who = new ArrayList<>();
		for (JsonElement e : o.getAsJsonArray("who")) if (who.size() < 10) who.add(UUID.fromString(e.getAsString()));
		JsonArray p = o.getAsJsonArray("plan");
		float[] plan = new float[4];
		for (int i = 0; i < 4; i++) plan[i] = p.get(i).getAsFloat();
		len = o.get("len").getAsFloat();
		lines.clear();
		for (JsonElement e : o.getAsJsonArray("lines")) {
			JsonObject l = e.getAsJsonObject();
			boolean name = l.has("name") && l.get("name").getAsBoolean();
			if (len >= 75.5f && !name) continue;
			lines.add(new Line(l.get("t").getAsFloat(), l.get("d").getAsFloat(), l.get("s").getAsString(),
					l.get("c").getAsInt(), name));
		}
		score(plan, who.size());
		Minecraft mc = Minecraft.getInstance();
		if (mc.gui.screen() != null && !(mc.gui.screen() instanceof PauseScreen)) mc.gui.setScreen(null);
		at = System.currentTimeMillis();
		cue = 0;
		on = true;
		UUID self = mc.player == null ? null : mc.player.getUUID();
		Cine.stars(len, who, plan, len >= 75.5f ? giftSeat(who, self, plan) : 0, lines.size());
	}

	// 시연용 별의 개수에는 가상 좌석도 포함된다. 자기 별에 이름이 뜨는 사람만 손으로 받는다.
	static int giftSeat(List<UUID> who, UUID self, float[] plan) {
		int seat = self == null ? -1 : who.indexOf(self);
		if (seat < 0 || seat >= plan[3]) return 0;
		float when = plan[0] + seat * plan[1];
		for (Line line : lines)
			if (line.name && Math.abs(line.t - when) < 0.001f) return seat + 1;
		return 0;
	}

	/** 연말판은 도입부에 수면을 가를 때의 물소리만 더한다. 짧은 판의 타이밍은 유지한다. */
	private static void score(float[] plan, int viewers) {
		cues.clear();
		float rain = plan[2];
		int n = Math.clamp(Math.round(plan[3]), 0, 10);
		boolean extended = len >= 59.5f && rain >= 39.5f;
		boolean mixedIntro = len >= 71.5f;
		if (len >= 83.5f && rain >= 50.5f && !lines.isEmpty()) {
			cues.add(new Cue(3.48f, "wish", .53f, 1f));
			cues.add(new Cue(11.65f, "wake", 0.125f, 1f));
		} else if (!mixedIntro) {
			float intro = plan[0] / 13f;
			cues.add(new Cue(5.45f * intro, "shore", 0.21f, 1f));
			if (viewers >= 3) {
				cues.add(new Cue(7.27f * intro, "tap", 0.60f, 1f));
				cues.add(new Cue(7.77f * intro, "tap", 0.53f, 0.94f));
			}
			cues.add(new Cue(10.12f * intro, "reflection", 0.25f, 1f));
		}
		for (int i = 0; i < n; i++) {
			float pitch = 0.91f + 0.045f * (i * 3 % 5);
			cues.add(new Cue(plan[0] + i * plan[1], "trail", mixedIntro ? 0.14f : 0.20f, pitch));
		}
		cues.add(new Cue(rain - 0.28f, "shower", 0.25f, 1f));
		cues.add(new Cue(rain + (extended ? 9.45f : 3.38f), "reveal", 0.38f, 1f));
		if (extended) cues.add(new Cue(rain + 12.74f, "glass", 0.20f, 1.48f));
		// gift(i) + 2.06초에 금빛이 가장 밝아진다. 짧은 간격으로 겹치는 잔향을 줄인다.
		float gain = 0.31f / (float) Math.sqrt(Math.clamp(n, 1, 5));
		float[] pitch = {0.82f, 0.92f, 1.03f, 1.23f, 1.38f};
		for (int i = 0; i < n; i++)
			cues.add(new Cue(rain + (extended ? 16.16f + 0.12f * i : 8.03f + 0.16f * i), "glass", gain, pitch[i % pitch.length]));
		cues.add(new Cue(rain + (extended ? 17.65f : 10.13f), "return", 0.19f, 1.18f));
	}

	private static void stopEffects() {
		var manager = Minecraft.getInstance().getSoundManager();
		for (var sound : playing) manager.stop(sound);
		playing.clear();
	}

	private static void play(Cue c) {
		var id = Identifier.fromNamespaceAndPath("jurumarble_ui", c.id.equals("wish") ? "shore.wish" : "star." + c.id);
		var sound = new SceneSound(id,c.vol,c.pitch);
		Minecraft.getInstance().getSoundManager().play(sound);
		playing.add(sound);
	}

	private static int fade(int c, float a) { return (int) (255 * Math.max(0, Math.min(1, a))) << 24 | c & 0xFFFFFF; }

	private static void draw(GuiGraphicsExtractor g) {
		if (!on) {
			if (cutAt != 0) {
				float left = (cutAt - System.nanoTime()) / 1_000_000_000f;
				if (left < -5) cutAt = 0;
				else if (left < 1.15f) g.fill(0, 0, g.guiWidth(), g.guiHeight(), fade(0, WishFade.out(left)));
			}
			return;
		}
		float t = (System.currentTimeMillis() - at) / 1000f;
		int w = g.guiWidth(), h = g.guiHeight();
		if (t > len) {      // 어두운 데서 게임 화면으로
			Cine.stop();
			float k = (t - len) / 0.9f;
			if (k >= 1) { stopEffects(); on = false; } else g.fill(0, 0, w, h, fade(0, 1 - k));
			return;
		}
		while (cue < cues.size() && t >= cues.get(cue).t) {
			Cue c = cues.get(cue++);
			if (t - c.t < 0.5f) play(c);
		}
		if (!Cine.draw(g) && (len >= 83.5f || t > 0.3f)) g.fill(0, 0, w, h, 0xFF060A1C);     // 그래픽카드가 못 그리면 밤하늘색에 글만
		if (reveal && t < 1.1f) g.fill(0, 0, w, h, fade(0, WishFade.in(t)));
		g.fill(0, 0, w, h, fade(0, (t - len + 1.3f) / 1.2f));
		Minecraft mc = Minecraft.getInstance();
		for (Line l : lines) {
			float ramp = l.name ? 0.15f : 0.4f;
			float a = Math.min(t - l.t, l.t + l.d - t) / ramp;
			if (a <= 0.04f) continue;
			int tw = mc.font.width(l.s);
			float size = l.name ? 390f : len >= 71.5f ? 300f : 330f;
			float s = Math.min(Math.max(1f, h / size), w * 0.9f / Math.max(1, tw));
			g.pose().pushMatrix();
			g.pose().translate(w / 2f, h * 0.89f);
			g.pose().scale(s, s);
			if (len < 59.5f) {
				g.fill(-tw / 2 - 6, -4, tw / 2 + 6, 12, fade(0x04060F, a * 0.45f));
			} else {
				// 호수와 인물을 가리지 않도록 글자에 옅은 외곽선만 남긴다.
				int ink = fade(0x05091D, a * 0.68f);
				g.text(mc.font, l.s, -tw / 2 - 1, 0, ink, false);
				g.text(mc.font, l.s, -tw / 2 + 1, 0, ink, false);
				g.text(mc.font, l.s, -tw / 2, -1, ink, false);
				g.text(mc.font, l.s, -tw / 2, 1, ink, false);
			}
			g.text(mc.font, l.s, -tw / 2, 0, fade(l.c, a), true);
			g.pose().popMatrix();
		}
	}
}
