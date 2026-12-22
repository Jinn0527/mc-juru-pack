package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.SanctuaryTransfer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelLoadingScreen.class)
abstract class SanctuaryLoadingMixin {
    @Inject(method="extractRenderState",at=@At("HEAD"),cancellable=true)
    private void jurumarble$maskTransfer(GuiGraphicsExtractor g,int x,int y,float delta,CallbackInfo ci) {
        if(!SanctuaryTransfer.cover((LevelLoadingScreen)(Object)this) && !kr.jurumarble.ui.CloudPass.active())return;
        if(kr.jurumarble.ui.CloudPass.active())kr.jurumarble.ui.CloudPass.draw(g,0);
        else g.fill(0,0,g.guiWidth(),g.guiHeight(),0xFF000000);
        ci.cancel();
    }
}
