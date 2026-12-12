package kr.jurumarble.ui;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * 몸을 감싸는 기운 (냉기·벚꽃·불꽃·번개·어둠·영혼·황금·무지개). 빛을 더해 그림 (충전된 크리퍼 빛과 같은 방식: 검정 = 안 보임, 무늬는 밝기, 색은 정점 색).
 * 1) 몸 둘레에서 머리 위까지 타오르는 불길 (윤곽 쪽이 진하고 몸 앞은 옅어서 얼굴을 안 가림)  2) 작은 빛 조각 (불씨·눈·꽃잎·번개)
 * 서버 메시지: {"op":"aura","players":{"uuid":"aura_flame", ...}} (목록 전체를 다시 보냄). 무늬: tools/cosmetics/make_aura_tex.py
 */
final class Aura {
	private static final int BRIGHT = 0xF000F0, FRAMES = 16;
	private static final RenderType HALO = RenderTypes.energySwirl(Identifier.fromNamespaceAndPath("jurumarble", "textures/aura/halo.png"), 0, 0);
	private static final RenderType FLAME = RenderTypes.energySwirl(Identifier.fromNamespaceAndPath("jurumarble", "textures/aura/flame.png"), 0, 0);
	private static final RenderType BITS = RenderTypes.energySwirl(Identifier.fromNamespaceAndPath("jurumarble", "textures/wing/white.png"), 0, 0);
	static final Map<UUID, String> WHO = new HashMap<>();

	/** 안쪽 빛, 바깥 불길, 조각 색 */
	private record Look(int in, int out, int bit, float rise) {}
	private static final Map<String, Look> LOOKS = Map.of(
			"aura_flame", new Look(0xFFB030, 0xFF4A10, 0xFFC040, 1.6f),
			"aura_frost", new Look(0x9CD8FF, 0x2E7CE8, 0xFFFFFF, -0.5f),
			"aura_spark", new Look(0xFFE860, 0xC89010, 0xFFFFC0, 1.0f),
			"aura_dark", new Look(0xA040F0, 0x4A0C90, 0xD090FF, 0.8f),
			"aura_soul", new Look(0x70F0F0, 0x1090B0, 0xC0FFFF, 0.7f),
			"aura_gold", new Look(0xFFD850, 0xD08C10, 0xFFF4B0, 0.9f),
			"aura_rainbow", new Look(0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0.9f),
			"aura_cherry", new Look(0xFFA8CC, 0xE0508C, 0xFFC0DC, 0.35f));

	static boolean has(String key) { return key != null && LOOKS.containsKey(key); }

	static void set(JsonObject players) {
		WHO.clear();
		for (Map.Entry<String, JsonElement> e : players.entrySet()) {
			try { WHO.put(UUID.fromString(e.getKey()), e.getValue().getAsString()); } catch (Exception ignored) { }
		}
	}

	/** pose = 플레이어 모델 좌표 (root 전). t = 틱, seed = 사람마다 다르게 */
	static void submit(PoseStack pose, SubmitNodeCollector out, PlayerModel m, String key, float t, int seed, boolean preview) {
		Look lk = LOOKS.get(key);
		if (lk == null) return;
		boolean rainbow = key.equals("aura_rainbow");
		float pulse = 0.85f + 0.15f * (float) Math.sin(t * 0.25f + seed);
		int frame = (int) Math.floor(t * 0.5f + seed) & (FRAMES - 1);

		pose.pushPose();
		m.root().translateAndRotate(pose);
		// 1) 몸 뒤 후광 + 몸 둘레 불길 (늘 카메라를 보는 판, 윤곽·뒤쪽은 진하고 몸 앞은 옅게)
		final int f2 = frame;
		if (!preview) out.submitCustomGeometry(pose, HALO, (p, vc) -> {   // 창 미리보기에선 밝은 판 위라 회색 테두리로 보여서 뺌
			Eye e = eye(p, preview, 0, 0.5f, 0);
			float s0 = 0.06f * (float) Math.sin(t * 0.2f);
			sprite(p, vc, e, -e.vx * 0.45f, 1.6f, -e.vz * 0.45f, 1.75f + s0, 2.9f + s0, scale(rainbow ? hsv(t * 0.01f) : lk.out, 0.3f * pulse), 0, 1);
		});
		out.submitCustomGeometry(pose, FLAME, (p, vc) -> {
			Eye e = eye(p, preview, 0, 0.5f, 0);
			for (int layer = 0; layer < 2; layer++) {
				int n = layer == 0 ? 12 : 9;
				float r = layer == 0 ? 0.5f : 0.36f, h = layer == 0 ? 2.75f : 2.35f, w = layer == 0 ? 0.62f : 0.55f;
				for (int i = 0; i < n; i++) {
					double a = (i + layer * 0.5) * Math.PI * 2 / n + t * 0.01;
					float cx = (float) Math.cos(a), cz = (float) Math.sin(a);
					float side = Math.abs(cx * e.vz - cz * e.vx), back = Math.max(0, -(cx * e.vx + cz * e.vz));
					float k = Math.min(1, 0.03f + 0.97f * side * side + back) * (layer == 0 ? 0.5f : 0.42f) * pulse;
					int c = rainbow ? hsv(t * 0.012f + i / (float) n) : layer == 0 ? lk.out : lk.in;
					int fi = (f2 + i * 5 + layer * 3) & (FRAMES - 1);
					float hh = h * (0.85f + 0.15f * (float) Math.sin(t * 0.15f + i * 2.1f));
					sprite(p, vc, e, cx * r, 1.55f, cz * r, w, hh, scale(c, k), fi / (float) FRAMES, (fi + 1) / (float) FRAMES);
				}
			}
		});
		// 2) 빛 조각
		out.submitCustomGeometry(pose, BITS, (p, vc) -> bits(p, vc, key, lk, t, seed));
		pose.popPose();
	}

	// ------------------------------------------------------------ 모양

	/** 부위 상자 b(모델 픽셀)를 g 픽셀 부풀린 껍질. 면마다 무늬 한 장 */
	private static void cube(PoseStack.Pose p, VertexConsumer vc, float[] b, float g, int c, int frame) {
		float x0 = (b[0] - g) / 16, y0 = (b[1] - g) / 16, z0 = (b[2] - g) / 16, x1 = (b[3] + g) / 16, y1 = (b[4] + g) / 16, z1 = (b[5] + g) / 16;
		float v0 = frame / (float) FRAMES, v1 = (frame + 1) / (float) FRAMES;
		quad(p, vc, c, v0, v1, x0, y1, z0, x1, y1, z0, x1, y0, z0, x0, y0, z0);   // 앞(-z)
		quad(p, vc, c, v0, v1, x1, y1, z1, x0, y1, z1, x0, y0, z1, x1, y0, z1);   // 뒤
		quad(p, vc, c, v0, v1, x0, y1, z1, x0, y1, z0, x0, y0, z0, x0, y0, z1);   // 옆
		quad(p, vc, c, v0, v1, x1, y1, z0, x1, y1, z1, x1, y0, z1, x1, y0, z0);
		quad(p, vc, c, v0, v1, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);   // 위(모델은 아래가 +y)
		quad(p, vc, c, v0, v1, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0);
	}

	/** 아래(y 큰 쪽) 두 점은 v1, 위 두 점은 v0 */
	private static void quad(PoseStack.Pose p, VertexConsumer vc, int c, float v0, float v1,
							 float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz) {
		vtx(p, vc, ax, ay, az, 0, v1, c);
		vtx(p, vc, bx, by, bz, 1, v1, c);
		vtx(p, vc, cx, cy, cz, 1, v0, c);
		vtx(p, vc, dx, dy, dz, 0, v0, c);
	}

	private static void vtx(PoseStack.Pose p, VertexConsumer vc, float x, float y, float z, float u, float v, int c) {
		vc.addVertex(p, x, y, z).setColor(c).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(BRIGHT).setNormal(p, 0, 1, 0);
	}

	/** 보는 눈의 방향 (모델 좌표, 수평만): 점에서 눈 쪽으로 (vx, vz) */
	private record Eye(float vx, float vz) {}

	/** 월드에서는 pose 결과가 카메라 기준 위치라 눈 = 변환 후 원점. 창 미리보기는 화면 정면(+z)에서 봄 */
	private static Eye eye(PoseStack.Pose p, boolean gui, float x, float y, float z) {
		org.joml.Matrix4f inv = new org.joml.Matrix4f(p.pose()).invert();
		org.joml.Vector3f v;
		if (gui) v = inv.transformDirection(0, 0, 1, new org.joml.Vector3f());
		else v = inv.transformPosition(0, 0, 0, new org.joml.Vector3f()).sub(x, y, z);
		float l = (float) Math.sqrt(v.x * v.x + v.z * v.z);
		return l < 1e-5f ? new Eye(0, -1) : new Eye(v.x / l, v.z / l);
	}

	/** 바닥 가운데 (x, bottom, z) 에 선, 눈을 보는 세로 판 (모델 y 는 아래가 +) */
	private static void sprite(PoseStack.Pose p, VertexConsumer vc, Eye e, float x, float bottom, float z, float w, float h, int c, float v0, float v1) {
		float rx = -e.vz * w / 2, rz = e.vx * w / 2, top = bottom - h;
		vc.addVertex(p, x - rx, bottom, z - rz).setColor(c).setUv(0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(BRIGHT).setNormal(p, 0, 1, 0);
		vc.addVertex(p, x + rx, bottom, z + rz).setColor(c).setUv(1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(BRIGHT).setNormal(p, 0, 1, 0);
		vc.addVertex(p, x + rx, top, z + rz).setColor(c).setUv(1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(BRIGHT).setNormal(p, 0, 1, 0);
		vc.addVertex(p, x - rx, top, z - rz).setColor(c).setUv(0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(BRIGHT).setNormal(p, 0, 1, 0);
	}

	/** 작은 빛 조각: 불씨(위로), 눈(아래로), 꽃잎(몸 둘레를 돎), 번개(삐뚤빼뚤 줄) */
	private static void bits(PoseStack.Pose p, VertexConsumer vc, String key, Look lk, float t, int seed) {
		boolean petals = key.equals("aura_cherry"), rainbow = key.equals("aura_rainbow");
		int n = key.equals("aura_flame") ? 14 : 10;
		for (int i = 0; i < n; i++) {
			float speed = Math.abs(lk.rise) * 0.012f + 0.004f;
			float life = t * speed + i / (float) n;
			int gen = (int) Math.floor(life);
			float u = life - gen;
			Random r = new Random(seed * 131L + gen * 977L + i * 31L);
			double a = r.nextDouble() * Math.PI * 2 + (petals ? t * 0.06 + u * 3 : 0);
			float rad = 0.32f + r.nextFloat() * 0.35f;
			float h = lk.rise >= 0 ? 1.45f - u * 2.6f : -1.0f + u * 2.5f;   // 모델 y: 1.5 = 발, -0.5 = 머리 꼭대기
			float x = (float) Math.cos(a) * rad + 0.05f * (float) Math.sin(t * 0.3f + i), z = (float) Math.sin(a) * rad;
			float fade = (float) Math.sin(u * Math.PI);
			int c = scale(rainbow ? hsv(t * 0.02f + i * 0.1f) : i % 3 == 0 ? lk.in : lk.bit, fade);
			float s = (petals ? 1.3f : 0.9f + r.nextFloat() * 0.7f) / 16f;
			box(p, vc, x, h, z, s, petals ? s * 0.35f : s, s, c);
		}
		if (key.equals("aura_spark") && ((int) (t / 3) + seed) % 3 == 0) {   // 지지직 번개 한 줄
			Random r = new Random(seed * 7L + (int) (t / 3));
			double a = r.nextDouble() * Math.PI * 2;
			float x = (float) Math.cos(a) * 0.48f, z = (float) Math.sin(a) * 0.48f, y = 1.4f;
			for (int k = 0; k < 9; k++) {
				float nx = x + (r.nextFloat() - 0.5f) * 0.22f, nz = z + (r.nextFloat() - 0.5f) * 0.22f, ny = y - 0.27f;
				line(p, vc, x, y, z, nx, ny, nz, 0.03f, 0xFF000000 | (k % 3 == 0 ? 0xFFFFFF : lk.in));
				x = nx; y = ny; z = nz;
			}
		}
	}

	private static void box(PoseStack.Pose p, VertexConsumer vc, float x, float y, float z, float sx, float sy, float sz, int c) {
		cube(p, vc, new float[]{(x - sx / 2) * 16, (y - sy / 2) * 16, (z - sz / 2) * 16, (x + sx / 2) * 16, (y + sy / 2) * 16, (z + sz / 2) * 16}, 0, c, 0);
	}

	/** 두 점을 잇는 굵기 w 의 각진 막대 */
	private static void line(PoseStack.Pose p, VertexConsumer vc, float x0, float y0, float z0, float x1, float y1, float z1, float w, int c) {
		int steps = 3;
		for (int k = 0; k <= steps; k++) {
			float f = k / (float) steps;
			box(p, vc, x0 + (x1 - x0) * f, y0 + (y1 - y0) * f, z0 + (z1 - z0) * f, w, 0.1f, w, c);
		}
	}

	/** 색 rgb 를 k (0~1) 만큼 어둡게 = 빛을 더해 그려서 그만큼 옅게 */
	private static int scale(int rgb, float k) {
		k = Math.max(0, Math.min(1, k));
		return 0xFF000000 | (int) (((rgb >> 16) & 255) * k) << 16 | (int) (((rgb >> 8) & 255) * k) << 8 | (int) ((rgb & 255) * k);
	}

	private static int hsv(float h) { return java.awt.Color.HSBtoRGB(h - (float) Math.floor(h), 0.75f, 1f) & 0xFFFFFF; }

	private Aura() { }
}
