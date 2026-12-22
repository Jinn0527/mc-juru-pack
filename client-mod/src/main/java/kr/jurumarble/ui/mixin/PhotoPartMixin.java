package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.MemoryScene;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=ModelPart.class,priority=400)
abstract class PhotoPartMixin {
    @Inject(method="translateAndRotate",at=@At("HEAD"))
    private void juru$part(com.mojang.blaze3d.vertex.PoseStack stack,CallbackInfo ci){
        MemoryScene.applyPose((ModelPart)(Object)this);
    }
}
