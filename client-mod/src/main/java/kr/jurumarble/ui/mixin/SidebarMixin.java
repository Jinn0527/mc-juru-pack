package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.SulHud;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.world.scores.Objective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 술 점수판 자리(바닐라 사이드바)에 SulHud 를 그린다. F1·연출 중 숨김은 바닐라 흐름을 그대로 따른다. */
@Mixin(Hud.class)
abstract class SidebarMixin {
	@Inject(method = "displayScoreboardSidebar", at = @At("HEAD"), cancellable = true)
	private void jurumarble$sul(GuiGraphicsExtractor g, Objective shown, CallbackInfo ci) {
		if (SulHud.draw(g, shown)) ci.cancel();
	}
}
