package kr.jurumarble.ui;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;
import kr.jurumarble.ui.mafia.MafiaHud;
import kr.jurumarble.ui.mission.Mission;
import kr.jurumarble.ui.mission.MissionPanel;
import kr.jurumarble.ui.mission.Pen;
import kr.jurumarble.ui.mission.SkeldMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/**
 * 마피아(어몽어스식) 미션 창. 서버 {"op":"mission","id":"번호표","kind":"wires","seed":1}
 * → 풀면 {"op":"mission_done","id"}, 닫으면 {"op":"mission_quit","id"}. 서버가 "mission_close" 를 보내면 바로 닫힘 (회의·사망).
 * 놀이 내용은 mission/ 폴더 (마크 없이도 돌아감: tools/mission 미리보기).
 */
public final class MissionScreen extends Screen {
	private final String id;
	private final Mission m;
	private final McPen pen = new McPen();
	private long last = System.nanoTime();
	private float open, doneT = -1, k = 1, ox, oy;
	private boolean sent, holding;

	private MissionScreen(String id, Mission m) {
		super(Component.literal(m.title));
		this.id = id;
		this.m = m;
		m.snd = pen;
	}

	static void open(JsonObject o) {
		String kind = o.get("kind").getAsString();
		Mission m = kind.equals("admin") ? new SkeldMap(true) : Mission.of(kind, o.get("seed").getAsLong(), o.has("arg") ? o.get("arg").getAsString() : "");
		if (m != null) Minecraft.getInstance().gui.setScreen(new MissionScreen(o.get("id").getAsString(), m));
	}

	/** 내 지도 (Z 키). 서버에 알릴 것 없음 */
	static void map() {
		SkeldMap.Sab s = !MafiaHud.mafia() ? null : new SkeldMap.Sab() {
			@Override public float ready() { return MafiaHud.sabReady(); }
			@Override public boolean shut(int room) { return MafiaHud.doorShut(room); }
			@Override public void use(String key) { MafiaHud.sabotage(key); }
		};
		Minecraft.getInstance().gui.setScreen(new MissionScreen("", new SkeldMap(false, s)));
	}

	/** {"op":"mission_other","on":반대쪽이 누르는 중} 또는 {"done":true} = 고쳐짐 */
	static void other(JsonObject o) {
		if (!(Minecraft.getInstance().gui.screen() instanceof MissionScreen s)) return;
		if (o.has("done")) s.m.finish(); else s.m.other(o.get("on").getAsBoolean());
	}

	private void hold() {
		if (id.isEmpty() || m.holding() == holding) return;
		holding = !holding;
		JsonObject o = new JsonObject();
		o.addProperty("op", "mission_hold");
		o.addProperty("id", id);
		o.addProperty("on", holding);
		JuruUi.send(o);
	}

	/** 관리실 지도: 방마다 사람 수가 새로 옴 */
	static void rooms(JsonObject o) {
		if (!(Minecraft.getInstance().gui.screen() instanceof MissionScreen s) || !(s.m instanceof SkeldMap k) || !k.admin) return;
		var a = o.getAsJsonArray("n");
		k.count = new int[a.size()];
		for (int i = 0; i < a.size(); i++) k.count[i] = a.get(i).getAsInt();
	}

	private void tell(String op) {
		if (sent || id.isEmpty()) return;
		sent = true;
		JsonObject o = new JsonObject();
		o.addProperty("op", op);
		o.addProperty("id", id);
		JuruUi.send(o);
	}

	@Override
	public boolean isPauseScreen() { return false; }

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyEvent ev) {
		if (m instanceof SkeldMap && TaskHud.map.matches(ev)) {   // 지도는 같은 키로 닫기
			onClose();
			return true;
		}
		return super.keyPressed(ev);
	}

	@Override
	public void removed() {
		tell(m.isDone() ? "mission_done" : "mission_quit");
		super.removed();
	}

	private void layout() {
		k = Math.min(Math.min((width - 24f) / MissionPanel.W, (height - 24f) / MissionPanel.H), 2.2f);
		ox = (width - MissionPanel.W * k) / 2;
		oy = (height - MissionPanel.H * k) / 2;
	}

	private float lx(double x) { return (float) ((x - ox) / k); }
	private float ly(double y) { return (float) ((y - oy) / k); }

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float pt) { g.fill(0, 0, width, height, 0x80000000); }

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float pt) {
		super.extractRenderState(g, mx, my, pt);
		long now = System.nanoTime();
		float dt = Math.min(0.1f, (now - last) / 1e9f);
		last = now;
		layout();
		open = Math.min(1, open + dt * 5);
		m.tick(dt);
		hold();
		if (m instanceof SkeldMap k && !k.admin && minecraft.player != null) {
			k.marks = TaskHud.marks();
			k.me = new float[]{(float) minecraft.player.getX() - TaskHud.ox, (float) minecraft.player.getZ() - TaskHud.oz, minecraft.player.getYRot()};
		}
		if (m.isDone()) {
			if (doneT < 0) {
				doneT = 0;
				tell("mission_done");
				pen.sound("entity.player.levelup", 0.5f, 1.6f);
			}
			doneT += dt;
			if (doneT > 0.95f) {
				minecraft.gui.setScreen(null);
				return;
			}
		}
		float e = 1 - (1 - open) * (1 - open) * (1 - open);   // 아래에서 쑥 올라옴
		pen.g = g;
		g.pose().pushMatrix();
		g.pose().translate(ox, oy + (1 - e) * height);
		g.pose().scale(k, k);
		MissionPanel.draw(pen, m, doneT, MissionPanel.onClose(lx(mx), ly(my)));
		g.pose().popMatrix();
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent ev, boolean dbl) {
		layout();
		if (ev.button() != InputConstants.MOUSE_BUTTON_LEFT) return true;
		if (MissionPanel.onClose(lx(ev.x()), ly(ev.y()))) onClose();
		else m.press(lx(ev.x()), ly(ev.y()));
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent ev) {
		layout();
		if (ev.button() == InputConstants.MOUSE_BUTTON_LEFT) m.release(lx(ev.x()), ly(ev.y()));
		return true;
	}

	@Override
	public void mouseMoved(double x, double y) {
		layout();
		m.mouse(lx(x), ly(y));
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent ev, double dx, double dy) {
		layout();
		m.mouse(lx(ev.x()), ly(ev.y()));
		return true;
	}

	private final class McPen implements Pen {
		private static final int Q = 8;   // 마크 fill 은 정수만 받아서 8배로 그리고 1/8 로 줄임
		GuiGraphicsExtractor g;

		@Override public void rect(float x, float y, float w, float h, int c) {
			if (w <= 0 || h <= 0) return;
			g.pose().pushMatrix();
			g.pose().scale(1f / Q, 1f / Q);
			g.fill(Math.round(x * Q), Math.round(y * Q), Math.round((x + w) * Q), Math.round((y + h) * Q), c);
			g.pose().popMatrix();
		}

		@Override public void text(String s, float x, float y, float size, int c, int align) {
			int w = font.width(s);
			g.pose().pushMatrix();
			g.pose().translate(x, y);
			g.pose().scale(size, size);
			g.text(font, Component.literal(s), align < 0 ? 0 : align == 0 ? -w / 2 : -w, 0, c, false);
			g.pose().popMatrix();
		}

		@Override public void push() { g.pose().pushMatrix(); }
		@Override public void pop() { g.pose().popMatrix(); }
		@Override public void move(float x, float y) { g.pose().translate(x, y); }
		@Override public void rotate(float rad) { g.pose().rotate(rad); }
		@Override public void scale(float v) { g.pose().scale(v, v); }

		@Override public void sound(String s, float vol, float pitch) {
			Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace(s)), pitch, vol));
		}
	}
}
