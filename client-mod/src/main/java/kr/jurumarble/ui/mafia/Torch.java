package kr.jurumarble.ui.mafia;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.textures.FilterMode;
import kr.jurumarble.ui.mixin.PipelinesAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * 정전: 시민은 캄캄하고 손전등이 비추는 곳만 보임. 남이 든 손전등도 보임 (마피아도 들고 있는 것처럼 보여서 들키지 않음, 마피아 눈에는 그대로 밝음).
 * 막 죽은 시체에서 나는 김도 여기서 그림 (셰이더마다 다르게 보이지 않게).
 * 절전 조명: 게임 중에는 내 둘레만 밝고, 먼 사람·시체는 실루엣이 됐다가 사라짐 (거리는 서버가 보냄, CCTV·유령·회의는 제한 없음).
 * 산소 부족: 조명이 빨개지고 경고등이 돌아가며 벽을 훑음. 숨이 가빠지고 화면 가장자리에 김이 서림. 모두 세상을 다 그린 화면 위에 한 번에 그림 (셰이더를 켜도 됨).
 */
public final class Torch {
	private static final int MAX = 12, PUFFS = 24, PEOPLE = 16;
	private static final float REACH = 8.5f;
	private static final RenderPipeline PIPE = PipelinesAccessor.jurumarble$register(RenderPipeline.builder(RenderPipelines.POST_PROCESSING_SNIPPET)
			.withLocation(Identifier.fromNamespaceAndPath("jurumarble_ui", "pipeline/torch"))
			.withVertexShader("core/screenquad").withFragmentShader(Identifier.fromNamespaceAndPath("jurumarble_ui", "core/torch"))
			.withBindGroupLayout(BindGroupLayout.builder().withUniform("SceneSampler", UniformType.COMBINED_IMAGE_SAMPLER).withUniform("DepthSampler", UniformType.COMBINED_IMAGE_SAMPLER).withUniform("PreSampler", UniformType.COMBINED_IMAGE_SAMPLER)
					.withUniform("Torch", UniformType.UNIFORM_BUFFER).build())
			.withColorTargetState(ColorTargetState.DEFAULT).build());

	private record Lamp(Vec3 at, Vec3 dir, float reach, float power) {}

	private static RenderTarget copy, pre;
	private static List<double[]> steam = List.of();
	private static MappableRingBuffer ubo;
	private static long darkAt, frame, breathAt;
	private static float lift, dark, gleam, fog, puff, alarm, sight, ownYaw, ownPitch;
	private static boolean out, clicked, inhale, drawn, broken;
	/** 손전등을 끈 사람 (서버가 알려 줌), 사람마다 켜진 정도 0~1 */
	private static final Set<UUID> OFF = new HashSet<>();
	private static final Map<UUID, Float> POWER = new HashMap<>();
	private static final Map<UUID, Float> REACHED = new HashMap<>();

	/** 시작할 때 불러서 PIPE 를 미리 등록 */
	static void register() {}

	static void reset() { KNIFE.clear(); OFF.clear(); POWER.clear(); lift = dark = gleam = fog = puff = alarm = sight = 0; out = clicked = false; breathAt = 0; REACHED.clear(); }

	// ───────────── 시간에 따라 ─────────────

	private static void time(Minecraft mc, long now) {
		float dt = Math.min(0.1f, (now - frame) / 1000f);
		frame = now;
		boolean lights = MafiaHud.playing() && MafiaHud.alive && MafiaHud.now.equals("lights");
		if (lights && !out) { darkAt = now; clicked = false; }
		out = lights;
		long t = now - darkAt;
		if (lights) {
			lift = t < 450 ? 0 : Math.min(1, lift + dt * 2.2f);              // 손전등을 들어 올림
			gleam = t < 1150 ? 0 : Math.min(1, gleam + dt * 5);
			if (MafiaHud.mafia()) dark = Math.max(0, dark - dt * 3);
			else dark = t < 700 ? (Gore.noise(t / 55.0, 3, 9) > 0.45 + t / 2600.0 ? 0.15f : 0.92f) : 1;   // 형광등이 깜빡이다 꺼짐
			if (t > 1150 && !clicked) { clicked = true; if (!MafiaHud.mafia()) MafiaHud.sound("block.copper_bulb.turn_on", 0.7f, 1.5f); }
		} else {
			dark = Math.max(0, dark - dt * 2.5f);
			lift = Math.max(0, lift - dt * 3);
			gleam = Math.max(0, gleam - dt * 4);
		}
		for (UUID u : MafiaHud.all) {
			float p = POWER.getOrDefault(u, 1f);
			POWER.put(u, OFF.contains(u) ? Math.max(0, p - dt * 6) : Math.min(1, p + dt * 6));
		}
		float yaw = mc.player.getYRot(), pitch = mc.player.getXRot(), k = 1 - (float) Math.exp(-dt * 13);   // 손이 고개를 조금 늦게 따라감
		if (Math.abs(Mth.wrapDegrees(yaw - ownYaw)) > 90) { ownYaw = yaw; ownPitch = pitch; }
		ownYaw += Mth.wrapDegrees(yaw - ownYaw) * k;
		ownPitch += (pitch - ownPitch) * k;

		boolean limit = MafiaHud.playing() && MafiaHud.alive;
		sight = limit ? Math.min(1, sight + dt * 0.7f) : Math.max(0, sight - dt * 2);
		boolean leak = MafiaHud.playing() && MafiaHud.now.equals("oxygen");   // 유령에게도 빨갛게
		alarm = leak ? Math.min(1, alarm + dt * 2) : Math.max(0, alarm - dt * 1.5f);
		boolean choke = MafiaHud.playing() && MafiaHud.alive && MafiaHud.now.equals("oxygen");
		puff = Math.max(0, puff - dt * 0.9f);
		if (!choke) { breathAt = 0; fog = Math.max(0, fog - dt * 0.5f); return; }
		float bad = 1 - Math.max(0, Math.min(1, MafiaHud.leftMs() / 45000f));
		fog += (0.10f + 0.62f * bad - fog) * Math.min(1, dt * 1.2f);
		if (breathAt == 0) { breathAt = now + 900; inhale = true; }
		if (now < breathAt) return;
		float half = 1750 - 1180 * bad;                      // 3.5초에 한 번 → 1.1초에 한 번
		if (inhale) MafiaHud.sound("entity.player.breath", 0.30f + 0.45f * bad, 0.92f + 0.28f * bad);
		else {
			MafiaHud.sound("entity.player.breath", 0.18f + 0.35f * bad, 0.66f + 0.16f * bad);
			puff = 0.10f + 0.16f * bad;                       // 내쉴 때마다 더 뿌예짐
			if (bad > 0.5f) MafiaHud.sound("entity.warden.heartbeat", 0.25f + 0.6f * (bad - 0.5f), 1.0f + 0.4f * bad);
		}
		inhale = !inhale;
		breathAt = now + (long) half;
	}

	// ───────────── 시야 제한 ─────────────

	/** 서버가 보내는 거리: 시민 또렷·끝, 마피아 또렷·끝 */
	static final float[] RANGE = {20, 22, 20, 22};

	private static float limit() { return broken || kr.jurumarble.ui.CamScreen.active() ? 0 : sight * sight * (3 - 2 * sight); }
	private static float near() { return Mth.lerp(limit(), 60, RANGE[MafiaHud.mafia() ? 2 : 0]); }
	private static float end() { return Mth.lerp(limit(), 90, RANGE[MafiaHud.mafia() ? 3 : 1]); }

	/** 그 자리의 사람·시체가 멀어진 정도: 0 = 또렷함, 1 = 안 보임 */
	static float away(Vec3 at) { var p = Minecraft.getInstance().player; return p == null ? 0 : away(at, p.position()); }
	private static float away(Vec3 at, Vec3 me) {
		if (limit() <= 0) return 0;
		float n = near();
		return Mth.clamp(((float) at.distanceTo(me) - n) / (end() - n), 0, 1);
	}

	private static boolean limited(Entity e) { return e instanceof Avatar && e != Minecraft.getInstance().player && MafiaHud.all.contains(e.getUUID()); }

	/** 너무 멀어서 안 그릴 사람인지 (머리에 얹은 장식 같은 탄 것도 같이) */
	public static boolean hidden(Entity e) {
		if (sight <= 0) return false;
		Entity r = e.getRootVehicle();
		return limited(e) && away(e.position()) >= 1 || r != e && limited(r) && away(r.position()) >= 0.2f;
	}

	/** 마피아 중에는 누군지 알 수 있는 치장을 안 그림 (서버도 안 보내지만 늦게 올 수 있어서) */
	public static boolean plain(Entity e) { return MafiaHud.on && MafiaHud.all.contains(e.getUUID()); }

	private static List<double[]> people(Minecraft mc, Vec3 cam, float pt) {
		List<double[]> l = new ArrayList<>();
		if (limit() <= 0) return l;
		for (Entity e : mc.level.entitiesForRendering()) {
			if (l.size() >= PEOPLE || !limited(e)) continue;
			Vec3 at = e.getPosition(pt), p = at.subtract(cam);
			float k = away(at, mc.player.getPosition(pt));
			if (k > 0 && k < 1) l.add(new double[]{p.x, p.y, p.z, k, 0.62, 2.35});
		}
		CorpseFx.far(cam, l, PEOPLE);
		return l;
	}

	// ───────────── 켜고 끄기 ─────────────

	static void off(Set<UUID> s) { OFF.clear(); OFF.addAll(s); }
	static float power(UUID u) { return POWER.getOrDefault(u, 1f); }
	public static float own() { var p = Minecraft.getInstance().player; return p == null ? 1 : power(p.getUUID()); }

	/** 우클릭: 정전 중이고 손전등을 들었으면 켜고 끔 */
	static boolean toggle(UUID me) {
		if (!out || !clicked) return false;
		boolean on = OFF.remove(me);
		if (!on) OFF.add(me);
		MafiaHud.sound("block.lever.click", 0.35f, on ? 1.7f : 1.3f);
		MafiaHud.send("torch", "on", on ? "1" : "0");
		return true;
	}

	/** 화면 아래 안내: 처음 몇 초와 꺼 둔 동안만 */
	static String hint(UUID me) {
		if (!out || !clicked) return null;
		return OFF.contains(me) ? "우클릭: 손전등 켜기" : System.currentTimeMillis() - darkAt < 9000 ? "우클릭: 손전등 끄기" : null;
	}

	// ───────────── 손 ─────────────

	private static final Map<UUID, Long> KNIFE = new HashMap<>();
	private static final Identifier TORCH = Identifier.fromNamespaceAndPath("jurumarble_ui", "torch"), BLADE = Identifier.fromNamespaceAndPath("jurumarble_ui", "knife");
	private static ItemStack torch, blade;   // 켜질 때는 아직 못 만들어서 처음 쓸 때

	private static ItemStack stack(Identifier id) {
		ItemStack s = new ItemStack(Items.STICK);
		s.set(DataComponents.ITEM_MODEL, id);
		return s;
	}

	/** 찌르는 순간만 손전등 대신 칼 */
	public static void knife(UUID u) { KNIFE.put(u, System.currentTimeMillis() + 550); }

	/** 정전 때 오른손에 보일 것. null 이면 원래 손 그대로 (보이는 것만 바뀌고 진짜 아이템은 그대로) */
	public static ItemStack held(Entity e) {
		if (lift <= 0 || !MafiaHud.all.contains(e.getUUID())) return null;
		Minecraft mc = Minecraft.getInstance();
		if (e == mc.player && (!MafiaHud.alive || MafiaHud.vent)) return null;
		if (torch == null) { torch = stack(TORCH); blade = stack(BLADE); }
		return KNIFE.getOrDefault(e.getUUID(), 0L) > System.currentTimeMillis() ? blade : torch;
	}

	public static boolean isTorch(ItemStack s) { return is(s, TORCH); }
	public static boolean isKnife(ItemStack s) { return is(s, BLADE); }
	private static boolean is(ItemStack s, Identifier w) { return !s.isEmpty() && s.is(Items.STICK) && w.equals(s.get(DataComponents.ITEM_MODEL)); }

	/** 남이 볼 때: 보는 쪽으로 팔을 뻗음. 불빛 흔들림(lamp)과 같은 박자 */
	public static void arm(AvatarRenderState st, ModelPart arm, ModelPart head, boolean right) {
		Entity who = Minecraft.getInstance().level == null ? null : Minecraft.getInstance().level.getEntity(st.id);
		float k = lift * lift * (3 - 2 * lift) * (who == null ? 1 : power(who.getUUID())) * (1 - Mth.sin(Math.min(1, st.swingAnimation) * Mth.PI) * 0.7f), w = st.walkAnimationPos * 0.6662f, s = Math.min(1, st.walkAnimationSpeed);
		arm.xRot = Mth.lerp(k, arm.xRot, head.xRot - Mth.HALF_PI + 0.06f + Math.abs(Mth.sin(w)) * s * 0.087f);
		arm.yRot = Mth.lerp(k, arm.yRot, head.yRot + (right ? -0.06f : 0.06f) + Mth.cos(w) * s * 0.105f);
		arm.zRot = Mth.lerp(k, arm.zRot, 0);
	}

	// ───────────── 손전등들 ─────────────

	private static Vec3 dir(float yaw, float pitch) { return Vec3.directionFromRotation(pitch, yaw); }

	private static Lamp lamp(Minecraft mc, Entity e, float pt, boolean own) {
		Vec3 eye = e.getEyePosition(pt);
		float yaw = own ? ownYaw : e.getYHeadRot(), pitch = own ? ownPitch : e.getXRot(pt);
		if (e instanceof Avatar a) {
			if (!own) yaw = Mth.rotLerp(pt, a.yHeadRotO, a.yHeadRot);
			float w = a.walkAnimation.position(pt) * 0.6662f, s = Math.min(1, a.walkAnimation.speed(pt));   // 걸으면 불빛이 흔들림
			yaw += Mth.cos(w) * s * (own ? 1.6f : 6f);
			pitch += Math.abs(Mth.sin(w)) * s * (own ? 1.2f : 5f);
		}
		double idle = System.currentTimeMillis() / 1000.0 + e.getId();
		yaw += (float) Math.sin(idle * 1.3) * 0.5f;
		pitch += (float) Math.sin(idle * 1.7) * 0.4f;
		Vec3 d = dir(yaw, pitch), side = dir((own || !(e instanceof Avatar b) ? yaw : Mth.rotLerp(pt, b.yBodyRotO, b.yBodyRot)) + 90, 0);   // 남은 어깨에서 (몸이 보는 쪽)
		double hit = mc.level.clip(new ClipContext(eye, eye.add(d.scale(REACH)), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, e)).getLocation().distanceTo(eye);
		boolean left = e instanceof Avatar h && h.getMainArm() == HumanoidArm.LEFT;
		Vec3 at = eye.add(side.scale((own ? 0.22 : 0.31) * (left ? -1 : 1))).add(0, own ? -0.2 : -0.34, 0).add(d.scale(own ? 0.05 : Math.min(1.06, Math.max(0.1, hit - 0.1))));   // 뻗은 손에 든 손전등 끝
		float want = (float) Math.min(REACH, hit * 1.25 + 1.2), old = REACHED.getOrDefault(e.getUUID(), want), now = own ? REACH : old + (want - old) * 0.35f;   // 남의 빛이 벽 너머를 비추지 않게
		REACHED.put(e.getUUID(), now);
		return new Lamp(at, d, now, gleam * power(e.getUUID()));
	}

	// ───────────── 그리기 ─────────────

	/** 팔을 그리기 전: 세상의 깊이를 복사해 둠 (팔을 그릴 때 지워질 수 있어서) */
	public static void beforeHand() {
		try { depth(); } catch (RuntimeException e) { fail(e); }
	}

	/** 세상과 팔을 다 그린 뒤 */
	public static void afterWorld() {
		if (!drawn) return;
		try { paint(); } catch (RuntimeException e) { fail(e); }
	}

	/** 이 컴퓨터에서 안 되면 튕기지 않고 그냥 어둡게만 (MafiaHud 가 덮음) */
	private static void fail(RuntimeException e) {
		drawn = false;
		broken = true;
		org.slf4j.LoggerFactory.getLogger("jurumarble_ui").error("손전등 그리기 실패 → 어둡게만 함", e);
	}

	static boolean broken() { return broken; }
	static int cover() { return broken && !MafiaHud.mafia() ? (int) (215 * dark) : 0; }

	private static void depth() {
		drawn = false;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) return;
		time(mc, System.currentTimeMillis());
		steam = CorpseFx.steam(mc.gameRenderer.gameRenderState().levelRenderState.cameraRenderState.pos, System.currentTimeMillis(), PUFFS);
		if (broken || dark <= 0 && gleam <= 0 && fog + puff <= 0.001f && alarm <= 0 && limit() <= 0 && steam.isEmpty()) return;
		RenderTarget main = mc.gameRenderer.mainRenderTarget();
		if (copy == null || copy.width != main.width || copy.height != main.height) {
			if (copy != null) copy.destroyBuffers();
			copy = new TextureTarget("jurumarble_torch", main.width, main.height, GpuFormat.RGBA8_UNORM, main.getDepthTexture().getFormat());
		}
		copy.copyDepthFrom(main);
		if (dark > 0 && !MafiaHud.mafia() || limit() > 0) {   // 팔을 그린 곳을 알아내려고
			if (pre == null || pre.width != main.width || pre.height != main.height) {
				if (pre != null) pre.destroyBuffers();
				pre = new TextureTarget("jurumarble_torch_pre", main.width, main.height, GpuFormat.RGBA8_UNORM, null);
			}
			pre.copyColorFrom(main);
		}
		drawn = true;
	}

	private static void paint() {
		Minecraft mc = Minecraft.getInstance();
		RenderTarget main = mc.gameRenderer.mainRenderTarget();
		copy.copyColorFrom(main);
		CameraRenderState cam = mc.gameRenderer.gameRenderState().levelRenderState.cameraRenderState;
		float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
		boolean mine = dark > 0 && !MafiaHud.mafia();
		List<Lamp> l = new ArrayList<>();
		if (mine) l.add(lamp(mc, mc.player, pt, true));
		if (gleam > 0) for (Entity e : mc.level.entitiesForRendering())
			if (l.size() < MAX && e != mc.player && e instanceof Avatar && MafiaHud.all.contains(e.getUUID()) && !e.isInvisible() && !e.isSpectator() && e.distanceToSqr(cam.pos) < 60 * 60) l.add(lamp(mc, e, pt, false));
		if (ubo == null) ubo = new MappableRingBuffer(() -> "jurumarble torch", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_MAP_WRITE, 128 + 64 + MAX * 32 + PUFFS * 32 + PEOPLE * 32);
		Matrix4f fwd = new Matrix4f(cam.projectionMatrix).mul(cam.viewRotationMatrix), inv = new Matrix4f(fwd).invert();
		List<double[]> who = people(mc, cam.pos, pt);
		boolean hand = mine || limit() > 0;
		try (var m = ubo.currentBuffer().map(false, true)) {
			Std140Builder b = Std140Builder.intoBuffer(m.data()).putMat4f(inv).putMat4f(fwd)
					.putVec4(dark, Math.min(0.95f, fog + puff), System.currentTimeMillis() % 1000000 / 1000f, l.size())
					.putVec4((float) main.width / main.height, mine ? 1 : 0, gleam * (MafiaHud.mafia() ? 0.45f : 1), steam.size())
					.putVec4(alarm, (float) (System.currentTimeMillis() % 1900 / 1900.0 * Math.PI * 2), (float) Mth.positiveModulo(cam.pos.x, 14), (float) Mth.positiveModulo(cam.pos.z, 14))
					.putVec4(limit(), near(), end(), who.size());
			for (int i = 0; i < MAX; i++) {
				if (i >= l.size()) { b.putVec4(0, 0, 0, 1); continue; }
				Lamp q = l.get(i);
				b.putVec4((float) (q.at.x - cam.pos.x), (float) (q.at.y - cam.pos.y), (float) (q.at.z - cam.pos.z), q.reach);
			}
			for (int i = 0; i < MAX; i++) {
				if (i >= l.size()) { b.putVec4(0, 0, 1, 0); continue; }
				Lamp q = l.get(i);
				b.putVec4((float) q.dir.x, (float) q.dir.y, (float) q.dir.z, q.power);
			}
			for (int i = 0; i < PUFFS; i++) {
				if (i >= steam.size()) { b.putVec4(0, 0, 0, 1); continue; }
				double[] p = steam.get(i);
				b.putVec4((float) (p[0] - cam.pos.x), (float) (p[1] - cam.pos.y), (float) (p[2] - cam.pos.z), (float) p[3]);
			}
			for (int i = 0; i < PUFFS; i++) {
				double[] p = i < steam.size() ? steam.get(i) : new double[6];
				b.putVec4((float) p[4], (float) p[5], 0, 0);
			}
			for (int j = 0; j < 2; j++) for (int i = 0; i < PEOPLE; i++) {
				double[] p = i < who.size() ? who.get(i) : new double[6];
				if (j == 0) b.putVec4((float) p[0], (float) p[1], (float) p[2], (float) p[3]); else b.putVec4((float) p[4], (float) p[5], 0, 0);
			}
		}
		try (var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "jurumarble torch", main.getColorTextureView(), Optional.empty())) {
			pass.setPipeline(RenderSystem.getCompiledPipeline(PIPE));
			RenderSystem.bindDefaultUniforms(pass);
			pass.setUniform("Torch", ubo.currentBuffer());
			pass.setUniform("SceneSampler", copy.getColorTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
			pass.setUniform("DepthSampler", copy.getDepthTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
			pass.setUniform("PreSampler", (hand && pre != null ? pre : copy).getColorTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
			pass.draw(3, 1, 0, 0);
		}
		ubo.rotate();
	}

	private Torch() {}
}
