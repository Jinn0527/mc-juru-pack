package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.MenuGlass;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.PauseScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PauseScreen.class)
abstract class GlassPauseMixin {
    @Inject(method="extractBackground",at=@At("RETURN"))
    private void juru$menu(GuiGraphicsExtractor g,int x,int y,float tick,CallbackInfo ci){
        MenuGlass.pause((PauseScreen)(Object)this,g);
    }
}
