package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.VillageProfile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.shadows.ShadowCompositeRenderer", remap = false)
abstract class VillageLightMixin {
    @Inject(method = "renderAll", at = @At(value = "INVOKE",
        target = "Lnet/irisshaders/iris/pipeline/programs/ComputeProgram;dispatch(FF)V"), require = 0)
    private void juru$beginLpv(CallbackInfo ci) {
        VillageProfile.begin(VillageProfile.LPV);
    }

    @Inject(method = "renderAll", at = @At(value = "INVOKE",
        target = "Lnet/irisshaders/iris/gl/IrisRenderSystem;memoryBarrier(I)V", shift = At.Shift.AFTER), require = 0)
    private void juru$endLpv(CallbackInfo ci) {
        VillageProfile.end(VillageProfile.LPV);
    }
}
