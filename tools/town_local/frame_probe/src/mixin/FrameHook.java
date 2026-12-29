package kr.juru.frameprobe.mixin;

import kr.juru.frameprobe.FrameProbe;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = Minecraft.class, remap = false)
abstract class FrameHook {
    @Inject(method = "renderFrame", at = @At("TAIL"), remap = false)
    private void juruProbeFrame(boolean tick, CallbackInfo ci) {
        FrameProbe.frame((Minecraft) (Object) this);
    }

    @Unique private long juruProbeClientStart;

    @Inject(method = "tick", at = @At("HEAD"), remap = false)
    private void juruProbeBeforeTick(CallbackInfo ci) {
        juruProbeClientStart = FrameProbe.clientStart();
    }

    @Inject(method = "tick", at = @At("RETURN"), remap = false)
    private void juruProbeAfterTick(CallbackInfo ci) {
        FrameProbe.clientEnd(juruProbeClientStart);
    }
}
