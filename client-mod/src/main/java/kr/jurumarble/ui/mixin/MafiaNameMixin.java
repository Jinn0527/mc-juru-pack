package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.mafia.MafiaHud;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 마피아 게임 중 벽 너머 이름표 숨기기 */
@Mixin(EntityRenderer.class)
abstract class MafiaNameMixin {
	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void jurumarble$name(Entity e, EntityRenderState s, float pt, CallbackInfo ci) {
		if (e instanceof Player && MafiaHud.hideName(e)) { s.nameTag = null; s.scoreText = null; }
	}
}
