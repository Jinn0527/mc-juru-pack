package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.SanctuaryMotion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.renderer.GameRenderer;

@Mixin(GameRenderer.class)
abstract class SanctuaryFrameMixin {
    @Inject(method="renderLevel",at=@At("RETURN"))
    private void juru$viewfinder(CallbackInfo ci){kr.jurumarble.ui.MemoryScene.afterWorld();kr.jurumarble.ui.ChatGlass.afterWorld();}

    @Inject(method="extract",at=@At("HEAD"))
    private void juru$frame(CallbackInfo ci){SanctuaryMotion.beginFrame();kr.jurumarble.ui.GlassMeter.frame();}
}
