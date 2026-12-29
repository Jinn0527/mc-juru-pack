"""Lossless changes to Photon Town's colored shadows and local light fog."""

SHADOWS = "shaders/include/lighting/shadows/pcss.glsl"
FOG = "shaders/include/fog/lpv_fog.glsl"


def _replace(source, old, new):
    if source.count(old) != 1:
        raise ValueError(f"Unexpected Photon source near {old[:72]!r}")
    return source.replace(old, new)


def patch(name: str, data: bytes) -> bytes:
    if name not in (SHADOWS, FOG):
        return data
    source = data.decode().replace("\r\n", "\n")
    if name == SHADOWS:
        # Basic filtering: avoid the 3x3 seam test and the center fetch if
        # the color term is multiplied by zero. Equality still casts color.
        source = _replace(source, """    float depth = texelFetch(shadowtex0, texel, 0).x;
    vec3 color = texelFetch(shadowcolor0, texel, 0).rgb * 4.0;""",
                          """    if (shadow == 0.0) return vec3(0.0);
    float depth = texelFetch(shadowtex0, texel, 0).x;
    if (depth > shadow_screen_pos.z) return vec3(shadow);
    vec3 color = texelFetch(shadowcolor0, texel, 0).rgb * 4.0;""")
        # PCF: the depth step is exactly zero or one. Keep summing every
        # tap, including white taps, with the same offsets and weights.
        source = _replace(source, """        vec3 color = texelFetch(shadowcolor0, texel, 0).rgb;
        color = mix(
            vec3(1.0),
            4.0 * color,
            step(depth, shadow_screen_pos_translucent.z)
        );""", """        vec3 color = vec3(1.0);
        if (depth <= shadow_screen_pos_translucent.z) {
            color = 4.0 * texelFetch(shadowcolor0, texel, 0).rgb;
        }""")
    else:
        # In the flat part of both density profiles, both exp2 arguments
        # clamp to 0 and the underground mix is 0. Use the original function
        # once there. Keep the boundary blocks and zero half-lives on the
        # original path. Underwater coefficients are already height invariant.
        source = _replace(source, "    for (uint i = 0u; i < step_count; ++i) {",
                          """#if defined WORLD_OVERWORLD
    const float flat_bottom = SEA_LEVEL + 1.0;
    const float flat_top = min(air_fog_falloff_start.x, air_fog_falloff_start.y) - 1.0;
    const bool flat_valid = all(greaterThan(air_fog_falloff_half_life, vec2(0.0)));
    mat2x3 surface_coefficients = get_lpv_fog_coefficients(vec3(0.0, flat_bottom, 0.0));
#endif

    for (uint i = 0u; i < step_count; ++i) {""")
        source = _replace(source, """        vec3 light = sqrt(sample_lpv(dithered_position_world));
        light *= sqrt(sqrt(light));
        mat2x3 coefficients = get_lpv_fog_coefficients(dithered_position_world)
            * step_length * distance_factor; // scattering, extinction

        vec3 step_transmittance = exp(-coefficients[1]);
        vec3 step_transmitted_fraction
            = (1.0 - step_transmittance) / max(coefficients[1], eps);

        vec3 visible_scattering = step_transmitted_fraction * transmittance;

        inscattered_light += light * visible_scattering * coefficients[0];""",
                          """        vec3 light = sample_lpv(dithered_position_world);
        mat2x3 coefficients;
#if defined WORLD_OVERWORLD
        float y = dithered_position_world.y;
        if (flat_valid && y >= flat_bottom && y <= flat_top) {
            coefficients = surface_coefficients;
        } else
#endif
        {
            coefficients = get_lpv_fog_coefficients(dithered_position_world);
        }
        coefficients = coefficients * step_length * distance_factor;
        vec3 step_transmittance = exp(-coefficients[1]);

        // An unlit cell still attenuates all following samples.
        if (light != vec3(0.0)) {
            light = sqrt(light);
            light *= sqrt(sqrt(light));
            vec3 step_transmitted_fraction
                = (1.0 - step_transmittance) / max(coefficients[1], eps);
            vec3 visible_scattering = step_transmitted_fraction * transmittance;
            inscattered_light += light * visible_scattering * coefficients[0];
        }""")
    return source.replace("\n", "\r\n" if b"\r\n" in data else "\n").encode()
