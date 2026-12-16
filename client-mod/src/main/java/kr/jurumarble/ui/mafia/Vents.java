package kr.jurumarble.ui.mafia;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 환풍구: 우주선 모드(juru-luna)가 바닥에 그리는 뚜껑(판 하나 + 살 여섯)을 넘겨받아 그대로 그리다가, 누가 타면 그 뚜껑이 들렸다 닫힘.
 * 우주선 모드는 고치지 않음: 켜질 때 그쪽 목록에서 뚜껑 조각만 빼 옴. 모양이 바뀌어 못 찾으면 예전처럼 우주선 모드가 그림 (안 열릴 뿐).
 * 서버: {"op":"vent","x","z":가운데,"u":탄 사람,"k":"in|out|move"}. 소리는 탄 사람만 들음.
 */
public final class Vents {
	private Vents() {}

	private record Piece(AABB box, int color, int light, Identifier skin) {}
	private static final class Lid {
		final Piece plate;
		final List<Piece> all = new ArrayList<>();
		long at;
		Lid(Piece p) { plate = p; all.add(p); }
	}

	private static final List<Lid> LIDS = new ArrayList<>();
	private static final Identifier STEEL = Identifier.withDefaultNamespace("textures/block/gray_concrete.png");
	private static final int LENGTH = 760;
	private static Method active;
	private static Field offset;

	static void init() {
		ClientLifecycleEvents.CLIENT_STARTED.register(mc -> {
			try { take(); } catch (Throwable t) {
				LIDS.clear();
				org.slf4j.LoggerFactory.getLogger("jurumarble_ui").warn("환풍구 뚜껑을 못 찾음 → 안 열림", t);
			}
		});
		LevelRenderEvents.COLLECT_SUBMITS.register(Vents::submit);
	}

	/** 우주선 모드의 조각 목록에서 뚜껑을 찾아 옮겨 옴 */
	@SuppressWarnings("unchecked")
	private static void take() throws Exception {
		Class<?> hull = Class.forName("kr.jurumarble.luna.Hull");
		active = hull.getMethod("active", Level.class);
		offset = hull.getField("offset");
		List<Object> parts = (List<Object>) get(hull, "parts", null);
		Map<Object, Piece> thin = new java.util.IdentityHashMap<>();
		for (Object p : parts) {
			AABB b = (AABB) get(p.getClass(), "bounds", p);
			double h = b.maxY - b.minY;
			if (b.minY < 63.99 || b.maxY > 64.1 || h > 0.07) continue;
			List<?> faces = (List<?>) get(p.getClass(), "faces", p);
			int color = 0, light = 0;
			for (Object f : faces) if (((Vec3) get(f.getClass(), "normal", f)).y > 0.9) {
				color = (int) get(f.getClass(), "color", f);
				light = (int) get(f.getClass(), "light", f);
			}
			if (color != 0) thin.put(p, new Piece(b, color, light, (Identifier) get(p.getClass(), "skin", p)));
		}
		List<Lid> found = new ArrayList<>();
		for (Piece p : thin.values()) {
			double w = p.box.maxX - p.box.minX, d = p.box.maxZ - p.box.minZ;
			if (Math.abs(p.box.maxY - p.box.minY - 0.024) < 0.002 && w > 1.2 && w < 2.5 && Math.abs(w / d - 1.39) < 0.06) found.add(new Lid(p));
		}
		List<Object> gone = new ArrayList<>();
		for (Lid l : found) {
			AABB in = l.plate.box.inflate(0.01, 0.1, 0.01);
			List<Object> mine = new ArrayList<>();
			thin.forEach((o, p) -> {
				if (p == l.plate) mine.add(o);
				else if (p.box.minX > in.minX && p.box.maxX < in.maxX && p.box.minZ > in.minZ && p.box.maxZ < in.maxZ && Math.abs(p.box.maxY - p.box.minY - 0.06) < 0.002) { l.all.add(p); mine.add(o); }
			});
			if (l.all.size() != 7) continue;   // 살이 여섯이 아니면 환풍구가 아님
			gone.addAll(mine);
			LIDS.add(l);
		}
		java.util.Set<Object> out = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
		out.addAll(gone);
		parts.removeIf(out::contains);
		org.slf4j.LoggerFactory.getLogger("jurumarble_ui").info("환풍구 뚜껑 {}곳", LIDS.size());
	}

	private static Object get(Class<?> c, String name, Object from) throws Exception {
		Field f = c.getDeclaredField(name);
		f.setAccessible(true);
		return f.get(from);
	}

	public static void set(JsonObject o) {
		Minecraft mc = Minecraft.getInstance();
		String k = o.get("k").getAsString();
		if (mc.player != null && mc.player.getUUID().toString().equals(o.get("u").getAsString())) ShipSound.clip("vent_" + k);
		if (k.equals("move") || offset == null) return;
		Vec3 s = shift();
		double x = o.get("x").getAsDouble() - s.x, z = o.get("z").getAsDouble() - s.z;
		for (Lid l : LIDS) if (l.plate.box.getCenter().distanceToSqr(x, l.plate.box.minY, z) < 1) l.at = System.currentTimeMillis();
	}

	private static Vec3 shift() { try { return (Vec3) offset.get(null); } catch (ReflectiveOperationException e) { return Vec3.ZERO; } }

	/** 뚜껑이 들린 각도: 확 튀어 올랐다가 쾅 닫히고 조금 튐 */
	static double angle(long ms) {
		double t = ms / 1000.0;
		if (t < 0 || t >= LENGTH / 1000.0) return 0;
		if (t < 0.13) { double k = 1 - t / 0.13; return 80 * (1 - k * k); }
		if (t < 0.42) return 74 + 6 * Math.cos((t - 0.13) * 26) * Math.exp(-(t - 0.13) * 7);
		if (t < 0.55) { double k = (t - 0.42) / 0.13; return 74 * (1 - k * k); }
		double k = (t - 0.55) / 0.21;
		return 7 * Math.abs(Math.sin(k * Math.PI * 2)) * (1 - k);
	}

	private static void submit(LevelRenderContext ctx) {
		ClientLevel w = Minecraft.getInstance().level;
		if (LIDS.isEmpty() || w == null) return;
		try { if (!(boolean) active.invoke(null, w)) return; } catch (ReflectiveOperationException e) { return; }
		Vec3 s = shift(), eye = ctx.levelState().cameraRenderState.pos.subtract(s);
		long now = System.currentTimeMillis();
		Map<Identifier, List<Runnable2>> draw = new HashMap<>();
		for (Lid l : LIDS) {
			Vec3 c = l.plate.box.getCenter();
			if (c.distanceToSqr(eye) > 58 * 58) continue;
			double deg = now - l.at < LENGTH && Torch.away(c.add(s)) < 1 ? angle(now - l.at) : 0, a = Math.toRadians(deg);
			for (Piece p : l.all) {
				draw.computeIfAbsent(p.skin, k -> new ArrayList<>()).add((pose, vc) -> box(p, p.box, l.plate.box, a, eye, pose, vc));
				if (deg > 0 && p != l.plate) {   // 밑면에도 살이 보이게
					AABB b = new AABB(p.box.minX, l.plate.box.minY - 0.03, p.box.minZ, p.box.maxX, l.plate.box.minY, p.box.maxZ);
					draw.computeIfAbsent(p.skin, k -> new ArrayList<>()).add((pose, vc) -> box(p, b, l.plate.box, a, eye, pose, vc));
				}
			}
			if (deg > 0.5) draw.computeIfAbsent(STEEL, k -> new ArrayList<>()).add((pose, vc) -> shaft(l.plate, eye, pose, vc));
		}
		draw.forEach((skin, list) -> ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(), RenderTypes.entityCutoutCull(skin), (pose, vc) -> { for (Runnable2 r : list) r.run(pose, vc); }));
	}

	private interface Runnable2 { void run(PoseStack.Pose pose, VertexConsumer vc); }

	private static final int[][] SIDE = {{2, 3, 7, 6}, {0, 4, 5, 1}, {0, 1, 3, 2}, {4, 6, 7, 5}, {0, 2, 6, 4}, {1, 5, 7, 3}};   // 위 아래 북 남 서 동 (비트: x=1 y=2 z=4)

	/** 상자 하나를 판의 북쪽 변을 축으로 돌려서. 면의 앞뒤는 법선을 보고 맞춤 */
	private static void box(Piece p, AABB b, AABB plate, double a, Vec3 eye, PoseStack.Pose pose, VertexConsumer vc) {
		double cos = Math.cos(a), sin = Math.sin(a), hy = plate.minY, hz = plate.minZ;
		for (int i = 0; i < 6; i++) {
			Vec3[] q = new Vec3[4];
			float[] uv = new float[8];
			for (int k = 0; k < 4; k++) {
				int n = SIDE[i][k];
				double x = (n & 1) == 0 ? b.minX : b.maxX, y = (n & 2) == 0 ? b.minY : b.maxY, z = (n & 4) == 0 ? b.minZ : b.maxZ;
				uv[k * 2] = (float) (i >= 4 ? z : x);
				uv[k * 2 + 1] = (float) (i < 2 ? z : -y);
				q[k] = new Vec3(x, hy + (y - hy) * cos + (z - hz) * sin, hz + (z - hz) * cos - (y - hy) * sin);
			}
			double ny = i == 0 ? 1 : i == 1 ? -1 : 0, nz = i == 2 ? -1 : i == 3 ? 1 : 0, nx = i == 4 ? -1 : i == 5 ? 1 : 0;
			Vec3 n = new Vec3(nx, ny * cos + nz * sin, nz * cos - ny * sin);
			double shade = n.y < -0.6 ? 0.62 : n.y > 0.6 ? 1 : i >= 4 ? 0.81 : 0.9;
			quad(q, uv, n, shade(p.color, shade), p.light, eye, pose, vc);
		}
	}

	private static int shade(int c, double k) { return 0xFF000000 | (int) ((c >> 16 & 255) * k) << 16 | (int) ((c >> 8 & 255) * k) << 8 | (int) ((c & 255) * k); }

	private static void quad(Vec3[] q, float[] uv, Vec3 n, int color, int light, Vec3 eye, PoseStack.Pose pose, VertexConsumer vc) {
		if (n.dot(eye.subtract(q[0])) < 0) return;
		boolean flip = q[2].subtract(q[0]).cross(q[3].subtract(q[1])).dot(n) < 0;
		for (int k = 0; k < 4; k++) {
			int i = flip ? 3 - k : k;
			vc.addVertex(pose, (float) (q[i].x - eye.x), (float) (q[i].y - eye.y), (float) (q[i].z - eye.z)).setColor(color).setUv(uv[i * 2], uv[i * 2 + 1])
					.setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, (float) n.x, (float) n.y, (float) n.z);
		}
	}

	/** 뚜껑 밑 통로: 바닥이 막혀 있으니, 눈에서 본 깊은 구덩이를 바닥 면 위에 그려서 파인 것처럼 보이게 */
	private static void shaft(Piece plate, Vec3 eye, PoseStack.Pose pose, VertexConsumer vc) {
		double y = plate.box.minY + 0.003, up = eye.y - y;
		if (up < 0.05) return;
		double x0 = plate.box.minX + 0.06, x1 = plate.box.maxX - 0.06, z0 = plate.box.minZ + 0.06, z1 = plate.box.maxZ - 0.06;
		double[][] top = {{x0, z0}, {x1, z0}, {x1, z1}, {x0, z1}};
		flat(List.of(new double[]{x0 - 0.05, z0 - 0.05}, new double[]{x1 + 0.05, z0 - 0.05}, new double[]{x1 + 0.05, z1 + 0.05}, new double[]{x0 - 0.05, z1 + 0.05}), y - 0.002, 0xFF3A424C, plate.light, eye, pose, vc);   // 테두리
		int[] wall = {0xFF222830, 0xFF181C22, 0xFF222830, 0xFF181C22};
		double[][] from = top;
		for (int ring = 1; ring <= 3; ring++) {   // 깊을수록 어두움
			double t = up / (up + 0.45 * ring);
			double[][] to = new double[4][];
			for (int i = 0; i < 4; i++) to[i] = new double[]{eye.x + (top[i][0] - eye.x) * t, eye.z + (top[i][1] - eye.z) * t};
			for (int i = 0; i < 4; i++) {
				int j = (i + 1) % 4;
				List<double[]> l = clip(List.of(from[i], from[j], to[j], to[i]), x0, x1, z0, z1);
				flat(l, y, shade(wall[i], 1.15 - 0.33 * ring), plate.light, eye, pose, vc);
			}
			from = to;
		}
		flat(clip(List.of(from), x0, x1, z0, z1), y, 0xFF020304, plate.light, eye, pose, vc);
	}

	private static List<double[]> clip(List<double[]> p, double x0, double x1, double z0, double z1) {
		double[][] e = {{0, 1, x0}, {0, -1, -x1}, {1, 1, z0}, {1, -1, -z1}};
		for (double[] c : e) {
			List<double[]> o = new ArrayList<>();
			for (int i = 0; i < p.size(); i++) {
				double[] a = p.get(i), b = p.get((i + 1) % p.size());
				double da = a[(int) c[0]] * c[1] - c[2], db = b[(int) c[0]] * c[1] - c[2];
				if (da >= 0) o.add(a);
				if (da >= 0 != db >= 0) { double t = da / (da - db); o.add(new double[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t}); }
			}
			p = o;
		}
		return p;
	}

	private static void flat(List<double[]> p, double y, int color, int light, Vec3 eye, PoseStack.Pose pose, VertexConsumer vc) {
		for (int i = 1; i + 1 < p.size(); i += 2) {
			double[][] c = {p.get(0), p.get(i), p.get(i + 1), p.get(Math.min(i + 2, p.size() - 1))};
			Vec3[] q = new Vec3[4];
			float[] uv = new float[8];
			for (int k = 0; k < 4; k++) { q[k] = new Vec3(c[k][0], y, c[k][1]); uv[k * 2] = (float) c[k][0]; uv[k * 2 + 1] = (float) c[k][1]; }
			quad(q, uv, new Vec3(0, 1, 0), color, light, eye, pose, vc);
		}
	}
}
