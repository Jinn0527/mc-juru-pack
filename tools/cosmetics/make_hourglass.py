"""모래시계 아이템: 아래쪽 모래가 0~10단계로 차오름 (custom_model_data 숫자 0~10). python make_hourglass.py <assets/jurumarble>"""
import json, os, random, sys
from PIL import Image
ROOT = sys.argv[1]; TEX = os.path.join(ROOT, "textures/item/cos")


def tex(name, base, dots, p, seed, frames=1):
    h = lambda s: tuple(int(s[i:i + 2], 16) for i in (0, 2, 4)) + (255,)
    im = Image.new("RGBA", (16, 16 * frames)); r = random.Random(seed)
    cell = [[r.choice(dots) if r.random() < p else base for _ in range(16)] for _ in range(16)]
    for f in range(frames):
        for y in range(16):
            for x in range(16): im.putpixel((x, y + 16 * f), h("FFFFFF" if frames > 1 and r.random() < .05 else cell[y][x]))
    im.save(os.path.join(TEX, name + ".png"))
    if frames > 1: json.dump({"animation": {"frametime": 7, "interpolate": True}}, open(os.path.join(TEX, name + ".png.mcmeta"), "w"))


tex("hgwood", "3B2F6B", ["4A3C86", "2E2456"], .3, 51)
tex("hgsand", "FFD86E", ["FFEBA8", "F2B84A"], .45, 52, 4)   # 반짝이는 금빛 모래
tex("hgglass", "BFD8F4", ["E8F4FF", "A4C2E6"], .3, 54)
tex("hgstar", "FFF6D0", ["FFFFFF", "FFE9A0"], .3, 53)

GLASS = ((2.3, 2.3, 4.6), (1.8, 4.6, 6), (1.2, 6, 7.2), (.6, 7.2, 8.8), (1.2, 8.8, 10), (1.8, 10, 11.4), (2.3, 11.4, 13.7))
LO, HI = 2.32, 7.2


def build(level):
    E = []

    def box(x0, y0, z0, x1, y1, z1, t, light=0):
        f = {d: {"uv": [round(v, 2) for v in uv], "texture": "#" + t} for d, uv in {
            "north": (x0, 16 - y1, x1, 16 - y0), "south": (x0, 16 - y1, x1, 16 - y0), "east": (z0, 16 - y1, z1, 16 - y0),
            "west": (z0, 16 - y1, z1, 16 - y0), "up": (x0, z0, x1, z1), "down": (x0, z0, x1, z1)}.items()}
        e = {"from": [round(v, 2) for v in (x0, y0, z0)], "to": [round(v, 2) for v in (x1, y1, z1)], "faces": f}
        if light: e["light_emission"] = light
        E.append(e)

    def mid(r, y0, y1, t, light=0): box(8 - r, y0, 8 - r, 8 + r, y1, 8 + r, t, light)

    mid(3.6, 1, 1.8, "wood"); mid(3.1, 1.8, 2.3, "wood"); mid(3.1, 13.7, 14.2, "gold"); mid(3.6, 14.2, 15, "wood")
    for sx in (-1, 1):
        for sz in (-1, 1):
            x, z = 8 + sx * 2.9, 8 + sz * 2.9
            box(x - .3, 2.3, z - .3, x + .3, 13.7, z + .3, "gold")
    top = LO + (HI - LO) * level / 10
    for r, y0, y1 in GLASS[:3]:
        y0 = max(y0, LO)
        if top > y0: mid(r - .2, y0, min(y1, top), "sand", 9 + level // 2)
    if 0 < level < 10: mid(min(.8, .3 + level * .1), top, top + .35, "sand", 9 + level // 2)   # 가운데 봉긋
    if level == 10:   # 가득: 위쪽 빈 유리에 별 하나
        mid(.35, 10.2, 12.6, "star", 15); box(6.8, 11.05, 7.65, 9.2, 11.75, 8.35, "star", 15); box(7.65, 11.05, 6.8, 8.35, 11.75, 9.2, "star", 15)
    # 유리: 반투명은 셰이더(Photon)가 손에 든 아이템에서 불투명하게 칠해 안이 안 보임 → 불투명한 얇은 테두리만, 면은 비움
    w = .16
    for i, (r, y0, y1) in enumerate(GLASS):
        for sx in (-1, 1):
            for sz in (-1, 1):
                a, b = sorted((8 + sx * r, 8 + sx * (r - w))); c, d = sorted((8 + sz * r, 8 + sz * (r - w)))
                box(a, y0, c, b, y1, d, "glass")
        ring = [y0] if i else []
        if i < len(GLASS) - 1: ring.append(y1 - w)
        for y in ring:
            for k in (-1, 1):
                a, b = sorted((8 + k * r, 8 + k * (r - w)))
                box(8 - r + w, y, a, 8 + r - w, y + w, b, "glass"); box(a, y, 8 - r + w, b, y + w, 8 + r - w, "glass")
    return E


disp = json.load(open(os.path.join(ROOT, "models/item/cos_soju_glass.json")))["display"]
hand = {"rotation": [0, 45, 0], "translation": [1, 2, 0], "scale": [.42, .42, .42]}
disp = dict(disp, gui={"rotation": [20, 30, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]}, firstperson_righthand=hand, firstperson_lefthand=hand)
for n in range(11):
    json.dump({"textures": dict({k: "jurumarble:item/cos/" + v for k, v in {"wood": "hgwood", "gold": "gold", "sand": "hgsand", "star": "hgstar", "glass": "hgglass", "particle": "gold"}.items()}),
               "elements": build(n), "display": disp}, open(os.path.join(ROOT, f"models/item/hourglass_{n}.json"), "w"), separators=(",", ":"))
m = lambda n: {"type": "minecraft:model", "model": f"jurumarble:item/hourglass_{n}"}
json.dump({"model": {"type": "minecraft:range_dispatch", "property": "minecraft:custom_model_data", "index": 0,
                     "entries": [{"threshold": n, "model": m(n)} for n in range(1, 11)], "fallback": m(0)}},
          open(os.path.join(ROOT, "items/hourglass.json"), "w"), indent=1)
