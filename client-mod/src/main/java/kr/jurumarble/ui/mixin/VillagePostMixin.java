package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.VillageProfile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.pipeline.IrisRenderingPipeline", remap = false)
abstract class VillagePostMixin {
    @Inject(method = "beginTranslucents", at = @At("HEAD"), require = 0)
    private void juru$beginDeferred(CallbackInfo ci) {
        VillageProfile.begin(VillageProfile.DEFERRED);
    }

    @Inject(method = "beginTranslucents", at = @At("RETURN"), require = 0)
    private void juru$endDeferred(CallbackInfo ci) {
        VillageProfile.end(VillageProfile.DEFERRED);
    }

    @Inject(method = "finalizeLevelRendering", at = @At("HEAD"), require = 0)
    private void juru$beginPost(CallbackInfo ci) {
        VillageProfile.begin(VillageProfile.POST);
    }

    @Inject(method = "finalizeLevelRendering", at = @At("RETURN"), require = 0)
    private void juru$endPost(CallbackInfo ci) {
        VillageProfile.end(VillageProfile.POST);
    }
}
