package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.mafia.ShipSound;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 원자로 사보타지: 화면만 조금 떨림 (겨누는 곳은 그대로) */
@Mixin(Camera.class)
abstract class CameraShakeMixin {
	@Shadow private float xRot;
	@Shadow private float yRot;
	@Shadow protected abstract void setRotation(float yRot, float xRot);

	@Inject(method = "alignWithEntity", at = @At("TAIL"))
	private void jurumarble$shake(float partial, CallbackInfo ci) {
		float a = ShipSound.shake(0), b = ShipSound.shake(1);
		if (a != 0 || b != 0) setRotation(yRot + a, xRot + b);
	}
}
