package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.MenuGlass;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.PauseScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PauseScreen.class)
abstract class GlassPauseMixin implements MenuGlass.Owner {
    @org.spongepowered.asm.mixin.Unique private MenuGlass juru$menuLayout;
    public MenuGlass juru$layout(){return juru$menuLayout;}

    @Inject(method="init",at=@At("RETURN"))
    private void juru$place(CallbackInfo ci){
        juru$menuLayout=MenuGlass.create((PauseScreen)(Object)this);
    }

    @Inject(method="extractBackground",at=@At("RETURN"))
    private void juru$menu(GuiGraphicsExtractor g,int x,int y,float tick,CallbackInfo ci){
        if(juru$menuLayout!=null)juru$menuLayout.background(g,x,y);
    }
}
