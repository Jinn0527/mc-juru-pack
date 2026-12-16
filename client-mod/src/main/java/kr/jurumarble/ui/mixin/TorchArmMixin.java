package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.mafia.Torch;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 손전등을 든 팔을 보는 쪽으로 뻗음 */
@Mixin(PlayerModel.class)
abstract class TorchArmMixin {
	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
	private void jurumarble$arm(AvatarRenderState st, CallbackInfo ci) {
		if (!Torch.isTorch(st.getMainHandItemStack())) return;
		PlayerModel m = (PlayerModel) (Object) this;
		Torch.arm(st, m.getArm(st.mainArm), m.head, st.mainArm == HumanoidArm.RIGHT);
	}
}
