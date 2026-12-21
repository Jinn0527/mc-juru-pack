package kr.jurumarble.ui.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import kr.jurumarble.ui.VillageDisplays;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EntityRenderDispatcher.class)
abstract class VillageVisibilityMixin {
    @ModifyReturnValue(method = "shouldRender", at = @At("RETURN"))
    private boolean juru$visible(boolean visible, Entity entity, Frustum frustum, double x, double y, double z, float partial) {
        return visible && VillageDisplays.visible(entity, frustum);
    }
}
