package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.MemoryScene;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=PlayerModel.class, priority=400)
abstract class PhotoPoseMixin {
    @Inject(method="setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V",at=@At("HEAD"))
    private void juru$pose(AvatarRenderState state,CallbackInfo ci){
        MemoryScene.preparePose((PlayerModel)(Object)this,state.id);
    }
}
