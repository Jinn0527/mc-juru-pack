package kr.jurumarble.ui.mixin;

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

/** 우주선을 밖에서 찍는 동안만 안개를 끔 (시야 거리가 짧은 사람도 배 앞쪽까지 찍히게) */
@Mixin(FogRenderer.class)
abstract class CineFogMixin {
	@Inject(method = "setupFog", at = @At("RETURN"))
	private void jurumarble$cineFog(Camera c, int far, DeltaTracker dt, float dark, ClientLevel level, CallbackInfoReturnable<FogData> ci) {
		if (!Cine.filming()) return;
		FogData f = ci.getReturnValue();
		f.environmentalStart = f.renderDistanceStart = 9000;
		f.environmentalEnd = f.renderDistanceEnd = 10000;
	}
}
