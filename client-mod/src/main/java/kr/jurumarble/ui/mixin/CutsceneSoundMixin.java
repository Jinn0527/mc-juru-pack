package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.CutsceneVolume;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.client.gui.screens.options.SoundOptionsScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SoundOptionsScreen.class)
abstract class CutsceneSoundMixin extends OptionsSubScreen {
    protected CutsceneSoundMixin(Screen parent,Options options,Component title){super(parent,options,title);}
    @Inject(method="addOptions",at=@At("HEAD"))
    private void juru$cutscene(CallbackInfo ci){list.addBig(CutsceneVolume.slider());}
}
