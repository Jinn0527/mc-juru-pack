"""치장품 3차 5종: 텍스처 + 마크 모델/아이템 JSON. python make_cos3.py <assets/jurumarble> <블렌더 출력폴더>
그다음 make_slots.py 를 다시 돌려야 cos_head(모자/안면/오라)에 들어감."""
import json, os, random, sys
from PIL import Image

ROOT, BL = sys.argv[1], sys.argv[2]
TEX = os.path.join(ROOT, "textures/item/cos"); MOD = os.path.join(ROOT, "models/item"); ITM = os.path.join(ROOT, "items")
os.makedirs(TEX, exist_ok=True)


def hx(s, a=255):
    s = s.lstrip("#"); return (int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16), a)


def tex(name, base, dots=(), p=0.12, seed=0, grad=0, a=255):
    r = random.Random(seed)
    im = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            c = hx(r.choice(dots), a) if dots and r.random() < p else hx(base, a)
            k = (y - 7.5) / 7.5 * grad
            im.putpixel((x, y), tuple(max(0, min(255, int(v - 40 * k))) for v in c[:3]) + (c[3],))
    im.save(os.path.join(TEX, name + ".png"))


tex("lens2", "FF4F8C", ["FF7AAA"], p=0.12, seed=51, a=200)
tex("hframe", "FFE6F0", ["FFFFFF"], p=0.15, seed=52)
tex("maskp", "6A1E8C", ["8430AA", "521470"], p=0.2, seed=53)
tex("feather", "FF73B0", ["FFA0CC", "E8508E"], p=0.3, seed=54)
tex("whisker", "1C1C22", [], seed=55)
tex("catnose", "FF8AA8", ["FFB0C4"], p=0.15, seed=56)
tex("heart1", "E0183C", ["FF4A64"], p=0.12, seed=57)
tex("heart2", "FF82AA", ["FFA8C4"], p=0.12, seed=58)
tex("bstring", "F2F2F2", [], seed=59)
tex("bearfur", "8A5A34", ["7A4C2A", "9A6A40"], p=0.3, seed=60)
tex("bearin", "D8B080", ["E4C090"], p=0.15, seed=61)
# gold 는 1차(make_cos.py) 것을 같이 씀

HEAD_DISPLAY = {
    "head": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]},
    "gui": {"rotation": [30, 225, 0], "translation": [0, -2, 0], "scale": [0.55, 0.55, 0.55]},
    "ground": {"translation": [0, 2, 0], "scale": [0.3, 0.3, 0.3]},
    "fixed": {"translation": [0, 0, 0], "scale": [0.5, 0.5, 0.5]},
}
FACE_DISPLAY = dict(HEAD_DISPLAY, gui={"rotation": [10, 200, 0], "translation": [0, 3, 0], "scale": [0.9, 0.9, 0.9]})
HAND_DISPLAY = {
    "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 1.5, 1.5], "scale": [0.55, 0.55, 0.55]},
    "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [0, 1.5, 1.5], "scale": [0.55, 0.55, 0.55]},
    "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
    "firstperson_lefthand": {"rotation": [0, 45, 0], "translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
    "gui": {"rotation": [25, 30, 0], "translation": [0, 0, 0], "scale": [0.75, 0.75, 0.75]},
    "ground": {"translation": [0, 2, 0], "scale": [0.4, 0.4, 0.4]},
    "fixed": {"translation": [0, 0, 0], "scale": [0.6, 0.6, 0.6]},
}


def bl(n):
    """복셀 판정 오류로 생긴 외톨이 칸 제거 (make_cos.py 와 같음)"""
    els = json.load(open(os.path.join(BL, n + "_elements.json")))
    def touch(a, b):
        return all(a["from"][i] <= b["to"][i] + 1e-3 and b["from"][i] <= a["to"][i] + 1e-3 for i in range(3))
    def small(a): return max(a["to"][i] - a["from"][i] for i in range(3)) < 0.9
    return [a for a in els if not small(a) or any(b is not a and touch(a, b) for b in els)]


def write(name, els, display):
    keys = []
    for e in els:
        for f in e["faces"].values():
            k = f["texture"][1:]
            if k not in keys: keys.append(k)
    t = {k: "jurumarble:item/cos/" + k for k in keys}
    t["particle"] = t[keys[0]]
    json.dump({"textures": t, "elements": els, "display": display}, open(os.path.join(MOD, name + ".json"), "w"), indent=1)
    json.dump({"model": {"type": "minecraft:model", "model": "jurumarble:item/" + name}}, open(os.path.join(ITM, name + ".json"), "w"), indent=2)
    print(name, len(els))



write("cos_heart_glasses", bl("heartglasses"), FACE_DISPLAY)
write("cos_mask", bl("mask"), FACE_DISPLAY)
write("cos_whiskers", bl("whiskers"), FACE_DISPLAY)
write("cos_hearts", bl("hearts"), HEAD_DISPLAY)
write("cos_heart_balloon", bl("balloon"), HAND_DISPLAY)
write("cos_bear_ears", bl("bearears"), HEAD_DISPLAY)
