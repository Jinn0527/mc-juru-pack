package kr.jurumarble.ui.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import kr.jurumarble.ui.Tweak;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** 머리 치장템(cos_head)을 사람마다 조절한 위치·크기로 그림 */
@Mixin(CustomHeadLayer.class)
abstract class CustomHeadLayerMixin {
	@WrapOperation(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;FF)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"))
	private void jurumarble$head(ItemStackRenderState item, PoseStack pose, SubmitNodeCollector out, int light, int overlay, int outline,
								 Operation<Void> original, @Local(argsOnly = true) LivingEntityRenderState st) {
		if (st instanceof AvatarRenderState av && Tweak.head(av, pose, out, light, overlay, outline)) return;
		original.call(item, pose, out, light, overlay, outline);
	}
}
