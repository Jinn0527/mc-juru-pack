package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.CamScreen;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 보안실 CCTV: 프레임마다 카메라를 바꿔 가며 세상을 그리고, 다 그린 화면을 그 카메라 칸에 복사 */
@Mixin(GameRenderer.class)
abstract class CamFeedMixin {
	@Inject(method = "update", at = @At("HEAD"))
	private void jurumarble$camBefore(DeltaTracker dt, CallbackInfo ci) { CamScreen.beforeFrame(); }

	@Inject(method = "renderLevel", at = @At("RETURN"))
	private void jurumarble$camAfter(CallbackInfo ci) { CamScreen.afterWorld(); }

	/** CCTV 화면에 내 팔이 찍히지 않게 */
	@Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
	private void jurumarble$noHand(CallbackInfo ci) { if (CamScreen.active()) ci.cancel(); }
}
