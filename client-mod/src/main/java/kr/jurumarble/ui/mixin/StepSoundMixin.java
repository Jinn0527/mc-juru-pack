package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.mafia.Steps;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 마피아 게임 중 내 발소리를 바닥마다 다르게 */
@Mixin(Player.class)
abstract class StepSoundMixin {
	@Inject(method = "playStepSound", at = @At("HEAD"), cancellable = true)
	private void jurumarble$step(BlockPos pos, BlockState s, CallbackInfo ci) {
		if ((Object) this instanceof LocalPlayer p && Steps.play(p, pos, s)) ci.cancel();
	}
}
