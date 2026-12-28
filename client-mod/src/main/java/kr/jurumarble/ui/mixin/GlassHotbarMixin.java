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
            GlassHud.hotbar(g,x,y,w,h);
        } else if (GlassHud.active() && id.getPath().equals("hud/hotbar_selection")) {
            GlassHud.selectedSlot(g,x+2,y+1);
        } else original.call(g,pipeline,id,x,y,w,h);
    }
}
