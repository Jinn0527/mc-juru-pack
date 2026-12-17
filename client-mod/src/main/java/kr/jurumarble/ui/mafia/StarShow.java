package kr.jurumarble.ui.mafia;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 다 같이 앉아 별똥별을 보는 장면 (그림은 Cine + shaders/core/star.fsh, 여기서는 글과 소리).
 * 서버: {"op":"sky", "who":[사람들], "plan":[첫 별, 간격, 쏟아지는 때, 앞에서 몇 명이 별을 받는지], "len":초, "lines":[{"t":언제,"d":얼마나,"s":글,"c":색}]} / {"op":"sky","stop":true}
 */
public final class StarShow {
	private StarShow() {}

	private record Line(float t, float d, String s, int c) {}
	private record Cue(float t, String id, float vol, float pitch) {}

	private static boolean on;
	private static long at;
	private static float len, firstWish;
	private static int cue;
	private static final List<Line> lines = new ArrayList<>();
	private static final List<Cue> cues = new ArrayList<>();

	static void init() {
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("jurumarble", "star_show"), (g, dt) -> draw(g));
	}

	public static void set(JsonObject o) {
		if (o.has("stop")) {
			if (on) Cine.stop();
			ShipSound.night(0);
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
			lines.add(new Line(l.get("t").getAsFloat(), l.get("d").getAsFloat(), l.get("s").getAsString(), l.get("c").getAsInt()));
		}
		firstWish = plan[0];
		score(plan);
		Minecraft mc = Minecraft.getInstance();
		if (mc.gui.screen() != null && !(mc.gui.screen() instanceof PauseScreen)) mc.gui.setScreen(null);
		at = System.currentTimeMillis();
		cue = 0;
		on = true;
		Cine.stars(len, who, plan);
	}

	/** 소리: 별 하나마다 한 음씩 올라가고, 쏟아질 때 종소리가 흩어지다가, 별자리가 이어지며 화음으로 */
	private static void score(float[] plan) {
		cues.clear();
		float b = plan[2];
		int n = Math.round(plan[3]);
		float[] scale = {0.5f, 0.561f, 0.63f, 0.749f, 0.841f, 1f, 1.122f, 1.26f, 1.498f, 1.682f};
		cues.add(new Cue(0.1f, "block.beacon.deactivate", 0.35f, 0.6f));
		cues.add(new Cue(0.9f, "block.amethyst_block.resonate", 0.8f, 0.6f));
		cues.add(new Cue(plan[0] * (10.4f / 13f), "item.trident.riptide_1", 0.18f, 1.5f));
		cues.add(new Cue(plan[0] * (11.55f / 13f), "block.amethyst_block.chime", 1f, 0.7f));
		for (int i = 0; i < n; i++) {
			float t = plan[0] + i * plan[1];
			cues.add(new Cue(t, "item.trident.riptide_2", 0.22f, 1.3f));
			cues.add(new Cue(t + 0.1f, "block.note_block.chime", 0.9f, scale[i]));
			cues.add(new Cue(t + 0.5f, "block.amethyst_block.chime", 1f, scale[i] * 1.2f));
		}
		// 쏟아질 때: 폭죽·파도 소리 없이 낮은 울림 위에 맑은 음이 듬성듬성
		cues.add(new Cue(b, "block.amethyst_block.resonate", 0.6f, 0.5f));
		for (int i = 0; i < 7; i++) {
			float r = (float) Gore.noise(i * 1.9, 4, 7);
			cues.add(new Cue(b + 0.3f + i * 0.55f + 0.2f * r, "block.amethyst_block.chime", 0.35f + 0.2f * r, scale[(i * 3 + 4) % 10] * 1.2f));
		}
		for (int i = 0; i < 5; i++) cues.add(new Cue(b + 3.6f + i * 0.42f, "block.amethyst_block.chime", 0.8f, scale[i * 2]));
		for (int i = 0; i < n; i++) cues.add(new Cue(b + 7.3f + 0.16f * i, "block.note_block.bell", 0.6f, scale[Math.min(9, i + 3)]));
		cues.sort((x, y) -> Float.compare(x.t, y.t));
	}

	private static int fade(int c, float a) { return (int) (255 * Math.max(0, Math.min(1, a))) << 24 | c & 0xFFFFFF; }

	private static void draw(GuiGraphicsExtractor g) {
		if (!on) return;
		float t = (System.currentTimeMillis() - at) / 1000f;
		int w = g.guiWidth(), h = g.guiHeight();
		if (t > len) {      // 어두운 데서 게임 화면으로
			Cine.stop();
			float k = (t - len) / 0.9f;
			ShipSound.night(k >= 1 ? 0 : 0.5f * (1 - k));
			if (k >= 1) on = false; else g.fill(0, 0, w, h, fade(0, 1 - k));
			return;
		}
		// 셰이더와 같은 도입부 시계. 미리 채우는 오디오 버퍼만큼 조금 앞서 조절한다.
		float intro = (t + 0.45f) * 13f / Math.max(firstWish, 0.1f);
		float lake = Math.clamp(Math.min((intro - 6f) / 2.5f, (13f - intro) / 2f), 0f, 1f);
		ShipSound.night(0.5f * Math.min(1, Math.max(0, (t - 0.8f) / 2.5f)), lake);   // 풀벌레·물·바람이 밤이 되면서 천천히 깔림
		while (cue < cues.size() && t >= cues.get(cue).t) {
			Cue c = cues.get(cue++);
			if (t - c.t < 0.5f) MafiaHud.sound(c.id, c.vol, c.pitch);
		}
		if (!Cine.draw(g) && t > 0.3f) g.fill(0, 0, w, h, 0xFF060A1C);     // 그래픽카드가 못 그리면 밤하늘색에 글만
		g.fill(0, 0, w, h, fade(0, (t - len + 1.3f) / 1.2f));
		Minecraft mc = Minecraft.getInstance();
		for (Line l : lines) {
			float a = Math.min((t - l.t) / 0.4f, (l.t + l.d - t) / 0.4f);
			if (a <= 0.04f) continue;
			int tw = mc.font.width(l.s);
			float s = Math.min(Math.max(1f, h / 330f), w * 0.9f / Math.max(1, tw));   // 영화 자막 크기 (예전 h/165 는 너무 컸음)
			g.pose().pushMatrix();
			g.pose().translate(w / 2f, h * 0.89f);
			g.pose().scale(s, s);
			g.fill(-tw / 2 - 6, -4, tw / 2 + 6, 12, fade(0x04060F, a * 0.45f));
			g.text(mc.font, l.s, -tw / 2, 0, fade(l.c, a), true);
			g.pose().popMatrix();
		}
	}
}
