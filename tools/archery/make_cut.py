"""Build the two 20 Hz shot lists, vector lettering and light atlas. Requires Pillow, NumPy and SciPy."""
from pathlib import Path
import json
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2] / "assets/jurumarble"
SIZE = (1024, 160)


def mark(x):
    im = Image.new("RGBA", SIZE)
    pen = ImageDraw.Draw(im)
    white = (255, 251, 238, 255)
    gold = (255, 208, 116, 255)
    silver = (172, 224, 248, 255)

    def stroke(u, points, width, color=white):
        coords = [(int(u + dx + .17 * (80 - dy)), int(80 + dy)) for dx, dy in points]
        pen.line(coords, fill=color, width=width, joint="curve")

    # 60 x 80 capitals. Preserve generous tracking even at 720p.
    paths = {
        "P": [[(0, 40), (0, -40), (46, -40), (58, -28), (58, -6), (46, 6), (0, 6)]],
        "E": [[(58, -40), (0, -40), (0, 40), (58, 40)], [(0, 0), (47, 0)]],
        "R": [[(0, 40), (0, -40), (46, -40), (58, -28), (58, -8), (46, 4), (0, 4)], [(31, 4), (60, 40)]],
        "F": [[(0, 40), (0, -40), (58, -40)], [(0, 0), (47, 0)]],
        "C": [[(58, -25), (43, -40), (15, -40), (0, -25), (0, 25), (15, 40), (43, 40), (58, 25)]],
        "T": [[(-4, -40), (64, -40)], [(30, -40), (30, 40)]],
        "N": [[(0, 40), (0, -40), (60, 40), (60, -40)]],
        "1": [[(10, -20), (39, -40), (39, 40)]],
        "0": [[(0, -26), (14, -40), (46, -40), (60, -26), (60, 26), (46, 40), (14, 40), (0, 26), (0, -26), (14, -40)]]
    }
    if x:
        # One cut through the crossing, with a gilded upper limb.
        stroke(258, [(-8, -56), (91, 55)], 21)
        stroke(258, [(-21, 55), (22, 13)], 18, gold)
        stroke(258, [(52, -13), (115, -68)], 18, gold)
        stroke(392, [(0, 0), (52, 0)], 9, gold)
        for i, c in enumerate("TEN"):
            for path in paths[c]:
                stroke(498 + i * 113, path, 16)
        for i in range(114):
            a = round(205 * (i / 113) ** 1.7)
            for pos in (89 + i, 934 - i):
                pen.line((pos, 78, pos, 82), fill=(*gold[:3], a))
    else:
        for i, c in enumerate("PERFECT"):
            for path in paths[c]:
                stroke(91 + i * 91, path, 12)
        for i, c in enumerate("10"):
            for path in paths[c]:
                stroke(773 + i * 95, path, 20, silver)
        stroke(738, [(0, -43), (0, 43)], 4, silver)
    dst = ROOT / "textures/effect"
    dst.mkdir(parents=True, exist_ok=True)
    im.save(dst / ("archery_x.png" if x else "archery_ten.png"))


def build(name, release, slow, impact, end, reverse=0, glass=0):
    dest = ROOT / "post_effect" / name
    dest.mkdir(parents=True, exist_ok=True)
    mark(name == "archery_x")
    for tick in range(end):
        # Keep every transition on the same tick as ArcheryCut. No wall-clock or world-time drift.
        uniforms = [
            dict(name="Clock", type="vec4", value=[tick, release, slow, impact]),
            dict(name="Style", type="vec4", value=[end, int(name == "archery_x"), reverse, glass])
        ]
        effect = dict(vertex_shader="minecraft:core/screenquad", fragment_shader="jurumarble:post/archery_cut",
                      inputs=[dict(sampler_name="In", target="minecraft:main", bilinear=True),
                              dict(sampler_name="Mark", location="jurumarble:" + name,
                                   width=SIZE[0], height=SIZE[1], bilinear=True),
                              dict(sampler_name="Flare", location="jurumarble:archery_flare",
                                   width=4096, height=1536, bilinear=True),
                              dict(sampler_name="Fracture", location="jurumarble:archery_fracture",
                                   width=2048, height=1024, bilinear=True)],
                      output="swap", uniforms=dict(ArcheryCut=uniforms))
        blit = dict(vertex_shader="minecraft:core/screenquad", fragment_shader="minecraft:post/blit",
                    inputs=[dict(sampler_name="In", target="swap")], output="minecraft:main",
                    uniforms=dict(BlitConfig=[dict(name="ColorModulate", type="vec4", value=[1., 1., 1., 1.])]))
        chain = dict(targets=dict(swap={}), passes=[effect, blit])
        (dest / f"f{tick:02}.json").write_text(json.dumps(chain, separators=(",", ":")) + "\n", encoding="ascii")


if __name__ == "__main__":
    import flare, fracture
    fracture.build()
    flare.build()
    build("archery_ten", 36, 48, 65, 136)
    build("archery_x", 72, 86, 151, 304, 202, 238)
