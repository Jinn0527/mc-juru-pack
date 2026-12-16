package kr.jurumarble.ui.mafia;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;

/** 마피아 게임 중 발소리: 내 것만, 바닥마다 다르게. 남의 발소리는 안 들림 (StepPacketMixin) */
public final class Steps {
	private static int wet;

	/** true 면 마크의 발소리는 안 냄 */
	public static boolean play(LocalPlayer p, BlockPos pos, BlockState s) {
		if (!MafiaHud.on) return false;
		if (MafiaHud.vent || !MafiaHud.alive) return true;
		float v = p.isSprinting() ? 1.25f : p.isCrouching() ? 0.35f : 1, r = 0.94f + p.getRandom().nextFloat() * 0.12f;
		if (Footprints.onBlood(p)) {
			wet = 5;
			MafiaHud.sound("block.honey_block.step", 0.34f * v, 0.82f * r);
			MafiaHud.sound("block.mud.step", 0.22f * v, 1.15f * r);
			return true;
		}
		String b = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
		if (has(b, "polished_andesite", "polished_deepslate", "polished_tuff", "tuff_bricks", "blackstone", "iron", "copper", "netherite", "chain")) {   // 우주선 철판: 텅텅
			MafiaHud.sound("block.netherite_block.step", 0.17f * v, 1.12f * r);
			MafiaHud.sound("block.copper.step", 0.07f * v, 0.72f * r);
		} else if (has(b, "smooth_stone", "sandstone", "tiles", "quartz", "concrete", "bricks")) MafiaHud.sound("block.deepslate_tiles.step", 0.20f * v, 1.3f * r);   // 타일: 또각
		else {
			SoundType t = s.getSoundType();
			MafiaHud.sound(t.getStepSound().location().getPath(), t.getVolume() * 0.17f * v, t.getPitch() * r);
		}
		if (wet > 0) MafiaHud.sound("block.wet_sponge.step", 0.045f * wet-- * v, 1.25f * r);   // 피 묻은 신발은 몇 걸음 더 질척
		return true;
	}

	private static boolean has(String b, String... k) {
		for (String q : k) if (b.contains(q)) return true;
		return false;
	}

	/** 서버가 알려 준 남의 발소리·착지 소리 */
	public static boolean mute(String sound, SoundSource src) {
		return MafiaHud.on && src == SoundSource.PLAYERS && (sound.endsWith(".step") || sound.endsWith(".fall") || sound.endsWith("_fall"));
	}

	private Steps() {}
}
