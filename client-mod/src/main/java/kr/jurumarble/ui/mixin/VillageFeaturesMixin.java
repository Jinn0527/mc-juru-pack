package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.VillageProfile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(net.minecraft.client.renderer.feature.FeatureRenderDispatcher.PreparedFrame.class)
abstract class VillageFeaturesMixin {
    @Inject(method = "executeSolid", at = @At("HEAD"), require = 0)
    private void juru$beginFeatures(CallbackInfo ci) {
        VillageProfile.begin(VillageProfile.FEATURES);
    }

    @Inject(method = "executeSolid", at = @At("RETURN"), require = 0)
    private void juru$endFeatures(CallbackInfo ci) {
        VillageProfile.end(VillageProfile.FEATURES);
    }
}
