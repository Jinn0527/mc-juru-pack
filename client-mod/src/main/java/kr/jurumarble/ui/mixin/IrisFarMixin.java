package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.Space;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 셰이더의 시야 거리 끝 안개가 우주 하늘을 덮지 않게 */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.uniforms.CameraUniforms", remap = false)
abstract class IrisFarMixin {
	@Inject(method = "getRenderDistanceInBlocks", at = @At("RETURN"), cancellable = true, require = 0)
	private static void jurumarble$far(CallbackInfoReturnable<Integer> ci) {
		int f = ci.getReturnValueI(), n = Space.far(f);
		if (n != f) ci.setReturnValue(n);
	}
}
