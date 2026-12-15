package kr.jurumarble.ui.mafia;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;
import kr.jurumarble.ui.TaskHud;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 회의 투표판. 닫아도(ESC) 지도 키로 다시 열림 (말하기 키를 쓰려면 닫아야 해서).
 * 서버: {"op":"meet","st":"talk|vote|result|off","left":ms,"alive":나,"voted":내가 했나,"skill":"check|heal|","rows":[{"u","n","dead","voted","by":[uuid]}],"skip":[uuid]}
 */
public final class MeetingScreen extends Screen {
	private record Row(UUID u, String n, boolean dead, boolean voted, List<UUID> by) {}

	private static String st = "off", skill = "";
	private static long end;
	private static boolean alive, voted;
	private static List<Row> rows = List.of();
	private static List<UUID> skip = List.of();
	private UUID pick;             // 고른 사람
	private boolean pickSkip;

	private MeetingScreen() { super(Component.literal("회의")); }

	public static void set(JsonObject o) {
		String before = st;
		st = o.get("st").getAsString();
		Minecraft mc = Minecraft.getInstance();
		if (st.equals("off")) {
			if (mc.gui.screen() instanceof MeetingScreen) mc.gui.setScreen(null);
			return;
		}
		end = System.currentTimeMillis() + o.get("left").getAsLong();
		alive = o.get("alive").getAsBoolean();
		voted = o.get("voted").getAsBoolean();
		skill = o.get("skill").getAsString();
		List<Row> l = new ArrayList<>();
		for (JsonElement e : o.getAsJsonArray("rows")) {
			JsonObject r = e.getAsJsonObject();
			l.add(new Row(UUID.fromString(r.get("u").getAsString()), r.get("n").getAsString(), r.get("dead").getAsBoolean(), r.get("voted").getAsBoolean(), ids(r.get("by"))));
		}
		rows = l;
		skip = ids(o.get("skip"));
		if (!st.equals(before)) {
			if (st.equals("vote")) MafiaHud.sound("block.note_block.bell", 1, 1.2f);
			if (st.equals("result")) MafiaHud.sound("block.note_block.bell", 1, 0.8f);
			if (mc.gui.screen() == null) open();
		}
	}

	private static List<UUID> ids(JsonElement e) {
		List<UUID> l = new ArrayList<>();
		if (e != null) for (JsonElement x : e.getAsJsonArray()) l.add(UUID.fromString(x.getAsString()));
		return l;
	}

	public static void open() { if (!st.equals("off")) Minecraft.getInstance().gui.setScreen(new MeetingScreen()); }

	@Override
	public boolean isPauseScreen() { return false; }

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float pt) { g.fill(0, 0, width, height, 0x50000000); }

	// 판: 가운데, 두 줄
	private int pw() { return Math.min(width - 20, 380); }
	private int lines() { return Math.max(1, (rows.size() + 1) / 2); }
	private int ch() { return Math.max(18, Math.min(34, (height - 20 - 62) / lines())); }
	private int ph() { return 62 + lines() * ch(); }
	private int px() { return (width - pw()) / 2; }
	private int py() { return (height - ph()) / 2; }
	private int[] cell(int i) {
		int w = (pw() - 24) / 2;
		return new int[]{px() + 8 + i % 2 * (w + 8), py() + 30 + i / 2 * ch(), w, ch() - 4};
	}
	private int[] skipBox() { return new int[]{px() + 8, py() + ph() - 26, 92, 18}; }

	/** 고른 칸 오른쪽 단추들: 0 취소, 1 투표, 2 능력 */
	private int[] act(int[] c, int k) {
		int s = Math.min(16, c[3] - 2);
		return new int[]{c[0] + c[2] - (s + 3) * (k + 1), c[1] + (c[3] - s) / 2, s, s};
	}

	private static boolean in(int[] b, double x, double y) { return x >= b[0] && x < b[0] + b[2] && y >= b[1] && y < b[1] + b[3]; }
	private static boolean canVote() { return alive && !voted && st.equals("vote"); }
	private static boolean canSkill() { return alive && !skill.isEmpty() && !st.equals("result"); }

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float pt) {
		super.extractRenderState(g, mx, my, pt);
		int x = px(), y = py(), w = pw(), h = ph();
		g.fill(x - 5, y - 5, x + w + 5, y + h + 5, 0xFF0A0C10);
		g.fill(x - 4, y - 4, x + w + 4, y + h + 4, 0xFF8B97AD);
		g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xFF3A4456);
		g.fill(x, y, x + w, y + 24, 0xFF1C212B);
		g.text(font, st.equals("result") ? "투표 결과" : "누가 마피아일까요?", x + 9, y + 8, 0xFFFFFFFF, true);
		long left = Math.max(0, (end - System.currentTimeMillis() + 999) / 1000);
		String clock = switch (st) { case "talk" -> "투표 시작까지 " + left + "초"; case "vote" -> "투표 끝까지 " + left + "초"; default -> ""; };
		g.text(font, clock, x + w - 9 - font.width(clock), y + 8, st.equals("vote") && left <= 10 ? 0xFFFF6A6A : 0xFFFFE14D, true);
		for (int i = 0; i < rows.size(); i++) {
			Row r = rows.get(i);
			int[] c = cell(i);
			boolean over = in(c, mx, my) && !r.dead && (canVote() || canSkill());
			g.fill(c[0], c[1], c[0] + c[2], c[1] + c[3], 0xFF12141A);
			g.fill(c[0] + 1, c[1] + 1, c[0] + c[2] - 1, c[1] + c[3] - 1, r.dead ? 0xFF2A2E36 : r.u.equals(pick) ? 0xFF5F86B8 : over ? 0xFF6C7A92 : 0xFF566176);
			int f = Math.min(c[3] - 4, 22), fy = c[1] + (c[3] - f) / 2;
			PlayerFaceExtractor.extractRenderState(g, MafiaHud.skin(r.u), c[0] + 3, fy, f);
			if (r.dead) {
				g.fill(c[0] + 3, fy, c[0] + 3 + f, fy + f, 0x90000000);
				g.centeredText(font, "✖", c[0] + 3 + f / 2, c[1] + c[3] / 2 - 4, 0xFFFF4A4A);
			}
			boolean two = !r.by.isEmpty();
			g.text(font, r.n, c[0] + f + 8, c[1] + (two ? 3 : c[3] / 2 - 4), r.dead ? 0xFF8A93A3 : MafiaHud.mates.contains(r.u) ? 0xFFFF7A7A : 0xFFFFFFFF, true);
			for (int k = 0; k < r.by.size(); k++) PlayerFaceExtractor.extractRenderState(g, MafiaHud.skin(r.by.get(k)), c[0] + f + 8 + k * 11, c[1] + c[3] - 12, 9);
			if (r.voted && !st.equals("result") && !r.u.equals(pick)) g.text(font, "투표함", c[0] + c[2] - 5 - font.width("투표함"), c[1] + c[3] / 2 - 4, 0xFF9CFFBC, true);
			if (r.u.equals(pick)) {
				key(g, act(c, 0), "✖", 0xFFB03A40, mx, my);
				if (canVote()) key(g, act(c, 1), "✔", 0xFF2F9E55, mx, my);
				if (canSkill()) key(g, act(c, 2), skill.equals("check") ? "?" : "+", skill.equals("check") ? 0xFF3E8BFF : 0xFF18B88A, mx, my);
			}
		}
		int[] b = skipBox();
		if (canVote()) {
			g.fill(b[0], b[1], b[0] + b[2], b[1] + b[3], 0xFF12141A);
			g.fill(b[0] + 1, b[1] + 1, b[0] + b[2] - 1, b[1] + b[3] - 1, pickSkip ? 0xFFB03A40 : in(b, mx, my) ? 0xFF6C7A92 : 0xFF566176);
			g.centeredText(font, pickSkip ? "한 번 더 누르기" : "투표 건너뛰기", b[0] + b[2] / 2, b[1] + 5, 0xFFFFFFFF);
		} else if (st.equals("result")) {
			String s = "건너뛴 사람 " + (skip.isEmpty() ? "없음" : "");
			g.text(font, s, b[0], b[1] + 5, 0xFFE6ECF5, true);
			for (int k = 0; k < skip.size(); k++) PlayerFaceExtractor.extractRenderState(g, MafiaHud.skin(skip.get(k)), b[0] + font.width(s) + 3 + k * 12, b[1] + 4, 10);
		} else g.text(font, !alive ? "유령은 투표할 수 없어요" : voted ? "투표했어요" : "먼저 이야기해 보세요", b[0], b[1] + 5, 0xFFB8C4D8, true);
		String tip = canSkill() ? skill.equals("check") ? "사람을 고르고 ? = 정체 조사 (한 번만)" : "사람을 고르고 + = 다음 회의까지 지키기" : "ESC 닫기 · [" + TaskHud.mapKey() + "] 다시 열기";
		g.text(font, tip, x + w - 9 - font.width(tip), b[1] + 5, 0xFF9FB0C8, true);
	}

	private void key(GuiGraphicsExtractor g, int[] b, String s, int c, int mx, int my) {
		boolean over = in(b, mx, my);
		g.fill(b[0], b[1], b[0] + b[2], b[1] + b[3], 0xFF12141A);
		g.fill(b[0] + 1, b[1] + 1, b[0] + b[2] - 1, b[1] + b[3] - 1, over ? 0xFFFFFFFF : c);
		g.text(font, s, b[0] + b[2] / 2 - font.width(s) / 2, b[1] + b[3] / 2 - 4, over ? 0xFF12141A : 0xFFFFFFFF, false);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent ev, boolean dbl) {
		if (ev.button() != InputConstants.MOUSE_BUTTON_LEFT) return true;
		double x = ev.x(), y = ev.y();
		if (canVote() && in(skipBox(), x, y)) {
			if (pickSkip) MafiaHud.send("vote", "t", "");
			pickSkip = !pickSkip;
			pick = null;
			MafiaHud.sound("ui.button.click", 0.4f, 1.2f);
			return true;
		}
		pickSkip = false;
		for (int i = 0; i < rows.size(); i++) {
			Row r = rows.get(i);
			int[] c = cell(i);
			if (!in(c, x, y)) continue;
			if (r.dead || !canVote() && !canSkill()) return true;
			MafiaHud.sound("ui.button.click", 0.4f, 1.4f);
			if (r.u.equals(pick)) {
				if (canVote() && in(act(c, 1), x, y)) MafiaHud.send("vote", "t", r.u.toString());
				else if (canSkill() && in(act(c, 2), x, y)) MafiaHud.send("skill", "t", r.u.toString());
				else if (!in(act(c, 0), x, y)) return true;
				pick = null;
			} else pick = r.u;
			return true;
		}
		pick = null;
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent ev) {
		if (TaskHud.isMapKey(ev)) { onClose(); return true; }
		return super.keyPressed(ev);
	}
}
