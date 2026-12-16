package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.mafia.Torch;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 정전 손전등과 김: 세상을 다 그린 화면 위에 (CCTV 칸에 복사하기 전에) */
@Mixin(value = GameRenderer.class, priority = 900)
abstract class TorchMixin {
	@Inject(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;render3dHud(Lnet/minecraft/client/renderer/state/level/CameraRenderState;Lnet/minecraft/client/renderer/state/level/PlayerRenderState;Lnet/minecraft/client/renderer/state/OptionsRenderState;Z)V"))
	private void jurumarble$depth(CallbackInfo ci) { Torch.beforeHand(); }

	@Inject(method = "renderLevel", at = @At("RETURN"))
	private void jurumarble$torch(CallbackInfo ci) { Torch.afterWorld(); }
}
