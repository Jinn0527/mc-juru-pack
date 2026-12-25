package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.GlassHud;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.ChatVisiblity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Skip only the black background strips under focused messages; keep tags and scrollbar. */
@Mixin(targets="net.minecraft.client.gui.components.ChatComponent$DrawingFocusedGraphicsAccess")
abstract class GlassHistoryMixin {
    @Inject(method="fill",at=@At("HEAD"),cancellable=true)
    private void juru$strip(int x,int y,int right,int bottom,int color,CallbackInfo ci) {
        var mc=Minecraft.getInstance();
        if (GlassHud.active() && x==-4 && (color&0xffffff)==0 && mc.gui.chatListener().queueSize()==0
                && mc.options.chatVisibility().get()!=ChatVisiblity.HIDDEN && mc.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen)
            ci.cancel();
    }
}
