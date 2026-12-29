"""Exercise the R2 composite1 cloud block as a fullscreen fragment pass (pip install moderngl)."""
import argparse
from pathlib import Path
from statistics import median
import struct
import sys
import time
from zipfile import ZipFile

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from photon_town_r2 import CLOUD_PASS, guard_clouds

SIZE = (512, 288)
VERTEX = """#version 400 core
out vec2 uv;
void main() {
    uv = vec2(gl_VertexID == 1 ? 2. : 0., gl_VertexID == 2 ? 2. : 0.);
    gl_Position = vec4(uv * 2. - 1., 0., 1.);
}
"""
DEFS = """#version 400 core
#define WORLD_OVERWORLD
#define LIGHTNING_FLASH
#define IS_IRIS
in vec2 uv;
uniform sampler2D colortex11, colortex12, layers;
uniform float taau_render_scale;
const float blindness = 0., darknessFactor = 0.;
vec2 view_res;
layout(location=0) out vec4 result_color;
"""
MAIN = """
void main() {
    view_res = vec2(textureSize(layers, 0));
    vec4 depths = texelFetch(layers, ivec2(gl_FragCoord.xy), 0);
    bool is_translucent = depths.x != depths.y;
    bool is_translucent_lod = depths.z != depths.w;
    vec2 delta = vec2(2.25, -1.125) / view_res;
    vec2 refracted_uv = is_translucent ? clamp(uv + delta, .25 / view_res, 1. - .25 / view_res) : uv;
    float view_distance = 64.;
    vec3 fragment_color = vec3(.125, .25, .375);
"""


def fragment(archive):
    def read(name):
        return archive.read(name).decode().replace("\r", "")

    helpers = read("shaders/include/global.glsl")
    helpers = helpers[helpers.index("#define rcp(x)"):helpers.index("float lift(")]
    program = read(CLOUD_PASS)
    block = program[program.index("// Blend clouds in front of translucents"):program.index("// Blend fog")]
    return "\n".join([DEFS, helpers, read("shaders/include/misc/lightning_flash.glsl"),
                      read("shaders/include/sky/clouds/sampling.glsl"), MAIN, block,
                      "result_color = vec4(fragment_color, 1.0); }"])


def textures(ctx):
    # Actual Photon formats. Distances cover invalid (<1), near, equal, and far.
    cloud, history = bytearray(), bytearray()
    for y in range(SIZE[1]):
        for x in range(SIZE[0]):
            distance = (.5, 12., 64., 80., 20., 60000.)[(x // 13 + y // 17) % 6]
            history.extend(struct.pack("3e", distance, (x + y) % 16, (x % 23) / 24))
            cloud.extend(struct.pack("4e", .5 + (x % 17) / 32, (y % 19) / 32, .25, (x % 8) / 8))
    c11 = ctx.texture(SIZE, 4, cloud, dtype="f2")
    c12 = ctx.texture(SIZE, 3, history, dtype="f2")
    c11.build_mipmaps()
    for unit, tex in enumerate((c11, c12)):
        tex.repeat_x = tex.repeat_y = False
        tex.use(unit)
    return c11, c12


def layers(pattern):
    # Regular glass and LoD glass are independent, including one-pixel seams.
    opaque, glass, lod, both = (bytes([0, x, 0, y]) for x, y in ((0, 0), (1, 0), (0, 1), (1, 1)))
    w, h = SIZE
    if pattern == "opaque":
        return opaque * (w*h)
    if pattern == "glass":
        return glass * (w*h)
    if pattern == "lod":
        return lod * (w*h)
    if pattern == "edges":
        return ((opaque + glass) * (w//2) + (both + lod) * (w//2)) * (h//2)
    return b"".join((opaque, opaque, glass, opaque, lod, opaque, both, opaque)[(x//29 + y//37) % 8]
                    for y in range(h) for x in range(w))


def exercise(ctx, shaders, target, pattern, flash, scale, rounds):
    depth = ctx.texture(SIZE, 4, layers(pattern))
    depth.use(2)
    frames = []
    for shader, vao in shaders:
        shader["lightning_flash_iris"].value = flash
        shader["taau_render_scale"].value = scale
        target.clear()
        vao.render(vertices=3)
        frames.append(target.read(components=4, dtype="f4"))
    if frames[0] != frames[1]:
        raise AssertionError(f"{pattern} flash={flash} scale={scale}: RGBA32F mismatch")
    count = sum(r > .375 for r, g, b, a in struct.iter_unpack("4f", frames[0]))
    if (count == 0) != (pattern == "opaque") or count == SIZE[0]*SIZE[1]:
        raise AssertionError(f"Unexpected cloud coverage: {count}")
    print(f"{pattern} flash={flash} scale={scale}: identical, cloud pixels {count}", flush=True)
    if rounds:
        samples = [[], []]
        ctx.finish()
        for n in range(rounds + 4):
            for i in (n % 2, 1 - n % 2):
                start = time.perf_counter_ns()
                shaders[i][1].render(vertices=3)
                ctx.finish()
                if n >= 4:
                    samples[i].append((time.perf_counter_ns() - start) / 1e6)
        a, b = map(median, samples)
        print(f"  draw + finish median over {rounds}: R2 {a:.3f} ms, guarded {b:.3f} ms")
    depth.release()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", required=True, type=Path)
    parser.add_argument("--candidate", required=True, type=Path)
    parser.add_argument("--timings", type=int, default=0)
    parser.add_argument("--backend", help="e.g. egl for headless Linux")
    args = parser.parse_args()
    if args.timings < 0:
        parser.error("timings must be nonnegative")
    with ZipFile(args.source) as a, ZipFile(args.candidate) as b:
        if (a.namelist() != b.namelist() or b.read(CLOUD_PASS) != guard_clouds(a.read(CLOUD_PASS))
                or any(a.read(n) != b.read(n) for n in a.namelist() if n != CLOUD_PASS)):
            raise AssertionError("Unexpected change in candidate")
        sources = [fragment(z) for z in (a, b)]

    import moderngl
    ctx = moderngl.create_standalone_context(require=400, **({"backend": args.backend} if args.backend else {}))
    print(ctx.info["GL_RENDERER"], SIZE)
    shaders = []
    for source in sources:
        program = ctx.program(vertex_shader=VERTEX, fragment_shader=source)
        for i, name in enumerate(("colortex11", "colortex12", "layers")):
            program[name].value = i
        shaders.append((program, ctx.vertex_array(program, [])))
    target = ctx.simple_framebuffer(SIZE, components=4, dtype="f4")
    target.use()
    cloud_textures = textures(ctx)
    for pattern in ("opaque", "mixed", "glass", "lod", "edges"):
        for flash in (0., .75):
            rounds = args.timings if pattern in ("opaque", "mixed", "glass") else 0
            exercise(ctx, shaders, target, pattern, flash, 1., rounds)
    for flash in (.01, .010001):
        exercise(ctx, shaders, target, "edges", flash, .75, 0)
    for obj in (*cloud_textures, target):
        obj.release()
    ctx.release()


if __name__ == "__main__":
    main()
