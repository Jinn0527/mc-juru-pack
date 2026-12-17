package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.SanctuarySky;
import net.minecraft.client.gui.Gui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
abstract class SanctuaryHudMixin {
    @Inject(method="extractRenderState",at=@At("HEAD"),cancellable=true)
    private void jurumarble$construction(CallbackInfo ci){
        if(SanctuarySky.filming())ci.cancel();
    }
}
