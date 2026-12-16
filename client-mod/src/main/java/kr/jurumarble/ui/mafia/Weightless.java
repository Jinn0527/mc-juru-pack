package kr.jurumarble.ui.mafia;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/**
 * 산소 사보타지: 시간이 줄수록 둘레의 자잘한 물건이 바닥에서 떠오름. 고치면 한꺼번에 떨어지고 사라짐.
 * 내 화면에만 있는 가짜 물건이라 줍거나 부딪히지 않음 (자리도 사람마다 달라서 힌트가 안 됨).
 */
final class Weightless {
	private Weightless() {}

	private static final int MAX = 46, FAR = 12;
	private static final Item[] KIND = {Items.PAPER, Items.GLASS_BOTTLE, Items.PAPER, Items.BOWL, Items.BREAD, Items.FEATHER, Items.CLOCK};
	private static final List<ItemEntity> ALL = new ArrayList<>();
	private static int id = -2_020_000_000, fall;
	private static ClientLevel in;

	static void clear() {
		for (ItemEntity e : ALL) e.discard();
		ALL.clear();
		fall = 0;
	}

	static void tick(Minecraft mc) {
		if (mc.level != in) { ALL.clear(); fall = 0; in = mc.level; }
		if (mc.level == null || mc.player == null) return;
		if (!MafiaHud.playing() || !MafiaHud.now.equals("oxygen")) {
			if (ALL.isEmpty()) return;
			if (fall++ == 0) for (ItemEntity e : ALL) e.setNoGravity(false);
			if (fall == 9) MafiaHud.sound("block.glass.hit", 0.35f, 1.4f);
			if (fall > 30 || !MafiaHud.playing()) clear();
			return;
		}
		if (fall > 0) clear();
		float bad = 1 - Math.max(0, Math.min(1, MafiaHud.leftMs() / 45000f));
		RandomSource r = mc.level.getRandom();
		ALL.removeIf(e -> {
			boolean gone = e.isRemoved() || e.distanceToSqr(mc.player) > 20 * 20;
			if (gone) e.discard();
			return gone;
		});
		for (int i = 0; i < 2; i++) if (ALL.size() < 12 + (MAX - 12) * bad) spawn(mc, r);
		double t = mc.level.getGameTime() * 0.05;
		for (ItemEntity e : ALL) {   // 아주 천천히 오르며 이리저리 흐름
			double p = e.getId() * 1.7, top = mc.player.getY() + 0.5 + Math.floorMod(e.getId() * 37, 100) * 0.026;   // 물건마다 머무는 높이가 다름
			double up = Math.max(-0.01, Math.min(0.012 + 0.014 * bad, (top - e.getY()) * 0.05)) + 0.003 * Math.sin(t * 0.4 + p);
			e.setDeltaMovement(0.006 * Math.sin(t * 0.3 + p), up, 0.006 * Math.cos(t * 0.27 + p * 1.3));
		}
	}

	private static void spawn(Minecraft mc, RandomSource r) {
		double a = r.nextDouble() * Math.PI * 2, d = 1.5 + r.nextDouble() * (FAR - 1.5), x = mc.player.getX() + Math.cos(a) * d, z = mc.player.getZ() + Math.sin(a) * d;
		BlockPos p = BlockPos.containing(x, mc.player.getY() + 0.1, z);
		if (!mc.level.getBlockState(p).isAir() || !mc.level.getBlockState(p.above()).isAir() || mc.level.getBlockState(p.below()).isAir()) return;
		ItemEntity e = new ItemEntity(mc.level, x, p.getY() + 0.02, z, new ItemStack(KIND[r.nextInt(KIND.length)]), 0, 0, 0);
		e.setId(id++);
		e.setNoGravity(true);
		e.setSilent(true);
		mc.level.addEntity(e);
		ALL.add(e);
	}
}
