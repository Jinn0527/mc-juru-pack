package kr.jurumarble.ui;

// Photon 1.4 uses separate deferred opaque and forward translucent passes.
// Register time with Iris, leaving the user's shader archive untouched.
public final class PhotonReveal {
    private PhotonReveal() {}

    // Cover whole block faces of the prebuilt pedestal, stair arms and landing lip.
    public static final String SUPPORT = """
            vec2 juruFoot = max(abs(p.xz) - vec2(.501), vec2(0.));
            bool juruBase = (p.y <= 8.001 && (dot(juruFoot,juruFoot) <= 64.01 ||
                (min(juruFoot.x,juruFoot.y) <= 2.0 && max(juruFoot.x,juruFoot.y) <= 10.0)))
                || (p.y <= 11.001 && max(juruFoot.x,juruFoot.y) <= 6.501);
        """;
    private static final String DISTANCE = """
        uniform float juruRevealTime;
        float juruVeilDistance(vec3 world) {
            if (juruRevealTime <= 0.0) return 1000.0;
            vec3 p = world - vec3(0.0, 168.0, 18.0);
            """ + SUPPORT + """
            if (juruBase || p.y <= 2.001 || max(abs(p.x),abs(p.z)) > 45.01) return 1000.0;
            float t = juruRevealTime - 1.0;
            float wave = .47*sin(.31*p.x+.16*p.z+.09*t) + .29*sin(.44*p.z-.14*p.x-.065*t);
            return 1.0 + 38.5*clamp((t-68.0)/92.0,0.0,1.0) + wave - p.y;
        }
        """;

    public static String patch(String src) {
        String pack = "gbuffer_data_0.x = pack_unorm_2x8(base_color.rg);";
        String id = "clamp01(float(material_mask) * rcp(255.0))";
        if (src.contains(pack) && src.contains(id) && src.contains("in vec3 scene_pos;")
                && src.contains("PROGRAM_GBUFFERS_TERRAIN")) {
            return DISTANCE + src.replace(pack, """
                float juruGlow = 0.0;
                #if defined PROGRAM_GBUFFERS_TERRAIN
                    vec3 juruWorld = scene_pos + cameraPosition;
                    float juruD = juruVeilDistance(juruWorld);
                    if (juruD < 0.0) discard;
                    if (juruD < 2.5) {
                        float juruSeed = fract(sin(dot(floor(juruWorld*10.0),vec3(17.7,57.1,113.3)))*4391.7);
                        float juruRim = 1.0-smoothstep(0.0,.42,juruD);
                        juruGlow = min(1.0, exp(-1.45*juruD)*(1.0+smoothstep(.88,.99,juruSeed)));
                        base_color.rgb = mix(base_color.rgb,vec3(1.,.61,.09)+vec3(0.,.22,.33)*juruRim,juruGlow);
                        adjusted_light_levels.x = max(adjusted_light_levels.x, juruGlow);
                    }
                #endif
                """ + pack).replace(id,"(juruGlow > .58 ? 35.0/255.0 : " + id + ")");
        }
        String pos = "vec3 world_pos = position_scene + cameraPosition;";
        String fog = "vec4 fog = common_fog(length(position_scene), false);";
        if (src.contains(pos) && src.contains(fog) && src.contains("PROGRAM_GBUFFERS_WATER")) {
            return DISTANCE + src.replace(pos, pos + "\n" + """
                #ifdef PROGRAM_GBUFFERS_WATER
                float juruD = juruVeilDistance(world_pos);
                if (juruD < 0.0) discard;
                #endif
                """).replace(fog, """
                #ifdef PROGRAM_GBUFFERS_WATER
                if (juruD < 2.5) {
                    float juruGlow = exp(-1.8*juruD);
                    fragment_color.rgb += vec3(3.0,1.38,.22)*juruGlow;
                    fragment_color.a = max(fragment_color.a,juruGlow);
                }
                #endif
                """ + fog);
        }
        return src;
    }
}
