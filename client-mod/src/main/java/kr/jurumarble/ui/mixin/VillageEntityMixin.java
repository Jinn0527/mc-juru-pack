package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.VillageProfile;
import kr.jurumarble.ui.VillageDisplays;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(net.minecraft.client.renderer.extract.LevelExtractor.class)
abstract class VillageEntityMixin {
    @Inject(method = "extractVisibleEntities", at = @At("HEAD"), require = 0)
    private void juru$beginEntities(CallbackInfo ci) {
        VillageDisplays.mainPass(true);
        VillageProfile.begin(VillageProfile.ENTITY_PREP);
    }

    @Inject(method = "extractVisibleEntities", at = @At("RETURN"), require = 0)
    private void juru$endEntities(CallbackInfo ci) {
        VillageDisplays.mainPass(false);
        VillageProfile.end(VillageProfile.ENTITY_PREP);
    }

    @ModifyReturnValue(method = "extractEntity", at = @At("RETURN"))
    private EntityRenderState juru$capture(EntityRenderState result, Entity entity, float partial) {
        VillageDisplays.capture(entity, partial, result);
        return result;
    }
}
