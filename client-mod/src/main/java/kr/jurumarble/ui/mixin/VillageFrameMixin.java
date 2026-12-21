package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.VillageRender;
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
}
