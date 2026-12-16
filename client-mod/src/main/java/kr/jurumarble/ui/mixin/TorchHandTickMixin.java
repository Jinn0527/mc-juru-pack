package kr.jurumarble.ui.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import kr.jurumarble.ui.mafia.Torch;
import net.minecraft.client.player.FirstPersonHandsAndItems;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 정전 때 내 손에 손전등이 올라오게. 찌를 때 칼은 바로 */
@Mixin(FirstPersonHandsAndItems.class)
abstract class TorchHandTickMixin {
	@Shadow private ItemStack mainHandItem;
	@Shadow private float mainHandHeight, oMainHandHeight;

	@WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getMainHandItem()Lnet/minecraft/world/item/ItemStack;"))
	private ItemStack jurumarble$torch(LocalPlayer p, Operation<ItemStack> original) {
		ItemStack s = Torch.held(p);
		return s != null ? s : original.call(p);
	}

	@Inject(method = "tick", at = @At("TAIL"))
	private void jurumarble$knife(LocalPlayer p, CallbackInfo ci) {
		ItemStack s = Torch.held(p);
		if (s == null || !Torch.isKnife(s)) return;
		mainHandItem = s;
		mainHandHeight = oMainHandHeight = 1;
	}
}
