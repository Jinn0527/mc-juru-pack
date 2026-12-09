"""치장품 10종: 텍스처 + 마크 모델/아이템 JSON. python make_cos.py <assets/jurumarble>"""
import json, os, random, sys
from PIL import Image

ROOT = sys.argv[1]
TEX = os.path.join(ROOT, "textures/item/cos"); MOD = os.path.join(ROOT, "models/item"); ITM = os.path.join(ROOT, "items")
BL = os.path.join(os.path.dirname(os.path.abspath(__file__)), "bl")
os.makedirs(TEX, exist_ok=True)


def hx(s, a=255):
    s = s.lstrip("#"); return (int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16), a)


def tex(name, base, dots=(), p=0.12, seed=0, grad=0, stripes=None, a=255):
    """기본색 + 점 무늬 + (선택) 위아래 그라데이션 / 세로줄"""
    r = random.Random(seed)
    im = Image.new("RGBA", (16, 16))
    b = hx(base, a)
    for y in range(16):
        for x in range(16):
            c = b
            if stripes and x % stripes[0] < stripes[1]: c = hx(stripes[2], a)
            if dots and r.random() < p: c = hx(r.choice(dots), a)
            k = (y - 7.5) / 7.5 * grad
            c = tuple(max(0, min(255, int(v - 40 * k))) for v in c[:3]) + (c[3],)
            im.putpixel((x, y), c)
    im.save(os.path.join(TEX, name + ".png"))


tex("pink", "FF5C9A", ["FF7EB0", "F04A88"], seed=1)
tex("yellow", "FFD43A", ["FFE36A", "F2C220"], seed=2)
tex("pom", "FFFFFF", ["EDEDF2", "F6F6FA"], p=0.3, seed=3)
tex("gold", "F2BE2C", ["FFE07A", "D49A14"], p=0.15, seed=4, grad=0.6)
tex("gem", "E0162A", ["FF6A78"], p=0.1, seed=5)
tex("gem2", "2A64F0", ["7AA8FF"], p=0.1, seed=6)
tex("knit", "D61F2A", ["B01822"], p=0.05, seed=7, stripes=(3, 1, "A8141E"))
tex("cuff", "F4F4F0", ["DCDCD6"], p=0.08, seed=8, stripes=(3, 1, "DADAD2"))
tex("fur", "2C2C34", ["3C3C46", "22222A"], p=0.25, seed=9)
tex("earin", "FF9AB4", ["FFB8CA"], p=0.15, seed=10)
tex("halo", "FFF09A", ["FFFFFF", "FFE060"], p=0.2, seed=11)
tex("horn", "C01822", ["D83038", "98101A"], p=0.15, seed=12, grad=0.5)
tex("horntip", "4A0810", ["600C16"], p=0.15, seed=13)
tex("wine", "8C0E2A", ["A8183A", "6E0A20"], p=0.12, seed=14, a=235)
tex("glass", "D8EEFA", ["FFFFFF"], p=0.08, seed=15, a=70)
tex("drink", "36C2F0", ["7ADCFF", "1EA0D8"], p=0.15, seed=16, a=220)
tex("umbrella", "FF4F8A", ["FFFFFF"], p=0.0, seed=17, stripes=(4, 2, "FFE0EC"))
tex("cherry", "D80018", ["FF5060"], p=0.08, seed=18)
tex("stick", "E8D4A0", [], seed=19)
tex("meat", "C8782A", ["E8A048", "9C5418", "F0B860"], p=0.35, seed=20, grad=0.4)
tex("bone", "F6F2E4", ["E4DCC6"], p=0.12, seed=21)
tex("frame", "1A1A22", ["2C2C38"], p=0.1, seed=22)
# 선글라스 렌즈: 보라 → 주황 노을 + 흰 반사줄
im = Image.new("RGBA", (16, 16))
for y in range(16):
    for x in range(16):
        k = y / 15
        c = (int(120 + 130 * k), int(40 + 70 * k), int(170 - 120 * k), 235)
        if x - y in (3, 4) or x - y == 9: c = (255, 255, 255, 220)
        im.putpixel((x, y), c)
im.save(os.path.join(TEX, "lens.png"))

HEAD_DISPLAY = {
    "head": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]},
    "gui": {"rotation": [30, 225, 0], "translation": [0, -2, 0], "scale": [0.55, 0.55, 0.55]},
    "ground": {"translation": [0, 2, 0], "scale": [0.3, 0.3, 0.3]},
    "fixed": {"translation": [0, 0, 0], "scale": [0.5, 0.5, 0.5]},
}
HAND_DISPLAY = {
    "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 1.5, 1.5], "scale": [0.55, 0.55, 0.55]},
    "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [0, 1.5, 1.5], "scale": [0.55, 0.55, 0.55]},
    "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
    "firstperson_lefthand": {"rotation": [0, 45, 0], "translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
    "gui": {"rotation": [25, 30, 0], "translation": [0, 0, 0], "scale": [0.75, 0.75, 0.75]},
    "ground": {"translation": [0, 2, 0], "scale": [0.4, 0.4, 0.4]},
    "fixed": {"translation": [0, 0, 0], "scale": [0.6, 0.6, 0.6]},
}


def write(name, els, keys, display):
    t = {k: "jurumarble:item/cos/" + k for k in keys}
    t["particle"] = t[keys[0]]
    json.dump({"textures": t, "elements": els, "display": display}, open(os.path.join(MOD, name + ".json"), "w"), indent=1)
    json.dump({"model": {"type": "minecraft:model", "model": "jurumarble:item/" + name}}, open(os.path.join(ITM, name + ".json"), "w"), indent=2)
    print(name, len(els))


def bl(n):
    """복셀 판정 오류로 생긴 외톨이 칸(아무것도 안 닿은 작은 상자) 제거"""
    els = json.load(open(os.path.join(BL, n + "_elements.json")))
    def touch(a, b):
        return all(a["from"][i] <= b["to"][i] + 1e-3 and b["from"][i] <= a["to"][i] + 1e-3 for i in range(3))
    def small(a): return max(a["to"][i] - a["from"][i] for i in range(3)) < 0.9
    keep = [a for a in els if not small(a) or any(b is not a and touch(a, b) for b in els)]
    if len(keep) != len(els): print("  외톨이 제거", n, len(els) - len(keep))
    return keep


def keys_of(els):
    ks = []
    for e in els:
        for f in e["faces"].values():
            k = f["texture"][1:]
            if k not in ks: ks.append(k)
    return ks


def box(frm, to, k, faces="nswe ud", uv=(0, 0, 16, 16)):
    names = {"n": "north", "e": "east", "s": "south", "w": "west", "u": "up", "d": "down"}
    return {"from": frm, "to": to, "faces": {names[c]: {"uv": list(uv), "texture": "#" + k} for c in faces if c != " "}}


party = bl("party")
for e in party: e["rotation"] = {"angle": -22.5, "axis": "z", "origin": [8, 14.4, 8]}
halo = bl("halo")
for e in halo: e["light_emission"] = 15     # 어두운 데서도 빛남

for name, els, disp in [("cos_party_hat", party, HEAD_DISPLAY), ("cos_crown", bl("crown"), HEAD_DISPLAY),
                        ("cos_beanie", bl("beanie"), HEAD_DISPLAY), ("cos_cat_ears", bl("ears"), HEAD_DISPLAY),
                        ("cos_halo", halo, HEAD_DISPLAY), ("cos_devil_horns", bl("horns"), HEAD_DISPLAY),
                        ("cos_wine", bl("wine"), HAND_DISPLAY), ("cos_cocktail", bl("cocktail"), HAND_DISPLAY),
                        ("cos_chicken", bl("chicken"), HAND_DISPLAY)]:
    write(name, els, keys_of(els), disp)

# 파티 선글라스 (얼굴 앞 = -z, 눈 높이 y 6.4~9.2)
Z0, Z1 = 0.05, 0.6
g = [
    box([2.4, 6.4, Z0 + 0.1], [7.2, 9.2, Z1], "lens", "nsud"), box([8.8, 6.4, Z0 + 0.1], [13.6, 9.2, Z1], "lens", "nsud"),
    box([1.8, 9.2, Z0], [14.2, 9.9, Z1], "frame"),            # 윗테
    box([2.4, 5.8, Z0], [7.2, 6.4, Z1], "frame"), box([8.8, 5.8, Z0], [13.6, 6.4, Z1], "frame"),   # 아랫테
    box([1.8, 5.8, Z0], [2.4, 9.2, Z1], "frame"), box([13.6, 5.8, Z0], [14.2, 9.2, Z1], "frame"),  # 바깥
    box([7.2, 6.4, Z0], [7.6, 9.2, Z1], "frame"), box([8.4, 6.4, Z0], [8.8, 9.2, Z1], "frame"),    # 안쪽
    box([7.6, 8.2, Z0], [8.4, 8.8, Z1], "frame"),             # 코다리
    box([0.3, 8.8, Z0], [0.8, 9.6, 9.0], "frame"), box([15.2, 8.8, Z0], [15.7, 9.6, 9.0], "frame"),  # 다리
    box([0.8, 8.8, Z0], [1.8, 9.6, Z1], "frame"), box([14.2, 8.8, Z0], [15.2, 9.6, Z1], "frame"),
]
write("cos_sunglasses", g, ["frame", "lens"], HEAD_DISPLAY)
