package kr.jurumarble.ui.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import kr.jurumarble.ui.GlassHud;
import kr.jurumarble.ui.ChatGlass;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.world.entity.player.ChatVisiblity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ChatScreen.class)
abstract class GlassInputMixin {
    @org.spongepowered.asm.mixin.injection.Inject(method="handleChatInput",at=@At("HEAD"),cancellable=true)
    private void juru$takePhoto(String text,boolean history,org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci){
        if("/성소 찰칵".equals(text.strip())){
            kr.jurumarble.ui.Album.command();
            ci.cancel();
        }
    }
    @Shadow protected EditBox input;
    @Shadow private ChatComponent.DisplayMode displayMode;

    @WrapOperation(method="extractRenderState", at=@At(value="INVOKE", target="Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V"))
    private void juru$composer(GuiGraphicsExtractor g, int x, int y, int end, int bottom, int color, Operation<Void> original) {
        var mc = Minecraft.getInstance();
        boolean glass = GlassHud.active() && !displayMode.showRestrictedPrompt
                && mc.options.chatVisibility().get() != ChatVisiblity.HIDDEN;
        int w = GlassHud.chatWidth(g.guiWidth());
        int left = glass ? 31 : 4;
        int width = glass ? w-41 : g.guiWidth()-4;
        // The vanilla EditBox handles clipping, the caret, selection, IME and long commands.
        if (input.getX()!=left || input.getWidth()!=width) {
            input.setX(left);
            input.setY(g.guiHeight()-(glass ? 14 : 12));
            input.setWidth(width);
            input.setCursorPosition(input.getCursorPosition());
        }
        if (!glass) {
            original.call(g,x,y,end,bottom,color);
            return;
        }
        int h = GlassHud.historyHeight(g.guiWidth())+64;
        int top=g.guiHeight()-h-1;
        ChatGlass.background(g,5,top,w,h,255);
        ChatGlass.icon(g,15,top+6,255);
        g.text(mc.font,"전체 채팅",31,top+8,0xfffaf9ff,false);
        g.fill(15,top+21,w-6,top+22,0x34ffffff);
        ChatGlass.inset(g,10,g.guiHeight()-22,w-10,19,255);
        ChatGlass.icon(g,15,g.guiHeight()-18,255);
    }
}
