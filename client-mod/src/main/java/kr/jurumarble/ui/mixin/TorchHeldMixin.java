package kr.jurumarble.ui.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import kr.jurumarble.ui.mafia.Torch;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** 정전 때 남의 손에 손전등이 보이게 */
@Mixin(ArmedEntityRenderState.class)
abstract class TorchHeldMixin {
	@WrapOperation(method = "extractArmedEntityRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getItemHeldByArm(Lnet/minecraft/world/entity/HumanoidArm;)Lnet/minecraft/world/item/ItemStack;"))
	private static ItemStack jurumarble$torch(LivingEntity e, HumanoidArm arm, Operation<ItemStack> original) {
		ItemStack s = arm == e.getMainArm() ? Torch.held(e) : null;
		return s != null ? s : original.call(e, arm);
	}
}
