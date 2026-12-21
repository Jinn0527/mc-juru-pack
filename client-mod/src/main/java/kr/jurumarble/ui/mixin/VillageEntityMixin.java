package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.VillageProfile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(net.minecraft.client.renderer.extract.LevelExtractor.class)
abstract class VillageEntityMixin {
    @Inject(method = "extractVisibleEntities", at = @At("HEAD"), require = 0)
    private void juru$beginEntities(CallbackInfo ci) {
        VillageProfile.begin(VillageProfile.ENTITY_PREP);
    }

    @Inject(method = "extractVisibleEntities", at = @At("RETURN"), require = 0)
    private void juru$endEntities(CallbackInfo ci) {
        VillageProfile.end(VillageProfile.ENTITY_PREP);
    }
}
