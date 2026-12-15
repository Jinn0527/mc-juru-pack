package kr.jurumarble.ui.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Iris 1.12 부터 "셰이더 다시 불러오기" 키는 설정 파일의 디버그 옵션을 켜야만 들음 → 항상 듣게 */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.Iris", remap = false)
abstract class IrisReloadKeyMixin {
	@ModifyExpressionValue(method = "handleKeybinds", at = @At(value = "INVOKE", target = "Lnet/irisshaders/iris/config/IrisConfig;areDebugOptionsEnabled()Z"), require = 0, remap = false)
	private static boolean jurumarble$reloadKey(boolean debug) { return true; }
}
