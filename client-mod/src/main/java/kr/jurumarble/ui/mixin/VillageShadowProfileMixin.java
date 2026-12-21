package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.VillageProfile;
import kr.jurumarble.ui.VillageDisplays;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.shadows.ShadowRenderer", remap = false)
abstract class VillageShadowProfileMixin {
    @Inject(method = "renderShadows", at = @At("HEAD"), require = 0)
    private void juru$beginShadow(CallbackInfo ci) {
        VillageProfile.begin(VillageProfile.SHADOW);
    }

    @Inject(method = "renderShadows", at = @At("RETURN"), require = 0)
    private void juru$endShadow(CallbackInfo ci) {
        VillageProfile.end(VillageProfile.SHADOW);
    }

    @Inject(method = "renderShadowPass", at = @At(value = "INVOKE",
        target = "Lnet/caffeinemc/mods/sodium/client/render/SodiumWorldRenderer;scheduleTerrainUpdate()V"), require = 0)
    private void juru$beginTerrain(CallbackInfo ci) {
        VillageProfile.begin(VillageProfile.SHADOW_TERRAIN);
    }

    @Inject(method = "renderShadowPass", at = @At(value = "INVOKE",
        target = "Lnet/caffeinemc/mods/sodium/client/render/SodiumWorldRenderer;prepareChunkRendering(Lnet/caffeinemc/mods/sodium/client/render/chunk/ChunkRenderMatrices;DDD)V",
        shift = At.Shift.AFTER), require = 0)
    private void juru$endTerrain(CallbackInfo ci) {
        VillageProfile.end(VillageProfile.SHADOW_TERRAIN);
    }

    @Inject(method = "renderShadowPass", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher;prepareFrame(Lnet/minecraft/client/renderer/SubmitNodeStorage;)Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher$PreparedFrame;"), require = 0)
    private void juru$beginModels(CallbackInfo ci) {
        VillageProfile.begin(VillageProfile.SHADOW_MODELS);
    }

    @Inject(method = "renderShadowPass", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher;renderAllFeatures(Lcom/mojang/renderpearl/api/commands/RenderPass;Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher$PreparedFrame;)V",
        shift = At.Shift.AFTER), require = 0)
    private void juru$endModels(CallbackInfo ci) {
        VillageProfile.end(VillageProfile.SHADOW_MODELS);
    }

    @Inject(method = "extractVisibleEntities", at = @At("HEAD"), require = 0)
    private void juru$beginShadowEntities(CallbackInfo ci) {
        VillageDisplays.shadowPass(true);
        VillageProfile.begin(VillageProfile.SHADOW_ENTITIES);
    }

    @Inject(method = "extractVisibleEntities", at = @At("RETURN"), require = 0)
    private void juru$endShadowEntities(CallbackInfo ci) {
        VillageDisplays.shadowPass(false);
        VillageProfile.end(VillageProfile.SHADOW_ENTITIES);
    }
}
