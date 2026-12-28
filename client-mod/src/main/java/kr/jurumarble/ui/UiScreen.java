package kr.jurumarble.ui;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.*;

/**
 * 서버가 보낸 위젯 트리를 그리는 화면. 좌표는 "판" 기준 픽셀 (판 크기 w×h), 화면에 맞춰 통째로 확대/축소.
 * 위젯: rect, frame, text, item, btn, scroll(자식 + 스크롤바), player(내 캐릭터 미리보기).
 */
public class UiScreen extends Screen {

	private JsonObject win;
	private String id;
	private int W, H;
	private float s = 1;
	private float ox, oy;
	private final Map<String, Float> scroll = new HashMap<>();
	private String dragging;      // 스크롤바 끄는 중인 scroll id
	private float dragGrab;
	private final Map<String, ItemStack> stacks = new HashMap<>();
	private record TabStop(String id, JsonObject button, JsonObject scrollArea) {}
	private final List<TabStop> tabStops = new ArrayList<>();
	private TabStop keyboardFocus;
	private TabStop keepEquipped;
	private boolean selectionHeld, cancelHeld;

	public UiScreen(JsonObject o) {
		super(Component.literal(o.has("title") ? o.get("title").getAsString() : ""));
		update(o);
	}

	public String windowId() { return id; }

	public void update(JsonObject o) {
		id = o.get("id").getAsString();
		if (glassShop()) o = ShopLayout.arrange(o);
		win = o;
		W = o.get("w").getAsInt();
		H = o.get("h").getAsInt();
		defFont = o.has("font") ? o.get("font").getAsString() : null;
		fh = o.has("fh") ? o.get("fh").getAsFloat() : 8;
		// 위치 조절 중인 캐릭터가 있으면 값을 서버 것으로 맞춤
		JsonObject ed = null;
		for (JsonElement e : o.getAsJsonArray("els")) if (e.getAsJsonObject().has("edit")) ed = e.getAsJsonObject();
		String key = ed == null ? null : ed.get("edit").getAsString();
		float yaw = ed == null ? 0 : num(ed, "yaw", 0);
		if (key == null || !key.equals(editKey) || yaw != editYaw) turn = 0;
		editKey = key;
		editYaw = yaw;
		editing = ed;
		grab = -1;
		edit = key == null ? null : Tweak.read(ed.getAsJsonObject("tw")).getOrDefault(key, new float[]{0, 0, 0, 1});

		// 서버가 선택/장착 뒤 창을 다시 보내도 같은 단추에서 탐색을 이어간다.
		String previous = keyboardFocus == null ? null : keyboardFocus.id();
		tabStops.clear();
		collectButtons(win.getAsJsonArray("els"), null);
		keepEquipped = "cosmetic".equals(id) ? buttonById("keep_equipped") : null;
		if (previous != null) focusButton(buttonById(previous));
		if (glassShop() && W == ShopLayout.WIDTH && (keyboardFocus == null || keyboardFocus.scrollArea() == null)) {
			for (var entry : tabStops) {
				if (entry.scrollArea() != null && str(entry.button(), "spr", "").endsWith("/slot_sel")) {
					revealButton(entry);
					break;
				}
			}
		}
	}

	// ---- 치장템 위치 조절 ("edit" 이 붙은 player 위젯): 왼쪽 끌기 = 옮기기, 오른쪽 끌기 = 돌려보기, 휠 = 크기
	private JsonObject editing;
	private String editKey;
	private float[] edit;
	private float editYaw, turn;
	private int grab = -1;

	private boolean inEdit(float cx, float cy) {
		if (editing == null) return false;
		float x = num(editing, "x", 0), y = num(editing, "y", 0);
		return cx >= x && cy >= y && cx < x + num(editing, "w", 0) && cy < y + num(editing, "h", 0);
	}

	private void sendEdit() {
		JsonObject o = new JsonObject();
		o.addProperty("op", "tweak");
		o.addProperty("id", id);
		o.addProperty("key", editKey);
		JsonArray a = new JsonArray();
		for (float v : edit) a.add(v);
		o.add("v", a);
		JuruUi.send(o);
	}

	/** 마우스가 (dx, dy) 만큼 움직임 (화면 픽셀). 보는 방향에 따라 좌우 끌기가 옆 또는 앞뒤로 */
	private void dragEdit(double dx, double dy) {
		if (grab == 1) { turn = (float) ((turn + dx * -0.8) % 360); return; }
		double px = 16 / 0.9375 / (num(editing, "scale", 40) * s);   // 화면 1픽셀 = 모델 몇 픽셀
		double a = Math.toRadians(editYaw + turn);
		edit[0] = clamp16(edit[0] + dx * Math.cos(a) * px);
		edit[1] = clamp16(edit[1] - dy * px);
		edit[2] = clamp16(edit[2] - dx * Math.sin(a) * px);
	}

	private static float clamp16(double v) { return (float) Math.max(-16, Math.min(16, v)); }

	private String defFont;
	private float fh = 8;

	/** 글자 → 글꼴 입힌 Component ("f" 가 있으면 그것, 없으면 창의 "font") */
	private Component cmp(String s1, JsonObject e) {
		String f = e != null && e.has("f") ? e.get("f").getAsString() : defFont;
		if (glassShop()) return GlassText.label(s1,f);
		Component c = Component.literal(s1);
		if (f == null || f.isEmpty()) return c;
		net.minecraft.network.chat.FontDescription fd = new net.minecraft.network.chat.FontDescription.Resource(Identifier.parse(f));
		return Component.literal(s1).withStyle(st -> st.withFont(fd));
	}

	@Override
	public boolean isPauseScreen() { return false; }

	@Override
	public void onClose() {
		JsonObject o = new JsonObject();
		o.addProperty("op", "closed");
		o.addProperty("id", id);
		JuruUi.send(o);
		super.onClose();
	}

	private boolean glassShop() { return GlassHud.liquid() && "cosmetic".equals(id); }

	private void layout() {
		s = Math.min((width - 12) / (float) W, (height - 12) / (float) H);
		s = Math.min(s, glassShop() ? 1.75f : 2.0f);
		ox = (width - W * s) / 2f;
		oy = (height - H * s) / 2f;
	}

	// ------------------------------------------------------------------ 그리기

	private record PlayerSlot(int x, int y, int w, int h, JsonObject e) {}
	private final List<PlayerSlot> players = new ArrayList<>();
	private List<Component> tip;
	private int tipX, tipY;

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float pt) {
		g.fill(0, 0, width, height, glassShop() ? 0x5C090812 : 0x99000000);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float pt) {
		try {
			draw(g, mx, my, pt);
		} catch (Throwable t) {   // 서버가 이상한 창을 보내도 게임이 꺼지지 않게
			org.slf4j.LoggerFactory.getLogger("jurumarble_ui").error("창 그리기 실패", t);
			minecraft.gui.setScreen(null);
		}
	}

	private void draw(GuiGraphicsExtractor g, int mx, int my, float pt) {
		super.extractRenderState(g, mx, my, pt);
		layout();
		players.clear();
		tip = null;
		tipX = mx;
		tipY = my;
		float cx = (mx - ox) / s, cy = (my - oy) / s;
		g.pose().pushMatrix();
		g.pose().translate(ox, oy);
		g.pose().scale(s, s);
		if (glassShop()) ShopGlass.plate(g, W, H, keepEquipped != null, editing != null);
		drawList(g, win.getAsJsonArray("els"), 0, 0, cx, cy, keyboardFocus == null);
		g.pose().popMatrix();
		for (PlayerSlot p : players) drawPlayer(g, p, mx, my);
		if (tip != null) g.setTooltipForNextFrame(font, tip, Optional.empty(), tipX, tipY);
	}

	private void drawList(GuiGraphicsExtractor g, JsonArray els, float dx, float dy, float cx, float cy, boolean mouseIn) {
		if (els == null) return;
		for (JsonElement je : els) draw(g, je.getAsJsonObject(), dx, dy, cx, cy, mouseIn);
	}

	private void draw(GuiGraphicsExtractor g, JsonObject e, float dx, float dy, float cx, float cy, boolean mouseIn) {
		String t = str(e, "t", "rect");
		int x = Math.round(num(e, "x", 0) + dx), y = Math.round(num(e, "y", 0) + dy);
		int w = (int) num(e, "w", 0), h = (int) num(e, "h", 0);
		boolean hov = mouseIn && cx >= x && cx < x + w && cy >= y && cy < y + h;
		switch (t) {
			case "rect" -> {
				if (glassShop() && col(e, "c", 0) == 0xA0EEE4D6)
					ChatGlass.lens(g, x, y, w, h, ChatGlass.Tint.WELL);
				else g.fill(x, y, x + w, y + h, col(e, "c", 0x80000000));
			}
			case "spr" -> spr(g, str(e, "id", ""), x, y, w, h, col(e, "c", 0xFFFFFFFF), num(e, "r", 1));
			case "frame" -> {
				g.fill(x, y, x + w, y + h, col(e, "c", 0xC0101020));
				g.outline(x, y, w, h, col(e, "oc", 0xFFFFFFFF));
			}
			case "text" -> text(g, e, x, y);
			case "item" -> item(g, e, x, y);
			case "btn" -> {
				boolean off = disabled(e);
				boolean focused = keyboardFocus != null && keyboardFocus.button() == e;
				hov |= focused;
				int labelColor = col(e, "lc", 0xFFFFFFFF);
				if (glassShop() && e.has("spr")) {
					labelColor = ShopGlass.button(g, str(e, "id", ""), str(e, "spr", ""), x, y, w, h, hov, off, focused);
				} else if (e.has("spr")) {
					String sp = off && e.has("dspr") ? str(e, "dspr", "") : hov && !off && e.has("hspr") ? str(e, "hspr", "") : str(e, "spr", "");
					spr(g, sp, x, y, w, h, 0xFFFFFFFF, num(e, "r", 1));
					if (e.has("oc")) g.outline(x, y, w, h, col(e, "oc", 0xFFFFFFFF));
				} else {
					int c = hov && !off ? col(e, "hc", col(e, "c", 0xC0303040)) : col(e, "c", 0xC0303040);
					g.fill(x, y, x + w, y + h, c);
					if (e.has("oc") || (hov && !off)) g.outline(x, y, w, h, hov && !off ? col(e, "hoc", 0xFFFFFFFF) : col(e, "oc", 0xFFFFFFFF));
				}
				if (e.has("label")) {
					Component label = cmp(e.get("label").getAsString(), e);
					float sc = num(e, "ls", 1);
					g.pose().pushMatrix();
					g.pose().translate(x + w / 2f, y + (h - fh * sc) / 2f + 0.5f);
					g.pose().scale(sc, sc);
					int lw = glassShop() ? GlassText.width(font,label) : font.width(label);
					if (!glassShop() && e.has("lo")) outline(g, label, -lw / 2, 0, col(e, "lo", 0xFF000000));
					g.text(font, label, -lw / 2, 0, labelColor, !glassShop() && !e.has("lo"));
					g.pose().popMatrix();
				}
				drawList(g, e.getAsJsonArray("els"), x, y, cx, cy, mouseIn);
				if (focused) {
					// 스크롤 목록의 가장자리에서도 두 줄 모두 보이게 안쪽에 그린다.
					if (!glassShop()) {
						g.outline(x, y, w, h, 0xFF352719);
						g.outline(x + 1, y + 1, w - 2, h - 2, 0xFFFFED92);
					}
					tipX = Math.round(ox + (x + w) * s);
					tipY = Math.round(oy + (y + h / 2f) * s);
				}
				if (hov && e.has("tip")) {
					List<Component> l = new ArrayList<>();
					for (JsonElement s1 : e.getAsJsonArray("tip")) l.add(Component.literal(s1.getAsString()));
					// 상품 설명을 목록 안쪽에 띄워 오른쪽의 착용 상태와 버튼을 가리지 않는다.
					if ("cosmetic".equals(id) && str(e, "id", "").startsWith("pick:")) {
						int widest = l.stream().mapToInt(font::width).max().orElse(0);
						int edge = Math.round(ox + (x + w) * s);
						int left = Math.round(ox + x * s) - widest - 20;
						tipX = left >= ox ? left : edge;
						tipY = Math.round(oy + (y + h / 2f) * s);
					}
					tip = l;
				}
			}
			case "scroll" -> {
				String sid = e.get("id").getAsString();
				int ch = (int) num(e, "ch", h);
				float off = clampScroll(sid, ch, h);
				g.enableScissor(x, y, x + w, y + h);
				drawList(g, e.getAsJsonArray("els"), x, y - off, cx, cy, mouseIn && hov);
				g.disableScissor();
				// 스크롤바 (오른쪽)
				int bw = (int) num(e, "bw", 6), bx = x + w + (int) num(e, "bgap", 4);
				if (glassShop() && ch <= h) break;
				if (e.has("bspr")) spr(g, str(e, "bspr", ""), bx, y, bw, h, 0xFFFFFFFF, num(e, "r", 1));
				else g.fill(bx, y, bx + bw, y + h, col(e, "bc", 0x60000000));
				if (ch > h) {
					int th = Math.max(16, h * h / ch);
					int ty = y + Math.round((h - th) * off / (ch - h));
					boolean bh = mouseIn && cx >= bx && cx < bx + bw && cy >= y && cy < y + h;
					boolean act = bh || sid.equals(dragging);
					if (e.has("tspr")) spr(g, act && e.has("thspr") ? str(e, "thspr", "") : str(e, "tspr", ""), bx, ty, bw, th, 0xFFFFFFFF, num(e, "r", 1));
					else g.fill(bx, ty, bx + bw, ty + th, act ? col(e, "thc", 0xFFE04848) : col(e, "tc", 0xFFB02828));
				}
			}
			case "player" -> players.add(new PlayerSlot(x, y, w, h, e));
			default -> { }
		}
	}

	private void text(GuiGraphicsExtractor g, JsonObject e, int x, int y) {
		Component s1 = cmp(e.get("s").getAsString(), e);
		float sc = num(e, "sc", 1);
		int tw = glassShop() ? GlassText.width(font,s1) : font.width(s1);
		if (glassShop() && e.has("maxWidth")) sc = Math.min(sc, num(e, "maxWidth", 100) / Math.max(1, tw));
		int c = col(e, "c", 0xFFFFFFFF);
		boolean shadow = !e.has("shadow") || e.get("shadow").getAsBoolean();
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(sc, sc);
		String align = str(e, "a", "l");
		int tx = align.equals("c") ? -tw / 2 : align.equals("r") ? -tw : 0;
		if (!glassShop() && e.has("o")) outline(g, s1, tx, 0, col(e, "o", 0xFF000000));
		g.text(font, s1, tx, 0, glassShop() ? ShopGlass.ink(c) : c, shadow && !e.has("o"));
		g.pose().popMatrix();
	}

	/** 글자 테두리 (8방향) */
	private void outline(GuiGraphicsExtractor g, Component s1, int x, int y, int c) {
		for (int ddx = -1; ddx <= 1; ddx++)
			for (int ddy = -1; ddy <= 1; ddy++)
				if (ddx != 0 || ddy != 0) g.text(font, s1, x + ddx, y + ddy, c, false);
	}

	/** 리소스팩 GUI 스프라이트 (textures/gui/sprites/..., .mcmeta 의 nine_slice 지원) */
	private void spr(GuiGraphicsExtractor g, String id, int x, int y, int w, int h, int color, float r) {
		if (id.isEmpty() || w <= 0 || h <= 0) return;
		if (glassShop() && ShopGlass.sprite(g, id, x, y, w, h)) return;
		var rp = net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED;
		if (r == 1) { g.blitSprite(rp, Identifier.parse(id), x, y, w, h, color); return; }
		// r 배 촘촘한 그림: r 배 크게 그리고 1/r 로 줄임 → 둥근 모서리가 매끈함
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(1 / r, 1 / r);
		g.blitSprite(rp, Identifier.parse(id), 0, 0, Math.round(w * r), Math.round(h * r), color);
		g.pose().popMatrix();
	}

	private void item(GuiGraphicsExtractor g, JsonObject e, int x, int y) {
		String m = e.get("model").getAsString();
		ItemStack st = stacks.computeIfAbsent(m, UiScreen::stack);
		float size = num(e, "size", 16);
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(size / 16f, size / 16f);
		g.fakeItem(st, 0, 0);
		g.pose().popMatrix();
	}

	/** "jurumarble:x" = 아이템 모델 id / "@minecraft:paper[...]" = 부품 붙은 아이템 (명령어 문법) */
	private static ItemStack stack(String model) {
		if (model.startsWith("@")) {
			try {
				var mc = net.minecraft.client.Minecraft.getInstance();
				return new net.minecraft.commands.arguments.item.ItemParser(mc.level.registryAccess())
						.parse(new com.mojang.brigadier.StringReader(model.substring(1))).createItemStack(1);
			} catch (Exception ex) {
				org.slf4j.LoggerFactory.getLogger("jurumarble_ui").warn("아이템 읽기 실패: " + model, ex);
				return ItemStack.EMPTY;
			}
		}
		ItemStack st = new ItemStack(Items.PAPER);
		st.set(DataComponents.ITEM_MODEL, Identifier.parse(model));
		return st;
	}

	/** 내 캐릭터 미리보기: head/offhand 를 잠깐 바꿔 끼우고 그림 (판 → 화면 좌표) */
	private void drawPlayer(GuiGraphicsExtractor g, PlayerSlot p, int mx, int my) {
		Player pl = minecraft.player;
		if (pl == null) return;
		int x1 = Math.round(ox + p.x * s), y1 = Math.round(oy + p.y * s);
		int x2 = Math.round(ox + (p.x + p.w) * s), y2 = Math.round(oy + (p.y + p.h) * s);
		Map<EquipmentSlot, ItemStack> saved = new EnumMap<>(EquipmentSlot.class);
		JsonObject eq = p.e.has("eq") ? p.e.getAsJsonObject("eq") : new JsonObject();
		for (Map.Entry<String, JsonElement> en : eq.entrySet()) {
			EquipmentSlot slot = switch (en.getKey()) {
				case "head" -> EquipmentSlot.HEAD;
				case "offhand" -> EquipmentSlot.OFFHAND;
				case "mainhand" -> EquipmentSlot.MAINHAND;
				case "chest" -> EquipmentSlot.CHEST;
				case "legs" -> EquipmentSlot.LEGS;
				case "feet" -> EquipmentSlot.FEET;
				default -> null;
			};
			if (slot == null) continue;
			saved.put(slot, pl.getItemBySlot(slot));
			String m = en.getValue().isJsonNull() ? "" : en.getValue().getAsString();
			pl.setItemSlot(slot, m.isEmpty() ? ItemStack.EMPTY : stacks.computeIfAbsent(m, UiScreen::stack));
		}
		int scale = Math.round(num(p.e, "scale", 40) * s);
		try {
			if (p.e.has("yaw")) drawTurned(g, x1, y1, x2, y2, scale, num(p.e, "yoff", 0.0625f), num(p.e, "yaw", 0) + (p.e.has("edit") ? turn : 0), pl, p.e.has("tw") ? preview(p.e, pl) : null);
			else InventoryScreen.extractEntityInInventoryFollowsMouse(g, x1, y1, x2, y2, scale, 0.0625f, mx, my, pl);
		} finally {
			for (Map.Entry<EquipmentSlot, ItemStack> en : saved.entrySet()) pl.setItemSlot(en.getKey(), en.getValue());
		}
	}

	private Tweak.Preview preview(JsonObject e, Player pl) {
		Map<String, float[]> tw = Tweak.read(e.getAsJsonObject("tw"));
		if (edit != null && e.has("edit")) tw.put(editKey, edit.clone());
		return new Tweak.Preview(pl.getItemBySlot(EquipmentSlot.HEAD), e.has("fx") ? e.get("fx").getAsString() : null, e.has("waist") ? e.get("waist").getAsString() : null, tw);
	}

	/** 정해진 방향(yaw 도)으로 돌려 세운 캐릭터 (마우스 안 따라감) */
	private static void drawTurned(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int scale, float yOff, float yaw, Player pl, Tweak.Preview pv) {
		var st = net.minecraft.client.Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(pl).createRenderState(pl, 1f);
		st.shadowPieces.clear();
		st.outlineColor = 0;
		if (pv != null) ((net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState) st).setData(Tweak.PREVIEW, pv);
		if (st instanceof net.minecraft.client.renderer.entity.state.AvatarRenderState av) av.id = -1;   // 미리보기엔 지금 낀 날개/별(BodyFx)이 겹쳐 안 나오게
		if (st instanceof net.minecraft.client.renderer.entity.state.LivingEntityRenderState ls) {
			ls.bodyRot = 180f + yaw;
			ls.yRot = 0f;
			ls.xRot = 0f;
			ls.boundingBoxWidth /= ls.scale;
			ls.boundingBoxHeight /= ls.scale;
			ls.scale = 1f;
		}
		var rot = new org.joml.Quaternionf().rotateZ((float) Math.PI);
		var cam = new org.joml.Quaternionf();
		g.entity(st, scale, new org.joml.Vector3f(0, st.boundingBoxHeight / 2f + yOff, 0), rot, cam, x1, y1, x2, y2);
	}

	// ------------------------------------------------------------------ 입력

	private static boolean disabled(JsonObject e) {
		return e.has("off") && e.get("off").getAsBoolean();
	}

	private TabStop buttonById(String id) {
		for (TabStop button : tabStops) if (button.id().equals(id)) return button;
		return null;
	}

	private void collectButtons(JsonArray els, JsonObject scrollArea) {
		if (els == null) return;
		for (JsonElement el : els) {
			JsonObject e = el.getAsJsonObject();
			String type = str(e, "t", "");
			if (type.equals("scroll")) collectButtons(e.getAsJsonArray("els"), e);
			if (type.equals("btn") && !disabled(e) && e.has("id")) {
				tabStops.add(new TabStop(e.get("id").getAsString(), e, scrollArea));
			}
		}
	}

	private void focusButton(TabStop target) {
		keyboardFocus = target;
		if (target != null && target.scrollArea() != null) revealButton(target);
	}

	private void revealButton(TabStop target) {
		JsonObject area = target.scrollArea();
		String sid = area.get("id").getAsString();
		int h = (int) num(area, "h", 0);
		float top = num(target.button(), "y", 0);
		float bottom = top + num(target.button(), "h", 0);
		float current = scroll.getOrDefault(sid, 0f);
		scroll.put(sid, Math.min(top, Math.max(current, bottom - h)));
		clampScroll(sid, (int) num(area, "ch", h), h);
	}

	private void clickButton(String hit, int button, boolean shift) {
		minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
		JsonObject o = new JsonObject();
		o.addProperty("op", "click");
		o.addProperty("id", id);
		o.addProperty("btn", hit);
		o.addProperty("mouse", button);
		o.addProperty("shift", shift);
		JuruUi.send(o);
	}

	// Navigate by row and column without activating a different cosmetic.
	private boolean moveShopFocus(int key) {
		if (keyboardFocus == null || !keyboardFocus.id().startsWith("pick:")) return false;
		int i = tabStops.indexOf(keyboardFocus);
		int step = switch (key) {
			case InputConstants.KEY_LEFT -> -1;
			case InputConstants.KEY_RIGHT -> 1;
			case InputConstants.KEY_UP -> -ShopLayout.COLUMNS;
			case InputConstants.KEY_DOWN -> ShopLayout.COLUMNS;
			default -> 0;
		};
		if (step == 0) return false;
		int j = i + step;
		if (j >= 0 && j < tabStops.size() && tabStops.get(j).scrollArea() == keyboardFocus.scrollArea()) {
			var next = tabStops.get(j);
			if (Math.abs(step) > 1 || num(next.button(), "y", 0) == num(keyboardFocus.button(), "y", 0)) focusButton(next);
		}
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent ev) {
		if (glassShop() && W == ShopLayout.WIDTH && moveShopFocus(ev.key())) return true;
		if (ev.isEscape() && "cosmetic".equals(id)) {
			if (cancelHeld) return true;
			if (editing != null || keepEquipped != null) {
				cancelHeld = true;
				grab = -1;
				clickButton(editing != null ? "tw_cancel" : keepEquipped.id(), InputConstants.MOUSE_BUTTON_LEFT, false);
				return true;
			}
		}
		if (ev.isCycleFocus() && !tabStops.isEmpty()) {
			if (keyboardFocus == null && keepEquipped != null) {
				focusButton(keepEquipped);
			} else {
				int i = keyboardFocus == null ? (ev.hasShiftDown() ? 0 : -1) : tabStops.indexOf(keyboardFocus);
				focusButton(tabStops.get(Math.floorMod(i + (ev.hasShiftDown() ? -1 : 1), tabStops.size())));
			}
			return true;
		}
		if (ev.isSelection() && keyboardFocus != null) {
			if (!selectionHeld) clickButton(keyboardFocus.id(), InputConstants.MOUSE_BUTTON_LEFT, ev.hasShiftDown());
			selectionHeld = true;
			return true;
		}
		return super.keyPressed(ev);
	}

	@Override
	public boolean keyReleased(KeyEvent ev) {
		if (ev.isSelection()) selectionHeld = false;
		if (ev.isEscape()) cancelHeld = false;
		return super.keyReleased(ev);
	}

	@Override
	public void mouseMoved(double x, double y) {
		keyboardFocus = null;
		super.mouseMoved(x, y);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent ev, boolean dbl) {
		keyboardFocus = null;
		layout();
		float cx = (float) ((ev.x() - ox) / s), cy = (float) ((ev.y() - oy) / s);
		int b = ev.button();   // 26.3 은 왼쪽 1, 가운데 2, 오른쪽 3
		if (b == InputConstants.MOUSE_BUTTON_LEFT || !"cosmetic".equals(id)) {
			if (hitBar(win.getAsJsonArray("els"), 0, 0, cx, cy)) return true;
			String hit = hitBtn(win.getAsJsonArray("els"), 0, 0, cx, cy, true);
			if (hit != null) {
				clickButton(hit, b, ev.hasShiftDown());
				return true;
			}
		}
		if (inEdit(cx, cy) && (b == InputConstants.MOUSE_BUTTON_LEFT || b == InputConstants.MOUSE_BUTTON_RIGHT)) {
			grab = b == InputConstants.MOUSE_BUTTON_LEFT ? 0 : 1;
			return true;
		}
		return super.mouseClicked(ev, dbl);
	}

	private String hitBtn(JsonArray els, float dx, float dy, float cx, float cy, boolean in) {
		if (els == null || !in) return null;
		for (int i = els.size() - 1; i >= 0; i--) {
			JsonObject e = els.get(i).getAsJsonObject();
			String t = str(e, "t", "rect");
			float x = num(e, "x", 0) + dx, y = num(e, "y", 0) + dy, w = num(e, "w", 0), h = num(e, "h", 0);
			boolean inside = cx >= x && cx < x + w && cy >= y && cy < y + h;
			if (t.equals("scroll") && inside) {
				String sid = e.get("id").getAsString();
				String r = hitBtn(e.getAsJsonArray("els"), x, y - scroll.getOrDefault(sid, 0f), cx, cy, true);
				if (r != null) return r;
			}
			if (t.equals("btn") && inside && !disabled(e)) return e.get("id").getAsString();
		}
		return null;
	}

	/** 스크롤바 눌렀으면 끌기 시작 */
	private boolean hitBar(JsonArray els, float dx, float dy, float cx, float cy) {
		if (els == null) return false;
		for (JsonElement je : els) {
			JsonObject e = je.getAsJsonObject();
			if (!str(e, "t", "").equals("scroll")) continue;
			float x = num(e, "x", 0) + dx, y = num(e, "y", 0) + dy, w = num(e, "w", 0), h = num(e, "h", 0);
			float bx = x + w + num(e, "bgap", 4), bw = num(e, "bw", 6);
			if (cx >= bx && cx < bx + bw && cy >= y && cy < y + h) {
				String sid = e.get("id").getAsString();
				int ch = (int) num(e, "ch", h);
				if (ch <= h) return true;
				float th = Math.max(16, h * h / ch);
				float ty = y + (h - th) * scroll.getOrDefault(sid, 0f) / (ch - h);
				dragging = sid;
				dragGrab = (cy >= ty && cy < ty + th) ? cy - ty : th / 2;
				dragTo(e, y, cy);
				return true;
			}
		}
		return false;
	}

	private void dragTo(JsonObject e, float y, float cy) {
		float h = num(e, "h", 0), ch = num(e, "ch", h);
		float th = Math.max(16, h * h / ch);
		float f = (cy - dragGrab - y) / Math.max(1, h - th);
		scroll.put(e.get("id").getAsString(), Math.max(0, Math.min(1, f)) * (ch - h));
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent ev, double ddx, double ddy) {
		if (grab >= 0 && editing != null) {
			layout();
			dragEdit(ddx, ddy);
			return true;
		}
		if (dragging != null) {
			layout();
			JsonObject e = findScroll(win.getAsJsonArray("els"), dragging);
			if (e != null) dragTo(e, num(e, "y", 0), (float) ((ev.y() - oy) / s));
			return true;
		}
		return super.mouseDragged(ev, ddx, ddy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent ev) {
		dragging = null;
		if (grab == 0 && edit != null) sendEdit();
		grab = -1;
		return super.mouseReleased(ev);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		keyboardFocus = null;
		layout();
		float cx = (float) ((mx - ox) / s), cy = (float) ((my - oy) / s);
		if (inEdit(cx, cy) && sy != 0) {
			edit[3] = (float) Math.max(0.3, Math.min(2.5, edit[3] * Math.pow(1.06, sy)));
			sendEdit();
			return true;
		}
		for (JsonElement je : win.getAsJsonArray("els")) {
			JsonObject e = je.getAsJsonObject();
			if (!str(e, "t", "").equals("scroll")) continue;
			float x = num(e, "x", 0), y = num(e, "y", 0), w = num(e, "w", 0) + num(e, "bgap", 4) + num(e, "bw", 6), h = num(e, "h", 0);
			if (cx >= x && cx < x + w && cy >= y && cy < y + h) {
				String sid = e.get("id").getAsString();
				scroll.put(sid, scroll.getOrDefault(sid, 0f) - (float) sy * num(e, "step", 20));
				clampScroll(sid, (int) num(e, "ch", h), (int) h);
				return true;
			}
		}
		return super.mouseScrolled(mx, my, sx, sy);
	}

	private JsonObject findScroll(JsonArray els, String sid) {
		for (JsonElement je : els) {
			JsonObject e = je.getAsJsonObject();
			if (str(e, "t", "").equals("scroll") && e.get("id").getAsString().equals(sid)) return e;
		}
		return null;
	}

	private float clampScroll(String sid, int ch, int h) {
		float v = Math.max(0, Math.min(Math.max(0, ch - h), scroll.getOrDefault(sid, 0f)));
		scroll.put(sid, v);
		return v;
	}

	// ------------------------------------------------------------------ JSON 도우미

	private static float num(JsonObject e, String k, float d) { return e.has(k) ? e.get(k).getAsFloat() : d; }

	private static String str(JsonObject e, String k, String d) { return e.has(k) ? e.get(k).getAsString() : d; }

	/** "#RRGGBB" / "#AARRGGBB" / 숫자 */
	private static int col(JsonObject e, String k, int d) {
		if (!e.has(k)) return d;
		JsonElement v = e.get(k);
		if (v.getAsJsonPrimitive().isNumber()) return (int) v.getAsLong();
		String s1 = v.getAsString().replace("#", "");
		long n = Long.parseLong(s1, 16);
		return s1.length() <= 6 ? (int) (0xFF000000L | n) : (int) n;
	}
}
