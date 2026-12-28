package kr.jurumarble.ui.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.PreeditEvent;
import org.lwjgl.sdl.SDLKeyboard;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
abstract class ChatOpeningKeyMixin {
    @Shadow @Final private Minecraft minecraft;
    @Shadow private PreeditEvent lastPreeditEvent;
    @Unique private long juru$chatKeyAt;

    @Unique
    private static boolean juru$isSiot(String text) {
        return "ㅅ".equals(text) || "ᄉ".equals(text);
    }

    // SDL can deliver the IME result after key-up. A new press, even another T,
    // belongs to the user and must always be allowed to start a new syllable.
    @Inject(method="keyPress", at=@At("HEAD"))
    private void juru$nextKey(long window, int action, KeyEvent key, CallbackInfo ci) {
        if (action==InputConstants.PRESS && window==minecraft.getWindow().handle())
            juru$chatKeyAt=0;
    }

    @Inject(method="keyPress", at=@At(value="INVOKE",
            target="Lnet/minecraft/client/KeyMapping;click(Lcom/mojang/blaze3d/platform/InputConstants$Key;)V"))
    private void juru$openingChat(long window, int action, KeyEvent key, CallbackInfo ci) {
        if (key.key()!=InputConstants.KEY_T || minecraft.gui.screen()!=null
                || !minecraft.options.keyChat.matches(key)) return;
        juru$chatKeyAt=System.nanoTime();
        // Vanilla replays this cached preedit when the new EditBox takes focus.
        if (lastPreeditEvent!=null && juru$isSiot(lastPreeditEvent.fullText()))
            lastPreeditEvent=null;
    }

    @Unique
    private boolean juru$openingSiot(long window, String text, boolean commit) {
        if (juru$chatKeyAt==0 || window!=minecraft.getWindow().handle()) return false;
        var screen=minecraft.gui.screen();
        boolean match=System.nanoTime()-juru$chatKeyAt<250_000_000L
                && (screen==null || screen instanceof ChatScreen) && juru$isSiot(text);
        if (!match || commit) juru$chatKeyAt=0;
        return match;
    }

    @Inject(method="textEditing", at=@At("HEAD"), cancellable=true)
    private void juru$openingPreedit(long window, PreeditEvent event, CallbackInfo ci) {
        if (event==null || !juru$openingSiot(window,event.fullText(),false)) return;
        lastPreeditEvent=null;
        // Cancel native composition too, so the next vowel cannot join the stray consonant.
        SDLKeyboard.SDL_ClearComposition(window);
        ci.cancel();
    }

    @Inject(method="textInput", at=@At("HEAD"), cancellable=true)
    private void juru$openingCommit(long window, String text, CallbackInfo ci) {
        if (juru$openingSiot(window,text,true)) ci.cancel();
    }
}
