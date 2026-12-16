package kr.jurumarble.luna.mixin;

import kr.jurumarble.luna.Hull;
import net.minecraft.client.renderer.CloudRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CloudRenderer.class)
public abstract class SpaceClouds {
    @Inject(method="render(Lnet/minecraft/client/CloudStatus;Lcom/mojang/renderpearl/api/commands/RenderPass;)V",
            at=@At("HEAD"),cancellable=true)
    private void luna$skipClouds(CallbackInfo ci){
        if(Hull.spaceCamera())ci.cancel();
    }
}
