package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.mafia.Cine;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 마피아 우주 장면: 배를 밖에서 찍고, 세상을 다 그린 뒤 장면을 그려 둠 */
@Mixin(GameRenderer.class)
abstract class CineMixin {
	@Inject(method = "update", at = @At("HEAD"))
	private void jurumarble$cineBefore(DeltaTracker dt, CallbackInfo ci) { Cine.beforeFrame(); }

	@Inject(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;render3dHud(Lnet/minecraft/client/renderer/state/level/CameraRenderState;Lnet/minecraft/client/renderer/state/level/PlayerRenderState;Lnet/minecraft/client/renderer/state/OptionsRenderState;Z)V"))
	private void jurumarble$cineFilm(CallbackInfo ci) { Cine.beforeHand(); }

	@Inject(method = "renderLevel", at = @At("RETURN"))
	private void jurumarble$cineAfter(CallbackInfo ci) { Cine.afterWorld(); }

	@Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
	private void jurumarble$cineNoHand(CallbackInfo ci) { if (kr.jurumarble.ui.VictoryView.active() || Cine.filming() || kr.jurumarble.ui.SanctuarySky.scriptedCamera()) ci.cancel(); }
}
