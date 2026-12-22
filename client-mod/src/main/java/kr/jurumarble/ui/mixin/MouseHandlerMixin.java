package kr.jurumarble.ui.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import kr.jurumarble.ui.MemoryScene;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 양궁 미세 조준: 활을 당겨 확대될수록 마우스가 느려져서, 다 당기면 감도가 1/10.
 * 확대 정도는 서버가 거는 이동속도 수정자(jurumarble:bow_zoom, 0 ~ -0.7)로 안다 → 양궁에서만 켜짐.
 */
@Mixin(MouseHandler.class)
abstract class MouseHandlerMixin {
    @Inject(method="onButton",at=@At("HEAD"),cancellable=true)
    private void juru$shutter(long window, MouseButtonInfo button, int action, CallbackInfo ci){
        if(MemoryScene.shutter(button.button(),action))ci.cancel();
    }

	@Unique
	private static final Identifier JURUMARBLE$ZOOM = Identifier.fromNamespaceAndPath("jurumarble", "bow_zoom");

	@WrapOperation(method = "turnPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"))
	private void jurumarble$fineAim(LocalPlayer p, double dx, double dy, Operation<Void> original) {
		AttributeInstance speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
		AttributeModifier zoom = speed == null ? null : speed.getModifier(JURUMARBLE$ZOOM);
		double k = zoom == null ? 1 : Math.pow(0.1, Math.clamp(-zoom.amount() / 0.7, 0, 1));
		original.call(p, dx * k, dy * k);
	}
}
