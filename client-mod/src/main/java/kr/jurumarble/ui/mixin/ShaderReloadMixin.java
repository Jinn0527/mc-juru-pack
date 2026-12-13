package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.PostWarm;
import net.minecraft.client.renderer.ShaderManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 리소스팩을 다시 읽으면 셰이더 캐시가 비워짐 → 화면 효과 셰이더 미리 만들기 다시 */
@Mixin(ShaderManager.class)
abstract class ShaderReloadMixin {
	@Inject(method = "apply", at = @At("TAIL"))
	private void jurumarble$afterReload(CallbackInfo ci) {
		PostWarm.request();
	}
}
