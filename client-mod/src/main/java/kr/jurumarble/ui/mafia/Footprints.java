package kr.jurumarble.ui.mafia;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import kr.jurumarble.ui.JuruUi;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * 아직 따뜻한 피를 밟고 걸으면 남는 발자국 (다섯 걸음, 점점 옅어짐). 식은 피는 안 묻음.
 * 내 발이 피에 닿았는지는 내 모드가 보고 서버에 알림 → 서버가 모두에게 보냄 (그래서 모든 화면에서 같은 자리).
 * 모드: {"op":"maf","a":"step","x","y","z","yaw":발끝 방향,"n":진하기 5~1,"l":왼발} / 서버: {"op":"step", 나머지 같음}
 */
public final class Footprints {
	private static final int STEPS = 5, CELL = 16, KINDS = 3, SIZE = 128, MAX = 800;
	private static final double STRIDE = 0.68, SIDE = 0.12, HALF = CELL / 2.0 / Gore.RES * 1.15;
	/** 오른발 신발 바닥: 위가 발끝. {시작 칸, 끝 칸}, 빈 줄 = 굽 앞의 틈 */
	private static final int[][] SOLE = {{}, {}, {6, 9}, {5, 10}, {5, 11}, {5, 11}, {5, 11}, {6, 10}, {6, 10}, {}, {6, 10}, {6, 10}, {6, 10}, {7, 9}, {}, {}};

	private record Print(double x, double y, double z, double yaw, int cell, long born) {}

	private static final List<Print> ALL = new ArrayList<>();
	private static RenderType type;
	private static Vec3 last;
	private static double walked;
	private static int soaked, tick;
	private static boolean left;

	static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(Footprints::tick);
		LevelRenderEvents.COLLECT_SUBMITS.register(Footprints::submit);
	}

	static void clear() { ALL.clear(); soaked = 0; }

	public static void add(JsonObject o) {
		int n = Math.max(1, Math.min(STEPS, o.get("n").getAsInt()));
		double x = o.get("x").getAsDouble(), z = o.get("z").getAsDouble();
		int kind = Math.floorMod((int) Math.floor(x * 37) + (int) Math.floor(z * 53), KINDS);
		if (ALL.size() >= MAX) ALL.removeFirst();
		ALL.add(new Print(x, o.get("y").getAsDouble(), z, o.get("yaw").getAsDouble(), (STEPS - n) + 8 * (kind * 2 + (o.get("l").getAsBoolean() ? 1 : 0)), System.currentTimeMillis()));
	}

	// ───────────── 걷기 ─────────────

	private static void tick(Minecraft mc) {
		LocalPlayer p = mc.player;
		if (p == null || CorpseFx.ALL.isEmpty() || !MafiaHud.walks() || p.isSpectator() || p.getAbilities().flying) { last = null; soaked = 0; return; }
		Vec3 at = p.position();
		double d = last == null ? 9 : Math.hypot(at.x - last.x, at.z - last.z);
		last = at;
		if (d > 1.5) { walked = 0; soaked = 0; return; }   // 순간이동
		if (!p.onGround()) return;
		double yaw = p.yBodyRot;
		if (++tick % 3 == 0 && (wet(foot(at, yaw, true), yaw) || wet(foot(at, yaw, false), yaw))) soaked = STEPS;
		walked += d;
		if (walked < STRIDE) return;
		walked = 0;
		left = !left;
		Vec3 f = foot(at, yaw, left);
		if (wet(f, yaw)) { soaked = STEPS; return; }
		if (soaked == 0) return;
		JsonObject o = new JsonObject();
		o.addProperty("op", "maf");
		o.addProperty("a", "step");
		o.addProperty("x", f.x);
		o.addProperty("y", f.y);
		o.addProperty("z", f.z);
		o.addProperty("yaw", yaw % 360);
		o.addProperty("n", soaked--);
		o.addProperty("l", left);
		JuruUi.send(o);
	}

	/** 지금 피를 밟고 있는지 */
	static boolean onBlood(LocalPlayer p) {
		return !CorpseFx.ALL.isEmpty() && (wet(foot(p.position(), p.yBodyRot, true), p.yBodyRot) || wet(foot(p.position(), p.yBodyRot, false), p.yBodyRot));
	}

	private static Vec3 foot(Vec3 at, double yaw, boolean left) {
		double r = Math.toRadians(yaw), s = left ? -SIDE : SIDE;
		return new Vec3(at.x - Math.cos(r) * s, at.y, at.z - Math.sin(r) * s);
	}

	/** 발바닥의 15% 넘게 피에 닿았는지 (작은 방울 한두 개로는 안 묻음) */
	private static boolean wet(Vec3 f, double yaw) {
		List<Gore.Face> near = new ArrayList<>();
		for (CorpseFx.Corpse c : CorpseFx.ALL) {
			if (c.pos.distanceToSqr(f) > 144 || System.currentTimeMillis() - c.born > CorpseFx.COLD) continue;
			for (Gore.Face q : c.g.faces)
				if (q.axis == 1 && q.sign > 0 && !q.hidden && Math.abs(q.plane - f.y) < 0.08 && Math.abs(q.a + 0.5 - f.x) < 0.8 && Math.abs(q.b + 0.5 - f.z) < 0.8) near.add(q);
		}
		if (near.isEmpty()) return false;
		double r = Math.toRadians(yaw), sin = Math.sin(r), cos = Math.cos(r);
		int hit = 0;
		for (int i = -3; i <= 3; i++) for (int j = -2; j <= 2; j++) {
			double x = f.x - sin * i * 0.05 - cos * j * 0.04, z = f.z + cos * i * 0.05 - sin * j * 0.04;
			int a = (int) Math.floor(x), b = (int) Math.floor(z), k = (int) ((z - b) * Gore.RES) * Gore.RES + (int) ((x - a) * Gore.RES);
			for (Gore.Face q : near) if (q.a == a && q.b == b && q.wet[k] != 0) { hit++; break; }
		}
		return hit > 5;
	}

	// ───────────── 그리기 ─────────────

	private static RenderType type() {
		if (type != null) return type;
		DynamicTexture tex = new DynamicTexture("jurumarble footprints", SIZE, SIZE, true);
		NativeImage im = tex.getPixels();
		for (int n = 0; n < STEPS; n++) for (int kind = 0; kind < KINDS; kind++) for (int l = 0; l < 2; l++) {
			double keep = 1.02 - n * 0.095;   // 걸을수록 군데군데 빠짐
			for (int y = 0; y < CELL; y++) {
				if (SOLE[y].length == 0) continue;
				for (int x = SOLE[y][0]; x <= SOLE[y][1]; x++) {
					double a = Gore.noise(x * 0.55 + kind * 31, y * 0.55 + n * 17, 61 + l), b = Gore.noise(x * 1.7, y * 1.7 + kind * 13, 62);
					if (a * 0.7 + b * 0.3 > keep) continue;
					boolean groove = y % 2 == 1 && x > SOLE[y][0] && x < SOLE[y][1];   // 신발 바닥 홈은 옅게
					int alpha = (int) ((245 - n * 24) * (groove ? 0.72 : 1) * (0.8 + 0.2 * b));
					int red = (int) (0x70 + 0x34 * b), px = l == 1 ? CELL - 1 - x : x;
					im.setPixel(n * CELL + px, (kind * 2 + l) * CELL + y, alpha << 24 | red << 16 | 0x0508 + (int) (4 * b) * 0x100);
				}
			}
		}
		tex.upload();
		Identifier id = Identifier.fromNamespaceAndPath("jurumarble_ui", "footprints");
		Minecraft.getInstance().getTextureManager().register(id, tex);
		return type = RenderTypes.entityTranslucent(id);
	}

	private static void submit(LevelRenderContext ctx) {
		ClientLevel w = Minecraft.getInstance().level;
		if (ALL.isEmpty() || w == null) return;
		Vec3 cam = ctx.levelState().cameraRenderState.pos;
		ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(), type(), (pose, vc) -> {
			long now = System.currentTimeMillis();
			for (int i = 0; i < ALL.size(); i++) {
				Print p = ALL.get(i);
				if (cam.distanceToSqr(p.x, p.y, p.z) < 48 * 48) draw(p, i, w, cam, now, pose, vc);
			}
		});
	}

	private static void draw(Print p, int i, ClientLevel w, Vec3 cam, long now, PoseStack.Pose pose, VertexConsumer vc) {
		double dry = Math.min(1, Math.max(0, (now - p.born - 8000) / 60000.0)), r = Math.toRadians(p.yaw), s = Math.sin(r) * HALF, c = Math.cos(r) * HALF;   // 얇아서 웅덩이보다 빨리 마름
		int tint = 0xFF000000 | (int) (255 - 105 * dry) << 16 | (int) (255 - 70 * dry) << 8 | (int) (255 - 90 * dry);
		int light = LightCoordsUtil.getLightCoords(w, BlockPos.containing(p.x, p.y + 0.1, p.z));
		float u = (float) (p.cell % 8) * CELL / SIZE, v = (float) (p.cell / 8) * CELL / SIZE, d = (float) CELL / SIZE;
		for (int n = 0; n < 4; n++) {
			int k = 3 - n, a = k == 1 || k == 2 ? 1 : 0, b = k >> 1, right = a * 2 - 1, back = b * 2 - 1;
			double x = p.x - c * right + s * back, z = p.z - s * right - c * back;
			vc.addVertex(pose, (float) (x - cam.x), (float) (p.y + 0.0062 + i % 8 * 0.0003 - cam.y), (float) (z - cam.z)).setColor(tint).setUv(u + a * d, v + b * d)
					.setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
		}
	}

	private Footprints() {}
}
