package kr.jurumarble.ui;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

/**
 * 컬링 중 화면 오른쪽에 위에서 본 하우스 미니맵 (위 = 백라인 쪽, 아래 = 호그라인).
 * 서버 메시지: {"op":"curling","on":true,"w":반폭,"tee":,"r":하우스반지름,"hog":,"back":,"end":,"sr":스톤반지름,"zone":가드보호중,
 *   "stones":[[u,z,rgb,flag],...]}  flag 1 = 점수 나는 스톤, 2 = 지금 미끄러지는 스톤. {"op":"curling","on":false} = 지움
 */
final class CurlingHud {
	private static JsonObject state;

	static void init() {
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("jurumarble", "curling_map"), (g, dt) -> draw(g));
	}

	static void set(JsonObject o) { state = o.has("on") && o.get("on").getAsBoolean() ? o : null; }

	private static double d(JsonObject o, String k, double def) { return o.has(k) ? o.get(k).getAsDouble() : def; }

	private static void draw(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		JsonObject o = state;
		if (o == null || mc.player == null) return;
		double hw = d(o, "w", 3.5), tee = d(o, "tee", 28), hr = d(o, "r", 3.6), hog = d(o, "hog", 18.5),
				back = d(o, "back", 31.6), end = d(o, "end", 34.5), sr = d(o, "sr", 0.44);
		double z0 = hog - 0.6, z1 = end;
		double k = 9;                                   // 1블록 = 9칸
		int W = (int) Math.round(2 * hw * k), H = (int) Math.round((z1 - z0) * k);
		int sw = mc.getWindow().getGuiScaledWidth(), sh = mc.getWindow().getGuiScaledHeight();
		int x0 = sw - W - 10, y0 = (sh - H) / 2 + 6;
		// 화면 좌표: u → 오른쪽, z 가 클수록 위
		double cx = x0 + W / 2.0;
		java.util.function.DoubleUnaryOperator Y = z -> y0 + (z1 - z) * k;

		// 테두리 + 얼음
		g.fill(x0 - 3, y0 - 14, x0 + W + 3, y0 + H + 3, 0xC0101830);
		g.fill(x0, y0, x0 + W, y0 + H, 0xFFDCEBF7);
		boolean zone = o.has("zone") && o.get("zone").getAsBoolean();
		g.text(mc.font, zone ? "§b가드 보호 중" : "§f하우스", x0, y0 - 11, 0xFFFFFFFF, true);
		if (zone) g.fill(x0, (int) Y.applyAsDouble(tee - hr), x0 + W, (int) Y.applyAsDouble(hog), 0x7088C8F0);
		// 하우스 고리
		double hy = Y.applyAsDouble(tee);
		disc(g, cx, hy, hr * k, 0xFF5B82E0, x0, y0, W, H);
		disc(g, cx, hy, hr * k * 0.67, 0xFFF4F4F4, x0, y0, W, H);
		disc(g, cx, hy, hr * k * 0.4, 0xFFE85050, x0, y0, W, H);
		disc(g, cx, hy, hr * k * 0.13, 0xFFF4F4F4, x0, y0, W, H);
		// 선: 센터, 티, 백, 호그
		g.fill((int) cx, y0, (int) cx + 1, y0 + H, 0x90202020);
		hline(g, x0, W, Y.applyAsDouble(tee), 0x90202020);
		hline(g, x0, W, Y.applyAsDouble(back), 0xC0202020);
		hline(g, x0, W, Y.applyAsDouble(hog), 0xFFD02020);

		// 스톤
		JsonArray st = o.has("stones") ? o.getAsJsonArray("stones") : new JsonArray();
		long t = System.currentTimeMillis();
		for (JsonElement el : st) {
			JsonArray a = el.getAsJsonArray();
			double u = a.get(0).getAsDouble(), z = a.get(1).getAsDouble();
			int rgb = a.get(2).getAsInt(), flag = a.size() > 3 ? a.get(3).getAsInt() : 0;
			if (z < z0 - sr || z > z1 + sr) continue;
			double sx = cx + u * k, sy = Y.applyAsDouble(z), r = Math.max(2.5, sr * k);
			int ring = (flag & 1) != 0 ? 0xFFFFD84A : 0xFF202020;
			if ((flag & 2) != 0 && (t / 150) % 2 == 0) ring = 0xFFFFFFFF;
			disc(g, sx, sy, r + 1.2, ring, x0, y0, W, H);
			disc(g, sx, sy, r, 0xFF000000 | rgb, x0, y0, W, H);
		}
	}

	private static void hline(GuiGraphicsExtractor g, int x0, int w, double y, int c) {
		int iy = (int) Math.round(y);
		g.fill(x0, iy, x0 + w, iy + 1, c);
	}

	/** 채운 원 (가로줄로), 판 밖은 자름 */
	private static void disc(GuiGraphicsExtractor g, double cx, double cy, double r, int c, int x0, int y0, int W, int H) {
		int top = (int) Math.floor(cy - r), bot = (int) Math.ceil(cy + r);
		for (int y = Math.max(top, y0); y < Math.min(bot, y0 + H); y++) {
			double dy = y + 0.5 - cy;
			if (Math.abs(dy) > r) continue;
			double dx = Math.sqrt(r * r - dy * dy);
			int a = (int) Math.max(x0, Math.round(cx - dx)), b = (int) Math.min(x0 + W, Math.round(cx + dx));
			if (b > a) g.fill(a, y, b, y + 1, c);
		}
	}

	private CurlingHud() { }
}
