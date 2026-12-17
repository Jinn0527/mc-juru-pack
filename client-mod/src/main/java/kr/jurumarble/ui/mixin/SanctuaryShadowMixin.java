package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.SanctuarySky;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.shadows.ShadowRenderer", remap = false)
abstract class SanctuaryShadowMixin {
    @Inject(method = "extractVisibleEntities", at = @At("HEAD"), cancellable = true, require = 0)
    private void juru$skipCasters(CallbackInfo ci) {
        if (SanctuarySky.shadowFree()) ci.cancel();
    }
}
