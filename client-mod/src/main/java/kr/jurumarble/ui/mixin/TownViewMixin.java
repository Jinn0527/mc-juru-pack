package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.TownVisibility;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(LevelExtractor.class)
abstract class TownViewMixin {
    @Inject(method="extract",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/extract/LevelExtractor;extractVisibleEntities(Lnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/culling/Frustum;Lnet/minecraft/client/DeltaTracker;Lnet/minecraft/client/renderer/state/level/LevelRenderState;)V"))
    private void juru$beginTown(DeltaTracker ticks,Camera camera,float partial,CallbackInfo ci) {
        TownVisibility.begin(camera);
    }

    @Inject(method="extract",at=@At(value="INVOKE",shift=At.Shift.AFTER,target="Lnet/minecraft/client/renderer/extract/LevelExtractor;extractVisibleBlockEntities(Lnet/minecraft/client/Camera;FLnet/minecraft/client/renderer/state/level/LevelRenderState;)V"))
    private void juru$endTown(CallbackInfo ci) { TownVisibility.end(); }

    @Inject(method="isEntityVisible",at=@At("HEAD"),cancellable=true)
    private void juru$visible(Entity e, Frustum frustum,double x,double y,double z,float partial,long fade,
                              CallbackInfoReturnable<Boolean> cir) {
        if (TownVisibility.hidden(e,frustum,partial)) cir.setReturnValue(false);
    }
}
