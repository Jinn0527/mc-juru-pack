package kr.juru.frameprobe.mixin;

import kr.juru.frameprobe.FrameProbe;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = Minecraft.class, remap = false)
abstract class FrameHook {
    @Inject(method = "renderFrame", at = @At("TAIL"), remap = false)
    private void juruProbeFrame(boolean tick, CallbackInfo ci) {
        FrameProbe.frame((Minecraft) (Object) this);
    }
}
