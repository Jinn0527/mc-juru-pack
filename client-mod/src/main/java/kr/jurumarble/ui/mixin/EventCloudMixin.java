package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.Space;
import net.minecraft.client.renderer.CloudRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CloudRenderer.class)
abstract class EventCloudMixin {
    @Inject(method="render(Lnet/minecraft/client/CloudStatus;Lcom/mojang/renderpearl/api/commands/RenderPass;)V",
            at=@At("HEAD"),cancellable=true)
    private void juru$clearSky(CallbackInfo ci) {
        if (Space.here()) ci.cancel();
    }
}
