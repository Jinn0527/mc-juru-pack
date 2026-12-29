package kr.juru.frameprobe.mixin;

import kr.juru.frameprobe.FrameProbe;
import net.minecraft.client.server.IntegratedServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BooleanSupplier;

@Mixin(value = IntegratedServer.class, remap = false)
abstract class ServerTickHook {
    @Unique private long juruProbeServerStart;

    @Inject(method = "tickServer", at = @At("HEAD"), remap = false)
    private void juruProbeBeforeServerTick(BooleanSupplier time, CallbackInfo ci) {
        juruProbeServerStart = FrameProbe.serverStart();
    }

    @Inject(method = "tickServer", at = @At("RETURN"), remap = false)
    private void juruProbeAfterServerTick(BooleanSupplier time, CallbackInfo ci) {
        FrameProbe.serverEnd(juruProbeServerStart);
    }
}
