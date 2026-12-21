package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.VillageRender;
import kr.jurumarble.ui.VillageProfile;
import kr.jurumarble.ui.VillageDisplays;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class VillageFrameMixin {
    @Inject(method = "extract", at = @At("HEAD"))
    private void juru$villageFrame(CallbackInfo ci) {
        VillageRender.frame();
    }

    @Inject(method = "extract", at = @At("RETURN"))
    private void juru$extracted(CallbackInfo ci) {
        VillageProfile.extracted();
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void juru$beginRender(CallbackInfo ci) {
        VillageProfile.begin(VillageProfile.RENDER);
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void juru$endRender(CallbackInfo ci) {
        VillageProfile.end(VillageProfile.RENDER);
        VillageDisplays.finish();
    }

    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void juru$beginWorld(CallbackInfo ci) {
        VillageProfile.begin(VillageProfile.WORLD);
    }

    @Inject(method = "renderLevel", at = @At("RETURN"))
    private void juru$endWorld(CallbackInfo ci) {
        VillageProfile.end(VillageProfile.WORLD);
    }
}
