package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.mafia.Torch;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 마피아 시야 제한: 너무 먼 사람은 안 그림 */
@Mixin(EntityRenderDispatcher.class)
abstract class SightMixin {
	@Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
	private void jurumarble$sight(Entity e, Frustum f, double x, double y, double z, float pt, CallbackInfoReturnable<Boolean> ci) {
		if (Torch.hidden(e)) ci.setReturnValue(false);
	}
}
