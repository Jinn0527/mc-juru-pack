package kr.jurumarble.ui.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Photon 은 높이 183~303 쯤을 구름층으로 봄. 우리 맵(스켈드 220, 우주선 289)이 그 안이라
 * 방 안 벽 위에 하늘(구름·노을·오로라)이 덧칠됐음 → 실내(하늘빛 없음)와 가까운 벽에는 구름을 안 섞음.
 * 셰이더 파일은 그대로 두고 Iris 가 읽을 때만 고침. Photon 에만 있는 식이라 다른 셰이더는 안 바뀜.
 */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.shaderpack.include.IncludeGraph", remap = false)
abstract class PhotonCloudMixin {
	@ModifyReturnValue(method = "readFile", at = @At("RETURN"), require = 0, remap = false)
	private static String jurumarble$indoorClouds(String src) {
		String mix = "fragment_color * clouds_and_aurora.w + clouds_and_aurora.xyz";
		if (src == null || !src.contains(mix)) return src;
		String sky = src.contains("sqr(clouds_apparent_distance) < length_squared(position_view)") ? "light_levels.y"
				: src.contains("uniform float eye_skylight;") ? "eye_skylight" : null;
		if (sky == null || !src.contains("view_distance")) return src;
		return src.replace(mix, "mix(fragment_color, " + mix + ", linear_step(24.0, 96.0, view_distance) * linear_step(0.0, 0.4, " + sky + "))");
	}
}
