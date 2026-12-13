package kr.jurumarble.ui.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.Mannequin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 달리기 경주 주자 (서버가 질주 표시한 마네킹): 다리를 2.3배 빨리 휘두름.
 * 바닐라는 이동 속도로 다리 속도를 정하는데 위 한계(1)가 있어서 서버만으론 더 빨리 못 함 → 다리 위상 배율(positionScale)을 키움 (아기 몹이 3배 쓰는 그 값)
 */
@Mixin(LivingEntity.class)
abstract class SprintLegsMixin {
	@Inject(method = "updateWalkAnimation", at = @At("HEAD"), cancellable = true)
	private void jurumarble$sprintLegs(float moved, CallbackInfo ci) {
		LivingEntity self = (LivingEntity) (Object) this;
		if (!(self instanceof Mannequin) || !self.level().isClientSide() || !self.isSprinting()) return;
		self.walkAnimation.update(Math.min(moved * 4.0f, 1.0f), 0.6f, 2.3f);
		ci.cancel();
	}
}
