package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.mafia.ShipSound;
import kr.jurumarble.ui.SanctuarySky;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 원자로 사보타지: 화면만 조금 떨림 (겨누는 곳은 그대로) */
@Mixin(Camera.class)
abstract class CameraShakeMixin {
    @Inject(method="calculateFov",at=@At("HEAD"),cancellable=true)
    private void juru$photoFov(float partial,org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Float> ci){
        if(kr.jurumarble.ui.MemoryScene.groupView())ci.setReturnValue(70f);
    }

	@Shadow private boolean detached;
	@Shadow protected abstract void setPosition(double x,double y,double z);
	@Shadow private float xRot;
	@Shadow private float yRot;
	@Shadow protected abstract void setRotation(float yRot, float xRot);

	@Inject(method = "alignWithEntity", at = @At("TAIL"))
	private void jurumarble$shake(float partial, CallbackInfo ci) {
		var garden=SanctuarySky.gardenView();
        if(garden!=null){
            detached=!kr.jurumarble.ui.Whorl.descending();
            setRotation(garden.yaw(),garden.pitch());
            setPosition(garden.x(),garden.y(),garden.z());
            return;
        }
        if(SanctuarySky.orbiting() || SanctuarySky.approaching()){
			var pose=SanctuarySky.orbiting()?SanctuarySky.orbit():SanctuarySky.approach(partial);
			detached=true;
			setRotation(pose.yaw(),pose.pitch());
			setPosition(pose.x(),pose.y(),pose.z());
			return;
		}
		float climb=kr.jurumarble.ui.MemoryScene.tilt();
        if(climb>0)setRotation(yRot,Math.clamp(xRot-climb*(float)Math.cos(Math.toRadians(yRot)),-89f,89f));
        var shot=kr.jurumarble.ui.VictoryView.sample();
        if (shot!=null) {
            detached=true;
            setRotation(shot.yaw(),shot.pitch());
            setPosition(shot.x(),shot.y(),shot.z());
            return;
        }
        if (kr.jurumarble.ui.GlassHud.reduceMotion) return;
        float a = ShipSound.shake(0), b = ShipSound.shake(1);
		if (a != 0 || b != 0) setRotation(yRot + a, xRot + b);
	}
}
