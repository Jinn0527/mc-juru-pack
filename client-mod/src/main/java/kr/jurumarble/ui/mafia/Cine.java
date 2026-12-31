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
import com.mojang.renderpearl.api.textures.GpuTextureView;
import kr.jurumarble.ui.CamScreen;
import kr.jurumarble.ui.SanctuarySky;
import kr.jurumarble.ui.mixin.GuiBlitInvoker;
import kr.jurumarble.ui.mixin.PipelinesAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * 마피아 우주 장면 (화면 전체를 셰이더로 그림): 추방 eject = 블랙홀, 원자로 폭발 boom, 시작 워프 warp, 산소가 떨어짐 air = 불 꺼진 식당에서 떠다님. 그리고 다 같이 별 보기 star (StarShow).
 * boom·warp 는 진짜 우주선을 밖에서 찍은 그림(textures/cine: 색, 면의 방향, 거리)을 조각내거나 움직임. 셰이더팩·시야 거리와 상관없이 똑같이 보임.
 * 우주선 겉모습이 바뀌면 -Djurumarble.film=true 로 켜서 다시 찍고 (카메라를 배 밖에 놓고 찍어 screenshots 에 저장) 그림과 INV·EYE 를 바꿈. 세상 그리기가 끝난 뒤 OUT 에 그려 두고 MafiaShow 가 화면에 붙임.
 */
public final class Cine {
	private Cine() {}

	/** 우주선 (0,0,0) 칸. 서버 Missions.OX/OY/OZ 와 같아야 함 */
	private static final Vec3 SHIP = new Vec3(2460, 289, -261);
	private static final Vec3 CORE = new Vec3(9, 9, 50);

	/** 그림을 찍은 카메라: 화면 → 자리, 우주선 기준 자리, 세로 50도 비율 (boom, warp, air. air 는 화면을 안 자름) */
	private static final float[][] INV = {{-0.86207277f, -3.246986e-08f, 0.8979925f, -3.2010724e-12f, 0.20623256f, 0.6391879f, 0.19798325f, 6.303278e-13f, 0f, -0f, 0f, 19.99951f, 0.658522f, -0.40828365f, 0.63218117f, 0.00048828125f},
			{0.25730953f, -2.4352396e-08f, 1.2179294f, -7.927212e-12f, 0.23889868f, 0.65625495f, -0.050471637f, 0f, -0f, 0f, 0f, 19.999514f, 0.91698813f, -0.3487138f, -0.19373026f, 0.00048828125f},
			{1.7446978f, -4.139109e-09f, -0.34135404f, -1.5875431e-11f, 0.028360944f, 0.9890315f, 0.14495589f, 2.1828661e-13f, 0f, 0f, 0f, 19.999512f, -0.18990558f, 0.14770426f, -0.9706282f, 0.00048828125f}};
	private static final Vec3[] EYE = {new Vec3(-38.000, 66.001, -44.000), new Vec3(-50.000, 62.001, 84.000), new Vec3(97.700, 7.101, 37.800)};
	private static final float CROP = 0.6659564f;
	private static final boolean FILM = Boolean.getBoolean("jurumarble.film");

	private static RenderPipeline pipe(String name) {
		var layout = BindGroupLayout.builder().withUniform("TexA", UniformType.COMBINED_IMAGE_SAMPLER).withUniform("TexB", UniformType.COMBINED_IMAGE_SAMPLER)
						.withUniform("TexC", UniformType.COMBINED_IMAGE_SAMPLER).withUniform("TexD", UniformType.COMBINED_IMAGE_SAMPLER).withUniform("TexE", UniformType.COMBINED_IMAGE_SAMPLER);
		if ("star".equals(name)) layout.withUniform("TexF", UniformType.COMBINED_IMAGE_SAMPLER).withUniform("TexG", UniformType.COMBINED_IMAGE_SAMPLER).withUniform("TexH", UniformType.COMBINED_IMAGE_SAMPLER)
				.withUniform("TexI", UniformType.COMBINED_IMAGE_SAMPLER).withUniform("TexJ", UniformType.COMBINED_IMAGE_SAMPLER);
		return PipelinesAccessor.jurumarble$register(RenderPipeline.builder(RenderPipelines.POST_PROCESSING_SNIPPET)
				.withLocation(id("pipeline/" + name)).withVertexShader("core/screenquad").withFragmentShader(id("core/" + name))
				.withBindGroupLayout(layout.withUniform("Cine", UniformType.UNIFORM_BUFFER).build())
				.withColorTargetState(name.equals("star") || name.equals("coaster")
                    ? new ColorTargetState(Optional.empty(), GpuFormat.RGBA16_FLOAT, ColorTargetState.DEFAULT.writeMask())
                    : ColorTargetState.DEFAULT).build());
	}
	private static Identifier id(String s) { return Identifier.fromNamespaceAndPath("jurumarble_ui", s); }

	private static final RenderPipeline BAKE = pipe("cine_bake"), EJECT = pipe("eject"), BOOM = pipe("boom"), WARP = pipe("warp"), SKINS = pipe("cine_skins"), AIR = pipe("air"), STAR = pipe("star"), COASTER = pipe("coaster"), FOG = pipe("station_fog"), FOG_MIX = pipe("station_mix"), SANCTUARY_FADE = pipe("sanctuary_fade"), PRINT = pipe("shore_print");

	private static String kind = "";
	private static long at, last;
	private static float len, scale = 1, slow;
	private static UUID who;
	private static List<UUID> crowd = List.of();   // air: 떠다니는 사람들 (다섯까지)
	private static boolean broken, outside, shot;
	private static int frames;
	private static long outAt;
	private static Marker eye;
	private static Entity before;
	/** 한 프레임에 여러 번 그리므로 그리는 일마다 따로 (섞이면 앞의 값이 덮임) */
	private static final MappableRingBuffer[] UBO = new MappableRingBuffer[10];
	/** grab·grabD: 찍은 그대로 / ship: 색+조각, 방향+금, 거리 / still·stillN: 장면 직전 화면과 그 면 방향 */
	private static RenderTarget out, grab, still, stillN, skins, skins2;
	// HUD에 이미 넘긴 텍스처는 그 프레임이 끝날 때까지 살아 있어야 한다.
	private static RenderTarget previousStarFrame;
	private static int wishCount;  // S.z는 시연용 가상 좌석을 뺀, 이름이 뜨는 소원자의 수
	private static int giftSeat;   // 별을 받은 본인의 스킨 번호 + 1. 관람자는 0
	private static float[] plan = new float[4];   // star: 장면의 시각들
	private static final RenderTarget[] ship = new RenderTarget[3];
	private static final Matrix4f inv = new Matrix4f(), fwd = new Matrix4f();
	private static Vec3 cam = Vec3.ZERO;
	private static final float wide = 16 / 9f;
	private static float crop = 1;
	private static boolean ready;

	/** 시작할 때 불러서 셰이더를 미리 등록 */
	static void register() {}

	static boolean works() { return !broken; }

	static void start(String k, float seconds, UUID u, List<UUID> many) {
		stop();
		if (broken) return;
		kind = k;
		len = seconds;
		who = u;
		crowd = many;
		at = last = System.currentTimeMillis();
		shot = ready = false;
		scale = 1;
		slow = 0;
		frames = 0;
	}

	/** 별 보기: 열 명까지 */
	static void stars(float seconds, List<UUID> many, float[] times, int recipient, int wishes) {
		start("star", seconds, null, many);
		giftSeat = recipient;
		wishCount = wishes;
		plan = times;
	}

	/** 새해 모래 열차: 앞자리 아홉 명까지 */
	static void coaster(float seconds, List<UUID> many, float[] times) {
		start("coaster", seconds, null, many);
		plan = times;
	}

    static boolean warming;
    private static boolean painted;
    static boolean warmed(){return warming && painted && out!=null;}
    static void depart(long when){warming=false;at=last=when;}
	static void stop() {
        warming=painted=false;
		home();
		kind = "";
		ready = false;
		free(previousStarFrame); previousStarFrame = null;
		free(negative); negative=null;
		free(out); free(grab); free(still); free(stillN); free(skins); free(skins2);
		out = grab = still = stillN = skins = skins2 = null;
		for (int i = 0; i < 3; i++) { free(ship[i]); ship[i] = null; }
	}

	private static void free(RenderTarget t) { if (t != null) t.destroyBuffers(); }
	private static float now() { return warming?0:(System.currentTimeMillis() - at) / 1000f; }

	/** 카메라를 원래대로 */
	private static void home() {
		if (!outside) return;
		outside = false;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null && mc.level != null) mc.setCameraEntity(before != null && !before.isRemoved() && before.level() == mc.level ? before : mc.player);
		before = null;
		eye = null;
	}

	/** 지금 배 밖에서 찍는 중인지 (내 팔을 안 그림) */
	public static boolean sanctuaryScene() {
        return ("star".equals(kind) || "coaster".equals(kind)) && now() <= len + 1;
    }
    public static boolean filming() { return outside; }

	// ───────────── 프레임 ─────────────

	/** 프레임 시작 */
	public static void beforeFrame() {
		if (kind.isEmpty()) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null || now() > len + 1) { stop(); return; }
		if (!FILM || kind.equals("star") || kind.equals("coaster") || shot || CamScreen.active() || kind.equals("eject") || (kind.equals("boom") || kind.equals("air")) && still == null) return;
		if (!outside) {
			before = mc.getCameraEntity();
			eye = new Marker(EntityTypes.MARKER, mc.level);
			// boom: 배 앞 오른쪽 위에서 원자로가 보이게 비스듬히 / warp: 뒤쪽 위에서 배가 나아가는 쪽으로
			// air: 식당 남쪽 문 앞에서 천장 창 쪽으로 (시야각 90 으로 찍을 것)
			Vec3 from = switch (kind) { case "boom" -> new Vec3(-38, 66, -44); case "warp" -> new Vec3(-50, 62, 84); default -> new Vec3(97.7, 7.1, 37.8); };
			Vec3 to = switch (kind) { case "boom" -> new Vec3(62, 4, 52); case "warp" -> new Vec3(92, 8, 54); default -> new Vec3(95, 9.2, 24); };
			Vec3 d = to.subtract(from);
			eye.snapTo(SHIP.x + from.x, SHIP.y + from.y, SHIP.z + from.z, (float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))));
			eye.setOldPosAndRot();
			outside = true;
			frames = 0;
			outAt = System.currentTimeMillis();
		}
		mc.setCameraEntity(eye);
	}

	/** 팔을 그리기 전 (깊이가 온전할 때) */
	private static RenderTarget fogFrame,clouds;
    private static boolean fogFailed;
    private static final Matrix4f fogInv=new Matrix4f();
    private static Vec3 fogEye=Vec3.ZERO;
    private static void stationFog(){
        if(fogFailed)return;
        var renderer=Minecraft.getInstance().gameRenderer;
        var state=renderer.gameRenderState().levelRenderState.cameraRenderState;
        var eye=kr.jurumarble.ui.StationFog.eye(state.pos);
        if(eye==null){
            if(fogFrame!=null){free(fogFrame);free(clouds);fogFrame=clouds=null;}
            return;
        }
        fogEye=eye;
        fogInv.set(state.projectionMatrix).mul(state.viewRotationMatrix).invert();
        var main=renderer.mainRenderTarget();
        int w=Math.min(640,main.width),h=Math.max(1,w*main.height/main.width);
        fogFrame=size(fogFrame,"station_scene",main.width,main.height,true);
        clouds=size(clouds,"station_clouds",w,h,false);
        fogFrame.copyColorFrom(main);fogFrame.copyDepthFrom(main);
        var noise=Minecraft.getInstance().getTextureManager().getTexture(kr.jurumarble.ui.StationFog.FIELD);
        pass(FOG,clouds,0,0,noise.getTextureView(),fogFrame.getDepthTextureView(),null,null,null);
        pass(FOG_MIX,main,0,0,view(fogFrame),fogFrame.getDepthTextureView(),view(clouds),null,null);
    }
    public static void beforeHand() {
        try{stationFog();}catch(RuntimeException e){
            fogFailed=true;
            org.slf4j.LoggerFactory.getLogger("jurumarble_ui").error("승강장 구름 렌더링 오류",e);
        }
		if (kind.isEmpty() || broken) return;
		// 60초 연출은 마을 사진에서 시작한다. 첫 프레임의 색/깊이 복사와 재질 변환을 생략한다.
		if (kind.equals("star") && len >= 59.5f && plan[2] >= 39.5f) return;
		try {
			if ((kind.equals("boom") || kind.equals("air") || kind.equals("star") || kind.equals("coaster")) && still == null) { still(); return; }
			if (kind.equals("star") || kind.equals("coaster")) return;
			if (!FILM && !ready && !kind.equals("eject")) { load(kind.equals("boom") ? 0 : kind.equals("warp") ? 1 : 2); return; }
			// 셰이더팩이 새 자리에 적응하도록 몇 장 흘려보낸 뒤 찍음
			if (outside && !shot && ++frames >= 12 && System.currentTimeMillis() - outAt > 550) film();
		} catch (RuntimeException e) { fail(e); }
	}

	/** 세상을 다 그린 뒤 */
    private static RenderTarget sanctuaryFrame,negative;

    // Retain the unclipped radiance through the shutter and diffusion pass.
    // Only the final resolve is display-referred, before drawing the HUD.
    private static RenderTarget film(RenderTarget old,int w,int h){
        if(old!=null && old.width==w && old.height==h)return old;
        free(old);
        return new TextureTarget("jurumarble_cine_light",w,h,GpuFormat.RGBA16_FLOAT,null);
    }
    private static void printFilm(RenderTarget src,RenderTarget dest,boolean lake){
        pass(PRINT,dest,lake?1:0,0,view(src),null,null,null,null);
    }
    private static void warmPrint(RenderTarget src,boolean lake){
        var dest=size(null,"resolve_sample",64,36,false);
        try{printFilm(src,dest,lake);}finally{free(dest);}
    }
    private static boolean postFailed;
    private static long exposureTime;
    private static final Matrix4f previousView=new Matrix4f(), reprojection=new Matrix4f();
    private static Vec3 eyeAtExposure=Vec3.ZERO;
    private static void sanctuaryPost(){
        double tick=SanctuarySky.filming()?SanctuarySky.fadeTick():-1;
        if(postFailed || (!SanctuarySky.canGrade() && !(tick>=496 && tick<545))){
            exposureTime=0;
            if(sanctuaryFrame!=null){free(sanctuaryFrame);sanctuaryFrame=null;}
            return;
        }
        try{
            var renderer=Minecraft.getInstance().gameRenderer;
            RenderTarget main=renderer.mainRenderTarget();
            sanctuaryFrame=size(sanctuaryFrame,"sanctuary",main.width,main.height,false);
            sanctuaryFrame.copyColorFrom(main);
            var camera=renderer.gameRenderState().levelRenderState.cameraRenderState;
            var curr=new Matrix4f(camera.projectionMatrix).mul(camera.viewRotationMatrix);
            long stamp=System.nanoTime();
            double gap=(stamp-exposureTime)*1.e-9;
            boolean cut=exposureTime==0 || gap>.18 || eyeAtExposure.distanceToSqr(camera.pos)>36;
            // Rotation only. Hand, UI and title frames are never accumulated.
            reprojection.set(previousView).mul(new Matrix4f(curr).invert());
            previousView.set(curr);
            exposureTime=stamp;eyeAtExposure=camera.pos;
            float shutter=cut?0:(float)Math.min(.66,.016/Math.max(.002,gap));
            pass(SANCTUARY_FADE,main,(float)tick,shutter,view(sanctuaryFrame),null,null,null,null);
        }catch(RuntimeException error){
            postFailed=true;
            org.slf4j.LoggerFactory.getLogger("jurumarble_ui").error("성소 화면 효과 오류",error);
        }
    }
	// 한 프레임만 작은 화면 밖 버퍼에 그린다. 실제 장면의 시계, 카메라, 스킨은 건드리지 않는다.
	private static boolean starsRequested, starsPrepared;
	public static void prepareStars() {
		if (!starsPrepared && !broken) starsRequested = true;
	}

	private static void starPass(RenderTarget target, int count, RenderTarget first, RenderTarget second, RenderTarget background) {
		Minecraft mc = Minecraft.getInstance();
		var woodland = mc.getTextureManager().getTexture(id("textures/star/trees.png")).getTextureView();
		var canopy = mc.getTextureManager().getTexture(id("textures/star/canopy.png")).getTextureView();
		var bough = mc.getTextureManager().getTexture(id("textures/star/bough.png")).getTextureView();
		var ferns = mc.getTextureManager().getTexture(id("textures/star/ferns.png")).getTextureView();
		var treeline = mc.getTextureManager().getTexture(id("textures/star/treeline.png")).getTextureView();
		var hourglass = mc.getTextureManager().getTexture(id("textures/star/hourglass.png")).getTextureView();
		var memories = mc.getTextureManager().getTexture(id("textures/star/memories.png")).getTextureView();
		pass(STAR, target, giftSeat, count, view(first), view(second), woodland, view(background), canopy, bough, ferns, treeline, hourglass, memories);
	}

	private static void warmStars() {
		starsRequested = false;
		if (starsPrepared || broken || !kind.isEmpty()) return;
		RenderTarget target = null, source = null;
		try {
			// 실제 스킨과 배경도 RGBA8 렌더 타깃이다. 다른 포맷을 쓰면 드라이버가 다시 컴파일한다.
			source = size(null, "star_sample", 320, 64, false);
			target = film(null,64,36);
			starPass(target, 1, source, source, source);
			warmPrint(target,true);
			starsPrepared = true;
		} catch (RuntimeException e) {
			org.slf4j.LoggerFactory.getLogger("jurumarble_ui").warn("별 보기 사전 준비 실패", e);
		} finally {
			free(target);
			free(source);
		}
	}

	// Compile the real train pipelines while the entrance is still closed. This pass
	// owns no boarding ticket and never exposes its output to the HUD.
	private static boolean coasterRequested;
	public static void requestCoasterWarmup(boolean requested) {
		coasterRequested = requested && !broken && kind.isEmpty();
	}

	private static void warmCoaster() {
		coasterRequested = false;
		if (broken || !kind.isEmpty() || kr.jurumarble.ui.Whorl.descending()) return;
		RenderTarget atlas = null, target = null;
		try {
			var textures = Minecraft.getInstance().getTextureManager();
			var actor = textures.getTexture(Identifier.withDefaultNamespace("textures/entity/player/wide/steve.png")).getTextureView();
			atlas = size(null, "coaster_skins", 320, 64, false);
			pass(SKINS, atlas, 5, 0, actor, actor, actor, actor, actor);
			target = film(null,64,36);
			var sky = textures.getTexture(id("textures/sanctuary/starpath.png")).getTextureView();
			var clouds = textures.getTexture(kr.jurumarble.ui.CloudPass.ID).getTextureView();
			pass(COASTER, target, 0, 8, view(atlas), view(atlas), sky, clouds, null);
            warmPrint(target,false);
		} catch (RuntimeException e) {
			org.slf4j.LoggerFactory.getLogger("jurumarble_ui").warn("열차 사전 준비 실패", e);
		} finally {
			free(target);
			free(atlas);
		}
	}

	public static void afterWorld() {
        sanctuaryPost();
		if (coasterRequested) warmCoaster();
		if (starsRequested) warmStars();
		if (kind.isEmpty() || broken) return;
		try { paint(); } catch (RuntimeException e) { fail(e); }
	}

	private static void fail(RuntimeException e) {
		broken = true;
		stop();
		org.slf4j.LoggerFactory.getLogger("jurumarble_ui").error("우주 장면 그리기 실패 → 이제부터 건너뜀", e);
	}

	private static RenderTarget size(RenderTarget t, String name, int w, int h, boolean depth) {
		if (t != null && t.width == w && t.height == h) return t;
		free(t);
		return new TextureTarget("jurumarble_cine_" + name, w, h, GpuFormat.RGBA8_UNORM, depth ? Minecraft.getInstance().gameRenderer.mainRenderTarget().getDepthTexture().getFormat() : null);
	}

	/** 지금 화면과 깊이를 grab 에 담고 카메라 값을 기억 */
	private static void grab() {
		Minecraft mc = Minecraft.getInstance();
		RenderTarget main = mc.gameRenderer.mainRenderTarget();
		grab = size(grab, "grab", main.width, main.height, true);
		grab.copyColorFrom(main);
		grab.copyDepthFrom(main);
		CameraRenderState c = mc.gameRenderer.gameRenderState().levelRenderState.cameraRenderState;
		fwd.set(c.projectionMatrix).mul(c.viewRotationMatrix);
		fwd.invert(inv);
		cam = c.pos.subtract(SHIP);
		crop = Math.min(1, (float) Math.tan(Math.toRadians(25)) * Math.abs(c.projectionMatrix.m11()));   // 시야각이 달라도 세로 50도만큼만 씀
	}

	/** 터지기 직전 화면 */
	private static void still() {
		grab();
		still = size(still, "still", grab.width, grab.height, false);
		still.copyColorFrom(grab);
		stillN = size(stillN, "still_n", grab.width, grab.height, false);
		pass(BAKE, stillN, 1, 0, grab.getColorTextureView(), grab.getDepthTextureView(), null, null, null);
	}

	/** 모드에 넣어 둔 우주선 그림 세 장을 불러와서 조각을 나눠 둠 */
	private static void load(int n) {
		inv.set(INV[n]);
		inv.invert(fwd);
		cam = EYE[n];
		crop = CROP;
		Minecraft mc = Minecraft.getInstance();
		Identifier[] id = new Identifier[3];
		GpuTextureView[] v = new GpuTextureView[5];
		String[] f = {"color", "normal", "far"};
		for (int i = 0; i < 3; i++) {
			id[i] = id("textures/cine/" + kind + "_" + f[i] + ".png");
			v[i] = mc.getTextureManager().getTexture(id[i]).getTextureView();
		}
		for (int i = 0; i < 3; i++) {
			ship[i] = size(ship[i], f[i], v[0].getWidth(0), v[0].getHeight(0), false);
			pass(BAKE, ship[i], i, 2, v);
		}
		ready = true;
		done = id;
	}

	private static Identifier[] done;   // 다 쓴 그림 (다음 프레임에 메모리에서 지움)

	private static void film() {
		grab();
		String[] n = {"color", "normal", "far"};
		for (int i = 0; i < 3; i++) {
			ship[i] = size(ship[i], n[i], grab.width, grab.height, false);
			pass(BAKE, ship[i], i, 1, grab.getColorTextureView(), grab.getDepthTextureView(), null, null, null);
		}
		shot = ready = true;
		home();
		String k = kind;
		for (int i = 0; i < 3; i++) Screenshot.grab(Minecraft.getInstance().gameDirectory, k + "_" + n[i] + ".png", ship[i], 1, c -> {});
		org.slf4j.LoggerFactory.getLogger("jurumarble_ui").info("우주선 찍음 {} INV={} EYE={} CROP={}", k, java.util.Arrays.toString(inv.get(new float[16])), cam, crop);
		free(grab);
		grab = null;
	}

	private static void paint() {
		Minecraft mc = Minecraft.getInstance();
		if (done != null && ready && now() > 0.3f) { for (Identifier i : done) mc.getTextureManager().release(i); done = null; }
		long ms = System.currentTimeMillis();
		float dt = ms - last, t = now();
		last = ms;
		if (t > 0.5f && !outside && dt < 400) {   // 버거우면 덜 촘촘하게
			slow += dt > 40 ? dt : -dt;
			slow = Math.max(0, slow);
			if (slow > 350 && scale > 0.45f) { scale *= 0.75f; slow = 0; }
		}
		RenderTarget main = mc.gameRenderer.mainRenderTarget();
		float s = Math.min(1, (kind.equals("warp") ? 1080f : 900f) / main.height) * scale;
		// 1단계 엔딩 하늘만 그리는 구간(star.fsh)에서는 가는 한글 획이 사라지지 않게 한다.
		// 작은 창은 기본 해상도까지, 큰 창은 너비 880 또는 높이 560까지만 하한을 둔다.
		if (kind.equals("star") && len >= 83.5f && plan[2] >= 50.5f && t >= 74.26f) {
			float titleScale = Math.min(880f / main.width, 560f / main.height);
			s = Math.max(s, Math.min(1f, titleScale));
		}
		int width = Math.max(64, Math.round(main.width * s));
		int height = Math.max(36, Math.round(main.height * s));
		// draw()가 기록한 뒤 paint()에서 해상도를 조절하면 예전 화면을 이번 프레임에도 사용한다.
		free(previousStarFrame);
		previousStarFrame = null;
		if ((kind.equals("star") || kind.equals("coaster")) && out != null && (out.width != width || out.height != height)) {
			previousStarFrame = out;
			out = null;
		}
		out = size(out, "out", width, height, false);
		switch (kind) {
			case "eject" -> {
				PlayerSkin k = who == null ? null : MafiaHud.skin(who);
				GpuTextureView skin = k == null ? null : mc.getTextureManager().getTexture(k.body().texturePath()).getTextureView();
				crop = 1;
				pass(EJECT, out, skin == null ? 0 : 1, k != null && k.model() == PlayerModelType.SLIM ? 1 : 0, skin, null, null, null, null);
			}
			case "boom" -> pass(BOOM, out, ready ? 1 : 0, 0, view(ship[0]), view(ship[1]), view(ship[2]), view(still), view(stillN));
			case "air" -> {
				int n = Math.min(5, crowd.size());
				skins = skins(skins, 0, 4);
				pass(AIR, out, ready ? 1 : 0, n, view(ship[0]), view(ship[1]), view(ship[2]), view(still), view(skins));
			}
			case "star" -> {
				skins = skins(skins, 0, 4);
				if (crowd.size() > 5) skins2 = skins(skins2, 5, 5);
				negative=film(negative,width,height);
				starPass(negative, Math.min(10, crowd.size()), skins, skins2 == null ? skins : skins2, still == null ? skins : still);
				printFilm(negative,out,true);
				starsPrepared = true;
			}
			case "coaster" -> {
                if(warming&&painted)break;
				skins = skins(skins, 0, 4);
				if (crowd.size() > 5) skins2 = skins(skins2, 5, 5);
				var sky = mc.getTextureManager().getTexture(id("textures/sanctuary/starpath.png")).getTextureView();
                negative=film(negative,width,height);
                pass(COASTER, negative, plan.length>4?plan[4]:0, Math.min(9, crowd.size()), view(skins), view(skins2), sky, plan.length>5?mc.getTextureManager().getTexture(kr.jurumarble.ui.CloudPass.ID).getTextureView():view(still), null);
                printFilm(negative,out,false);
                painted=true;
			}
			default -> pass(WARP, out, ready ? 1 : 0, 0, view(ship[0]), view(ship[1]), view(ship[2]), null, null);
		}
	}

	/** 스킨 다섯 장(from 번째부터)을 한 그림으로. 늦게 받아질 수 있어서 매번 */
	private static RenderTarget skins(RenderTarget to, int from, int slot) {
		Minecraft mc = Minecraft.getInstance();
		GpuTextureView[] v = new GpuTextureView[5];
		int slim = 0, n = Math.min(5, crowd.size() - from);
		for (int i = 0; i < n; i++) {
            String guest=kind.equals("coaster")?CoasterShow.guest(crowd.get(from+i)):null;
            if(guest!=null){
                v[i]=mc.getTextureManager().getTexture(Identifier.parse("minecraft:textures/entity/player/wide/"+guest+".png")).getTextureView();
                continue;
            }
			PlayerSkin k = MafiaHud.skin(crowd.get(from + i));
			v[i] = mc.getTextureManager().getTexture(k.body().texturePath()).getTextureView();
			if (k.model() == PlayerModelType.SLIM) slim |= 1 << i;
		}
		to = size(to, "skins" + from, 320, 64, false);
		skinSlot = slot;
		pass(SKINS, to, n, slim, v);
		return to;
	}
	private static int skinSlot = 4;

	private static GpuTextureView view(RenderTarget t) { return t == null ? null : t.getColorTextureView(); }

	private static void pass(RenderPipeline p, RenderTarget to, float sx, float sy, GpuTextureView... tex) {
		Minecraft mc = Minecraft.getInstance();
		int slot = p==PRINT?9:p==FOG?7:p==FOG_MIX?8:p == SANCTUARY_FADE ? 6 : p == BAKE ? (int) sx : p == SKINS ? skinSlot : 3;
		if (UBO[slot] == null) UBO[slot] = new MappableRingBuffer(() -> "jurumarble cine", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_MAP_WRITE, 128 + 64);
		MappableRingBuffer ubo = UBO[slot];
		try (var m = ubo.currentBuffer().map(false, true)) {
			boolean fog=p==FOG||p==FOG_MIX;
            Vec3 origin=fog?fogEye:cam;
			boolean preview = p == COASTER && kind.isEmpty();
			float[] cues = preview ? new float[]{2.1f, 1.18f, 17.05f, 8, 0, 1} : plan;
            Std140Builder.intoBuffer(m.data()).putMat4f(p==SANCTUARY_FADE?reprojection:fog?fogInv:inv).putMat4f(fwd)
					.putVec4(preview || (p == STAR || p == PRINT) && kind.isEmpty() ? 0f : now(), preview ? 20.85f : len, (float) to.width / to.height, at % 1000 / 10f)
					.putVec4(sx, sy, p == STAR ? wishCount : p == COASTER ? (cues.length > 5 ? cues[5] : 0) : crop, mc.options.screenEffectScale().get().floatValue())
					.putVec4((float) origin.x, (float) origin.y, (float) origin.z, wide)
					.putVec4(p == STAR || p == COASTER ? cues[0] : (float) CORE.x, p == STAR || p == COASTER ? cues[1] : (float) CORE.y, p == STAR || p == COASTER ? cues[2] : (float) CORE.z, p == STAR || p == COASTER ? cues[3] : fog ? kr.jurumarble.ui.MemoryScene.cloudCover() : 0);
		}
		GpuTextureView none = mc.getTextureManager().getTexture(Identifier.withDefaultNamespace("textures/block/black_concrete.png")).getTextureView();
		try (var r = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "jurumarble cine", to.getColorTextureView(), Optional.empty())) {
			r.setPipeline(RenderSystem.getCompiledPipeline(p));
			RenderSystem.bindDefaultUniforms(r);
			r.setUniform("Cine", ubo.currentBuffer());
			for (int i = 0; i < tex.length; i++) r.setUniform("Tex" + (char) ('A' + i), tex[i] == null ? none : tex[i], RenderSystem.getSamplerCache().getClampToEdge(p == BAKE || p == EJECT || p == SKINS ? FilterMode.NEAREST : FilterMode.LINEAR));
			r.draw(3, 1, 0, 0);
		}
		ubo.rotate();
	}

	/** 그려 둔 장면을 화면에 붙임. 아직 없으면 false */
	static boolean draw(GuiGraphicsExtractor g) {
		if (kind.isEmpty() || out == null) return false;
		((GuiBlitInvoker) g).jurumarble$blit(CamScreen.FEED, out.getColorTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR), 0, 0, g.guiWidth(), g.guiHeight(), 0, 1, 1, 0, -1);
		return true;
	}
}
