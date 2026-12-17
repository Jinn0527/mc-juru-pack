package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.SanctuarySky;
import net.minecraft.client.renderer.entity.EntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderer.class)
abstract class SanctuaryContactMixin {
    @Inject(method = "extractShadow", at = @At("HEAD"), cancellable = true)
    private void juru$noBlob(CallbackInfo ci) {
        if (SanctuarySky.shadowFree()) ci.cancel();
    }
}
