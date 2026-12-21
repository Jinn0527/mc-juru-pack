package kr.jurumarble.ui.mafia;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 시체와 피 그리기. 계산은 Gore (모두 같은 씨앗이라 모든 화면에서 같은 자리).
 * 서버: {"op":"corpse","id","u":스킨 주인,"x","y","z","yaw","part":"HEAD","h":[찔린 점, 몸 기준 칸],"d":[칼 방향],"seed","age":지난 ms}
 *       {"op":"corpse_clear"} = 몸만 치움 (핏자국은 남음. 예전 서버용), "all":true = 피까지 전부
 */
public final class CorpseFx {
	private static final int TW = 1024, TH = 512, COLS = TW / Gore.RES, SOLID = 480, MEAT = 481, JAG = 482, STAIN = 483;

	static final class Corpse {
		final String id;
		final PlayerSkin skin;
		final Vec3 pos;
		final long born;
		final Gore g;
		final Map<Long, double[][]> blocks = new HashMap<>();
		final DynamicTexture tex;
		final Identifier texId;
		final RenderType blood;
		final Pallor pale;
		boolean gone;
		int drawn = -1, faces;
		long drawnAt, checked;

		Corpse(JsonObject o, PlayerSkin skin) {
			this.id = o.get("id").getAsString();
			this.skin = skin;
			pos = new Vec3(o.get("x").getAsDouble(), o.get("y").getAsDouble(), o.get("z").getAsDouble());
			born = System.currentTimeMillis() - (o.has("age") ? o.get("age").getAsLong() : 0);
			double[] hit = vec(o, "h"), dir = vec(o, "d");
			long seed = o.get("seed").getAsLong();
			double yaw = o.get("yaw").getAsDouble();
			Gore.Part part = Gore.Part.valueOf(o.get("part").getAsString());
			g = new Gore(this::solid, seed, pos.x, pos.y, pos.z, yaw, part, hit, dir, skin.model() == PlayerModelType.SLIM);
			texId = Identifier.fromNamespaceAndPath("jurumarble_ui", "blood/" + id.toLowerCase(java.util.Locale.ROOT));
			tex = new DynamicTexture("jurumarble blood " + id, TW, TH, true);
			Minecraft.getInstance().getTextureManager().register(texId, tex);
			blood = RenderTypes.entityTranslucent(texId);
			pale = new Pallor(skin.body().texturePath(), id);
			fixed();
		}

		private static double[] vec(JsonObject o, String k) {
			var a = o.getAsJsonArray(k);
			return new double[]{a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble()};
		}

		double[][] solid(int x, int y, int z) {
			return blocks.computeIfAbsent(BlockPos.asLong(x, y, z), k -> {
				ClientLevel w = Minecraft.getInstance().level;
				BlockPos p = new BlockPos(x, y, z);
				List<AABB> l = w == null ? List.of() : w.getBlockState(p).getCollisionShape(w, p).toAabbs();
				double[][] r = new double[l.size()][];
				for (int i = 0; i < r.length; i++) {
					AABB b = l.get(i);
					r[i] = new double[]{x + b.minX, y + b.minY, z + b.minZ, x + b.maxX, y + b.maxY, z + b.maxZ};
				}
				return r;
			});
		}

		/** 늘 쓰는 그림: 피 한 점, 잘린 면, 잘린 자리 둘레, 찔린 자국 */
		private void fixed() {
			NativeImage im = tex.getPixels();
			int r = Gore.RES;
			for (int y = 0; y < r; y++) for (int x = 0; x < r; x++) {
				double n = Gore.noise(x * 0.5, y * 0.5, 21), dx = x - 15.5, dy = y - 15.5, d = Math.sqrt(dx * dx + dy * dy);
				put(im, SOLID, x, y, 0xFF7E0609);
				double sq = Math.max(Math.abs(dx), Math.abs(dy));
				int c = sq > 13.5 ? 0xFF3C0406 : d > 7.5 ? mix(0xFF8C1216, 0xFFC2353A, n) : d > 3.5 ? mix(0xFFD9CBA8, 0xFFF0E6CC, n) : mix(0xFF8E3A33, 0xFFB45548, n);
				put(im, MEAT, x, y, c);
				double edge = 8 + 20 * Gore.noise(x / 32.0 * 6, 0.5, 33);   // 위에서 아래로 흘러내린 톱니
				put(im, JAG, x, y, y < edge ? (int) (235 - 70 * (y / edge)) << 24 | mix(0x6E0508, 0x920A0E, n) : 0);
				double e = 8 + 7 * Gore.noise(Math.atan2(dy, dx) * 1.6 + 9, 0.5, 44);
				put(im, STAIN, x, y, Math.abs(dy + dx * 0.25) < 1.7 && Math.abs(dx) < 7 ? 0xFF1E0102 : d < e ? 0xE0000000 | mix(0x780508, 0x9C0C10, n) : 0);
			}
		}

		private static void put(NativeImage im, int slot, int x, int y, int argb) { im.setPixel(slot % COLS * Gore.RES + x, slot / COLS * Gore.RES + y, argb); }

		private static int mix(int a, int b, double t) {
			int o = 0;
			for (int s = 0; s < 32; s += 8) { int x = a >>> s & 255, y = b >>> s & 255; o |= (int) (x + (y - x) * t) << s; }
			return o;
		}

		/** 젖은 정도 → 그림. 두꺼울수록 짙고, 한쪽 가장자리는 빛을 받아 밝음 */
		void paint() {
			NativeImage im = tex.getPixels();
			int r = Gore.RES;
			for (Gore.Face f : g.faces) for (int j = 0; j < r; j++) for (int i = 0; i < r; i++) {
				int w = f.wet[j * r + i] & 255;
				if (w == 0) continue;
				double k = w / 255.0, n = Gore.noise((f.a * r + i) * 0.2, (f.b * r + j) * 0.2, 2);
				int c = mix(0xA80C10, 0x5C0306, Math.min(1, k * 0.8 + n * 0.25)), alpha = (int) (150 + 100 * k);
				int bi = i - 1, bj = f.axis == 1 ? j - 1 : j + 1, si = i + 1, sj = f.axis == 1 ? j + 1 : j - 1;
				if (bi >= 0 && bj >= 0 && bj < r && (f.wet[bj * r + i] == 0 || f.wet[j * r + bi] == 0)) c = mix(c, 0xE23A3C, 0.45 * k);
				else if (si < r && sj >= 0 && sj < r && (f.wet[sj * r + i] == 0 || f.wet[j * r + si] == 0)) c = mix(c, 0x2A0103, 0.5);
				put(im, f.slot, i, j, alpha << 24 | c);
			}
			tex.upload();
		}

		Vec3 center() {
			double[] c = g.pieces.getFirst().center();
			return new Vec3(c[0], c[1], c[2]);
		}

		void close() {
			Minecraft.getInstance().getTextureManager().release(texId);
			pale.close();
		}
	}

	/** 이만큼 지나면 몸도 피도 식음: 김이 안 나고, 밟아도 발자국이 안 남음 */
	static final long COLD = 36_000;
	static final List<Corpse> ALL = new ArrayList<>();

	public static void init() {
		LevelRenderEvents.COLLECT_SUBMITS.register(CorpseFx::submit);
		ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> mc.execute(() -> clear(true)));
	}

	public static void add(JsonObject o) {
		UUID u = UUID.fromString(o.get("u").getAsString());
		String id = o.get("id").getAsString();
		ALL.removeIf(c -> { if (c.id.equals(id)) c.close(); return c.id.equals(id); });
		ALL.add(new Corpse(o, MafiaHud.skin(u)));
	}

	public static void clear(boolean all) {
		if (all) {
			ALL.forEach(Corpse::close);
			ALL.clear();
			Footprints.clear();
		} else for (Corpse c : ALL) c.gone = true;
	}

	/** 신고할 수 있는 가까운 시체: 4칸 안 + 그쪽을 보고 있음 */
	static Corpse near(Vec3 eye, Vec3 look) {
		Corpse best = null;
		double d = 4.2;
		for (Corpse c : ALL) {
			if (c.gone || c.g.t < 0.8) continue;
			for (Gore.Piece p : c.g.pieces) {
				double[] a = p.center();
				Vec3 to = new Vec3(a[0] - eye.x, a[1] - eye.y, a[2] - eye.z);
				double n = to.length();
				if (n < d && to.dot(look) / Math.max(0.01, n) > 0.72) { d = n; best = c; }
			}
		}
		return best;
	}

	// ───────────── 그리기 ─────────────

	/** 실루엣으로 보일 먼 시체 (Torch 가 그림) */
	static void far(Vec3 cam, List<double[]> l, int max) {
		for (Corpse c : ALL) {
			float k = Torch.away(c.pos);
			if (c.gone || k <= 0 || k >= 1 || l.size() >= max) continue;
			double x = 0, z = 0;
			for (Gore.Piece p : c.g.pieces) { double[] a = p.center(); x += a[0]; z += a[2]; }
			int n = Math.max(1, c.g.pieces.size());
			l.add(new double[]{x / n - cam.x, c.pos.y - cam.y, z / n - cam.z, k, 1.25, c.g.t < 1.5 ? 2 : 0.8});
		}
	}

	private static void submit(LevelRenderContext ctx) {
		if (ALL.isEmpty()) return;
		Minecraft mc = Minecraft.getInstance();
		ClientLevel w = mc.level;
		if (w == null) return;
		Vec3 cam = ctx.levelState().cameraRenderState.pos;
		long now = System.currentTimeMillis();
		for (Corpse c : ALL) {
			if (c.pos.distanceToSqr(cam) > 110 * 110) continue;
			run(c, w, now);
			if (c.g.t == 0) continue;
			if (c.g.changed != c.drawn && (now - c.drawnAt > 60 || c.drawn < 0)) {
				c.drawn = c.g.changed;
				c.drawnAt = now;
				c.paint();
			}
			if (now - c.checked > 500) {   // 문이 열려서 사라진 벽의 핏자국은 숨김
				c.checked = now;
				for (Gore.Face f : c.g.faces) f.hidden = w.getBlockState(cell(f, -0.02)).getCollisionShape(w, cell(f, -0.02)).isEmpty();
			}
			if (Torch.away(c.pos) >= 1) continue;
			ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(), c.blood, (pose, vc) -> stains(c, w, cam, pose, vc, now));
			if (c.gone) continue;
			ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(), RenderTypes.entityTranslucent(c.pale.at((now - c.born) / 1000.0)), (pose, vc) -> {
				for (Gore.Piece p : c.g.pieces) skin(new Box(p, cam, light(w, p.center())), pose, vc);
			});
			ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(), c.blood, (pose, vc) -> {
				for (Gore.Piece p : c.g.pieces) cuts(c, new Box(p, cam, light(w, p.center())), pose, vc);
				drops(c, w, cam, pose, vc);
			});
		}
	}

	/** 지금 시각까지 계산 (멀리 있다가 늦게 온 사람은 밀린 만큼 빨리 감기) */
	private static void run(Corpse c, ClientLevel w, long now) {
		if (c.g.over()) return;
		if (c.g.t == 0) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++)   // 둘레 땅을 다 받은 뒤에 시작해야 모두 같은 결과
			if (!w.getChunkSource().hasChunk(((int) Math.floor(c.pos.x) >> 4) + x, ((int) Math.floor(c.pos.z) >> 4) + z)) return;
		double want = (now - c.born) / 1000.0;
		long until = System.nanoTime() + 5_000_000;
		while (c.g.t < want && System.nanoTime() < until && !c.g.over()) c.g.step();
	}

	private static BlockPos cell(Gore.Face f, double off) {
		double p = f.plane + f.sign * off;
		return f.axis == 0 ? BlockPos.containing(p, f.b, f.a) : f.axis == 1 ? BlockPos.containing(f.a, p, f.b) : BlockPos.containing(f.a, f.b, p);
	}

	private static int light(ClientLevel w, double[] p) { return LightCoordsUtil.getLightCoords(w, BlockPos.containing(p[0], p[1] + 0.2, p[2])); }

	/** 벽·바닥 핏자국. 시간이 지나면 검붉게 마름 */
	private static void stains(Corpse c, ClientLevel w, Vec3 cam, PoseStack.Pose pose, VertexConsumer vc, long now) {
		double dry = Math.min(1, Math.max(0, (now - c.born - 15000) / 150000.0));
		int tint = (int) (255 * (1 - Torch.away(c.pos))) << 24 | (int) (255 - 105 * dry) << 16 | (int) (255 - 70 * dry) << 8 | (int) (255 - 90 * dry);
		for (Gore.Face f : c.g.faces) {
			if (f.hidden) continue;
			int l = LightCoordsUtil.getLightCoords(w, cell(f, 0.05));
			double p = f.plane + f.sign * (0.004 + f.slot % 3 * 0.0006);
			float u0 = (float) (f.slot % COLS * Gore.RES) / TW, v0 = (float) (f.slot / COLS * Gore.RES) / TH, du = (float) Gore.RES / TW, dv = (float) Gore.RES / TH;
			for (int n = 0; n < 4; n++) {
				int k = (f.axis != 2) == (f.sign > 0) ? 3 - n : n, i = k == 1 || k == 2 ? 1 : 0, j = k >> 1;   // 늘 바깥이 앞면
				double a = f.a + i, b = f.b + j, x = f.axis == 0 ? p : a, y = f.axis == 1 ? p : b, z = f.axis == 0 ? a : f.axis == 1 ? b : p;
				vc.addVertex(pose, (float) (x - cam.x), (float) (y - cam.y), (float) (z - cam.z)).setColor(tint).setUv(u0 + i * du, v0 + j * dv)
						.setOverlay(OverlayTexture.NO_OVERLAY).setLight(l).setNormal(pose, f.axis == 0 ? f.sign : 0, f.axis == 1 ? f.sign : 0, f.axis == 2 ? f.sign : 0);
			}
		}
	}

	private static void drops(Corpse c, ClientLevel w, Vec3 cam, PoseStack.Pose pose, VertexConsumer vc) {
		int l = LightCoordsUtil.getLightCoords(w, BlockPos.containing(c.pos.x, c.pos.y + 1, c.pos.z));
		float u = (SOLID % COLS + 0.5f) / COLS, v = (SOLID / COLS + 0.5f) * Gore.RES / TH;
		for (Gore.Drop d : c.g.drops) {
			double sp = Math.sqrt(d.vx * d.vx + d.vy * d.vy + d.vz * d.vz);
			if (sp < 1e-4) continue;
			Vec3 at = new Vec3(d.x - cam.x, d.y - cam.y, d.z - cam.z), f = new Vec3(d.vx / sp, d.vy / sp, d.vz / sp), s = f.cross(at);
			if (s.lengthSqr() < 1e-8) continue;
			s = s.normalize().scale(d.r * 0.8);                       // 나는 쪽으로 길쭉한 조각, 늘 카메라를 봄
			Vec3 e = f.scale(d.r + sp * 0.007);
			for (int k = 0; k < 4; k++) {
				double a = k == 0 || k == 3 ? -1 : 1, b = k < 2 ? -1 : 1;
				vc.addVertex(pose, (float) (at.x + s.x * a + e.x * b), (float) (at.y + s.y * a + e.y * b), (float) (at.z + s.z * a + e.z * b)).setColor(0xFFFFFFFF).setUv(u, v)
						.setOverlay(OverlayTexture.NO_OVERLAY).setLight(l).setNormal(pose, 0, 1, 0);
			}
		}
	}

	// ───────────── 김 ─────────────

	/** 막 죽은 몸에서 피어오르는 김 덩이 {x, y, z, 크기, 짙기, 무늬}. COLD 가 지나면 다 식어서 안 남. 그리기는 Torch */
	static List<double[]> steam(Vec3 cam, long now, int max) {
		if (ALL.isEmpty()) return List.of();
		List<double[]> l = new ArrayList<>();
		for (Corpse c : ALL) {
			double age = (now - c.born) / 1000.0, warm = Math.min(1, (age - 1.5) / 2) * Math.max(0, Math.min(1, (COLD / 1000.0 - age) / 26)) * (1 - Torch.away(c.pos));
			if (warm <= 0 || c.pos.distanceToSqr(cam) > 40 * 40) continue;
			for (int i = 0; i < 12 && l.size() < max; i++) {
				double f = age * 0.24 + i * 0.618, life = f - Math.floor(f);
				int n = (int) Math.floor(f);
				double[] p = c.g.pieces.get(i % c.g.pieces.size()).center();
				double a = Gore.noise(n * 3.7, i, 5) * 6.3 + life * 1.4, r = 0.08 + 0.16 * life;
				l.add(new double[]{p[0] + Math.cos(a) * r, p[1] + 0.12 + life * 1.05, p[2] + Math.sin(a) * r, 0.11 + 0.20 * life, 0.62 * warm * Math.sin(Math.PI * life), i * 7.3 + n * 3.1});
			}
		}
		return l;
	}

	/** 조각 하나의 자리와 방향 */
	private static final class Box {
		final Gore.Piece p;
		final int light;
		final double[] c, x, y, z = new double[3];

		Box(Gore.Piece p, Vec3 cam, int light) {
			this.p = p;
			this.light = light;
			c = p.center();
			c[0] -= cam.x; c[1] -= cam.y; c[2] -= cam.z;
			y = p.axis(1);
			x = p.axis(0);
			double d = x[0] * y[0] + x[1] * y[1] + x[2] * y[2], n = 0;
			for (int i = 0; i < 3; i++) { x[i] -= y[i] * d; n += x[i] * x[i]; }
			n = Math.sqrt(n);
			for (int i = 0; i < 3; i++) x[i] /= n;
			z[0] = x[1] * y[2] - x[2] * y[1]; z[1] = x[2] * y[0] - x[0] * y[2]; z[2] = x[0] * y[1] - x[1] * y[0];
		}

		/** 몸 기준 점 네 개(칸)로 사각형. uv = {u0, v0, u1, v1} 을 0~1 로 */
		void quad(PoseStack.Pose pose, VertexConsumer vc, double[][] q, float u0, float v0, float u1, float v1, double nx, double ny, double nz) {
			float[] n = new float[3];
			for (int i = 0; i < 3; i++) n[i] = (float) (x[i] * nx + y[i] * ny + z[i] * nz);
			double[] e = {q[1][0] - q[0][0], q[1][1] - q[0][1], q[1][2] - q[0][2]}, f = {q[2][0] - q[1][0], q[2][1] - q[1][1], q[2][2] - q[1][2]};
			boolean back = (e[1] * f[2] - e[2] * f[1]) * nx + (e[2] * f[0] - e[0] * f[2]) * ny + (e[0] * f[1] - e[1] * f[0]) * nz < 0;   // 늘 바깥이 앞면
			for (int m = 0; m < 4; m++) {
				int k = back ? 3 - m : m;
				double a = (q[k][0] - (p.lo[0] + p.hi[0]) / 2) * Gore.PX, b = (q[k][1] - (p.lo[1] + p.hi[1]) / 2) * Gore.PX, d = (q[k][2] - (p.lo[2] + p.hi[2]) / 2) * Gore.PX;
				vc.addVertex(pose, (float) (c[0] + x[0] * a + y[0] * b + z[0] * d), (float) (c[1] + x[1] * a + y[1] * b + z[1] * d), (float) (c[2] + x[2] * a + y[2] * b + z[2] * d))
						.setColor(0xFFFFFFFF).setUv(k == 0 || k == 3 ? u0 : u1, k < 2 ? v0 : v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, n[0], n[1], n[2]);
			}
		}

		/** 옆면 하나: side 0 앞, 1 왼쪽, 2 뒤, 3 오른쪽. 위 두 점부터, 스킨 그림이 이어지는 순서 */
		double[][] side(int side, double y0, double y1, double e) {
			double x0 = p.lo[0] - e, x1 = p.hi[0] + e, z0 = p.lo[2] - e, z1 = p.hi[2] + e;
			double ax = side == 0 || side == 3 ? x0 : x1, az = side == 0 || side == 1 ? z1 : z0, bx = side == 0 || side == 1 ? x1 : x0, bz = side == 0 || side == 3 ? z1 : z0;
			return new double[][]{{ax, y1, az}, {bx, y1, bz}, {bx, y0, bz}, {ax, y0, az}};
		}

		double[][] flat(double h, double x0, double z0, double x1, double z1) { return new double[][]{{x0, h, z0}, {x1, h, z0}, {x1, h, z1}, {x0, h, z1}}; }
	}

	private static final double[][] NORMAL = {{0, 0, 1}, {1, 0, 0}, {0, 0, -1}, {-1, 0, 0}};

	private static void skin(Box b, PoseStack.Pose pose, VertexConsumer vc) {
		Gore.Piece p = b.p;
		for (int layer = 0; layer < 2; layer++) {
			int u = layer == 0 ? p.u : p.ou, v = layer == 0 ? p.v : p.ov;
			double e = layer == 0 ? 0 : p.part == Gore.Part.HEAD ? 0.5 : 0.25, top = p.full0 + p.h;
			float v0 = (float) (v + p.d + top - p.hi[1]) / 64, v1 = (float) (v + p.d + top - p.lo[1]) / 64;
			int[] from = {u + p.d, u + p.d + p.w, u + p.d * 2 + p.w, u}, len = {p.w, p.d, p.w, p.d};
			for (int s = 0; s < 4; s++)
				b.quad(pose, vc, b.side(s, p.lo[1] - (p.cutBottom ? 0 : e), p.hi[1] + (p.cutTop ? 0 : e), e), from[s] / 64f, v0, (from[s] + len[s]) / 64f, v1, NORMAL[s][0], NORMAL[s][1], NORMAL[s][2]);
			boolean limb = p.part != Gore.Part.HEAD && p.part != Gore.Part.BODY;
			if (!(limb && p.cutTop)) b.quad(pose, vc, b.flat(p.hi[1] + e, p.lo[0] - e, p.lo[2] - e, p.hi[0] + e, p.hi[2] + e), (u + p.d) / 64f, v / 64f, (u + p.d + p.w) / 64f, (v + p.d) / 64f, 0, 1, 0);
			if (!(limb && p.cutBottom)) b.quad(pose, vc, b.flat(p.lo[1] - e, p.lo[0] - e, p.lo[2] - e, p.hi[0] + e, p.hi[2] + e), (u + p.d + p.w) / 64f, v / 64f, (u + p.d + p.w * 2) / 64f, (v + p.d) / 64f, 0, -1, 0);
		}
	}

	private static float[] slot(int s) {
		float u = (float) (s % COLS) / COLS, v = (float) (s / COLS * Gore.RES) / TH;
		return new float[]{u, v, u + 1f / COLS, v + (float) Gore.RES / TH};
	}

	/** 잘린 면의 살과 뼈, 둘레에 흘러내린 피, 찔린 자국 */
	private static void cuts(Corpse c, Box b, PoseStack.Pose pose, VertexConsumer vc) {
		Gore.Piece p = b.p;
		float[] m = slot(MEAT), j = slot(JAG), s = slot(STAIN);
		for (int up = 0; up < 2; up++) {
			if (up == 1 ? !p.cutTop : !p.cutBottom) continue;
			boolean limb = p.part != Gore.Part.HEAD && p.part != Gore.Part.BODY;
			double h = up == 1 ? p.hi[1] : p.lo[1], o = up == 1 ? 1 : -1, e = limb ? 0.3 : p.part == Gore.Part.HEAD ? 0.56 : 0.3;
			double out = limb ? 0.02 : e + 0.02;
			double hx = limb ? (p.hi[0] - p.lo[0]) / 2 : 2, cx = (p.lo[0] + p.hi[0]) / 2;
			if (!limb) b.quad(pose, vc, b.flat(h + o * (e - 0.01), p.lo[0], p.lo[2], p.hi[0], p.hi[2]), s[0] + 0.004f, s[1] + 0.008f, s[0] + 0.012f, s[3] - 0.008f, 0, o, 0);
			b.quad(pose, vc, b.flat(h + o * out, cx - hx, -2, cx + hx, 2), m[0], m[1], m[2], m[3], 0, o, 0);
			for (int k = 0; k < 4; k++) {
				double len = limb ? Math.min(4, p.hi[1] - p.lo[1]) : 4.5;
				double[][] q = up == 1 ? b.side(k, h - len, h, e) : b.side(k, h, h + len, e);
				b.quad(pose, vc, q, j[0], up == 1 ? j[1] : j[3], j[2], up == 1 ? j[3] : j[1], NORMAL[k][0], NORMAL[k][1], NORMAL[k][2]);
			}
		}
		if (p.part != Gore.Part.BODY || c.g.wound == null) return;
		double[] w = c.g.wound;
		int k = 0;
		double best = 99;
		double[] gap = {p.hi[2] - w[2], p.hi[0] - w[0], w[2] - p.lo[2], w[0] - p.lo[0]};
		for (int i = 0; i < 4; i++) if (Math.abs(gap[i]) < best) { best = Math.abs(gap[i]); k = i; }
		double y = Math.max(p.lo[1] + 2.5, Math.min(p.hi[1] - 2.5, w[1])), r = 2.5;
		double[][] q = b.side(k, y - r, y + r, 0.32);
		double at = k % 2 == 0 ? Math.max(p.lo[0] + r, Math.min(p.hi[0] - r, w[0])) : 0, rr = k % 2 == 0 ? r : 2;
		for (double[] v : q) {
			int a = k % 2 == 0 ? 0 : 2;
			v[a] = at + Math.signum(v[a]) * rr;
		}
		b.quad(pose, vc, q, s[0], s[1], s[2], s[3], NORMAL[k][0], NORMAL[k][1], NORMAL[k][2]);
	}

	private CorpseFx() {}
}
