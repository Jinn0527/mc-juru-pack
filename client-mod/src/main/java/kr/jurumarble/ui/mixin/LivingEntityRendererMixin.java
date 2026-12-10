package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.Afterimage;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** 반투명(투명화인데 나한테 보이는) 몸 색 0x26FFFFFF 를 잔상을 그리는 동안만 잔상 색으로 바꿈 */
@Mixin(LivingEntityRenderer.class)
abstract class LivingEntityRendererMixin {
	@ModifyConstant(method = "submit", constant = @Constant(intValue = 0x26FFFFFF))
	private int jurumarble$ghostTint(int original) {
		return Afterimage.tint != 0 ? Afterimage.tint : original;
	}
}
