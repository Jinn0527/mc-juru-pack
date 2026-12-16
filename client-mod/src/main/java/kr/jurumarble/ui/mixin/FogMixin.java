package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.Space;
import kr.jurumarble.ui.mafia.Cine;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 우주 하늘이 보이는 동안 안개를 끔 (안 그러면 하늘 아래쪽이 안개에 묻힘) */
@Mixin(FogRenderer.class)
abstract class FogMixin {
	@Inject(method = "setupFog", at = @At("RETURN"))
	private void jurumarble$cineFog(Camera c, int far, DeltaTracker dt, float dark, ClientLevel level, CallbackInfoReturnable<FogData> ci) {
		if (!Cine.filming() && !Space.here()) return;
		FogData f = ci.getReturnValue();
		f.environmentalStart = f.renderDistanceStart = 9000;
		f.environmentalEnd = f.renderDistanceEnd = 10000;
	}
}
