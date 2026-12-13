package kr.jurumarble.ui.mixin;

import com.mojang.blaze3d.pipeline.PipelineCache;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * 주루마블 화면 효과는 한 틱마다 다른 post_effect(f00, f01, …)로 바꿔 끼워서 움직임.
 * 바닐라는 post_effect 마다 셰이더를 처음부터 다시 만듦 (SPIR-V 변환 + GL 컴파일, 렌더 스레드에서 기다림)
 * → 효과가 나올 때마다 매 틱 화면이 멈칫.
 * 프레임들은 셰이더·입력이 똑같고 uniform 값만 다르므로, 같은 셰이더면 이미 만든 걸 같이 씀.
 */
@Mixin(PipelineCache.class)
abstract class PostPipelineShareMixin {
	@Shadow @Final private Map<RenderPipeline, CompiledRenderPipeline> cache;

	// 필드 초기값은 생성자 전에 clear() 가 불리는 경우가 있어 null 일 수 있음 → 쓸 때 만듦
	@Unique private Map<RenderPipeline, CompiledRenderPipeline> jurumarble$alias;
	@Unique private Map<List<Object>, CompiledRenderPipeline> jurumarble$shared;

	@Unique private static final boolean jurumarble$OFF = Boolean.getBoolean("jurumarble.noShare");   // 시험 비교용

	@Unique
	private static boolean jurumarble$ours(RenderPipeline p) {
		return !jurumarble$OFF && "jurumarble".equals(p.getLocation().getNamespace());
	}

	@Unique
	private static List<Object> jurumarble$key(RenderPipeline p) {
		// Arrays.asList: 후처리 파이프라인은 깊이 설정이 null → List.of 는 null 을 못 받아 터짐 (1.0.24 버그)
		return Arrays.asList(p.getShaders(), p.getShaderDefines(), p.getBindGroupLayouts(), p.getDepthStencilState(),
				p.getPolygonMode(), p.isCull(), p.getColorTargetStates(), p.getVertexFormatBindings(),
				p.getPrimitiveTopology(), p.pushConstantSize(), p.wantsDepthTexture());
	}

	@Inject(method = "get", at = @At("HEAD"), cancellable = true)
	private void jurumarble$shareGet(RenderPipeline p, CallbackInfoReturnable<CompiledRenderPipeline> cir) {
		if (!jurumarble$ours(p) || cache.containsKey(p)) return;
		if (jurumarble$alias == null) { jurumarble$alias = new IdentityHashMap<>(); jurumarble$shared = new HashMap<>(); }
		CompiledRenderPipeline a = jurumarble$alias.get(p);
		if (a != null && !a.isClosed()) { cir.setReturnValue(a); return; }
		CompiledRenderPipeline s = jurumarble$shared.get(jurumarble$key(p));
		if (s != null && !s.isClosed()) { jurumarble$alias.put(p, s); cir.setReturnValue(s); }
	}

	@Inject(method = "get", at = @At("RETURN"))
	private void jurumarble$shareStore(RenderPipeline p, CallbackInfoReturnable<CompiledRenderPipeline> cir) {
		CompiledRenderPipeline r = cir.getReturnValue();
		if (r != null && jurumarble$ours(p) && jurumarble$shared != null) jurumarble$shared.putIfAbsent(jurumarble$key(p), r);
	}

	/** 같이 쓰던 것은 원래 주인(cache 안)만 닫음. 별칭은 버리기만 */
	@Inject(method = "clear", at = @At("HEAD"))
	private void jurumarble$shareClear(CallbackInfo ci) {
		if (jurumarble$alias != null) jurumarble$alias.clear();
		if (jurumarble$shared != null) jurumarble$shared.clear();
	}
}
