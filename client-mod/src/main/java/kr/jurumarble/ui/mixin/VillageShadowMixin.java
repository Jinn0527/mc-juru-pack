package kr.jurumarble.ui.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import kr.jurumarble.ui.VillageRender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.shadows.ShadowRenderer", remap = false)
abstract class VillageShadowMixin {
    // Iris 1.12.3 uses halfPlaneLength for both projection and culling. Only cap
    // frustum boxes, including the outer box in the colored-light safe zone.
    // Leave the projection, near voxel box and normal terrain visibility alone.
    @ModifyExpressionValue(method = "createShadowFrustum", at = @At(value = "FIELD",
        target = "Lnet/irisshaders/iris/shadows/ShadowRenderer;halfPlaneLength:F"),
        require = 0, remap = false)
    private float juru$villageShadowRange(float distance) {
        return VillageRender.shadowRange(distance);
    }
}
