"""Build the optional village shader from the release Photon archive (Python 3.9+)."""
import argparse
from pathlib import Path
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
NAME = "photon_v1.4_juru_town_r1.zip"

TILE = """
// Juru Town: cache 8x8x4 cells plus the six face slabs in a 10x10x6 tile.
// Exactly one center and one halo read per work item. The corners aren't used.
shared vec3 juruTile[600];

int juruIndex(ivec3 p) {
    return 111 + p.x + p.y * 10 + p.z * 100;
}

vec3 juruGather(sampler3D volume, ivec3 previous_pos) {
    ivec3 p = ivec3(gl_LocalInvocationID);
    int lane = int(gl_LocalInvocationIndex);
    ivec3 h;
    if (lane < 64) {
        h = ivec3(lane < 32 ? -1 : 8, lane & 7, (lane >> 3) & 3);
    } else if (lane < 128) {
        h = ivec3(lane & 7, lane < 96 ? -1 : 8, (lane >> 3) & 3);
    } else {
        h = ivec3(lane & 7, (lane >> 3) & 7, lane < 192 ? -1 : 4);
    }
    int c = juruIndex(p);
    juruTile[c] = texelFetch(volume, clamp_to_voxel_volume(previous_pos), 0).rgb;
    juruTile[juruIndex(h)] = texelFetch(volume,
        clamp_to_voxel_volume(previous_pos - p + h), 0).rgb;
    barrier();

    // Beyond exact integer float coordinates, camera reprojection need not
    // be a uniform shift. Fall back after the barrier, never before it.
    if (any(greaterThan(abs(cameraPosition), vec3(4000000.0))) ||
        any(greaterThan(abs(previousCameraPosition), vec3(4000000.0)))) {
        return gather_light(volume, previous_pos);
    }
    if (clamp_to_voxel_volume(previous_pos) != previous_pos) return vec3(0.0);
    const float center_weight = 1.05;
    return (juruTile[c] * center_weight
          + juruTile[c + 1] + juruTile[c + 10] + juruTile[c + 100]
          + juruTile[c - 1] + juruTile[c - 10] + juruTile[c - 100])
        * rcp(7.0 * center_weight);
}

"""


def change(s, old, new):
    if s.count(old) != 1:
        raise ValueError(f"Unexpected Photon revision at {old[:72]!r}")
    return s.replace(old, new)


def patch(name, data):
    if name not in (
        "shaders/program/lpv/floodfill.csh",
        "shaders/program/d4a_generate_sky_sh.csh",
        "shaders/include/lighting/lpv/floodfill.glsl",
        "shaders/include/lighting/lpv/blocklight.glsl",
        "shaders/program/d4_deferred_shading.fsh",
    ):
        return data
    text = data.decode().replace("\r\n", "\n")
    if name.endswith("floodfill.csh"):
        text = change(text, "layout(local_size_x = 32) in;",
                      "layout(local_size_x = 8, local_size_y = 8, local_size_z = 4) in;")
        for n in (64, 96, 128, 256, 512):
            text = change(text, f"workGroups = ivec3({n//32}, {n}, {n});",
                          f"workGroups = ivec3({n//8}, {n//8}, {n//4});")
    elif name.endswith("d4a_generate_sky_sh.csh"):
        # The fallback path used 36 KiB on drivers padding vec3 to 16 bytes.
        # Stage the upper 128 values first, then do the identical first add.
        text = change(text, "shared vec3 shared_memory[256][9];", "shared vec3 shared_memory[128][9];")
        text = change(text, """    for (uint band = 0u; band < 9u; ++band) {
        shared_memory[i][band]
            = radiance * coeff[band / 3u][band % 3u]
            * (tau / float(sample_count));
    }""", """    // Juru Town: identical 256 directions, coefficients and reduction order.
    if (i >= 128u) {
        for (uint band = 0u; band < 9u; ++band) {
            shared_memory[i - 128u][band] = radiance * coeff[band / 3u][band % 3u]
                * (tau / float(sample_count));
        }
    }
    barrier();
    if (i < 128u) {
        for (uint band = 0u; band < 9u; ++band) {
            vec3 lo = radiance * coeff[band / 3u][band % 3u] * (tau / float(sample_count));
            shared_memory[i][band] = lo + shared_memory[i][band];
        }
    }""")
        text = change(text, "    PARALLEL_REDUCTION_ITER(128u)", "    // 128-pair reduction already completed above")
    elif name.endswith("floodfill.glsl"):
        text = change(text, "void update_lpv(", TILE + "void update_lpv(")
        text = change(text, "light_avg = gather_light(", "light_avg = juruGather(")
    elif name.endswith("blocklight.glsl"):
        text = change(text, "        float distance_fade = lpv_distance_fade(scene_pos);", "")
        text = change(text, "    vec3 voxel_pos = scene_to_voxel_space(scene_pos);",
                      """    // The final mix already returns mc_blocklight at full fade.
    float distance_fade = lpv_distance_fade(scene_pos);
    if (distance_fade == 1.0) return mc_blocklight;
    vec3 voxel_pos = scene_to_voxel_space(scene_pos);""")
    else:
        old = """        fragment_color
            += get_specular_highlight(material, NoL, NoV, NoH, LoV, LoH)
            * light_color * shadows * cloud_shadows * ao;"""
        text = change(text, old, """        // Skip only direct highlights with an exactly zero multiplier.
        if (any(notEqual(shadows, vec3(0.0))) && cloud_shadows != 0.0 && ao != 0.0) {
            fragment_color
                += get_specular_highlight(material, NoL, NoV, NoH, LoV, LoH)
                * light_color * shadows * cloud_shadows * ao;
        }""")
    return text.replace("\n", "\r\n" if b"\r\n" in data else "\n").encode()


def build(source, dest, control=False):
    if dest.resolve() == source.resolve():
        raise ValueError("Choose a separate output archive")
    with ZipFile(source) as src:
        files = [(entry, src.read(entry)) for entry in src.infolist()]
    names = {entry.filename for entry, _ in files}
    if "LICENSE" not in names or len(names) != len(files):
        raise ValueError("Missing license or duplicate entries")
    outputs = [
        (entry, patch(entry.filename, data)
         if not control or entry.filename == "shaders/program/d4a_generate_sky_sh.csh"
         else data)
        for entry, data in files
    ]
    changed = [e.filename for (e, a), (_, b) in zip(files, outputs) if a != b]
    if len(changed) != (1 if control else 5):
        raise ValueError(changed)
    dest.parent.mkdir(parents=True, exist_ok=True)
    with ZipFile(dest, "w") as out:
        for entry, data in outputs:
            out.writestr(entry, data)
    with ZipFile(dest) as check:
        if check.testzip() is not None:
            raise ValueError("Invalid output")
    print(dest, changed)


if __name__ == "__main__":
    arg = argparse.ArgumentParser()
    arg.add_argument("--source", type=Path, default=ROOT/"modpack/overrides/shaderpacks/photon_v1.4_juru.zip")
    arg.add_argument("--out", type=Path)
    arg.add_argument("--control", action="store_true", help="Only fix sky reduction for devices with a 32 KiB shared memory limit")
    opts = arg.parse_args()
    out = opts.out or Path("photon_SHcontrol.zip" if opts.control else NAME)
    if out.exists():
        arg.error(f"Output already exists: {out}. Choose a new --out path.")
    build(opts.source, out, opts.control)
