package kr.jurumarble.ui.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import kr.jurumarble.ui.TitleFx;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 플레이어를 그릴 때 머리 위 칭호와 신화 칭호 연출을 같이 그림 (몸에 딱 붙어 따라옴) */
@Mixin(EntityRenderer.class)
abstract class EntityRendererTitleMixin {
	@Inject(method = "submit", at = @At("TAIL"))
	private void jurumarble$title(EntityRenderState state, PoseStack pose, SubmitNodeCollector out, CameraRenderState cam, CallbackInfo ci) {
		TitleFx.submit(state, pose, out, cam);
	}
}
