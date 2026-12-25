package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.MenuGlass;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(net.minecraft.client.gui.components.Button.Plain.class)
abstract class GlassPauseActionMixin {
    @Inject(method="extractContents",at=@At("HEAD"),cancellable=true)
    private void juru$button(GuiGraphicsExtractor g,int x,int y,float tick,CallbackInfo ci){
        var layout=MenuGlass.current();
        if(layout!=null && layout.action((AbstractButton)(Object)this,g))ci.cancel();
    }
}
