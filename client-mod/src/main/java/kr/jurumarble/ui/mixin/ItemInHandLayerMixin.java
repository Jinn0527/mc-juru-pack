package kr.jurumarble.ui.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import kr.jurumarble.ui.Tweak;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 손 치장템을 사람마다 조절한 위치·크기로 그림 (3인칭) */
@Mixin(ItemInHandLayer.class)
abstract class ItemInHandLayerMixin {
	private static float[] jurumarble$tweak(ArmedEntityRenderState st, ItemStack stack, HumanoidArm arm) {
		if (!(st instanceof AvatarRenderState av) || arm == st.mainArm) return null;   // 치장템은 왼손(보조 손)
		String key = Tweak.key(stack);
		return key == null ? null : Tweak.of(av, key);
	}

	@Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true)
	private void juru$emptyHands(ArmedEntityRenderState st, ItemStackRenderState item, ItemStack stack, HumanoidArm arm, PoseStack pose, SubmitNodeCollector out, int light, CallbackInfo ci) {
		if (st instanceof AvatarRenderState av && kr.jurumarble.ui.MemoryScene.pose(av.id)>=0) ci.cancel();
	}

	@Inject(method = "submitArmWithItem", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V", shift = At.Shift.AFTER))
	private void jurumarble$move(ArmedEntityRenderState st, ItemStackRenderState item, ItemStack stack, HumanoidArm arm, PoseStack pose, SubmitNodeCollector out, int light, CallbackInfo ci) {
		float[] v = jurumarble$tweak(st, stack, arm);
		if (v != null) Tweak.move(pose, v);
	}

	@WrapOperation(method = "submitArmWithItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"))
	private void jurumarble$size(ItemStackRenderState item, PoseStack pose, SubmitNodeCollector out, int light, int overlay, int outline, Operation<Void> original,
								 @Local(argsOnly = true) ArmedEntityRenderState st, @Local(argsOnly = true) ItemStack stack, @Local(argsOnly = true) HumanoidArm arm) {
		float[] v = jurumarble$tweak(st, stack, arm);
		if (v != null) pose.scale(v[3], v[3], v[3]);
		original.call(item, pose, out, light, overlay, outline);
	}
}
