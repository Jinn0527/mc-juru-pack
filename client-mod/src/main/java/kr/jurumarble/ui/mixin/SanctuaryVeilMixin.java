package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.SanctuarySky;
import net.minecraft.client.renderer.GlobalSettingsUniform;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(GlobalSettingsUniform.class)
abstract class SanctuaryVeilMixin {
    // Terrain does not use the menu blur slot. Negative values mark cinematic time.
    @ModifyVariable(method="update",at=@At("HEAD"),argsOnly=true,ordinal=2)
    private int juru$veilTime(int blur) {
        if (!SanctuarySky.filming() || net.minecraft.client.Minecraft.getInstance().gui.screen() != null) return blur;
        double age = SanctuarySky.sceneTick()-180;
        return age >= -10 && age < 160 ? -10000-(int)(Math.max(0,age)*1000) : blur;
    }
}
