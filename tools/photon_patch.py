import sys,os
B=sys.argv[1]
def ed(f,*rs):
    p=os.path.join(B,'shaders',f); raw=open(p,'rb').read(); crlf=b'\r\n' in raw; s=raw.decode().replace('\r\n','\n')
    for a,b in rs:
        assert s.count(a)==1,(f,s.count(a),a[:90]); s=s.replace(a,b)
    open(p,'wb').write((s.replace('\n','\r\n') if crlf else s).encode())
# 비트로 NaN/Inf 판정 (드라이버 최적화가 isnan 을 지워도 안 속음)
ed('include/global.glsl',('float sqr(float x) { return x * x; }\n','''float sqr(float x) { return x * x; }

// [juru] bit-exact NaN/Inf test: max(x, 0.0) / isnan() are not reliable on every driver
bool is_bad(float x) { return (floatBitsToUint(x) & 0x7F800000u) == 0x7F800000u; }
bool is_bad(vec2 v) { return is_bad(v.x) || is_bad(v.y); }
bool is_bad(vec3 v) { return is_bad(v.x) || is_bad(v.y) || is_bad(v.z); }
bool is_bad(vec4 v) { return is_bad(v.xyz) || is_bad(v.w); }
float good_or(float x, float d) { return is_bad(x) ? d : x; }
vec2 good_or(vec2 v, vec2 d) { return is_bad(v) ? d : v; }
vec3 good_or(vec3 v, vec3 d) { return is_bad(v) ? d : v; }
vec4 good_or(vec4 v, vec4 d) { return is_bad(v) ? d : v; }
// farthest cloud distance that fits in a 16-bit float target (1e6 overflows to Inf)
const float clouds_far = 60000.0;
float cloud_dist(float x) { return is_bad(x) ? clouds_far : min(x, clouds_far); }
vec4 cloud_dist(vec4 v) { return vec4(cloud_dist(v.x), cloud_dist(v.y), cloud_dist(v.z), cloud_dist(v.w)); }
'''))
# 구름
ed('program/d1_clouds.fsh',('    clouds.xyz += draw_aurora(ray_dir, dither) * clouds.w;\n','''    clouds.xyz += draw_aurora(ray_dir, dither) * clouds.w;

    clouds = good_or(clouds, vec4(0.0, 0.0, 0.0, 1.0)); // [juru]
    clouds_data = vec2(cloud_dist(clouds_data.x), good_or(clouds_data.y, 0.0));
'''))
ed('program/d2_clouds_upscaling.fsh',
 ('    vec4 current = texelFetch(colortex9, src_texel, 0);\n    vec2 current_data = texelFetch(colortex10, src_texel, 0).xy;\n','''    vec4 current = good_or(texelFetch(colortex9, src_texel, 0), vec4(0.0, 0.0, 0.0, 1.0)); // [juru]
    vec2 current_data = texelFetch(colortex10, src_texel, 0).xy;
    current_data = vec2(cloud_dist(current_data.x), good_or(current_data.y, 0.0));
'''),
 ('            clouds_data.x = 1e6; // apparent distance','            clouds_data.x = clouds_far; // apparent distance'),
 ('min(min_of(samples_0), min_of(samples_1)),','min(min_of(cloud_dist(samples_0)), min_of(cloud_dist(samples_1))),'),
 ('min(min_of(samples_2), min_of(samples_3))','min(min_of(cloud_dist(samples_2)), min_of(cloud_dist(samples_3)))'),
 ('        = texture(colortex12, previous_uv_clamped * taau_render_scale).xyz;\n','''        = texture(colortex12, previous_uv_clamped * taau_render_scale).xyz;
    bool history_bad = is_bad(history) || is_bad(history_data) || is_bad(previous_uv); // [juru]
'''),
 ('    disocclusion = disocclusion || any(isnan(history));\n','    disocclusion = disocclusion || history_bad;\n'),
 ('        history.z = ambient_scattering;\n','        history_data = vec3(apparent_distance, 0.0, ambient_scattering);\n'),
 ('    clouds_data.z = mix(ambient_scattering, history_data.z, history_weight);\n','''    clouds_data.z = mix(ambient_scattering, history_data.z, history_weight);

    if (is_bad(clouds_history) || is_bad(clouds_data)) { // [juru]
        clouds_history = good_or(current, vec4(0.0, 0.0, 0.0, 1.0));
        clouds_data = vec3(clouds_far, 0.0, 0.0);
    }
'''))
ed('include/sky/clouds/sampling.glsl',
 ('        = min_of(textureGather(colortex12, uv * taau_render_scale, 0));\n    vec4 result = textureLod(colortex11, uv * taau_render_scale, ld);\n','''        = min_of(cloud_dist(textureGather(colortex12, uv * taau_render_scale, 0)));
    vec4 result = good_or(textureLod(colortex11, uv * taau_render_scale, ld), vec4(0.0, 0.0, 0.0, 1.0)); // [juru]
    if (apparent_distance < 1.0) apparent_distance = clouds_far; // no cloud can be this close
'''),
 ('= texelFetch(colortex12, ivec2(uv * view_res * taau_render_scale), 0).y;','= good_or(texelFetch(colortex12, ivec2(uv * view_res * taau_render_scale), 0).y, 0.0);'))
# 그늘(AO)
ed('program/d3_ao.fsh',
 ('    // Temporal accumulation\n','''    bent_normal = good_or(bent_normal, view_normal); // [juru]
    ao = good_or(ao, vec2(1.0, 0.0));

    // Temporal accumulation
'''),
 ('    if (clamp01(previous_screen_pos.xy) == previous_screen_pos.xy) {','''    bool history_bad = is_bad(history) || is_bad(history_data) || is_bad(previous_screen_pos); // [juru]

    if (!history_bad && clamp01(previous_screen_pos.xy) == previous_screen_pos.xy) {'''),
 ('        float history_weight = pixel_age / (pixel_age + 1.0);\n','''        pixel_age = good_or(pixel_age, 0.0); // [juru]
        float history_weight = pixel_age / (pixel_age + 1.0);
'''),
 ('    if (is_hand) {\n        ambient_history_data.x = 1.0;','''    // [juru]
    ambient = good_or(ambient, vec4(ao, view_normal.xy * 0.5 + 0.5));
    ambient_history_data = good_or(ambient_history_data, vec2(1.0 - depth, 0.0));

    if (is_hand) {
        ambient_history_data.x = 1.0;'''))
# 하늘빛
ed('program/d0_sky_map.fsh',('        sky_map = sky_map * fog[1] + fog[0];\n#endif\n    }\n','        sky_map = sky_map * fog[1] + fog[0];\n#endif\n    }\n\n    sky_map = good_or(sky_map, vec3(0.0)); // [juru]\n'))
ed('program/d4a_generate_sky_sh.csh',('        = texture(colortex4, project_sky(direction)).rgb * skylight_boost;\n','        = texture(colortex4, project_sky(direction)).rgb * skylight_boost;\n    radiance = good_or(radiance, vec3(0.0)); // [juru]\n'))
# 장면 색
ed('program/d4_deferred_shading.fsh',('        fragment_color = purkinje_shift(fragment_color, light_levels);\n    }\n}','''        fragment_color = purkinje_shift(fragment_color, light_levels);
    }

    fragment_color = good_or(fragment_color, vec3(0.0)); // [juru]
}'''))
ed('program/c0_vl.fsh',('        += get_lpv_fog_scattering(world_start_pos, world_end_pos, dither);\n#endif\n','''        += get_lpv_fog_scattering(world_start_pos, world_end_pos, dither);
#endif

    if (is_bad(fog_scattering) || is_bad(fog_transmittance)) { // [juru]
        fog_scattering = vec3(0.0);
        fog_transmittance = vec3(1.0);
    }
'''))
ed('program/c1_blend_layers.fsh',('    bloomy_fog = bloomy_fog * 0.5 + 0.5;\n#endif\n#endif\n}','    bloomy_fog = bloomy_fog * 0.5 + 0.5;\n#endif\n#endif\n\n    fragment_color = good_or(fragment_color, good_or(original_color, vec3(0.0))); // [juru]\n}'))
# TAA
ed('program/c4_taa_exposure.fsh',
 ('    history_color = max0(history_color); // Eliminate NaNs in the history\n\n    float pixel_age = texelFetch(colortex5, ivec2(previous_uv * view_res), 0).a;\n','''    bool history_bad = is_bad(history_color) || is_bad(previous_uv); // [juru]
    history_color = history_bad ? vec3(0.0) : max0(history_color);

    float pixel_age = good_or(texelFetch(colortex5, ivec2(previous_uv * view_res), 0).a, 0.0);
'''),
 ('    pixel_age\n        = max0(pixel_age * float(clamp01(previous_uv) == previous_uv) + 1.0);\n','''    pixel_age
        = max0(pixel_age * float(clamp01(previous_uv) == previous_uv) + 1.0);
    if (history_bad) pixel_age = 1.0; // [juru]
'''),
 ('    current_color = reinhard(current_color);\n    history_color = reinhard(history_color);\n\n    history_color = neighborhood_clipping(','''    current_color = good_or(current_color, history_color); // [juru]
    current_color = reinhard(current_color);
    history_color = reinhard(history_color);

    history_color = neighborhood_clipping('''),
 ('    result = vec4(current_color, pixel_age * offcenter_rejection);\n','''    current_color = good_or(current_color, vec3(0.0)); // [juru]
    result = vec4(current_color, good_or(pixel_age * offcenter_rejection, 1.0));
'''),
 ('    result = texelFetch(colortex0, texel, 0);\n','    result = good_or(texelFetch(colortex0, texel, 0), vec4(0.0, 0.0, 0.0, 1.0)); // [juru]\n'),
 ('        result.a = exposure;\n','        result.a = good_or(exposure, 1.0);\n'),
 *[(f'    vec3 {v} = texelFetch(colortex0, texel + ivec2({o}), 0).rgb;',f'    vec3 {v} = good_or(texelFetch(colortex0, texel + ivec2({o}), 0).rgb, current_hdr);') for v,o in (('a','-1, 1'),('b','0, 1'),('c','1, 1'),('d','-1, 0'),('f','1, 0'),('g','-1, -1'),('h','0, -1'),('i','1, -1'))],
 ('    // Fetch 3x3 neighborhood\n','    vec3 current_hdr = reinhard_inverse(min(current_color, vec3(0.9999))); // [juru]\n\n    // Fetch 3x3 neighborhood\n'))
