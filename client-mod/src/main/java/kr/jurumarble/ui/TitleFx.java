package kr.jurumarble.ui;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.serialization.JsonOps;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * 머리 위 칭호 + 신화 칭호 연출을 모드가 직접 그림 (서버 엔티티는 늦게 따라와서).
 * 몸이 안 그려지는 1인칭에선 내 칭호도 안 보임. 웅크리면(이름표처럼) 숨김.
 * 서버 메시지: {"op":"title","players":{"uuid":{"t":<칭호 컴포넌트 JSON>,"fx":"jumong"|"creator"|"chicken"|"star"|""}, ...}} (목록 전체)
 */
public final class TitleFx {
	private static final int BRIGHT = 0xF000F0;
	private static final float TEXT_SCALE = 0.025f * 0.85f;   // 서버 TextDisplay 0.85배와 같게
	private static final double TITLE_Y = 0.62;               // 칭호 글자 바닥 = 키 + 0.62

	private record Entry(Component text, String fx) {}
	private static volatile Map<UUID, Entry> WHO = Map.of();

	static void set(JsonObject players) {
		Map<UUID, Entry> m = new HashMap<>();
		Minecraft mc = Minecraft.getInstance();
		for (Map.Entry<String, JsonElement> e : players.entrySet()) {
			try {
				JsonObject v = e.getValue().getAsJsonObject();
				var ops = mc.level != null ? mc.level.registryAccess().createSerializationContext(JsonOps.INSTANCE) : JsonOps.INSTANCE;
				Component c = ComponentSerialization.CODEC.parse(ops, v.get("t")).getOrThrow();
				m.put(UUID.fromString(e.getKey()), new Entry(c, v.has("fx") ? v.get("fx").getAsString() : ""));
			} catch (Exception ignored) { }
		}
		WHO = m;
	}

	/** EntityRenderer.submit 끝에서 (pose = 엔티티 발 위치, 월드 축) */
	public static void submit(EntityRenderState s, PoseStack pose, SubmitNodeCollector out, CameraRenderState cam) {
		if (WHO.isEmpty() || !(s instanceof AvatarRenderState st)) return;
		if (st.isInvisible || st.isSpectator || st.isDiscrete) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || !(mc.level.getEntity(st.id) instanceof Player p)) return;
		Entry en = WHO.get(p.getUUID());
		if (en == null || kr.jurumarble.ui.mafia.MafiaHud.on) return;   // 마피아 중엔 칭호로 벽 너머가 보이지 않게
		Font font = mc.font;
		float bottom = (float) (st.boundingBoxHeight + TITLE_Y);
		float halfW = font.width(en.text) * TEXT_SCALE / 2;
		float midY = bottom + 4.5f * TEXT_SCALE;

		// 칭호 글자 (늘 카메라를 봄)
		pose.pushPose();
		pose.translate(0, bottom, 0);
		pose.rotate(cam.orientation);
		pose.scale(TEXT_SCALE, -TEXT_SCALE, TEXT_SCALE);
		out.submitText(pose, -font.width(en.text) / 2f, -9, en.text.getVisualOrderText(), true, Font.DisplayMode.NORMAL, st.lightCoords, 0xFFFFFFFF, 0, 0);
		pose.popPose();

		float t = st.ageInTicks;
		int seed = p.getUUID().hashCode();
		switch (en.fx) {
			case "jumong" -> arrow(pose, out, cam, t, seed, midY, halfW);
			case "creator" -> blocks(pose, out, t, seed, bottom);
			case "chicken" -> egg(pose, out, cam, t, seed, bottom, halfW);
			case "star" -> star(pose, out, cam, ((mc.level.getGameTime() % 24000) + t - (float) Math.floor(t)) / 20f % 6f, bottom + 9 * TEXT_SCALE, halfW);
			default -> { }
		}
	}

	// ───────────── 주몽: 화살이 옆에서 날아와 칭호 글자에 꽂힘 ─────────────

	private static final RenderType ARROW = RenderTypes.entityCutout(Identifier.withDefaultNamespace("textures/item/arrow.png"), true);
	private static final int CYCLE = 50;

	private static void arrow(PoseStack pose, SubmitNodeCollector out, CameraRenderState cam, float t, int seed, float midY, float halfW) {
		int n = (int) Math.floor(t / CYCLE);
		float f = t - n * CYCLE;
		if (f > 38) return;
		Random r = new Random(seed * 31L + n);
		float side = r.nextBoolean() ? 1 : -1;
		// 화면 기준 오른쪽·위 (누가 봐도 칭호 옆에서 날아와 박힘)
		Vector3f right = cam.orientation.transform(new Vector3f(1, 0, 0)), up = cam.orientation.transform(new Vector3f(0, 1, 0));
		float size = 0.38f;
		float len = size * 1.25f;                  // 그림 대각선 중 화살 몸 길이쯤
		float tipStuck = halfW - 0.06f;            // 촉이 글자 안쪽으로 살짝
		// 촉 위치 (칭호 가운데 기준, side 쪽 거리) 와 높이
		float dist, lift, wob = 0, scale = 1;
		if (f < 4) {                               // 휙 날아옴 (빨라졌다가 꽂힘)
			float k = f / 4f;
			k = k * k;
			dist = 2.4f + (tipStuck - 2.4f) * k;
			lift = 0.35f * (1 - k);
		} else {
			dist = tipStuck; lift = 0;
			if (f < 9) wob = (float) Math.sin((f - 4) * 3.2f) * 0.2f * (9 - f) / 5f;   // 부르르
			if (f > 32) scale = Math.max(0, 1 - (f - 32) / 6f);                      // 사라짐
		}
		// 날아가는 방향 d = -side·right (살짝 아래로), 촉 = 가운데 + side·dist·right
		float dx = -side, dy = -0.12f + wob;       // (right, up) 평면 성분
		float dl = (float) Math.sqrt(dx * dx + dy * dy);
		dx /= dl; dy /= dl;
		float tipR = side * dist, tipU = lift;
		float cR = tipR - dx * len / 2 * scale, cU = tipU - dy * len / 2 * scale;
		Vector3f c = new Vector3f(right).mul(cR).add(new Vector3f(up).mul(cU)).add(0, midY, 0);
		Vector3f dir = new Vector3f(right).mul(dx).add(new Vector3f(up).mul(dy));
		Vector3f nrm = new Vector3f(dir).cross(right.cross(up, new Vector3f())).normalize();   // 판 안에서 화살에 수직
		float h = size * scale;
		Vector3f face = right.cross(up, new Vector3f()).normalize();   // 카메라 쪽 (빛을 정면으로 받게)
		out.submitCustomGeometry(pose, ARROW, (p, vc) -> {
			// 그림 (u,v): 촉은 오른쪽 위 → 화면 좌표 (u-0.5, 0.5-v) 를 -45° 돌리면 촉 = +dir
			float[][] uv = {{0, 1}, {1, 1}, {1, 0}, {0, 0}};
			for (float[] q : uv) {
				float x = q[0] - 0.5f, y = 0.5f - q[1];
				float a = (x + y) * 0.7071f, b = (y - x) * 0.7071f;
				Vector3f v = new Vector3f(c).add(new Vector3f(dir).mul(a * h * 1.414f)).add(new Vector3f(nrm).mul(b * h * 1.414f));
				vc.addVertex(p, v.x, v.y, v.z).setColor(0xFFFFFFFF).setUv(q[0], q[1]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(BRIGHT).setNormal(p, face.x, face.y, face.z);
			}
		});
	}

	// ───────────── 만계지왕: 달걀이 글자 위를 굴러가다 톡 깨지고, 왕관 쓴 병아리가 폴짝 뛰고 사라짐 ─────────────

	private static RenderType titleTex(String n) { return RenderTypes.entityCutout(Identifier.fromNamespaceAndPath("jurumarble", "textures/title/" + n + ".png"), true); }
	private static final RenderType EGG = titleTex("egg"), EGG_CRACK = titleTex("egg_crack"), CHICK = titleTex("chick"),
			SHELL_TOP = titleTex("shell_top"), SHELL_BOTTOM = titleTex("shell_bottom");
	private static final int CYCLE_E = 100;

	private static void egg(PoseStack pose, SubmitNodeCollector out, CameraRenderState cam, float t, int seed, float bottom, float halfW) {
		float lt = t + Math.floorMod(seed, CYCLE_E);
		int n = (int) Math.floor(lt / CYCLE_E);
		float f = lt - n * CYCLE_E;
		float dir = (n & 1) == 0 ? 1 : -1;             // 번갈아 왼쪽·오른쪽으로 굴러감
		float size = 0.21f, half = size / 2;
		float ground = bottom + 9.5f * TEXT_SCALE;     // 글자 윗변
		float endX = dir * (halfW - 0.08f), y = ground + half;
		if (f < 42) {                                  // 또르르 (점점 느려짐)
			float k = f / 42f;
			k = 1 - (1 - k) * (1 - k);
			float x = -endX + 2 * endX * k;
			float grow = Math.min(1, f / 5f);
			sprite(pose, out, cam, EGG, x, y + (float) Math.abs(Math.sin(x / half)) * 0.012f, size * grow, (endX - x) / half);
		} else if (f < 56) {                           // 흔들흔들 → 금
			float k = (f - 42) / 14f;
			sprite(pose, out, cam, k > 0.5f ? EGG_CRACK : EGG, endX, y, size, (float) Math.sin(f * 1.5f) * 0.28f * k);
		} else {                                       // 껍질이 튀고 병아리가 폴짝 두 번
			float g = f - 56;
			if (g < 14) {
				float fall = 0.05f * g - 0.0052f * g * g, s = size * Math.min(1, (14 - g) / 5f);
				sprite(pose, out, cam, SHELL_TOP, endX + dir * 0.022f * g, y + fall, s, -dir * g * 0.28f);
				sprite(pose, out, cam, SHELL_BOTTOM, endX - dir * 0.008f * g, y - 0.0009f * g * g, s, dir * g * 0.1f);
			}
			float hop = g < 12 ? hop(g / 12f) * 0.26f : g > 17 && g < 27 ? hop((g - 17) / 10f) * 0.15f : 0;
			float x = endX - dir * 0.12f * Math.min(1, g / 27f);
			float s = 0.25f * Math.min(1, 0.4f + g / 6f) * Math.max(0, Math.min(1, (42 - g) / 5f));
			if (s > 0.005f) sprite(pose, out, cam, CHICK, x, ground + s / 2 + hop, s, (float) Math.sin(g * 0.55f) * (hop > 0 ? 0.16f : 0.05f));
		}
	}

	private static float hop(float k) { return 4 * k * (1 - k); }

	/** 카메라를 보는 그림 한 장. (x = 화면 오른쪽, y = 발에서 높이), rot = 반시계 라디안 */
	private static void sprite(PoseStack pose, SubmitNodeCollector out, CameraRenderState cam, RenderType rt, float x, float y, float size, float rot) {
		Vector3f right = cam.orientation.transform(new Vector3f(1, 0, 0)), up = cam.orientation.transform(new Vector3f(0, 1, 0));
		Vector3f face = right.cross(up, new Vector3f()).normalize();
		Vector3f c = new Vector3f(right).mul(x).add(new Vector3f(face).mul(0.02f)).add(0, y, 0);
		float cs = (float) Math.cos(rot) * size, sn = (float) Math.sin(rot) * size;
		out.submitCustomGeometry(pose, rt, (p, vc) -> {
			float[][] uv = {{0, 1}, {1, 1}, {1, 0}, {0, 0}};
			for (float[] q : uv) {
				float a = q[0] - 0.5f, b = 0.5f - q[1];
				Vector3f v = new Vector3f(c).add(new Vector3f(right).mul(a * cs - b * sn)).add(new Vector3f(up).mul(a * sn + b * cs));
				vc.addVertex(p, v.x, v.y, v.z).setColor(0xFFFFFFFF).setUv(q[0], q[1]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(BRIGHT).setNormal(p, face.x, face.y, face.z);
			}
		});
	}

	// ───────────── 별빛: 별똥별이 글자에 부딪히고, 글자에서 별 다섯 개가 떠올라 별자리가 됐다가 다시 내려앉음 (6초) ─────────────

	private static RenderType skyTex(String n) { return RenderTypes.entityTranslucent(Identifier.fromNamespaceAndPath("jurumarble", "textures/title/" + n + ".png")); }
	private static final RenderType STAR = skyTex("star"), STAR_S = skyTex("star_small"), METEOR = skyTex("meteor"), DOT = skyTex("dot");
	private static final float DOTS = TEXT_SCALE / 2;                  // 연출의 한 점 = 글꼴 점의 반
	private static final float[][] SKY = {{-15, -45}, {15, -47}, {0, -29}, {-16, -12}, {16, -13}};   // 글자 가운데·윗변 기준, y 아래로 +
	private static final int[][] LINKS = {{0, 1}, {1, 2}, {2, 3}, {3, 4}, {4, 2}, {2, 0}};

	private static final float[] DROP_TIMES = {2.8f, 3.5f, 4.2f};
	private static final float[][] STAR_UV = {{0, 1}, {1, 1}, {1, 0}, {0, 0}};

	private static float ease(float k) { k = Math.max(0, Math.min(1, k)); return k * k * (3 - 2 * k); }

	private static void star(PoseStack pose, SubmitNodeCollector out, CameraRenderState cam, float s, float top, float halfW) {
		// 카메라 축은 이 칭호를 그리는 모든 별과 선에서 같다.
		Vector3f right = cam.orientation.transform(new Vector3f(1, 0, 0)), viewUp = cam.orientation.transform(new Vector3f(0, 1, 0));
		Vector3f face = right.cross(viewUp, new Vector3f()).normalize();
		float w = halfW / DOTS;
		if (s < 0.45f) {                                               // 별똥별: 왼쪽 위에서 글자 왼쪽 끝으로
			float k = (float) Math.pow(s / 0.45f, 1.3), ax = -w - 46, ay = -68, bx = -w + 2, by = 4;
			float ang = (float) Math.atan2(ay - by, bx - ax), x = ax + (bx - ax) * k, y = ay + (by - ay) * k;
			float len = 34, cx = x - (float) Math.cos(ang) * len / 2, cy = y + (float) Math.sin(ang) * len / 2;
			quad(pose, out, right, viewUp, face, METEOR, cx, cy, len, 5, ang, 0xFFFFFFFF, top, 0.02f);
			quad(pose, out, right, viewUp, face, STAR, x, y, 9, 9, 0, 0xFFFFFFFF, top, 0.03f);
		}
		float fade = 1 - ease((s - 4.8f) / 0.6f);
		for (int n = 0; n < LINKS.length; n++) {
			float k = Math.min(1, (s - 1.5f - n * 0.16f) / 0.2f);
			if (k <= 0 || fade <= 0) continue;
			float[] a = SKY[LINKS[n][0]], b = SKY[LINKS[n][1]];
			float ex = a[0] + (b[0] - a[0]) * k, ey = a[1] + (b[1] - a[1]) * k;
			float len = (float) Math.hypot(ex - a[0], ey - a[1]), ang = (float) Math.atan2(a[1] - ey, ex - a[0]);
			int al = (int) (230 * fade) << 24;
			quad(pose, out, right, viewUp, face, DOT, (a[0] + ex) / 2, (a[1] + ey) / 2 + 1, len, 1, ang, al | 0x101234, top, 0.01f);
			quad(pose, out, right, viewUp, face, DOT, (a[0] + ex) / 2, (a[1] + ey) / 2, len, 1, ang, al | 0xB0C4FF, top, 0.015f);
		}
		for (float s0 : DROP_TIMES) {               // 목에서 떨어지는 한 알
			float k = (s - s0) / 0.55f;
			if (k > 0 && k < 1) quad(pose, out, right, viewUp, face, DOT, SKY[2][0], SKY[2][1] + 3 + k * k * 13, 1.5f, 2, 0, 0xFFFFD678, top, 0.02f);
		}
		for (int n = 0; n < SKY.length; n++) {
			float up = ease((s - 0.6f - n * 0.14f) / 0.6f), down = ease((s - 5.0f - n * 0.06f) / 0.55f), k = up * (1 - down);
			if (up <= 0 || down >= 1) continue;
			float fx = -w + 2 * w * (n + 0.5f) / SKY.length, x = fx + (SKY[n][0] - fx) * k;
			float y = 6 + (SKY[n][1] - 6) * k - (float) Math.sin(Math.PI * k) * 4;
			boolean big = k > 0.98f;
			float size = big ? 9 * (1 + 0.14f * (float) Math.sin(s * Math.PI * 4 / 3 + n * 1.7f)) : 5;
			quad(pose, out, right, viewUp, face, big ? STAR : STAR_S, x, y, size, size, 0, 0xFFFFFFFF, top, 0.03f);
		}
	}

	/** 카메라를 보는 색칠한 네모. x·y·w·h 는 연출 점 단위(y 아래로 +, 칭호 윗변 기준), rot 반시계 라디안, z = 카메라 쪽으로 당기는 거리 */
	private static void quad(PoseStack pose, SubmitNodeCollector out, Vector3f right, Vector3f up, Vector3f face,
			RenderType rt, float x, float y, float w, float h, float rot, int color, float top, float z) {
		// 글자 판과 같은 평면: 칭호 윗변에서 화면 위쪽으로
		Vector3f c = new Vector3f(right).mul(x * DOTS).add(new Vector3f(up).mul(9 * TEXT_SCALE - y * DOTS)).add(new Vector3f(face).mul(z)).add(0, top - 9 * TEXT_SCALE, 0);
		float cs = (float) Math.cos(rot) * DOTS, sn = (float) Math.sin(rot) * DOTS;
		out.submitCustomGeometry(pose, rt, (p, vc) -> {
			for (float[] q : STAR_UV) {
				float a = (q[0] - 0.5f) * w, b = (0.5f - q[1]) * h;
				float r = a * cs - b * sn, u = a * sn + b * cs;
				float vx = c.x + right.x * r + up.x * u;
				float vy = c.y + right.y * r + up.y * u;
				float vz = c.z + right.z * r + up.z * u;
				vc.addVertex(p, vx, vy, vz).setColor(color).setUv(q[0], q[1]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(BRIGHT).setNormal(p, face.x, face.y, face.z);
			}
		});
	}

	// ───────────── 창조주: 칭호 둘레 네 군데에 작은 블록이 톡톡 쌓였다 사라짐 ─────────────

	private static final String[] BLOCK_TEX = {"gold_block", "diamond_block", "emerald_block", "amethyst_block", "quartz_block_side", "lapis_block", "redstone_block"};
	private static final RenderType[] BLOCK_RT = new RenderType[BLOCK_TEX.length];
	static {
		for (int i = 0; i < BLOCK_TEX.length; i++)
			BLOCK_RT[i] = RenderTypes.entityCutoutCull(Identifier.withDefaultNamespace("textures/block/" + BLOCK_TEX[i] + ".png"));
	}
	private static final int PILLARS = 4, STACK = 4, EVERY = 24, CYCLE_B = EVERY * (STACK + 1);
	private static final float CUBE = 0.1f, RING = 0.5f;

	private static void blocks(PoseStack pose, SubmitNodeCollector out, float t, int seed, float bottom) {
		for (int j = 0; j < PILLARS; j++) {
			float lt = t + j * 6 + 1000;
			int n = (int) Math.floor(lt / CYCLE_B);
			float f = lt - n * CYCLE_B;
			double ang = t * 0.03 + j * Math.PI * 2 / PILLARS;
			float px = (float) Math.cos(ang) * RING, pz = (float) Math.sin(ang) * RING;
			float shrink = f >= STACK * EVERY ? Math.max(0, 1 - (f - STACK * EVERY) / 8f) : 1;
			if (shrink <= 0) continue;
			for (int i = 0; i < STACK; i++) {
				float born = i * EVERY;
				if (f < born) break;
				float drop = Math.min(1, (f - born) / 5f);
				float lift = 0.35f * (1 - drop * drop);
				Random r = new Random(seed * 17L + n * 131L + j * 7L + i);
				int tex = r.nextInt(BLOCK_RT.length);
				float s = CUBE * shrink;
				float cy = bottom - 0.06f + i * CUBE + CUBE / 2 + lift;
				float fx = px, fz = pz;
				out.submitCustomGeometry(pose, BLOCK_RT[tex], (p, vc) -> cube(p, vc, fx, cy, fz, s / 2));
			}
		}
	}

	/** 가운데 (x,y,z), 반 크기 h 정육면체 (면마다 그림 한 장) */
	private static void cube(PoseStack.Pose p, VertexConsumer vc, float x, float y, float z, float h) {
		float x0 = x - h, x1 = x + h, y0 = y - h, y1 = y + h, z0 = z - h, z1 = z + h;
		face(p, vc, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0, 0, 1);    // 남
		face(p, vc, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0, 0, -1);   // 북
		face(p, vc, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 1, 0, 0);    // 동
		face(p, vc, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, -1, 0, 0);   // 서
		face(p, vc, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0, 1, 0);    // 위
		face(p, vc, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, 0, -1, 0);   // 아래
	}

	/** 반시계(바깥에서 볼 때) 네 점: 왼아래, 오른아래, 오른위, 왼위 */
	private static void face(PoseStack.Pose p, VertexConsumer vc, float ax, float ay, float az, float bx, float by, float bz,
							 float cx, float cy, float cz, float dx, float dy, float dz, float nx, float ny, float nz) {
		vc.addVertex(p, ax, ay, az).setColor(0xFFFFFFFF).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(BRIGHT).setNormal(p, nx, ny, nz);
		vc.addVertex(p, bx, by, bz).setColor(0xFFFFFFFF).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(BRIGHT).setNormal(p, nx, ny, nz);
		vc.addVertex(p, cx, cy, cz).setColor(0xFFFFFFFF).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(BRIGHT).setNormal(p, nx, ny, nz);
		vc.addVertex(p, dx, dy, dz).setColor(0xFFFFFFFF).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(BRIGHT).setNormal(p, nx, ny, nz);
	}

	private TitleFx() { }
}
