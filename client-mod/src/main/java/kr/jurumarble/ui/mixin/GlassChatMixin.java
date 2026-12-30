package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.GlassHud;
import kr.jurumarble.ui.ChatRows;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.List;
import net.minecraft.world.entity.player.ChatVisiblity;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChatComponent.class)
abstract class GlassChatMixin {
    @Shadow @Final private List<GuiMessage.Line> trimmedMessages;
    @Shadow private int chatScrollbarPos;
    @Shadow @Final private List<GuiMessage> allMessages;
    @Shadow public abstract void rescaleChat();
    @Shadow public abstract void resetChatScroll();

    @Inject(method="addServerSystemMessage",at=@At("HEAD"))
    private void juru$replaceSeedList(net.minecraft.network.chat.Component message,CallbackInfo ci) {
        if (!"juru:seed_list".equals(message.getStyle().getInsertion())) return;
        if (allMessages.removeIf(m -> m.signature()==null &&
                "juru:seed_list".equals(m.content().getStyle().getInsertion()))) {
            ChatRows.clear();
            rescaleChat();
        }
        resetChatScroll();
    }

    @Shadow private double getScale() { throw new AssertionError(); }
    @Shadow private int getLineHeight() { throw new AssertionError(); }

    @Inject(method="clearMessages",at=@At("HEAD"))
    private void juru$forget(CallbackInfo ci) { ChatRows.clear(); }
    @Shadow public abstract int getLinesPerPage();

    // The same wrap width is used when vanilla builds lines, draws links and hit-tests.
    @Inject(method="getWidth()I",at=@At("RETURN"),cancellable=true)
    private void juru$width(CallbackInfoReturnable<Integer> cir) {
        if (!GlassHud.active()) return;
        int limit = GlassHud.chatWidth(Minecraft.getInstance().getWindow().getGuiScaledWidth()) - 43;
        cir.setReturnValue(Math.min(limit,cir.getReturnValueI()));
    }

    @Inject(method="getHeight()I",at=@At("RETURN"),cancellable=true)
    private void juru$height(CallbackInfoReturnable<Integer> cir) {
        if (!GlassHud.active()) return;
        var mc = Minecraft.getInstance();
        if (mc.gui.screen() instanceof ChatScreen)
            cir.setReturnValue(Math.min(cir.getReturnValueI(),GlassHud.historyHeight(mc.getWindow().getGuiScaledWidth())));
    }

    // Vanilla computes the drawing and scroll heights in two separate methods.
    @ModifyExpressionValue(method={"getLineHeight","extractRenderState(Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;IILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;)V"},
            at=@At(value="INVOKE",target="Ljava/lang/Double;doubleValue()D"))
    private double juru$spacing(double original) {
        return ChatRows.focused() ? 1.12+original*0.5 : original;
    }

    @ModifyConstant(method="lambda$extractRenderState$0",constant=@Constant(floatValue=4.0F))
    private static float juru$indent(float original) {
        if (!GlassHud.active()) return original;
        var mc = Minecraft.getInstance();
        return ChatRows.focused() ? (float)(36/mc.options.chatScale().get()) : original;
    }

    @Inject(method="extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;IIILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;Z)V",at=@At("HEAD"),cancellable=true)
    private void juru$chat(GuiGraphicsExtractor g, Font font, int tick, int mx, int my, ChatComponent.DisplayMode display, boolean insertion, CallbackInfo ci) {
        if (!GlassHud.active() || display.showRestrictedPrompt) return;
        if (GlassHud.hideOverlays()) { ci.cancel(); return; }
        if (display.foreground) {
            if (ChatRows.focused()) ChatRows.portraits(g,trimmedMessages,chatScrollbarPos,
                    Math.min(getLinesPerPage(),trimmedMessages.size()-chatScrollbarPos),getLineHeight(),(float)getScale());
            return;
        }
        if (chatScrollbarPos!=0) return;
        var mc = Minecraft.getInstance();
        if (mc.options.chatVisibility().get()==ChatVisiblity.HIDDEN || mc.gui.chatListener().queueSize()>0) return;
        ChatRows.draw(g,font,trimmedMessages,tick,getLinesPerPage(),(float)getScale());
        ci.cancel();
    }
}
