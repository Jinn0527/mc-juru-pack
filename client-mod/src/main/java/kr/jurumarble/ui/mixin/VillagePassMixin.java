package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.VillageProfile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(net.minecraft.client.renderer.LevelRenderer.class)
abstract class VillagePassMixin {
    @Inject(method = "executeSolid", at = @At("HEAD"), require = 0)
    private void juru$beginSolid(CallbackInfo ci) {
        VillageProfile.begin(VillageProfile.SOLID);
    }

    @Inject(method = "executeSolid", at = @At("RETURN"), require = 0)
    private void juru$endSolid(CallbackInfo ci) {
        VillageProfile.end(VillageProfile.SOLID);
    }

    @Inject(method = "executeClassicTransparency", at = @At("HEAD"), require = 0)
    private void juru$beginTransparent(CallbackInfo ci) {
        VillageProfile.begin(VillageProfile.TRANSPARENT);
    }

    @Inject(method = "executeClassicTransparency", at = @At("RETURN"), require = 0)
    private void juru$endTransparent(CallbackInfo ci) {
        VillageProfile.end(VillageProfile.TRANSPARENT);
    }
}
