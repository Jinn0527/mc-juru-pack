package kr.jurumarble.ui.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.decoration.Mannequin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 달리기 경주 주자 마네킹 다리:
 * - 질주 표시 → 다리를 2.3배 빨리 휘두름 (바닐라는 이동 속도로 정하는데 위 한계가 있어서, 다리 위상 배율을 키움. 아기 몹이 3배 쓰는 그 값)
 * - 웅크림(스케이트보드 / 감전) → 움직여도 다리 멈춤
 */
@Mixin(LivingEntity.class)
abstract class SprintLegsMixin {
	@Inject(method = "updateWalkAnimation", at = @At("HEAD"), cancellable = true)
	private void jurumarble$sprintLegs(float moved, CallbackInfo ci) {
		LivingEntity self = (LivingEntity) (Object) this;
		if (!(self instanceof Mannequin) || !self.level().isClientSide()) return;
		if (self.getPose() == Pose.CROUCHING) {
			self.walkAnimation.update(0.0f, 0.5f, 1.0f);
			ci.cancel();
		} else if (self.isSprinting()) {
			self.walkAnimation.update(Math.min(moved * 4.0f, 1.0f), 0.6f, 2.3f);
			ci.cancel();
		}
	}
}
