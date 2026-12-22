package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.mafia.MafiaHud;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 마피아 게임 중 참가자 이름표·망토 숨기기 */
@Mixin(EntityRenderer.class)
abstract class MafiaNameMixin {
	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void jurumarble$name(Entity e, EntityRenderState s, float pt, CallbackInfo ci) {
		if (e instanceof Avatar && (MafiaHud.hideName(e) || kr.jurumarble.ui.MemoryScene.groupView())) { s.nameTag = null; s.scoreText = null; }
		if (e instanceof Avatar && kr.jurumarble.ui.mafia.Torch.plain(e) && s instanceof net.minecraft.client.renderer.entity.state.AvatarRenderState av) av.showCape = false;
	}
}
