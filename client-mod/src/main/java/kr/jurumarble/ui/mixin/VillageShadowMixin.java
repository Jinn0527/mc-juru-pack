package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.VillageDisplays;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.shadows.ShadowRenderer", remap = false)
abstract class VillageShadowMixin {
    // A direct fallback avoids boxing partial and building varargs for every miss, even when off.
    @Redirect(method = "extractVisibleEntities", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/entity/EntityRenderDispatcher;extractEntity(Lnet/minecraft/world/entity/Entity;F)Lnet/minecraft/client/renderer/entity/state/EntityRenderState;"),
        require = 0, remap = false)
    private EntityRenderState juru$reuse(EntityRenderDispatcher dispatcher, Entity entity, float partial) {
        var prepared = VillageDisplays.forShadow(entity, partial);
        return prepared != null ? prepared : dispatcher.extractEntity(entity, partial);
    }
}
