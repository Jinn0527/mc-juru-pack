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
		if (src == null) return null;
        src = kr.jurumarble.ui.PhotonReveal.patch(src);
        // Preserve Photon's voxel lighting. Discard only shadow-map geometry after voxelization.
        if(src.contains("vec3 shadow_clip_pos = project_ortho") && src.contains("update_voxel_map(material_mask)"))
            src=src.replace("bool is_top_vertex = uv.y < mc_midTexCoord.y;",
                "if(juruSanctuary){gl_Position=vec4(-1.0);return;} bool is_top_vertex = uv.y < mc_midTexCoord.y;");
        if(src.contains("vec3 get_filtered_shadows("))
            src=src.replace("sss_depth = 0.0;\n\n    float NoL", "sss_depth = 0.0; if(juruSanctuary){distance_fade=0.0;return vec3(1.0);}\n\n    float NoL");
        if(src.contains("float get_screen_space_shadows("))
            src=src.replace("// Dithering for ray offset", "if(juruSanctuary){sss_depth=0.0;return 1.0;} // Dithering for ray offset");
        if(src.contains("float border_fog(vec3 scene_pos, vec3 world_dir) {"))
            src=src.replace("float border_fog(vec3 scene_pos, vec3 world_dir) {",
                "float border_fog(vec3 scene_pos, vec3 world_dir) { if(juruSanctuary)return 1.0;");
        if(src.contains("juruSanctuary")) src="#ifndef JURU_SANCTUARY_UNIFORM\n#define JURU_SANCTUARY_UNIFORM\nuniform bool juruSanctuary;\n#endif\n"+src;
        // Photon 1.4 and the bundled Juru variant. Bypass the cached layer as well as the sky map.
        src = src.replace("vec4 read_clouds_and_aurora(vec2 uv, out float apparent_distance) {",
            "vec4 read_clouds_and_aurora(vec2 uv, out float apparent_distance) { if(juruClearSky){apparent_distance=60000.0;return vec4(0.0,0.0,0.0,1.0);}")
            .replace("float get_cloud_shadows(sampler2D cloud_shadow_map, vec3 scene_pos) {",
            "float get_cloud_shadows(sampler2D cloud_shadow_map, vec3 scene_pos) { if(juruClearSky)return 1.0;");
        if (src.contains("vec4 get_clouds_and_aurora("))
            src = src.replace("clouds_apparent_distance = 1e6;", "clouds_apparent_distance = 1e6; if(juruClearSky)return vec4(0.0,0.0,0.0,1.0);");
        if (src.contains("out vec3 fog_transmittance;") && src.contains("ivec2 fog_texel = ivec2(gl_FragCoord.xy);"))
            src = src.replace("void main() {", "void main() { if(juruClearSky){fog_scattering=vec3(0.0);fog_transmittance=vec3(1.0);return;}");
        if (src.contains("out vec4 clouds;") && src.contains("CloudsResult result = draw_clouds("))
            src = src.replace("void main() {", "void main() { if(juruClearSky){clouds=vec4(0.0,0.0,0.0,1.0);clouds_data=vec2(60000.0,0.0);return;}");
        if(src.contains("juruClearSky")) src = "#ifndef JURU_CLEAR_SKY_UNIFORM\n#define JURU_CLEAR_SKY_UNIFORM\nuniform bool juruClearSky;\n#endif\n" + src;
        String mix = "fragment_color * clouds_and_aurora.w + clouds_and_aurora.xyz";
		if (src == null || !src.contains(mix)) return src;
		String sky = src.contains("sqr(clouds_apparent_distance) < length_squared(position_view)") ? "light_levels.y"
				: src.contains("uniform float eye_skylight;") ? "eye_skylight" : null;
		if (sky == null || !src.contains("view_distance")) return src;
		return src.replace(mix, "mix(fragment_color, " + mix + ", linear_step(24.0, 96.0, view_distance) * linear_step(0.0, 0.4, " + sky + "))");
	}
}
