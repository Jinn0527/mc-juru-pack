package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.SanctuarySky;
import net.minecraft.client.renderer.entity.EntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderer.class)
abstract class SanctuaryContactMixin {
    @Inject(method = "extractRenderState", at = @At("RETURN"))
    private void juru$train(net.minecraft.world.entity.Entity entity,
                            net.minecraft.client.renderer.entity.state.EntityRenderState state,
                            float partial, CallbackInfo ci) {
        kr.jurumarble.ui.MemoryScene.alignTrain(entity,state,partial);
    }

    @Inject(method = "extractShadow", at = @At("HEAD"), cancellable = true)
    private void juru$noBlob(CallbackInfo ci) {
        if (SanctuarySky.shadowFree()) ci.cancel();
    }
}
