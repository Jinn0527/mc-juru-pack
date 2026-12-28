package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.TownVisibility;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockEntityRenderDispatcher.class)
abstract class TownBlocksMixin {
    @Inject(method="tryExtractRenderState",at=@At("HEAD"),cancellable=true)
    private void juru$decor(BlockEntity block,float partial,ModelFeatureRenderer.CrumblingOverlay breaking,
                            boolean global,CallbackInfoReturnable<BlockEntityRenderState> cir) {
        if (!global && breaking==null && TownVisibility.hidden(block)) cir.setReturnValue(null);
    }
}
