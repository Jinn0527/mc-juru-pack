package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.MenuGlass;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class GlassBlurMixin {
    @Inject(method="processBlurEffect",at=@At("HEAD"),cancellable=true)
    private void juru$pauseBlur(CallbackInfo ci) {
        if (MenuGlass.blurBackground()) ci.cancel();
    }
}
