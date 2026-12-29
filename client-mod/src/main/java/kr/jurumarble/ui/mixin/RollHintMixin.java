package kr.jurumarble.ui.mixin;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 큰 GUI에서 채팅과 겹치는 주사위 안내만 상단으로 옮긴다. */
@Mixin(Hud.class)
abstract class RollHintMixin {
    @Shadow private Component overlayMessageString;
    @Shadow private int overlayMessageTime;

    @Inject(method = "extractOverlayMessage", at = @At("HEAD"), cancellable = true)
    private void jurumarble$rollHint(GuiGraphicsExtractor g, DeltaTracker dt, CallbackInfo ci) {
        if (overlayMessageTime <= 0 || overlayMessageString == null
                || !"jurumarble:roll".equals(overlayMessageString.getStyle().getInsertion())) return;
        ci.cancel();
        if (kr.jurumarble.ui.SulHud.skipRollIntro(overlayMessageString)) return;
        // 바닐라 액션바의 마지막 20틱 페이드 유지
        int alpha = Math.min(255, (int) ((overlayMessageTime - dt.getGameTimeDeltaPartialTick(false)) * 255 / 20));
        if (alpha <= 0) return;
        var font = Minecraft.getInstance().font;
        int width = font.width(overlayMessageString) + 16;
        float scale = Math.min(1f, (g.guiWidth() - 16f) / width);
        g.nextStratum();
        g.pose().pushMatrix();
        g.pose().translate((int) ((g.guiWidth() - width * scale) / 2), kr.jurumarble.ui.GlassHud.active() ? 36 : 12);
        g.pose().scale(scale, scale);
        if (kr.jurumarble.ui.GlassHud.active()) kr.jurumarble.ui.GlassHud.panel(g,0,0,width,font.lineHeight+10,1,alpha);
        else {
            g.fill(0, 0, width, font.lineHeight + 10, (alpha * 9 / 10 << 24) | 0x261B17);
            g.fill(0, 0, 2, font.lineHeight + 10, (alpha << 24) | 0xFFB55C);
        }
        g.text(font, overlayMessageString, 8, 5, (alpha << 24) | 0xFFFFFF, true);
        g.pose().popMatrix();
    }
}
