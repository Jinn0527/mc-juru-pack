"""Run R2.1 and R3 PCF on identical synthetic inputs using ModernGL (GL 4.3).

Use --backend egl for headless Linux. --timings measures synchronized dispatches,
including the CPU/driver overhead. These are not Minecraft frame times.
"""
import argparse
from array import array
import math
from pathlib import Path
import statistics
import time
from zipfile import ZipFile

from test_photon_pass import COMMON, COUNT, SHADOW_SETUP, SHADOW_RUN, fixtures
from photon_town_r3 import BASE_NAME, LOCAL, NAME, SHADOWS, patch


def sources(base, candidate):
    if candidate.namelist() != base.namelist():
        raise AssertionError("Shader entries differ")
    for name in base.namelist():
        data = base.read(name)
        if candidate.read(name) != (patch(data) if name == SHADOWS else data):
            raise AssertionError(f"Unexpected content: {name}")
    distortion = base.read("shaders/include/lighting/shadows/distortion.glsl").decode()
    sampling = base.read("shaders/include/utility/sampling.glsl").decode()
    setup = SHADOW_SETUP
    setup += distortion[distortion.index("float quartic_length"):distortion.index("vec3 distort_shadow_space")]
    setup += sampling[sampling.index("vec2 vogel_disc_sample"):sampling.index("vec3 uniform_sphere_sample")]
    for archive in (base, candidate):
        source = archive.read(SHADOWS).decode()
        constants = source[source.index("const ivec2[9]"):source.index("vec2 blocker_search")]
        pcf = source[source.index("vec3 shadow_pcf"):source.index("vec3 get_filtered_shadows")]
        yield setup + constants + pcf + SHADOW_RUN


def compare(ctx, shaders, out, case, colored, rounds):
    results = []
    for program in shaders:
        out.clear()
        program.run(COUNT // 64)
        ctx.memory_barrier()
        results.append(out.read())
    if results[0] != results[1]:
        raise AssertionError(f"{case}: FP32 value changed")
    rgba = array("f", results[0])
    if not all(map(math.isfinite, rgba)) or set(rgba[3::4]) != {1.0}:
        raise AssertionError(f"{case}: invalid output")
    red = rgba[::4]
    if case == "blocked" and (any(red) or any(rgba[1::4]) or any(rgba[2::4])):
        raise AssertionError("Expected no light")
    if case.startswith("mixed") and not (min(red) == 0 and max(red) > 0):
        raise AssertionError("Expected both dark and bright samples")
    if case == "bright" and (len(set(red)) > 1) != colored:
        raise AssertionError("Expected transmitted color only with SHADOW_COLOR")
    print(f"{case} colored={colored}: {COUNT} identical RGBA32F results", flush=True)
    if rounds:
        times = [[], []]
        ctx.finish()
        for index in range(rounds + 4):
            for i in (index % 2, 1 - index % 2):
                start = time.perf_counter_ns()
                shaders[i].run(COUNT // 64)
                ctx.finish()
                elapsed = time.perf_counter_ns() - start
                if index >= 4:
                    times[i].append(elapsed / 1e6)
        a, b = map(statistics.median, times)
        print(f"  median of {rounds} dispatches R2.1 {a:.3f} ms R3 {b:.3f} ms ({b/a-1:+.2%})", flush=True)


def main():
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("--candidate", type=Path, default=LOCAL / NAME)
    cli.add_argument("--backend")
    cli.add_argument("--timings", type=int, default=0)
    args = cli.parse_args()
    if args.timings < 0:
        cli.error("--timings must be nonnegative")
    import moderngl
    with ZipFile(LOCAL / BASE_NAME) as base, ZipFile(args.candidate) as candidate:
        programs = list(sources(base, candidate))
    ctx = moderngl.create_standalone_context(require=430, **({"backend": args.backend} if args.backend else {}))
    print(ctx.info["GL_RENDERER"])
    resources = fixtures(ctx)
    out = ctx.buffer(reserve=COUNT * 16)
    out.bind_to_storage_buffer(1)
    blocked, bright = [ctx.depth_texture((256, 256), array("f", [d]) * COUNT) for d in (0., 1.)]
    # Large lit and occluded regions plus mixed-depth boundaries. Random
    # per-texel depths in the original "mixed" case stress divergent warps.
    depths = array("f", (0.0 if x < 96 else 1.0 if x > 159 else (y % 64) / 64.0
                         for y in range(256) for x in range(256)))
    regions = ctx.depth_texture((256, 256), depths)
    regions.compare_func = blocked.compare_func = bright.compare_func = "<="
    for colored in (True, False):
        prefix = COMMON + ("#define SHADOW_COLOR\n" if colored else "")
        shaders = [ctx.compute_shader(prefix + s) for s in programs]
        for program in shaders:
            for unit, sampler in enumerate(("shadowtex0", "shadowtex1", "shadowcolor0")):
                if sampler in program:
                    program[sampler].value = unit
        for case, tex in (("blocked", blocked), ("mixed", resources[2]),
                          ("mixed-regions", regions), ("bright", bright)):
            tex.use(1)
            compare(ctx, shaders, out, case, colored, args.timings if colored else 0)
        for program in shaders:
            program.release()
    for resource in resources + (out, blocked, bright, regions):
        resource.release()
    ctx.release()


if __name__ == "__main__":
    main()
