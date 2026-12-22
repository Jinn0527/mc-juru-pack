package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.SanctuarySky;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Hud.class)
abstract class SanctuaryHudMixin {
    @Shadow private void extractOverlayMessage(GuiGraphicsExtractor g, DeltaTracker dt) {}
    @Shadow private void extractTitle(GuiGraphicsExtractor g, DeltaTracker dt) {}

    @Inject(method="extractRenderState",at=@At("HEAD"),cancellable=true)
    private void jurumarble$construction(GuiGraphicsExtractor g, DeltaTracker dt, CallbackInfo ci){
        if(SanctuarySky.gardenHud(g) || kr.jurumarble.ui.mafia.CoasterShow.transitionHud(g)){ci.cancel();return;}
        if(!SanctuarySky.filming() && !SanctuarySky.approaching())return;
        extractOverlayMessage(g,dt);
        extractTitle(g,dt);
        ci.cancel();
    }
}
