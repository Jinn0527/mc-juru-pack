package kr.jurumarble.ui;

import com.google.gson.JsonObject;
import kr.jurumarble.ui.mixin.ContainerScreenAccessor;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import java.util.HashSet;
import java.util.Set;

/**
 * Ctrl 누른 채 좌클릭 + 드래그: 지나간 내 인벤토리 칸(0~35)의 템을 지움.
 * 지우는 건 서버가 함 ({"op":"trash","slot":i,"item":"minecraft:dirt"}), 게임 중엔 서버가 막음.
 */
final class TrashDrag {
	private static final int CTRL = 0x2;   // GLFW_MOD_CONTROL
	private static boolean on;
	private static double lx, ly;   // 지난 마우스 위치 (빠르게 끌어도 사이 칸을 안 건너뛰게 이어서 훑음)
	private static final Set<Integer> sent = new HashSet<>();

	static void init() {
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (!(screen instanceof AbstractContainerScreen<?>) || screen instanceof CreativeModeInventoryScreen) return;
			on = false;
			ScreenMouseEvents.allowMouseClick(screen).register((s, e) -> {
				if (e.button() != 0 || (e.modifiers() & CTRL) == 0) return true;
				on = true;
				sent.clear();
				lx = e.x(); ly = e.y();
				trash(s, lx, ly);
				return false;
			});
			ScreenMouseEvents.allowMouseDrag(screen).register((s, e, dx, dy) -> {
				if (!on) return true;
				int n = (int) Math.ceil(Math.max(Math.abs(e.x() - lx), Math.abs(e.y() - ly)) / 4) + 1;
				for (int k = 1; k <= n; k++) trash(s, lx + (e.x() - lx) * k / n, ly + (e.y() - ly) * k / n);
				lx = e.x(); ly = e.y();
				return false;
			});
			ScreenMouseEvents.allowMouseRelease(screen).register((s, e) -> {
				if (!on || e.button() != 0) return true;
				on = false;
				return false;
			});
		});
	}

	private static void trash(Object screen, double x, double y) {
		Slot sl = ((ContainerScreenAccessor) screen).jurumarble$slotAt(x, y);
		if (sl == null || !(sl.container instanceof Inventory) || !sl.hasItem()) return;
		int i = sl.getContainerSlot();
		if (i < 0 || i > 35 || !sent.add(i)) return;
		JsonObject o = new JsonObject();
		o.addProperty("op", "trash");
		o.addProperty("slot", i);
		o.addProperty("item", BuiltInRegistries.ITEM.getKey(sl.getItem().getItem()).toString());
		JuruUi.send(o);
	}
}
