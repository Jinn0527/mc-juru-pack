package kr.jurumarble.ui.mixin;
import kr.jurumarble.ui.MemoryScene;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
abstract class PhotoKeyMixin {
    @Inject(method="keyPress",at=@At("HEAD"),cancellable=true)
    private void juru$photoKey(long window,int action,KeyEvent event,CallbackInfo ci){
        if(MemoryScene.choose(event.key(),action))ci.cancel();
    }
}
