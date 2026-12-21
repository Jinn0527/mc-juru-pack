package kr.jurumarble.ui.mixin;

import java.util.List;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import org.joml.Matrix4fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(BlockModelRenderState.class)
public interface BlockModelBoundsAccessor {
    @Accessor("modelParts")
    List<BlockStateModelPart> jurumarble$modelParts();

    @Accessor("transformation")
    Matrix4fc jurumarble$transformation();

    @Accessor("specialRenderer")
    SpecialModelRenderer<?> jurumarble$specialRenderer();
}
