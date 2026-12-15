package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.mafia.MafiaHud;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 마피아 게임 중 접속 목록(Tab) 가리기: 죽은 사람이 목록에서 빠져서 들통나니까 */
@Mixin(PlayerTabOverlay.class)
abstract class MafiaTabMixin {
	@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
	private void jurumarble$tab(CallbackInfo ci) { if (MafiaHud.hideTab()) ci.cancel(); }
}
