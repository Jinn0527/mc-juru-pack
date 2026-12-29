package kr.juru.frameprobe.mixin;

import kr.juru.frameprobe.FrameProbe;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import com.mojang.blaze3d.platform.InputConstants;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = KeyboardHandler.class, remap = false)
abstract class Shortcut {
    @Unique private boolean juruProbeHeld;

    @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true, remap = false)
    private void juruProbeKey(long window, int action, KeyEvent event, CallbackInfo ci) {
        if (event.key() != InputConstants.KEY_F8) return;
        var mc = Minecraft.getInstance();
        if (window != mc.getWindow().handle()) return;
        if (action == InputConstants.PRESS) {
            int other = InputConstants.MOD_SHIFT | InputConstants.MOD_ALT | InputConstants.MOD_SUPER;
            juruProbeHeld = (event.modifiers() & InputConstants.MOD_CONTROL) != 0
                    && (event.modifiers() & other) == 0 && FrameProbe.toggle(mc);
        }
        if (juruProbeHeld) {
            if (action == InputConstants.RELEASE) juruProbeHeld = false;
            ci.cancel();
        }
    }
}
