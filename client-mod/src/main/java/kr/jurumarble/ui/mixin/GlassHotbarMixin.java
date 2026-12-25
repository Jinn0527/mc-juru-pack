package kr.jurumarble.ui.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import kr.jurumarble.ui.GlassHud;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Hud.class)
abstract class GlassHotbarMixin {
    @WrapOperation(method="extractItemHotbar", at=@At(value="INVOKE",target="Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V"))
    private void juru$slots(GuiGraphicsExtractor g, RenderPipeline pipeline, Identifier id, int x, int y, int w, int h, Operation<Void> original) {
        if (GlassHud.active() && id.getPath().equals("hud/hotbar")) {
            GlassHud.card(g,x-3,y-3,w+6,h+3);
            for (int i=1;i<9;i++) g.fill(x+20*i,y+3,x+20*i+1,y+18,0x25ffffff);
        } else if (GlassHud.active() && id.getPath().equals("hud/hotbar_selection")) {
            GlassHud.panel(g,x+1,y+1,22,21,2,255);
        } else original.call(g,pipeline,id,x,y,w,h);
    }
}
