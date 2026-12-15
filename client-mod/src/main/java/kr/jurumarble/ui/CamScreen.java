package kr.jurumarble.ui;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.FilterMode;
import kr.jurumarble.ui.mixin.GuiBlitInvoker;
import kr.jurumarble.ui.mixin.PipelinesAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Marker;

import java.util.ArrayList;
import java.util.List;

/**
 * 보안실 CCTV: 카메라 4개를 한 화면에. 프레임마다 한 대씩 돌아가며 진짜 세상을 그려서 칸에 복사 (CamFeedMixin).
 * 칸을 누르면 크게 (그땐 그 카메라만 그려서 더 부드러움). 카메라는 이 컴퓨터에만 있는 가짜 엔티티라 서버 위치는 그대로.
 * 서버: {"op":"cams","id":"번호표","cams":[{"n":"의무실 복도","x","y","z","yaw","pitch"}]} → 닫으면 {"op":"mission_quit","id"}
 */
public final class CamScreen extends Screen {
	private record Cam(String name, Marker at) {}

	/** 투명도를 무시하고 그리는 방식 (셰이더마다 화면 알파 값이 달라서) */
	private static final RenderPipeline FEED = PipelinesAccessor.jurumarble$register(RenderPipeline.builder(PipelinesAccessor.jurumarble$guiTextured())
			.withLocation(Identifier.fromNamespaceAndPath("jurumarble_ui", "pipeline/cctv"))
			.withFragmentShader(Identifier.fromNamespaceAndPath("jurumarble_ui", "core/cctv")).build());

	private static CamScreen cur;

	private final String id;
	private final List<Cam> cams = new ArrayList<>();
	private final RenderTarget[] tex;
	private final boolean[] ready;
	private int now = -1, next, zoom = -1;

	private CamScreen(JsonObject o) {
		super(Component.literal("보안실 카메라"));
		id = o.get("id").getAsString();
		for (JsonElement e : o.getAsJsonArray("cams")) {
			JsonObject c = e.getAsJsonObject();
			Marker m = new Marker(EntityTypes.MARKER, Minecraft.getInstance().level);
			m.snapTo(c.get("x").getAsDouble(), c.get("y").getAsDouble(), c.get("z").getAsDouble(), c.get("yaw").getAsFloat(), c.get("pitch").getAsFloat());
			m.setOldPosAndRot();
			cams.add(new Cam(c.get("n").getAsString(), m));
		}
		tex = new RenderTarget[cams.size()];
		ready = new boolean[cams.size()];
	}

	/** 시작할 때 불러서 FEED 를 미리 등록 */
	static void register() {}

	static void open(JsonObject o) {
		CamScreen s = new CamScreen(o);
		if (s.cams.isEmpty()) return;
		Minecraft.getInstance().gui.setScreen(s);
		cur = s;
	}

	public static boolean active() { return cur != null; }

	/** 프레임 시작: 이번에 그릴 카메라로 바꿈 */
	public static void beforeFrame() {
		CamScreen s = cur;
		if (s == null) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.gui.screen() != s || mc.level == null) {
			s.stop();
			return;
		}
		s.now = s.zoom >= 0 ? s.zoom : s.next;
		s.next = (s.now + 1) % s.cams.size();
		mc.setCameraEntity(s.cams.get(s.now).at);
	}

	/** 세상을 다 그린 뒤 (글·창을 그리기 전): 그 카메라 칸에 복사 */
	public static void afterWorld() {
		CamScreen s = cur;
		if (s == null || s.now < 0) return;
		RenderTarget main = Minecraft.getInstance().gameRenderer.mainRenderTarget(), t = s.tex[s.now];
		if (t == null || t.width != main.width || t.height != main.height) {
			if (t != null) t.destroyBuffers();
			t = s.tex[s.now] = new TextureTarget("jurumarble_cam" + s.now, main.width, main.height, GpuFormat.RGBA8_UNORM, null);
		}
		t.copyColorFrom(main);
		s.ready[s.now] = true;
	}

	private void stop() {
		if (cur == this) cur = null;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) mc.setCameraEntity(mc.player);
		for (int i = 0; i < tex.length; i++) if (tex[i] != null) {
			tex[i].destroyBuffers();
			tex[i] = null;
			ready[i] = false;
		}
	}

	@Override
	public void removed() {
		stop();
		JsonObject o = new JsonObject();
		o.addProperty("op", "mission_quit");
		o.addProperty("id", id);
		JuruUi.send(o);
		super.removed();
	}

	@Override
	public boolean isPauseScreen() { return false; }

	/** 칸 자리 {x, y, w, h} (zoom 이면 화면 가득) */
	private int[] box(int i) {
		int top = 22, pad = 6, cols = zoom >= 0 ? 1 : 2, rows = zoom >= 0 ? 1 : (cams.size() + 1) / 2;
		int w = (width - pad * (cols + 1)) / cols, h = (height - top - 18 - pad * (rows - 1)) / rows;
		float a = (float) width / height;
		if (w > h * a) w = Math.round(h * a); else h = Math.round(w / a);
		int x0 = (width - w * cols - pad * (cols - 1)) / 2, k = zoom >= 0 ? 0 : i;
		return new int[]{x0 + k % cols * (w + pad), top + k / cols * (h + pad), w, h};
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float pt) { g.fill(0, 0, width, height, 0xFF0B0E13); }

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float pt) {
		super.extractRenderState(g, mx, my, pt);
		long ms = System.currentTimeMillis();
		g.text(font, "보안실 카메라", 8, 7, 0xFFE6ECF5, true);
		int live = width - 8 - font.width("실시간");
		if (ms / 600 % 2 == 0) g.fill(live - 10, 8, live - 4, 14, 0xFFE5484D);
		g.text(font, "실시간", live, 7, 0xFFE5484D, true);
		for (int i = 0; i < cams.size(); i++) {
			if (zoom >= 0 && zoom != i) continue;
			int[] b = box(i);
			int x = b[0], y = b[1], x2 = x + b[2], y2 = y + b[3];
			boolean over = mx >= x && mx < x2 && my >= y && my < y2;
			g.fill(x - 2, y - 2, x2 + 2, y2 + 2, over && zoom < 0 ? 0xFF8FC8FF : 0xFF39414D);
			g.fill(x, y, x2, y2, 0xFF000000);
			if (ready[i] && tex[i] != null) {
				((GuiBlitInvoker) g).jurumarble$blit(FEED, tex[i].getColorTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR), x, y, x2, y2, 0, 1, 1, 0, -1);
				for (int k = y; k < y2; k += 3) g.fill(x, k, x2, k + 1, 0x20000000);   // 주사선
				int roll = y + (int) (ms / 14 % Math.max(1, b[3]));
				g.fill(x, roll, x2, Math.min(y2, roll + 5), 0x12FFFFFF);
				g.fill(x, y, x2, y2, 0x10204830);
			} else g.centeredText(font, "신호 잡는 중…", (x + x2) / 2, (y + y2) / 2 - 4, 0xFF8B97AD);
			g.fill(x + 3, y + 3, x + 11 + font.width(cams.get(i).name), y + 15, 0xB0000000);
			g.text(font, cams.get(i).name, x + 7, y + 5, 0xFFFFFFFF, false);
		}
		g.centeredText(font, zoom >= 0 ? "누르면 전체 보기 · ←→ 다른 카메라 · ESC 닫기" : "누르면 크게 보기 · ESC 닫기", width / 2, height - 12, 0xFF9FB0C8);
	}

	private void beep() { minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.6f)); }

	@Override
	public boolean mouseClicked(MouseButtonEvent ev, boolean dbl) {
		if (ev.button() != InputConstants.MOUSE_BUTTON_LEFT) return true;
		if (zoom >= 0) {
			zoom = -1;
			beep();
			return true;
		}
		for (int i = 0; i < cams.size(); i++) {
			int[] b = box(i);
			if (ev.x() >= b[0] && ev.x() < b[0] + b[2] && ev.y() >= b[1] && ev.y() < b[1] + b[3]) {
				zoom = i;
				beep();
				return true;
			}
		}
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent ev) {
		if (zoom >= 0 && (ev.key() == InputConstants.KEY_LEFT || ev.key() == InputConstants.KEY_RIGHT)) {
			zoom = Math.floorMod(zoom + (ev.key() == InputConstants.KEY_LEFT ? -1 : 1), cams.size());
			beep();
			return true;
		}
		return super.keyPressed(ev);
	}
}
