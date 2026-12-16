package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.mafia.Steps;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 마피아 게임 중 남의 발소리는 안 들리게 */
@Mixin(ClientPacketListener.class)
abstract class StepPacketMixin {
	@Inject(method = "handleSoundEvent", at = @At("HEAD"), cancellable = true)
	private void jurumarble$mute(ClientboundSoundPacket p, CallbackInfo ci) {
		if (Steps.mute(p.getSound().value().location().getPath(), p.getSource())) ci.cancel();
	}
}
