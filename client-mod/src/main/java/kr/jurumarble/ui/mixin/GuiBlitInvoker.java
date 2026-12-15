package kr.jurumarble.ui.mixin;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** 그리기 방식을 골라서 그림 한 장 그리기 */
@Mixin(GuiGraphicsExtractor.class)
public interface GuiBlitInvoker {
	@Invoker("innerBlit")
	void jurumarble$blit(RenderPipeline p, GpuTextureView t, GpuSampler s, int x0, int y0, int x1, int y1, float u0, float u1, float v0, float v1, int color);
}
