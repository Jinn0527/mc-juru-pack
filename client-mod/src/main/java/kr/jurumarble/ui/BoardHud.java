package kr.jurumarble.ui;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** 미니 보드판을 크게 보는 동안 화면 왼쪽에 진행 상황 글. 서버 메시지: {"op":"board","text":"여러 줄"} (빈 글 = 지움) */
final class BoardHud {
	private static String[] lines = {};

	static void init() {
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> set(""));
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("jurumarble", "board_status"), (g, dt) -> draw(g));
	}

	static void set(String text) { layout = null; lines = text.isEmpty() ? new String[0] : text.split("\n"); }

	private static boolean board(ItemStack s) {
		Identifier m = s.get(DataComponents.ITEM_MODEL);
		return m != null && m.getNamespace().equals("jurumarble") && m.getPath().startsWith("mini_board");
	}

	private record Layout(int width,int height,int generation,int panelW,int panelH,int first,int end,
			int left,boolean split,String header,float scale) {}
	private static Layout layout;

	private static Layout measure(GuiGraphicsExtractor g, Minecraft mc) {
		int w = 0, lh = mc.font.lineHeight + 2;
		for (String l : lines) w = Math.max(w, mc.font.width(l));
		int pad = 6, panelW = w + pad * 2, panelH = lines.length * lh + pad * 2;
		// 보드판은 화면 높이에 따라 커진다. 왼쪽 여백을 넘을 때만 상단 2열로 전환한다.
		boolean crowded = panelW + 12 > g.guiWidth() / 2 - g.guiHeight() * .38f
				&& panelH + 8 > g.guiHeight() / 3;
		int first = 0, end = lines.length;
		while (first < end && !playerRow(lines[first])) first++;
		while (end > first && !playerRow(lines[end - 1])) end--;
		boolean split = crowded && end - first >= 3;
		String header = "";
		int left = 0;
		if (split) {
			int right = 0;
			for (int i = 0; i < lines.length; i++) {
				if (i < first || i >= end) header += (header.isEmpty() ? "" : "   ") + lines[i];
				else if ((i - first) % 2 == 0) left = Math.max(left, mc.font.width(lines[i]));
				else right = Math.max(right, mc.font.width(lines[i]));
			}
			panelW = Math.max(mc.font.width(header), left + 2 * pad + right) + pad * 2;
			panelH = pad * 2 + (1 + (end - first + 1) / 2) * lh + 3;
		}
		float maxH = split ? g.guiHeight() / 3f - 8 : g.guiHeight() - 48f;
		float scale = Math.min(1f, Math.min((g.guiWidth() - 16f) / panelW, maxH / panelH));
		return new Layout(g.guiWidth(),g.guiHeight(),GlassText.generation,panelW,panelH,first,end,left,split,header,scale);
	}

	private static void draw(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		if (lines.length == 0 || mc.player == null || mc.gui.screen() != null) return;
		if (!board(mc.player.getMainHandItem()) && !board(mc.player.getOffhandItem())) return;
		if (layout==null || layout.width!=g.guiWidth() || layout.height!=g.guiHeight()
				|| layout.generation!=GlassText.generation) layout=measure(g,mc);
		int pad=6, lh=mc.font.lineHeight+2, panelW=layout.panelW, panelH=layout.panelH;
		int first=layout.first, end=layout.end, left=layout.left;
		boolean split=layout.split;
		float scale=layout.scale;
		String header=layout.header;
		g.pose().pushMatrix();
		g.pose().translate(8f, 8f);
		g.pose().scale(scale, scale);
		if (GlassHud.liquid()) ChatGlass.Pane.MINI.draw(g,0,0,panelW,panelH,255);
		else {
			g.fill(0, 0, panelW, panelH, 0xE5261B17);
			g.fill(0, 0, panelW, 2, 0xFFFFB55C);
		}
		int divider = left + 2 * pad;
		if (split) {
			g.text(mc.font, header, pad, pad, 0xFFFFFFFF, true);
			g.fill(divider, pad + lh + 2, divider + 1, panelH - pad, 0x80FFB55C);
		}
		for (int i = split ? first : 0; i < (split ? end : lines.length); i++) {
			boolean second = split && (i - first) % 2 == 1;
			int x = second ? divider + 1 : 0;
			int y = pad + (split ? (1 + (i - first) / 2) * lh + 3 : i * lh);
			if (lines[i].startsWith("§e▶"))
				g.fill(x, y - 1, split && !second ? divider : panelW, y + lh - 1, 0x604E96A0);
			g.text(mc.font, lines[i], x + pad, y, 0xFFFFFFFF, true);
		}
		g.pose().popMatrix();
	}

	private static boolean playerRow(String line) {
		return line.startsWith("§e▶") || line.startsWith("§7  ");
	}

	private BoardHud() { }
}
