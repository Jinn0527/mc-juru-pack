"""Build Town R3 from the bundled R2.1 ZIP. Python 3.9+."""
import argparse
from pathlib import Path
from zipfile import ZipFile

from photon_town import change
from photon_town_r2 import NAME as BASE_NAME, SHADOWS, check_option_references

LOCAL = Path(__file__).resolve().parent / "town_local"
NAME = "photon_v1.4_juru_town_r3.zip"


def patch(data):
    source = data.decode().replace("\r\n", "\n")
    source = change(source, "    // perform first 4 iterations and filter shadow color", """    // Keep the exact Vogel offsets. Only the color fetches are deferred.
#ifdef SHADOW_COLOR
    vec2 color_offsets[4];
#endif""")
    source = change(source, """#ifdef SHADOW_COLOR
        // sample shadow color
        uv = shadow_clip_pos_translucent.xy + offset;""", """#ifdef SHADOW_COLOR
        color_offsets[i] = offset;
#endif
    }

    // Fully occluded pixels discard the color term, even with stained glass.
    if (shadow < eps) return vec3(0.0);

#ifdef SHADOW_COLOR
    for (int i = 0; i < 4; ++i) {
        vec2 uv = shadow_clip_pos_translucent.xy + color_offsets[i];""")
    source = change(source, """        weight_sum += weight;
#endif
    }

    vec3 color = weight_sum""", """        weight_sum += weight;
    }
#endif

    vec3 color = weight_sum""")
    source = change(source, """        return color;
    } else if (shadow < eps) {
        return vec3(0.0);
    }""", """        return color;
    }""")
    result = source.replace("\n", "\r\n" if b"\r\n" in data else "\n").encode()
    check_option_references(SHADOWS, data, result)
    return result


def build(source, dest):
    dest.parent.mkdir(parents=True, exist_ok=True)
    with ZipFile(source) as base:
        names = base.namelist()
        if len(names) != len(set(names)) or "LICENSE" not in names:
            raise ValueError("Expected a Photon archive with unique entries and LICENSE")
        updated = patch(base.read(SHADOWS))
        with ZipFile(dest, "x") as candidate:
            candidate.comment = base.comment
            for entry in base.infolist():
                candidate.writestr(entry, updated if entry.filename == SHADOWS else base.read(entry))
    with ZipFile(dest) as result:
        if result.testzip() is not None:
            raise ValueError("Invalid shader archive")
    print(dest, SHADOWS)


if __name__ == "__main__":
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("--source", type=Path, default=LOCAL / BASE_NAME)
    cli.add_argument("--out", type=Path, default=LOCAL / NAME)
    args = cli.parse_args()
    build(args.source, args.out)
