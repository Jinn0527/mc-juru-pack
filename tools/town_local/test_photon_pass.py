"""Compare R1 and R2 on synthetic inputs (Python 3.9+, pip install moderngl).

Run with --backend egl for headless Linux. Optional --timings measures isolated
OpenGL dispatches, not game frames. The fixture uses Photon functions directly
from the R1 archive. World inputs and the light volume are synthetic.
"""

import argparse
from array import array
import math
from pathlib import Path
import random
import re
import statistics
import struct
import sys
import time
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parent
sys.path.insert(0, str(ROOT.parent))
from photon_town_r2 import FOG, SHADOWS, RAY, SPEC, check_option_references, lighting_patch, reflections

COUNT = 256 * 256
COMMON = '''#version 430
layout(local_size_x=64) in;
layout(std430,binding=0) readonly buffer In {vec4 input_data[];};
layout(std430,binding=1) writeonly buffer Out {vec4 output_data[];};
#define rcp(x) (1.0/(x))
#define clamp01(x) clamp(x,0.0,1.0)
#define sqr(x) ((x)*(x))
#define max0(x) max((x),0.0)
#define pow4(x) sqr(sqr(x))
const float eps=1e-6,tau=6.2831853;
float max_of(vec3 v){return max(max(v.x,v.y),v.z);}
float linear_step(float lo,float hi,float x){return clamp01((x-lo)/(hi-lo));}
float length_squared(vec3 v){return dot(v,v);}
'''
FOG_SETUP = '''
#define VOXEL_VOLUME_SIZE 128
#define WATER_ABSORPTION_R_UNDERWATER 0.20
#define WATER_ABSORPTION_G_UNDERWATER 0.08
#define WATER_ABSORPTION_B_UNDERWATER 0.04
#define WATER_SCATTERING_UNDERWATER 0.03
#define LPV_VL_INTENSITY_OVERWORLD 1.00
#define LPV_VL_INTENSITY_UNDERGROUND 1.00
#define LPV_VL_INTENSITY_END 1.00
#define LPV_VL_INTENSITY_NETHER 1.00
#define OVERWORLD_FOG_INTENSITY 1.00
#define AIR_FOG_RAYLEIGH_FALLOFF_START 30.0
#define AIR_FOG_RAYLEIGH_FALLOFF_HALF_LIFE 30.0
#define AIR_FOG_MIE_FALLOFF_HALF_LIFE 7.0
const mat3 rec709_to_working_color=mat3(1.0);
const mat4 gbufferModelViewInverse=mat4(1.0);
const float blindness=0.,darknessFactor=0.,isotropic_phase=0.079577;
const vec3 ambient_color=vec3(.1,.2,.15);
const ivec3 voxel_volume_size=ivec3(VOXEL_VOLUME_SIZE);
vec3 cameraPosition;
int isEyeInWater;
struct Fog{vec3 rayleigh_scattering_coeff;vec3 mie_scattering_coeff;vec3 mie_extinction_coeff;};
Fog fog_params=Fog(vec3(.003,.009,.013),vec3(.02,.01,.013),vec3(.025,.015,.02));
void length_normalize(vec3 v,out vec3 d,out float l){float x=dot(v,v);float s=inversesqrt(x);d=v*s;l=x*s;}
vec3 scene_to_voxel_space(vec3 p){return p+64.;}
vec3 get_voxel_volume_center(vec3 dir){return vec3(0.0);}
uniform sampler3D volume;
vec3 read_lpv_linear(vec3 p){
    return textureLod(volume,p,0.).rgb;
}
'''
FOG_RUN = '''
void main(){
    uint i=gl_GlobalInvocationID.x;
    vec4 a=input_data[i];
    cameraPosition=vec3(2000., (i/128u)%3u==0u?(SEA_LEVEL+1.):a.y*100.+SEA_LEVEL-36.,-397.);
    isEyeInWater=int((i/128u)%7u==0u);
    vec3 endp=cameraPosition + (a.xyz-0.5)*vec3(190.,(i/128u)%2u==0u?6.:220.,190.);
    output_data[i]=vec4(get_lpv_fog_scattering(cameraPosition,endp,a.w),1.0);
}
'''
SHADOW_SETUP = '''
#define SHADOW_DISTORTION 0.83
#define SHADOW_PCF_STEPS_MIN 6
#define SHADOW_PCF_STEPS_MAX 12
#define SHADOW_PCF_STEPS_SCALE 1.0
#define shadowMapResolution 256
#define MC_SHADOW_QUALITY 1.0
uniform sampler2D shadowtex0;
uniform sampler2DShadow shadowtex1;
uniform sampler2D shadowcolor0;
'''
SHADOW_RUN = '''
void main(){
    uint i=gl_GlobalInvocationID.x;
    vec4 a=input_data[i];
    vec3 p=vec3(a.xy*0.8+0.1, a.z);
    vec3 clip=vec3((a.xy-.5)*.95,a.z);
#ifdef BASIC
        output_data[i]=vec4(shadow_basic(p),1.);
#else
        output_data[i]=vec4(shadow_pcf(p,clip,
#ifdef SHADOW_COLOR
        p,clip+vec3(.015,-.012,0.),
#endif
        .01*a.w,a.x),1.);
#endif
}
'''


SSR_SETUP = """
uniform sampler2D combined_depth_tex;
uniform sampler2D colortex4;
uniform sampler2D colortex5;
uniform sampler2D colortex7;
const mat4 combined_projection_matrix = mat4(1.0), combined_projection_matrix_inverse = mat4(1.);
const mat4 gbufferModelView = mat4(1.0);
const mat4 gbufferModelViewInverse = mat4(1.,0.,0.,0., 0.,1.,0.,0., 0.,.77,1.,0., 0.,0.,0.,1.);
const float hand_depth = .1, taau_render_scale = 1., eye_skylight = .77;
const float pi = tau * .5, half_pi = pi * .5, rcp_pi = 1. / pi;
const vec2 view_res = vec2(256.), view_pixel_size = 1. / view_res;
const vec3 cameraPosition = vec3(0.);
float min_of(vec3 v){return min(v.x,min(v.y,v.z));}
float dampen(float x){x=clamp01(x);return x*(2.-x);}
float pow12(float x){float y=pow4(x);return y*y*y;}

// Synthetic projection and previous frame offset exercise out-of-bounds hits.
vec3 view_to_screen_space(mat4 m, vec3 p, bool j){return p+vec3(0.,0.,2.);}
vec3 screen_to_view_space(mat4 m, vec3 p, bool j){return p;}
vec3 view_to_scene_space(vec3 p){return p;}
vec3 reproject_scene_space(vec3 p, bool b, bool c){return p+vec3(.09,.07,0.);}
mat2x3 air_fog_analytic(vec3 a, vec3 b, bool c, float d, float e){
    return mat2x3(vec3(.02), vec3(.8));
}
"""
SSR_RUN = """
void main(){
    uint i=gl_GlobalInvocationID.x;
    vec4 a=input_data[i];
    vec3 p=vec3(a.xy*.97+.015,a.z*.7+.15);
    vec3 view=p-vec3(0.,0.,2.);
    vec3 dir=normalize(vec3(2.*a.w-1.,.35-a.x,.3+a.z));
#ifdef DEPTH_ONLY
    vec3 hit_pos;
    bool hit=raymarch_depth_buffer(p,view,dir,a.w,intersection_steps,SSR_REFINEMENT_STEPS,hit_pos);
    output_data[i]=vec4(hit?hit_pos:vec3(0.),1.);
#else
    float skylight=a.y<.25?0.:a.y;
    output_data[i]=vec4(trace_specular_ray(p,view,p,dir,a.w,skylight,intersection_steps,SSR_REFINEMENT_STEPS,0),1.);
#endif
}
"""


def reflection_cases(archive, intersections=12):
    rays = list(shader_sources(archive, RAY))
    runner = f"const uint intersection_steps = {intersections}u;\n" + SSR_RUN
    # Photon R1 leaves final_depth undefined with zero refinement. Its zero
    # path is kept by the patch; only compare well-defined outputs at runtime.
    for n in (1, 4, 8):
        options = f"#define SSR_REFINEMENT_STEPS {n}\n#define DEPTH_ONLY\n"
        yield f"raymarch {n}", [options + SSR_SETUP + s + runner for s in rays], n == 4

    def segment(name, start, end):
        text = archive.read("shaders/include/" + name).decode()
        return text[text.index(start):text.index(end)]

    setup = SSR_SETUP
    setup += segment("utility/bicubic.glsl", "vec4 bicubic_weights", "// Source: https://gist")
    setup += segment("utility/fast_math.glsl", "float fast_acos", "vec2 fast_acos")
    setup += segment("sky/projection.glsl", "const ivec2 sky_map_res", "vec3 unproject_sky")
    sources = []
    for ray, lighting in zip(rays, shader_sources(archive, SPEC)):
        functions = lighting[lighting.index("vec3 get_sky_reflection"):lighting.index("vec3 get_specular_reflections")]
        sources.append(setup + ray + functions + runner)
    for world, sky, env in [("OVERWORLD", True, True), ("OVERWORLD", True, False),
                            ("OVERWORLD", False, True), ("NETHER", True, True)]:
        options = f"#define WORLD_{world}\n#define SSR_REFINEMENT_STEPS 4\n"
        if sky:
            options += "#define SKY_REFLECTIONS\n"
        if env:
            options += "#define ENVIRONMENT_REFLECTIONS\n"
        name = f"reflections {world} sky={sky} env={env}"
        yield name, [options + s for s in sources], sky and env and world == "OVERWORLD"


def patch(name, data):
    return reflections(name, lighting_patch(name, data))


def shader_sources(archive, name):
    original = archive.read(name)
    for data in [original, patch(name, original)]:
        text = data.decode().replace("\r", "")
        yield re.sub("^#include .*", "", text, flags=re.M)


def cases(archive, intersections=12):
    fog = list(shader_sources(archive, FOG))
    constants = archive.read("shaders/include/fog/overworld/constants.glsl").decode()
    for world in ("OVERWORLD", "NETHER", "END"):
        profiles = [(63, 7, 24)]
        if world == "OVERWORLD":
            profiles += [(-60, 7, 4), (4, 1, 32), (63, 0, 16), (63, 2, 24), (63, 64, 32)]
        for level, start, steps in profiles:
            settings = (f"#define WORLD_{world}\n#define SEA_LEVEL {level}.0\n"
                        f"#define AIR_FOG_MIE_FALLOFF_START {start}.0\n#define LPV_VL_STEPS {steps}\n")
            sources = [settings + FOG_SETUP + constants + s + FOG_RUN for s in fog]
            default = world == "OVERWORLD" and (level, start, steps) == (63, 7, 24)
            yield f"fog {world} {level}/{start}/{steps}", sources, default

    distortion = archive.read("shaders/include/lighting/shadows/distortion.glsl").decode()
    sampling = archive.read("shaders/include/utility/sampling.glsl").decode()
    setup = SHADOW_SETUP
    setup += distortion[distortion.index("float quartic_length"):distortion.index("vec3 distort_shadow_space")]
    setup += sampling[sampling.index("vec2 vogel_disc_sample"):sampling.index("vec3 uniform_sphere_sample")]
    for colored in (True, False):
        sources = []
        for s in shader_sources(archive, SHADOWS):
            offsets = s[s.index("const ivec2[9]"):s.index("vec2 blocker_search")]
            functions = s[s.index("vec3 shadow_basic"):s.index("vec3 get_filtered_shadows")]
            sources.append(("#define SHADOW_COLOR\n" if colored else "") + setup + offsets + functions + SHADOW_RUN)
        yield f"PCF colored={colored}", sources, colored
        yield f"basic colored={colored}", ["#define BASIC\n" + s for s in sources], colored

    yield from reflection_cases(archive, intersections)


def fixtures(ctx):
    rng = random.Random(2568)
    data, depths, colors, light = (array("f") for _ in range(4))
    for i in range(COUNT):
        x, y = i % 256, i // 256
        # Include depth ties and both blocked and clear regions.
        data.extend([(x+.5)/256, (y+.5)/256, .5 if y % 64 < 16 else rng.random(), rng.random()])
        depths.append(.5 if y % 2 == 0 else (1. if x < 128 else rng.random()))
        colors.extend([0.] * 3 if 20 < x < 110 and 20 < y < 110 else [rng.random() for _ in range(3)])
    for i in range(32**3):
        v = 0. if (i // 1024) % 8 < 5 else rng.random()
        light.extend([v * 1e-7, v * .0001, v * .22])
    inp = ctx.buffer(data)
    inp.bind_to_storage_buffer(0)
    depth = ctx.texture((256, 256), 1, depths, dtype="f4")
    opaque = ctx.depth_texture((256, 256), array("f", (rng.random() for _ in range(COUNT))))
    opaque.compare_func = "<="
    color = ctx.texture((256, 256), 3, colors, dtype="f4")
    volume = ctx.texture3d((32, 32, 32), 3, light, dtype="f4")
    for unit, tex in enumerate((depth, opaque, color, volume)):
        tex.use(unit)
    return inp, depth, opaque, color, volume


def compare(ctx, out, name, sources, rounds):
    shaders = [ctx.compute_shader(COMMON + s) for s in sources]
    results = []
    for shader in shaders:
        units = {"shadowtex0": 0, "shadowtex1": 1, "shadowcolor0": 2, "volume": 3,
                 "combined_depth_tex": 0, "colortex4": 2, "colortex5": 2, "colortex7": 0}
        for sampler, unit in units.items():
            if sampler in shader:
                shader[sampler].value = unit
        out.clear()
        shader.run(COUNT // 64)
        ctx.memory_barrier()
        results.append(out.read())

    a, b = [array("f", result) for result in results]
    if not all(map(math.isfinite, a)) or not all(map(math.isfinite, b)):
        raise AssertionError(f"{name}: nonfinite output")
    if max(a[::4]) <= 0 or min(a[3::4]) != 1:
        raise AssertionError(f"{name}: invalid fixture or output")
    if name.startswith("raymarch") and min(a[::4]) != 0:
        raise AssertionError(f"{name}: no missed rays")
    if results[0] != results[1]:
        delta = max(abs(x - y) for x, y in zip(a, b))
        # Some GLSL drivers lower mix(a, b, 1) to a + (b - a). Returning b
        # directly can avoid one rounding step. Only this test allows that,
        # capped at 2^-24 for normalized inputs and exact after FP16 rounding.
        if name != "reflections OVERWORLD sky=True env=True" or delta > 2**-24:
            raise AssertionError(f"{name}: output differs, max abs delta {delta}")
        changed = [(x, y) for x, y in zip(a, b) if x != y]
        if any(struct.pack("e", x) != struct.pack("e", y) for x, y in changed):
            raise AssertionError(f"{name}: rounded FP16 output differs")
        print(f"{name}: {COUNT} FP16 matches, {len(changed)} changed FP32 channels, max abs {delta:.9g}", flush=True)
    else:
        print(f"{name}: {COUNT} identical RGBA32F results", flush=True)

    if rounds:
        # Alternate order after two untimed warm-up pairs.
        # llvmpipe can return a zero or 1 ns timer query. Use the same
        # synchronized wall clock on both paths, including dispatch overhead.
        times = [[], []]
        ctx.finish()
        for r in range(rounds + 2):
            for i in (r % 2, 1 - r % 2):
                start = time.perf_counter_ns()
                shaders[i].run(COUNT // 64)
                ctx.finish()
                ns = time.perf_counter_ns() - start
                if r >= 2:
                    times[i].append(ns / 1e6)
        print(f"  synthetic dispatch+finish median over {rounds}: "
              f"R1 {statistics.median(times[0]):.3f} ms, patched {statistics.median(times[1]):.3f} ms")
    for shader in shaders:
        shader.release()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--candidate", type=Path, help="check all four R2 sources in a built ZIP")
    parser.add_argument("--backend", help="ModernGL context backend (e.g. egl)")
    parser.add_argument("--ssr-intersections", type=int, default=12, choices=range(4, 33), metavar="N",
                        help="SSR intersection steps (12 reproduces R2 evidence, 16 smooth, 8 rough)")
    parser.add_argument("--timings", type=int, default=0, help="optional paired timing rounds")
    args = parser.parse_args()
    if args.timings < 0:
        parser.error("--timings must not be negative")
    import moderngl
    opts = {"backend": args.backend} if args.backend else {}
    ctx = moderngl.create_standalone_context(require=430, **opts)
    print(ctx.info["GL_RENDERER"])
    print("SSR intersection steps:", args.ssr_intersections)
    resources = fixtures(ctx)
    out = ctx.buffer(reserve=COUNT * 16)
    out.bind_to_storage_buffer(1)
    with ZipFile(ROOT / "photon_v1.4_juru_town_r1.zip") as archive:
        if args.candidate:
            with ZipFile(args.candidate) as candidate:
                for entry in (FOG, SHADOWS, RAY, SPEC):
                    check_option_references(entry, archive.read(entry), candidate.read(entry))
                    if candidate.read(entry) != patch(entry, archive.read(entry)):
                        raise AssertionError(f"{entry} in {args.candidate} differs from patch output")
        for name, sources, timed in cases(archive, args.ssr_intersections):
            compare(ctx, out, name, sources, args.timings if timed else 0)
    for obj in resources + (out,):
        obj.release()
    ctx.release()


if __name__ == "__main__":
    main()
