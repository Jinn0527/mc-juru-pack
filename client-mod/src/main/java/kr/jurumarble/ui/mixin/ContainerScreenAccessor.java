package kr.jurumarble.ui.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** 인벤토리 창에서 (x, y) 에 있는 칸 (Ctrl+드래그 지우기용) */
@Mixin(AbstractContainerScreen.class)
public interface ContainerScreenAccessor {
	@Invoker("getHoveredSlot")
	Slot jurumarble$slotAt(double x, double y);
}
