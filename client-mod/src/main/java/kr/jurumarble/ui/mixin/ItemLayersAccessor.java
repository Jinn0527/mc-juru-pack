package kr.jurumarble.ui.mixin;

import net.minecraft.client.renderer.item.ItemStackRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ItemStackRenderState.class)
public interface ItemLayersAccessor {
    @Accessor("layers") ItemStackRenderState.LayerRenderState[] juru$layers();
    @Accessor("activeLayerCount") int juru$activeLayerCount();
}
