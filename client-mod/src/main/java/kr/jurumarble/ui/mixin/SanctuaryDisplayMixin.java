package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.SanctuaryMotion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.renderer.entity.DisplayRenderer;
import net.minecraft.client.renderer.entity.state.DisplayEntityRenderState;
import net.minecraft.world.entity.Display;

@Mixin(DisplayRenderer.class)
abstract class SanctuaryDisplayMixin {
    @Inject(method="extractRenderState(Lnet/minecraft/world/entity/Display;Lnet/minecraft/client/renderer/entity/state/DisplayEntityRenderState;F)V",at=@At("TAIL"))
    private void juru$motion(Display entity,DisplayEntityRenderState state,float partial,CallbackInfo ci){
        SanctuaryMotion.apply(entity,state);
    }
}
