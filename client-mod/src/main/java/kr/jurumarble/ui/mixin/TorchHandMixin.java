package kr.jurumarble.ui.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import kr.jurumarble.ui.mafia.Torch;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 일인칭: 손전등을 쥔 손 (마크는 물건을 들면 손을 안 그려서, 손과 손전등을 같이 그림) */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
abstract class TorchHandMixin {
	@Shadow
	private void renderPlayerArm(PoseStack pose, SubmitNodeCollector out, int light, float low, float swing, HumanoidArm arm, PlayerRenderState p) {}

	@Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true)
	private void jurumarble$torch(PlayerRenderState p, FirstPersonHandsAndItemsRenderState hands, float pt, float xRot, InteractionHand hand, float swing, ItemStack stack, float low, PoseStack pose, SubmitNodeCollector out, int light, CallbackInfo ci) {
		if (hand != InteractionHand.MAIN_HAND || !Torch.isTorch(stack)) return;
		ci.cancel();
		HumanoidArm arm = p.avatarRenderState.mainArm;
		float f = arm == HumanoidArm.RIGHT ? 1 : -1;
		pose.pushPose();
		float off = 1 - Torch.own();   // 끄면 조금 내림
		pose.translate(0, 0.05f - off * 0.14f, 0);
		renderPlayerArm(pose, out, light, low, swing, arm, p);
		pose.popPose();
		pose.pushPose();
		pose.translate(f * 0.60f, -0.385f - low * 0.6f - off * 0.14f, -0.95f);
		pose.rotateDegrees(Axis.YP, f * 14);
		pose.rotateDegrees(Axis.XP, 8 - low * 35 - off * 14);
		pose.translate(0, 0, -0.065f);
		pose.scale(0.5f, 0.5f, 0.36f);   // 꼬리가 팔을 뚫고 나오지 않게 짧게
		hands.mainHandRenderState.submit(pose, out, light, OverlayTexture.NO_OVERLAY, 0);
		pose.popPose();
	}
}
