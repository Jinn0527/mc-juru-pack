package kr.jurumarble.ui.mixin;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.renderer.RenderPipelines;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** 우리만의 화면 그리기 방식을 등록 (CCTV 칸) */
@Mixin(RenderPipelines.class)
public interface PipelinesAccessor {
	@Accessor("GUI_TEXTURED_SNIPPET")
	static RenderPipeline.Snippet jurumarble$guiTextured() { throw new AssertionError(); }

	@Invoker("register")
	static RenderPipeline jurumarble$register(RenderPipeline p) { throw new AssertionError(); }
}
