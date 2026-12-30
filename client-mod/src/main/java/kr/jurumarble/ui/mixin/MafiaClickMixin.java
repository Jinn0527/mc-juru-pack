package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.mafia.MafiaHud;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 마피아 게임 중 클릭: 왼쪽 = 찌르기, 오른쪽 = 신고 · 환풍구 · 비상 버튼 */
@Mixin(Minecraft.class)
abstract class MafiaClickMixin {
	@Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
	private void jurumarble$stab(CallbackInfoReturnable<Boolean> cir) { if (MafiaHud.attack()) cir.setReturnValue(false); }

	@Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
	private void jurumarble$use(CallbackInfo ci) { if (kr.jurumarble.ui.Sprouts.use() || MafiaHud.use()) ci.cancel(); }
}
