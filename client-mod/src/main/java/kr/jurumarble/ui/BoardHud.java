package kr.jurumarble.ui;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** 미니 보드판을 크게 보는 동안 화면 오른쪽에 진행 상황 글. 서버 메시지: {"op":"board","text":"여러 줄"} (빈 글 = 지움) */
final class BoardHud {
	private static String[] lines = {};

	static void init() {
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("jurumarble", "board_status"), (g, dt) -> draw(g));
	}

	static void set(String text) { lines = text.isEmpty() ? new String[0] : text.split("\n"); }

	private static boolean board(ItemStack s) {
		Identifier m = s.get(DataComponents.ITEM_MODEL);
		return m != null && m.getNamespace().equals("jurumarble") && m.getPath().startsWith("mini_board");
	}

	private static void draw(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		if (lines.length == 0 || mc.player == null) return;
		if (!board(mc.player.getMainHandItem()) && !board(mc.player.getOffhandItem())) return;
		int w = 0, lh = mc.font.lineHeight + 2;
		for (String l : lines) w = Math.max(w, mc.font.width(l));
		int x = 8, y = 8, pad = 5;
		g.fill(x, y, x + w + pad * 2, y + lines.length * lh + pad * 2 - 2, 0xB0281A0A);
		for (int i = 0; i < lines.length; i++) g.text(mc.font, lines[i], x + pad, y + pad + i * lh, 0xFFFFFFFF, true);
	}

	private BoardHud() { }
}
