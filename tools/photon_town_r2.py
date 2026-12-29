"""Build Photon Town R2 from the bundled Photon release. Python 3.9+."""
import argparse
from pathlib import Path
from zipfile import ZipFile
from photon_town import ROOT, change, patch as town_patch
from photon_pass import FOG, SHADOWS, patch as lighting_patch

NAME = "photon_v1.4_juru_town_r2.zip"
RAY = "shaders/include/misc/raytracer.glsl"
SPEC = "shaders/include/lighting/specular_lighting.glsl"
R2_FILES = frozenset([FOG, SHADOWS, RAY, SPEC])


def reflections(name, data):
    if name not in (RAY, SPEC):
        return data
    source = data.decode().replace("\r\n", "\n")
    if name == RAY:
        # The first refinement runs on the exact texel that just passed
        # the exact same hit test. Reuse both results. Keep the original
        # path when the user has disabled refinement.
        source = change(source, "    bool hit = false;", """    bool hit = false;
#if SSR_REFINEMENT_STEPS > 0
    float hit_depth;
#endif""")
        source = change(source, "            hit = true;", """#if SSR_REFINEMENT_STEPS > 0
            hit_depth = depth;
#endif
            hit = true;""")
        source = change(source, """    float final_depth;

    for (int i = 0; i < refinement_step_count; ++i) {""", """#if SSR_REFINEMENT_STEPS > 0
    // Same position and depth predicate as the successful intersection.
    float final_depth = hit_depth;
    ray_step *= 0.5;
    ray_pos -= ray_step;
    for (int i = 1; i < refinement_step_count; ++i) {
#else
    float final_depth;
    for (int i = 0; i < refinement_step_count; ++i) {
#endif""")
    else:
        # The overworld bicubic uses explicit LOD. Do not move the other
        # dimensions' implicit-derivative lookup into a nonuniform branch.
        source = change(source, "    return bicubic_filter(colortex4, project_sky(ray_dir)).rgb", """    if (skylight_falloff == 0.0) return vec3(0.0);
    return bicubic_filter(colortex4, project_sky(ray_dir)).rgb""")
        source = change(source, """#ifdef SKY_REFLECTIONS
    vec3 sky_reflection = get_sky_reflection(ray_dir, skylight, hit_pos);""", """#if defined SKY_REFLECTIONS && defined WORLD_OVERWORLD
    // Defer the four explicit-LOD samples until the sky has nonzero weight.
    #define JURU_SKY_TERM get_sky_reflection(ray_dir, skylight, hit_pos)
#elif defined SKY_REFLECTIONS
    vec3 sky_reflection = get_sky_reflection(ray_dir, skylight, hit_pos);""")
        source = change(source, """    const vec3 sky_reflection = vec3(0.0);
#endif""", """    const vec3 sky_reflection = vec3(0.0);
#endif
#ifndef JURU_SKY_TERM
    #define JURU_SKY_TERM sky_reflection
#endif""")
        source = change(source, "            return sky_reflection;", "            return JURU_SKY_TERM;")
        source = change(source, """        return mix(sky_reflection, reflection, border_attenuation);
    } else {
        return sky_reflection;
    }""", """#if defined WORLD_OVERWORLD && defined SKY_REFLECTIONS
        if (border_attenuation == 1.0) return reflection;
#endif
        return mix(JURU_SKY_TERM, reflection, border_attenuation);
    } else {
        return JURU_SKY_TERM;
    }
#undef JURU_SKY_TERM""")
    return source.replace("\n", "\r\n" if b"\r\n" in data else "\n").encode()


def patch(name, data):
    return reflections(name, lighting_patch(name, town_patch(name, data)))


def build(source, dest):
    dest.parent.mkdir(parents=True, exist_ok=True)
    changed = set()
    with ZipFile(source) as src:
        if len(src.namelist()) != len(set(src.namelist())) or "LICENSE" not in src.namelist():
            raise ValueError("Expected Photon with unique entries and LICENSE")
        files = []
        for entry in src.infolist():
            data = src.read(entry)
            updated = patch(entry.filename, data)
            if data != updated:
                changed.add(entry.filename)
            files.append((entry, updated))
        if len(changed) != 9 or not R2_FILES.issubset(changed):
            raise ValueError(f"Unexpected source revision: {changed}")
    with ZipFile(dest, "x") as result:
        for entry, data in files:
            result.writestr(entry, data)
    with ZipFile(dest) as verify:
        if verify.testzip() is not None:
            raise ValueError("Invalid shader archive")
    print(dest, sorted(changed))


if __name__ == "__main__":
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("--source", type=Path, default=ROOT/"modpack/overrides/shaderpacks/photon_v1.4_juru.zip")
    cli.add_argument("--out", type=Path, default=ROOT/"tools/town_local"/NAME)
    args = cli.parse_args()
    build(args.source, args.out)
