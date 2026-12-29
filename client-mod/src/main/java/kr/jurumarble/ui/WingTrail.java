package kr.jurumarble.ui;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * 날개 흔적: 날개를 단 사람이 움직이면 지나간 자리에 날개에 어울리는 작은 복셀 조각을 흘린다.
 * 불꽃 = 솟는 불씨 + 바닥에 남는 잔불 / 천사 = 흩날려 떨어지는 깃털 + 금빛 반짝이
 * 악마 = 검붉은 연기 + 날아가는 박쥐 / 나비 = 작은 나비 + 분홍·보라 반짝이
 * 날개(WingMesh)와 같은 1/32 블록 픽셀이라 한 몸처럼 보임. 사라질 때는 흐려지지 않고 작아진다.
 */
final class WingTrail {
	private static final double MOVE = 0.04;   // 한 틱에 이만큼은 움직여야 흘림
	private static final int MAX = 420;        // 한꺼번에 최대 개수
	private static final double FAR = 48;      // 이보다 먼 사람은 안 흘림
	private static final float PX = 1 / 32f;
	private static final int BRIGHT = 0xF000F0;
	private static final RenderType TYPE = RenderTypes.entityCutoutCull(Identifier.fromNamespaceAndPath("jurumarble", "textures/wing/white.png"));
	private static final Random R = new Random();

	private enum Kind { EMBER, FLAME, FEATHER, SPARK, SMOKE, BAT, GLITTER, FLY }

	// ---------------- 픽셀 그림 (위 → 아래) ----------------

	/** 복셀 조각: 정점 xyz (4개씩 사각형, 가운데가 원점) + 색. fold = 접히는 날개폭이 시작되는 x (없으면 무한대) */
	private record Sprite(float[] v, int[] color, float fold) {}

	private static Sprite sprite(Map<Character, Integer> pal, int foldHalf, String... rows) {
		int h = rows.length, w = rows[0].length();
		List<float[]> vs = new ArrayList<>();
		List<Integer> cs = new ArrayList<>();
		for (int y = 0; y < h; y++)
			for (int x = 0; x < w; x++) {
				Integer c = pal.get(rows[y].charAt(x));
				if (c == null) continue;
				float x0 = (x - w / 2f) * PX, x1 = x0 + PX, y1 = (h / 2f - y) * PX, y0 = y1 - PX, z = PX / 2;
				quad(vs, cs, c, 1f, x0, y0, z, x1, y0, z, x1, y1, z, x0, y1, z);
				quad(vs, cs, c, .92f, x1, y0, -z, x0, y0, -z, x0, y1, -z, x1, y1, -z);
				if (!on(pal, rows, x, y - 1)) quad(vs, cs, c, 1f, x0, y1, z, x1, y1, z, x1, y1, -z, x0, y1, -z);
				if (!on(pal, rows, x, y + 1)) quad(vs, cs, c, .7f, x0, y0, -z, x1, y0, -z, x1, y0, z, x0, y0, z);
				if (!on(pal, rows, x + 1, y)) quad(vs, cs, c, .84f, x1, y0, z, x1, y0, -z, x1, y1, -z, x1, y1, z);
				if (!on(pal, rows, x - 1, y)) quad(vs, cs, c, .84f, x0, y0, -z, x0, y0, z, x0, y1, z, x0, y1, -z);
			}
		float[] v = new float[vs.size() * 3];
		int[] color = new int[cs.size()];
		for (int i = 0; i < color.length; i++) {
			System.arraycopy(vs.get(i), 0, v, i * 3, 3);
			color[i] = cs.get(i);
		}
		return new Sprite(v, color, foldHalf < 0 ? Float.MAX_VALUE : (foldHalf + .5f) * PX);
	}

	private static boolean on(Map<Character, Integer> pal, String[] rows, int x, int y) {
		return y >= 0 && y < rows.length && x >= 0 && x < rows[0].length() && pal.containsKey(rows[y].charAt(x));
	}

	private static void quad(List<float[]> vs, List<Integer> cs, int c, float shade, float... p) {
		for (int i = 0; i < 12; i += 3) { vs.add(new float[]{p[i], p[i + 1], p[i + 2]}); cs.add(mul(c, shade)); }
	}

	private static final Sprite CUBE = sprite(Map.of('#', 0xFFFFFF), -1, "#");
	private static final Sprite FEATHER = sprite(Map.of('w', 0xFFFFFF, 's', 0xC2CBE4, 'l', 0xE2E9F8, 'd', 0xB4C2E2), -1,
			"..w..",
			".wwl.",
			".wsl.",
			"wwsl.",
			"wwsll",
			"wwsld",
			"wlsld",
			".lsd.",
			".lsd.",
			"..s..",
			"..s..");
	private static final String[] STAR = {"..o..", "..w..", "owwwo", "..w..", "..o.."};
	private static final Sprite GOLD = sprite(Map.of('o', 0xFFD24A, 'w', 0xFFF8D8), -1, STAR);
	private static final Sprite PINK = sprite(Map.of('o', 0xFF7CC8, 'w', 0xFFF0FB), -1, STAR);
	private static final Sprite LILAC = sprite(Map.of('o', 0xA878F4, 'w', 0xEEE2FF), -1, STAR);
	private static final Sprite BAT = sprite(Map.of('k', 0x1E0810, 'm', 0x5A1022, 'e', 0xFF4040), 1,
			"k...........k",
			"kk..k...k..kk",
			"kmk.kkkkk.kmk",
			"kmmkkekekkmmk",
			".kmmkkkkkmmk.",
			".k.kmkkkmk.k.",
			"....k.k.k....",
			"......k......");
	private static final Sprite FLY_P = fly(0xFF6FBE, 0xFFE08A, 0xB784F0), FLY_V = fly(0xA66CF0, 0xFFD9F2, 0xFF8FD0);
	private static Sprite fly(int a, int dot, int low) {
		return sprite(Map.of('b', 0x3A1A66, 'p', a, 'y', dot, 'l', low, 'k', 0x1B1030), 0,
				"bb.......bb",
				"bppb...bppb",
				"bpypb.bpypb",
				"bpppbkbpppb",
				".bppbkbppb.",
				".bllbkbllb.",
				"bllb.k.bllb",
				".bb.....bb.");
	}
	private static final Map<Character, Integer> FIRE = Map.of('d', 0xA5150D, 'r', 0xE2460E, 'o', 0xFB8A1C, 'y', 0xFFC83E, 'w', 0xFFF5B8);
	private static final Sprite[] FLAME = {
			sprite(FIRE, -1, "...r.", "..rr.", "r.ro.", ".roo.", "rooyr", "royyr", "oywyo", ".oyo."),
			sprite(FIRE, -1, ".r...", ".r...", ".or..", "roo.r", "royor", "ryyor", "oywyo", ".oyo.")};

	private static final int[] HOT = {0xFFF5B8, 0xFFC83E, 0xFB8A1C, 0xE2460E, 0x8A160C, 0x3A1512};
	private static final int[] DARK = {0xA01838, 0x741224, 0x4A0C1C, 0x2A0812, 0x180610};

	// ---------------- 조각 ----------------

	private static final class Bit {
		final Kind kind;
		final int life, light;
		final float size, seed;
		double x, y, z, px, py, pz, vx, vy, vz, floor;
		float yaw;
		int age;
		boolean landed;

		Bit(Kind kind, double x, double y, double z, int life, float size, int light, double floor) {
			this.kind = kind; this.life = life; this.size = size; this.light = light; this.floor = floor;
			this.x = px = x; this.y = py = y; this.z = pz = z;
			seed = R.nextFloat() * 6.2832f;
			yaw = seed;
		}

		void tick() {
			px = x; py = y; pz = z;
			age++;
			switch (kind) {
				case EMBER -> { vy += 0.0022; vx = vx * .94 + Math.sin(age * .35 + seed) * .0035; vz = vz * .94 + Math.cos(age * .31 + seed) * .0035; vy *= .97; }
				case SMOKE -> { vy = vy * .96 + .0006; vx *= .93; vz *= .93; }
				case FEATHER -> {
					vy = vy * .9 - .0042;
					vx = vx * .9 + Math.cos(age * .17 + seed) * .0042;
					vz = vz * .9 + Math.sin(age * .15 + seed) * .0042;
				}
				case SPARK -> { vy -= .0006; vx *= .95; vz *= .95; }
				case GLITTER -> { vy = vy * .95 - .0012; vx *= .95; vz *= .95; }
				case BAT -> {
					yaw += (float) Math.sin(age * .21 + seed) * .09f;
					vx = -Math.sin(yaw) * .13; vz = Math.cos(yaw) * .13;
					vy = .035 + Math.sin(age * .55 + seed) * .03;
				}
				case FLY -> {
					yaw += (float) Math.sin(age * .27 + seed) * .16f;
					vx = -Math.sin(yaw) * .045; vz = Math.cos(yaw) * .045;
					vy = .010 + Math.sin(age * .4 + seed) * .03;
				}
				case FLAME -> { }
			}
			if (landed) return;
			x += vx; y += vy; z += vz;
			if (kind != Kind.FLAME && vy < 0 && y < floor + .02) { y = floor + .02; landed = true; vx = vz = 0; }
		}

		/** 크기: 톡 나타나서 끝에 작아짐 */
		float scale(float a) {
			float u = a / life, in = Math.min(1, (a + .6f) / 3f), out = Math.min(1, (1 - u) / .35f);
			float s = size * in * Math.max(0, out);
			return switch (kind) {
				case SPARK, GLITTER -> s * (.45f + .55f * Math.abs((float) Math.sin(a * .38f + seed)));
				case SMOKE -> s * (.7f + .7f * u);
				case FLAME -> s * (.92f + .12f * (float) Math.sin(a * .9f + seed));
				default -> s;
			};
		}
	}

	private static final List<Bit> BITS = new ArrayList<>();
	private static final Map<UUID, Vec3> LAST = new HashMap<>();

	static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(WingTrail::tick);
		LevelRenderEvents.COLLECT_SUBMITS.register(WingTrail::submit);
	}

	private static void tick(Minecraft mc) {
		if (mc.level == null) { BITS.clear(); LAST.clear(); return; }
		if (mc.isPaused()) return;
		BITS.removeIf(b -> b.age >= b.life);
		for (Bit b : BITS) b.tick();
		if (!BodyFx.hasWings()) { LAST.clear(); return; }
		LAST.keySet().removeIf(id -> BodyFx.wing(id) == null);
		if (mc.player == null) return;
		for (Player p : mc.level.players()) {
			String fx = BodyFx.wing(p.getUUID());
			if (fx == null || kr.jurumarble.ui.mafia.Torch.plain(p) || p.isInvisible() || p.isSpectator() || p.distanceToSqr(mc.player) > FAR * FAR) { LAST.remove(p.getUUID()); continue; }
			Vec3 now = p.position(), last = LAST.put(p.getUUID(), now);
			if (last == null) continue;
			double d = last.distanceToSqr(now);
			if (d > 16 || d < MOVE * MOVE) continue;   // 순간이동 / 가만히
			drop(mc, p, fx, now);
		}
	}

	/** 이번 틱에 흘릴 조각들 */
	private static void drop(Minecraft mc, Player p, String name, Vec3 at) {
		int light = mc.getEntityRenderDispatcher().getPackedLightCoords(p, 1f);
		HitResult hit = mc.level.clip(new ClipContext(at.add(0, .5, 0), at.add(0, -5, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
		double floor = hit.getType() == HitResult.Type.MISS ? at.y - 100 : hit.getLocation().y;
		switch (name) {
			case "cos_wing_fire" -> {
				for (int i = 0; i < 4; i++) {
					Bit b = wing(Kind.EMBER, p, at, 16 + R.nextInt(14), .55f + R.nextFloat() * .85f, BRIGHT, floor);
					if (b != null) { b.vx = rnd(.025); b.vz = rnd(.025); b.vy = .015 + R.nextDouble() * .03; }
				}
				if (at.y - floor < 1.2 && R.nextInt(3) == 0)
					add(new Bit(Kind.FLAME, at.x + rnd(.3), floor, at.z + rnd(.3), 26 + R.nextInt(14), .8f + R.nextFloat() * .5f, BRIGHT, floor));
			}
			case "cos_wing_angel" -> {
				if (R.nextInt(3) == 0) {
					Bit b = wing(Kind.FEATHER, p, at, 60 + R.nextInt(30), .8f + R.nextFloat() * .4f, light, floor);
					if (b != null) { b.vx = rnd(.04); b.vz = rnd(.04); }
				}
				if (R.nextInt(5) < 4) {
					Bit b = wing(Kind.SPARK, p, at, 16 + R.nextInt(12), .45f + R.nextFloat() * .4f, BRIGHT, floor);
					if (b != null) { b.vx = rnd(.02); b.vz = rnd(.02); b.vy = R.nextDouble() * .01; }
				}
			}
			case "cos_wing_devil" -> {
				for (int i = 0; i < 3; i++) {
					Bit b = wing(Kind.SMOKE, p, at, 20 + R.nextInt(14), .8f + R.nextFloat() * 1.0f, light, floor);
					if (b != null) { b.vx = rnd(.04); b.vz = rnd(.04); b.vy = R.nextDouble() * .02; }
				}
				if (R.nextInt(6) == 0) wing(Kind.BAT, p, at, 30 + R.nextInt(14), .75f + R.nextFloat() * .35f, light, floor);
			}
			case "cos_wing_butterfly" -> {
				for (int i = 0; i < 2; i++) {
					Bit b = wing(Kind.GLITTER, p, at, 24 + R.nextInt(18), .4f + R.nextFloat() * .35f, BRIGHT, floor);
					if (b != null) { b.vx = rnd(.03); b.vz = rnd(.03); b.vy = .01 - R.nextDouble() * .02; }
				}
				if (R.nextInt(6) == 0) wing(Kind.FLY, p, at, 45 + R.nextInt(25), .7f + R.nextFloat() * .4f, BRIGHT, floor);
			}
			default -> { }
		}
	}

	/** 날개 어딘가 (등 뒤, 좌우로 펼쳐진 자리) 에서 하나 */
	private static Bit wing(Kind k, Player p, Vec3 at, int life, float size, int light, double floor) {
		double yaw = Math.toRadians(p.yBodyRot), side = (.2 + R.nextDouble() * .75) * (R.nextBoolean() ? 1 : -1), back = .25 + Math.abs(side) * .45;
		double up = p.getBbHeight() * (.42 + R.nextDouble() * .55);
		double sin = Math.sin(yaw), cos = Math.cos(yaw);   // 앞 = (-sin, cos), 왼쪽 = (cos, sin)
		Bit b = new Bit(k, at.x + cos * side + sin * back, at.y + up, at.z + sin * side - cos * back, life, size, light, floor);
		b.yaw = (float) (yaw + Math.PI + rnd(1.2));
		return add(b) ? b : null;
	}

	private static boolean add(Bit b) { return BITS.size() < MAX && BITS.add(b); }
	private static double rnd(double r) { return (R.nextDouble() * 2 - 1) * r; }

	// ---------------- 그리기 ----------------

	private static void submit(LevelRenderContext ctx) {
		if (BITS.isEmpty()) return;
		Vec3 c = ctx.levelState().cameraRenderState.pos;
		float pt = ctx.levelState().worldPartialTicks;
		Bit[] bits = BITS.toArray(new Bit[BITS.size()]);
		ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(), TYPE, (pose, vc) -> {
			Matrix4f m = new Matrix4f();
			Vector3f q = new Vector3f();
			Vector3f normal = pose.transformNormal(0, 1, 0, new Vector3f());
			for (Bit b : bits) {
				float a = Math.max(0, b.age - 1 + pt), s = b.scale(a);
				if (s <= .02f) continue;
				float x = (float) (b.px + (b.x - b.px) * pt - c.x), y = (float) (b.py + (b.y - b.py) * pt - c.y), z = (float) (b.pz + (b.z - b.pz) * pt - c.z);
				s *= Math.min(1, ((float) Math.sqrt(x * x + y * y + z * z) - .9f) / 2f);   // 눈앞에서는 작아져서 화면을 안 가림
				if (s <= .02f) continue;
				Sprite sp = CUBE;
				int tint = 0xFFFFFF;
				float flap = 0, u = a / b.life;
				m.translation(x, y, z);
				switch (b.kind) {
					case EMBER -> { tint = ramp(HOT, u); m.rotateY(b.seed + a * .12f).rotateX(a * .1f); }
					case SMOKE -> { tint = ramp(DARK, u); m.rotateY(b.seed + a * .04f).rotateZ(b.seed + a * .03f); }
					case FLAME -> { sp = FLAME[((b.age + (int) (b.seed * 3)) / 3) & 1]; m.translate(0, 4 * PX * s, 0).rotateY((float) Math.atan2(-x, -z)); }
					case FEATHER -> {
						sp = FEATHER;
						if (b.landed) m.rotateY(b.seed).rotateX(1.5f);
						else m.rotateY(b.seed + a * .05f).rotateX(.9f + .35f * (float) Math.sin(a * .15f + b.seed)).rotateZ(.7f * (float) Math.sin(a * .17f + b.seed));
					}
					case SPARK -> { sp = GOLD; m.rotateY((float) Math.atan2(-x, -z)).rotateZ(b.seed * .3f + a * .04f); }
					case GLITTER -> { sp = b.seed < 3.1f ? PINK : LILAC; m.rotateY((float) Math.atan2(-x, -z)).rotateZ(b.seed * .3f + a * .05f); }
					case BAT -> { sp = BAT; flap = .75f * (float) Math.sin(a * 1.25f + b.seed); m.rotateY(-b.yaw).rotateX(.55f); }
					case FLY -> { sp = b.seed < 3.1f ? FLY_P : FLY_V; flap = -.2f - .95f * (float) Math.abs(Math.sin(a * .55f + b.seed)); m.rotateY(-b.yaw).rotateX(1.0f); }
				}
				m.scale(s);
				float fs = (float) Math.sin(flap), fc = (float) Math.cos(flap);
				for (int i = 0; i < sp.color.length; i++) {
					float vx = sp.v[i * 3], vy = sp.v[i * 3 + 1], vz = sp.v[i * 3 + 2], o = Math.abs(vx) - sp.fold;
					if (o > 0) {   // 펄럭: 몸통 바깥쪽을 접힘선에서 꺾음
						float sg = Math.signum(vx), nx = o * fc - vz * fs;
						vz = o * fs + vz * fc;
						vx = sg * (sp.fold + nx);
					}
					m.transformPosition(vx, vy, vz, q);
					vc.addVertex(pose, q.x, q.y, q.z).setColor(0xFF000000 | tint(sp.color[i], tint)).setUv(.5f, .5f)
							.setOverlay(OverlayTexture.NO_OVERLAY).setLight(b.light).setNormal(normal.x, normal.y, normal.z);
				}
			}
		});
	}

	private static int ramp(int[] c, float u) { return c[Math.min(c.length - 1, (int) (u * c.length))]; }

	private static int mul(int c, float f) {
		return (int) ((c >> 16 & 255) * f) << 16 | (int) ((c >> 8 & 255) * f) << 8 | (int) ((c & 255) * f);
	}

	private static int tint(int c, int t) {
		if (t == 0xFFFFFF) return c;
		return ((c >> 16 & 255) * (t >> 16 & 255) / 255) << 16 | ((c >> 8 & 255) * (t >> 8 & 255) / 255) << 8 | (c & 255) * (t & 255) / 255;
	}

	private WingTrail() { }
}
