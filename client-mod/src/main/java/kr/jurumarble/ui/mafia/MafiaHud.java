package kr.jurumarble.ui.mafia;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import kr.jurumarble.ui.JuruUi;
import kr.jurumarble.ui.TaskHud;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.CameraType;
import net.minecraft.client.entity.ClientMannequin;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 실시간 마피아 게임 상태 + 화면 단추 + 누르기 (판정은 전부 서버 MafiaGame).
 * 서버: {"op":"maf","on":true,"role","alive","phase":"play|meet|show","kill":남은 ms,"killMax","sab","sabMax","now":"lights|oxygen|reactor|comms|","left":ms,
 *        "vent":false,"all":[uuid],"mates":[uuid],"doors":[방 번호],"pts":[{"k":"vent|button","x","y","z"}]}
 * 모드: {"op":"maf","a":"stab|report|button|vent|unvent|sab|door|vote|skill", ...}
 */
public final class MafiaHud {
	private record Pt(String k, Vec3 at) {}
	private record Target(Avatar p, Gore.Part part, double[] hit, double[] dir) {}

	public static boolean on;
	static String role = "", phase = "", now = "";
	public static boolean alive, vent;
	private static long killAt, sabAt, leftAt;
	private static float killMax = 1, sabMax = 1;
	private static List<Pt> pts = List.of();
	static final Set<UUID> mates = new HashSet<>();
	static final List<UUID> all = new ArrayList<>();
	static final Set<Integer> doors = new HashSet<>();
	private static final Map<UUID, PlayerInfo> INFO = new HashMap<>();
	private static final Map<UUID, PlayerSkin> DUMMY = new HashMap<>();   // 더미(마네킹)의 스킨: 죽어서 사라진 뒤 시체·투표판에도 써야 함
	private static Target target;
	private static boolean sneak;
	private static long siren;

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(MafiaHud::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> mc.execute(MafiaHud::reset));
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("jurumarble", "mafia"), (g, dt) -> draw(g));
		CorpseFx.init();
		Footprints.init();
		Vents.init();
		Torch.register();
		Cine.register();
		MafiaShow.init();
		StarShow.init();
		CoasterShow.init();
	}

	private static void reset() {
		on = alive = vent = false;
		ventView(false);
		useDown = sneak = false;
		role = phase = now = "";
		pts = List.of();
		mates.clear();
		all.clear();
		doors.clear();
		INFO.clear();
		DUMMY.clear();
		target = null;
		MafiaShow.stop();
		CorpseFx.clear(true);
		Torch.reset();
		if (Minecraft.getInstance().gui.screen() instanceof MeetingScreen) Minecraft.getInstance().gui.setScreen(null);
	}

	public static void set(JsonObject o) {
		if (!o.get("on").getAsBoolean()) { reset(); return; }
		long t = System.currentTimeMillis();
		on = true;
		role = o.get("role").getAsString();
		alive = o.get("alive").getAsBoolean();
		phase = o.get("phase").getAsString();
		now = o.get("now").getAsString();
		vent = o.get("vent").getAsBoolean() && alive && playing();
		ventView(vent);
		if (vent) {
			ventHere = o.has("ventHere") ? o.get("ventHere").getAsString() : "환풍구";
			ventNext = o.has("ventNext") ? o.get("ventNext").getAsString() : "연결된 환풍구";
			if (ventStart.isEmpty()) ventStart = ventHere;
		}
		if (o.has("torchOff")) {
			java.util.Set<UUID> off = new java.util.HashSet<>();
			o.getAsJsonArray("torchOff").forEach(e -> off.add(UUID.fromString(e.getAsString())));
			Torch.off(off);
		}
		if (o.has("sight")) for (int i = 0; i < 4; i++) Torch.RANGE[i] = o.getAsJsonArray("sight").get(i).getAsFloat();
		killAt = t + o.get("kill").getAsLong();
		sabAt = t + o.get("sab").getAsLong();
		leftAt = t + o.get("left").getAsLong();
		killMax = o.get("killMax").getAsFloat();
		sabMax = o.get("sabMax").getAsFloat();
		ids(o.getAsJsonArray("mates"), mates);
		ids(o.getAsJsonArray("all"), all);
		doors.clear();
		for (JsonElement e : o.getAsJsonArray("doors")) doors.add(e.getAsInt());
		List<Pt> l = new ArrayList<>();
		for (JsonElement e : o.getAsJsonArray("pts")) {
			JsonObject p = e.getAsJsonObject();
			l.add(new Pt(p.get("k").getAsString(), new Vec3(p.get("x").getAsDouble(), p.get("y").getAsDouble(), p.get("z").getAsDouble())));
		}
		pts = l;
		var c = Minecraft.getInstance().getConnection();   // 죽은 사람은 접속 목록에서 사라지므로 스킨을 미리 잡아 둠
		if (c != null) for (UUID u : all) if (!INFO.containsKey(u) && c.getPlayerInfo(u) != null) INFO.put(u, c.getPlayerInfo(u));
	}

	private static void ids(JsonArray a, java.util.Collection<UUID> to) {
		to.clear();
		for (JsonElement e : a) to.add(UUID.fromString(e.getAsString()));
	}

	public static PlayerSkin skin(UUID u) {
		if (DUMMY.containsKey(u)) return DUMMY.get(u);
		PlayerInfo i = INFO.get(u);
		var c = Minecraft.getInstance().getConnection();
		if (i == null && c != null) i = c.getPlayerInfo(u);
		return i != null ? i.getSkin() : DefaultPlayerSkin.get(u);
	}

	static void send(String a, String k, String v) {
		JsonObject o = new JsonObject();
		o.addProperty("op", "maf");
		o.addProperty("a", a);
		if (k != null) o.addProperty(k, v);
		JuruUi.send(o);
	}

	static void sound(String id, float vol, float pitch) {
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace(id)), pitch, vol));
	}

	// ───────────── 다른 화면이 묻는 것 ─────────────

	public static boolean mafia() { return on && role.equals("MAFIA"); }
	/** 발자국을 남길 수 있는 몸인지 (게임 밖에서는 /board mafia test 확인용) */
	static boolean walks() { return !on || playing() && alive && !vent; }
	/** 산소·원자로가 터질 때까지 남은 ms */
	static long leftMs() { return leftAt - System.currentTimeMillis(); }
	public static boolean on() { return on; }
	public static boolean playing() { return on && phase.equals("play"); }
	public static boolean meeting() { return on && phase.equals("meet"); }
	/** 게임 중엔 접속 목록을 가림 (누가 죽었는지 보이니까) */
	public static boolean hideTab() { return on; }
	/** 사보타지 다시 쓸 때까지 0~1 (1 = 지금 됨) */
	public static float sabReady() { return !now.isEmpty() ? 0 : Math.max(0, Math.min(1, 1 - (sabAt - System.currentTimeMillis()) / sabMax)); }
	public static boolean doorShut(int room) { return doors.contains(room); }
	public static void sabotage(String k) {
		if (k.startsWith("door")) send("door", "r", k.substring(4)); else send("sab", "k", k);
	}

	/** 회의와 투표 UI는 그대로 두고 월드의 참가자 이름표만 가린다. */
	public static boolean hideName(Entity e) {
		return on && all.contains(e.getUUID());
	}

	private static CameraType savedView;
	private static boolean useDown;
	private static String ventHere = "", ventNext = "", ventStart = "";

	private static void ventView(boolean inside) {
		Minecraft mc = Minecraft.getInstance();
		if (inside && savedView == null) {
			savedView = mc.options.getCameraType();
			mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			sneak = mc.options.keyShift.isDown();
			useDown = mc.options.keyUse.isDown();
		} else if (!inside && savedView != null) {
			mc.options.setCameraType(savedView);
			savedView = null;
			ventHere = ventNext = ventStart = "";
		}
	}

	// ───────────── 누르기 ─────────────

	private static void tick(Minecraft mc) {
		ShipSound.tick(mc, on && (phase.equals("play") || phase.equals("meet")), phase.equals("play") ? now : "");
		if (mc.level == null || mc.player == null || !on) { target = null; return; }
		if (mc.player.tickCount % 10 == 0) for (Entity e : mc.level.entitiesForRendering()) if (e instanceof ClientMannequin m && all.contains(m.getUUID())) DUMMY.put(m.getUUID(), m.getSkin());
		target = canStab(mc) ? pick(mc) : null;
		boolean s = mc.options.keyShift.isDown();
		if (!mc.options.keyUse.isDown()) useDown = false;
		if (vent && s && !sneak && mc.gui.screen() == null) send("unvent", null, null);
		sneak = s;
		if (now.equals("reactor") && phase.equals("play") && System.currentTimeMillis() - siren > 1100) {
			siren = System.currentTimeMillis();
			sound("block.note_block.bit", 0.5f, 0.7f);
			sound("block.note_block.bit", 0.3f, 1.05f);
		}
	}

	private static boolean critical() { return now.equals("oxygen") || now.equals("reactor"); }
	private static boolean canStab(Minecraft mc) { return mafia() && alive && !vent && playing() && mc.gui.screen() == null; }

	/** 보고 있는 사람의 몸 어디를 찌르는지 (스킨 상자 6개 중 먼저 닿는 것) */
	private static Target pick(Minecraft mc) {
		Vec3 eye = mc.player.getEyePosition(), look = mc.player.getLookAngle();
		Target best = null;
		double near = 3.6;
		for (Avatar p : mc.level.getEntitiesOfClass(Avatar.class, mc.player.getBoundingBox().inflate(6))) {
			if (p == mc.player || p.isSpectator() || !all.contains(p.getUUID()) || mates.contains(p.getUUID()) || p.distanceToSqr(mc.player) > 36) continue;
			double yaw = Math.toRadians(p.yBodyRot), c = Math.cos(yaw), s = Math.sin(yaw), low = p.isCrouching() ? 1.5 / 1.8 : 1;
			Vec3 at = p.position(), d = eye.subtract(at);
			double[] o = {(d.x * c + d.z * s) / Gore.PX, d.y / Gore.PX / low, (-d.x * s + d.z * c) / Gore.PX}, v = {(look.x * c + look.z * s) / Gore.PX, look.y / Gore.PX / low, (-look.x * s + look.z * c) / Gore.PX};
			double a = skin(p.getUUID()).model() == PlayerModelType.SLIM ? 7 : 8;
			double[][] box = {{-4, 24, -4, 4, 32, 4}, {-4, 12, -2, 4, 24, 2}, {-a, 12, -2, -4, 24, 2}, {4, 12, -2, a, 24, 2}, {-4, 0, -2, 0, 12, 2}, {0, 0, -2, 4, 12, 2}};
			for (int i = 0; i < 6; i++) {
				double t = ray(o, v, box[i]);
				if (t < 0 || t >= near) continue;
				near = t;
				double[] h = {o[0] + v[0] * t, Math.max(0, Math.min(32, o[1] + v[1] * t)), o[2] + v[2] * t};
				best = new Target(p, Gore.Part.values()[i], h, new double[]{look.x, look.y * 0.6, look.z});
			}
		}
		if (best == null) return null;
		Vec3 end = eye.add(look.scale(near));
		return mc.level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player)).getType() == HitResult.Type.MISS ? best : null;
	}

	private static double ray(double[] o, double[] v, double[] b) {
		double in = 0, out = 1e9;
		for (int a = 0; a < 3; a++) {
			double lo = b[a] - 0.8, hi = b[a + 3] + 0.8;
			if (Math.abs(v[a]) < 1e-9) { if (o[a] < lo || o[a] > hi) return -1; continue; }
			double t0 = (lo - o[a]) / v[a], t1 = (hi - o[a]) / v[a];
			in = Math.max(in, Math.min(t0, t1));
			out = Math.min(out, Math.max(t0, t1));
		}
		return in <= out ? in : -1;
	}

	/** 왼쪽 클릭. true 면 마크의 공격은 안 함 */
	public static boolean attack() {
		Minecraft mc = Minecraft.getInstance();
		if (!canStab(mc)) return false;
		Target t = pick(mc);
		if (t == null) return false;
		long at = System.currentTimeMillis();
		if (at < killAt) return true;
		double n = Math.sqrt(t.dir[0] * t.dir[0] + t.dir[1] * t.dir[1] + t.dir[2] * t.dir[2]);
		JsonObject o = new JsonObject();
		o.addProperty("op", "maf");
		o.addProperty("a", "stab");
		o.addProperty("t", t.p.getUUID().toString());
		o.addProperty("part", t.part.name());
		o.addProperty("yaw", t.p.yBodyRot);
		JsonArray h = new JsonArray(), d = new JsonArray();
		for (int i = 0; i < 3; i++) { h.add(t.hit[i]); d.add(t.dir[i] / n); }
		o.add("h", h);
		o.add("d", d);
		JuruUi.send(o);
		mc.player.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
		Torch.knife(mc.player.getUUID());
		killAt = at + 1500;   // 서버가 답할 때까지
		return true;
	}

	/** 오른쪽 클릭: 시체 신고 → 환풍구 → 비상 버튼. true 면 마크의 오른쪽 클릭은 안 함 */
	public static boolean use() {
		Minecraft mc = Minecraft.getInstance();
		if (!playing() || mc.player == null || !alive) return false;
		if (vent) {
			if (!useDown) send("vent", null, null);
			useDown = true;
			return true;
		}
		CorpseFx.Corpse c = CorpseFx.near(mc.player.getEyePosition(), mc.player.getLookAngle());
		if (c != null) { send("report", "id", c.id); return true; }
		Pt p = point(mc);
		if (p == null) {   // 미션 자리를 보고 있으면 미션이 먼저, 아니면 손전등
			if (mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult r && r.getEntity() instanceof net.minecraft.world.entity.Interaction) return false;
			if (useDown) return now.equals("lights");
			if (!Torch.toggle(mc.player.getUUID())) return false;
			useDown = true;
			return true;
		}
		if (p.k.equals("vent")) {
			if (useDown) return true;
			useDown = true;
		}
		send(p.k, null, null);
		return true;
	}

	private static Pt point(Minecraft mc) {
		Vec3 eye = mc.player.getEyePosition(), look = mc.player.getLookAngle();
		for (Pt p : pts) {
			Vec3 to = p.at.subtract(eye);
			double d = to.length();
			boolean v = p.k.equals("vent");
			if (v && !mafia() || d > (v ? 3.2 : 7)) continue;
			if (v && d < 2.2 || to.dot(look) / d > (v ? 0.6 : 0.93)) return p;   // 덮개 위에 서 있으면 어디를 봐도 됨
		}
		return null;
	}

	// ───────────── 화면 ─────────────

	private static void draw(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		if (!on || mc.player == null) return;
		long t = System.currentTimeMillis();
		int w = g.guiWidth(), h = g.guiHeight();
		if (Torch.cover() > 0) g.fill(0, 0, w, h, Torch.cover() << 24);
		if (!now.isEmpty() && phase.equals("play")) {
			boolean crit = critical();
			if (now.equals("reactor") || crit && Torch.broken()) {   // 산소는 조명이 빨개짐 (Torch). 화면 가장자리가 붉게 맥박침
				float k = 0.5f + 0.5f * (float) Math.sin(t / 175.0);
				int a = (int) (28 + 50 * k);
				for (int i = 0; i < 14; i++) {
					int c = a * (14 - i) / 14 << 24 | 0xE01020, s = i * 5;
					g.fill(0, s, w, s + 5, c);
					g.fill(0, h - s - 5, w, h - s, c);
					g.fill(s, 0, s + 5, h, c);
					g.fill(w - s - 5, 0, w - s, h, c);
				}
			}
			String s = switch (now) {
				case "lights" -> "정전! 전기실에서 불을 켜세요";
				case "comms" -> "통신 마비! 통신실에서 고치세요";
				case "oxygen" -> "산소 부족! 산소실에 암호 입력 — " + Math.max(0, (leftAt - t + 999) / 1000) + "초";
				default -> "원자로 폭발! 양쪽 손바닥 판을 같이 누르세요 — " + Math.max(0, (leftAt - t + 999) / 1000) + "초";
			};
			int c = crit && t / 400 % 2 == 0 ? 0xFFFF5A5A : 0xFFFFE14D, tw = mc.font.width(s), cx = Math.min(Math.max(w / 2, kr.jurumarble.ui.TaskHud.right + tw / 2 + 14), w - tw / 2 - 10);   // 할 일 판과 안 겹치게
			g.fill(cx - tw / 2 - 8, 6, cx + tw / 2 + 8, 22, 0xC0150A0C);
			g.centeredText(mc.font, s, cx, 10, c);
		}
		if (!phase.equals("play") || mc.gui.screen() != null) return;
		if (!alive) {
			g.centeredText(mc.font, mafia() ? "유령: 사보타지로 마피아를 도울 수 있어요" : "유령: 남은 미션을 하면 시민에게 도움이 돼요", w / 2, h - 58, 0xFF9FB0C8);
			if (mafia()) sabButton(g, mc, w - 46, h - 46, t);
			return;
		}
		String tip = null;
		int tc = 0xFFFFFFFF;
		if (vent) {
			ventHud(g, mc, w, h);
			sabButton(g, mc, w - 46, h - 46, t);
			return;
		}
		else if (CorpseFx.near(mc.player.getEyePosition(), mc.player.getLookAngle()) != null) { tip = "우클릭: 시체 신고!"; tc = 0xFFFF6A6A; }
		else if (target != null && t >= killAt) {
			tip = "좌클릭: " + switch (target.part) { case HEAD -> "목"; case BODY -> "몸통"; case ARM_R, ARM_L -> "팔"; default -> "다리"; } + " 찌르기";
			tc = 0xFFFF6A6A;
		} else {
			Pt p = point(mc);
			if (p != null && p.k.equals("vent")) {
				String key = ventKey(mc, true);
				int width = ventWidth(mc, key, "벤트 타기");
				ventAction(g, mc, w / 2 - width / 2, h / 2 + 13, width, key, "벤트 타기", 0);
			} else if (p != null) tip = "우클릭: 긴급 회의";
		}
		if (tip != null) {
			int tw = mc.font.width(tip);
			g.fill(w / 2 - tw / 2 - 6, h / 2 + 14, w / 2 + tw / 2 + 6, h / 2 + 28, 0xA0101218);
			g.centeredText(mc.font, tip, w / 2, h / 2 + 17, tc);
		}
		String lamp = alive ? Torch.hint(mc.player.getUUID()) : null;
		if (lamp != null) g.centeredText(mc.font, lamp, w / 2, h - 54, 0xFFB9C0CC);
		if (mafia()) {
			button(g, mc, w - 46, h - 46, "찌르기", "좌클릭", 1 - (killAt - t) / killMax, (killAt - t + 999) / 1000, target != null, true);
			sabButton(g, mc, w - 88, h - 46, t);
		}
	}

	// Keep rebound keys visible, but shorten default mouse and sneak labels.
	private static String ventKey(Minecraft mc, boolean use) {
		var key = use ? mc.options.keyUse : mc.options.keyShift;
		if (key.isDefault()) return use ? "우클릭" : "Shift";
		return key.getTranslatedKeyMessage().getString();
	}

	private static int ventWidth(Minecraft mc, String key, String label) {
		return 35 + mc.font.width(key) + mc.font.width(label);
	}

	private static void ventHud(GuiGraphicsExtractor g, Minecraft mc, int w, int h) {
		boolean back = ventNext.equals(ventStart);
		String move = ventNext + (back ? " 복귀" : " 이동"), exit = "나가기";
		String use = ventKey(mc, true), shift = ventKey(mc, false);
		int left = ventWidth(mc, use, move), right = ventWidth(mc, shift, exit);
		int width = left + 5 + right;
		// Stay above the hotbar, clear of the sabotage control on narrow screens.
		float scale = Math.min(1f, (w - 16f) / Math.max(width, mc.font.width(ventHere) + 30));
		g.pose().pushMatrix();
		g.pose().translate(w / 2f, h - 54);
		g.pose().scale(scale, scale);
		int x = -width / 2;
		int half = (mc.font.width(ventHere) + 25) / 2;
		ventPlate(g, -half, -39, half * 2, 16, 0xFF101922);
		ventGrille(g, -half + 6, -35);
		g.centeredText(mc.font, ventHere, 6, -35, 0xFFFFFFFF);
		ventAction(g, mc, x, -22, left, use, move, back ? -1 : 1);
		ventAction(g, mc, x + left + 5, -22, right, shift, exit, 2);
		g.pose().popMatrix();
	}

	// Stepped corners, dark rim and a raised key cap match the pixel HUD.
	private static void ventPlate(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
		for (int layer = 0; layer < 2; layer++) {
			int c = layer == 0 ? 0xFF070B11 : color;
			g.fill(x + 4, y, x + w - 4, y + h, c);
			g.fill(x + 2, y + 1, x + w - 2, y + h - 1, c);
			g.fill(x + 1, y + 2, x + w - 1, y + h - 2, c);
			g.fill(x, y + 4, x + w, y + h - 4, c);
			x++; y++; w -= 2; h -= 2;
		}
	}

	private static void ventGrille(GuiGraphicsExtractor g, int x, int y) {
		g.fill(x, y, x + 10, y + 8, 0xFF9BE5EC);
		for (int i = 1; i < 7; i += 2) g.fill(x + 1, y + i, x + 9, y + i + 1, 0xFF1D3643);
	}

	private static void ventAction(GuiGraphicsExtractor g, Minecraft mc, int x, int y, int w,
			String key, String label, int direction) {
		boolean exit = direction == 2;
		int accent = exit ? 0xFFFFBC84 : 0xFF84EFE6;
		ventPlate(g, x, y, w, 22, exit ? 0xFF54282A : 0xFF123A49);
		g.fill(x + 5, y + 1, x + w - 5, y + 2, accent);
		int k = mc.font.width(key) + 8;
		ventPlate(g, x + 3, y + 4, k, 15, accent);
		g.text(mc.font, key, x + 7, y + 7, 0xFF0A1821, false);
		int cx = x + k + 11, cy = y + 11;
		if (direction == 0) ventGrille(g, cx - 5, cy - 4);
		else if (exit) {
			g.fill(cx - 1, cy - 4, cx + 2, cy + 3, accent);
			for (int i = 0; i < 5; i++) g.fill(cx - i, cy - 5 + i, cx + i + 1, cy - 4 + i, accent);
			g.fill(cx - 5, cy + 4, cx + 6, cy + 6, accent);
		} else {
			g.fill(cx - 4, cy - 1, cx + 5, cy + 2, accent);
			for (int i = -4; i <= 4; i++) {
				int end = cx + direction * (4 - Math.abs(i));
				g.fill(Math.min(cx, end), cy + i, Math.max(cx, end) + 1, cy + i + 1, accent);
			}
		}
		g.text(mc.font, label, cx + 9, y + 7, 0xFFFFFFFF, true);
	}

	private static void sabButton(GuiGraphicsExtractor g, Minecraft mc, int x, int y, long t) {
		button(g, mc, x, y, "사보타지", "[" + TaskHud.mapKey() + "]", now.isEmpty() ? 1 - (sabAt - t) / sabMax : 0, now.isEmpty() ? (sabAt - t + 999) / 1000 : 0, true, false);
	}

	private static void button(GuiGraphicsExtractor g, Minecraft mc, int x, int y, String name, String key, float ready, long left, boolean hot, boolean knife) {
		ready = Math.max(0, Math.min(1, ready));
		boolean ok = ready >= 1;
		g.fill(x - 1, y - 1, x + 37, y + 37, 0xFF0D0F14);
		g.fill(x, y, x + 36, y + 36, ok && hot ? 0xFFE5484D : 0xFF5A2A30);
		g.fill(x + 1, y + 1, x + 35, y + 35, ok && hot ? 0xFF8E1C22 : 0xFF2C171B);
		int c = ok ? 0xFFF4F6FA : 0xFF8A7A7C;
		g.pose().pushMatrix();
		g.pose().translate(x + 18, y + 14);
		if (knife) {
			g.pose().rotate(-0.78f);
			g.fill(-10, -2, 5, 2, c);
			g.fill(-12, -1, -10, 1, c);
			g.fill(5, -4, 7, 4, 0xFFB08040);
			g.fill(7, -2, 12, 2, 0xFF6A4526);
		} else {
			g.fill(-2, -9, 2, 3, c);
			g.fill(-2, 5, 2, 8, c);
			g.fill(-9, 9, 9, 11, c);
		}
		g.pose().popMatrix();
		if (!ok) g.fill(x + 1, y + 1, x + 35, y + 1 + Math.round(34 * (1 - ready)), 0xA0000000);
		if (left > 0) g.centeredText(mc.font, String.valueOf(left), x + 18, y + 11, 0xFFFFFFFF);
		g.centeredText(mc.font, name, x + 18, y + 26, 0xFFFFFFFF);
		g.centeredText(mc.font, key, x + 18, y - 11, 0xFF9FB0C8);
	}

	private MafiaHud() {}
}
