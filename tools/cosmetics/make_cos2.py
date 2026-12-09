"""치장품 2차 6종: 텍스처 + 마크 모델/아이템 JSON. python make_cos2.py <assets/jurumarble> <블렌더 출력폴더>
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


tex("hatblack", "17171C", ["24242C", "101014"], p=0.15, seed=31)
tex("hatband", "B8101E", ["D02030"], p=0.1, seed=32)
tex("vine", "34902F", ["4AAE3A", "26721F"], p=0.25, seed=33)
tex("petal1", "FF73A6", ["FF9CC0"], p=0.15, seed=34)
tex("petal2", "FFFFFF", ["F0F0F6"], p=0.2, seed=35)
tex("fcenter", "FFD02A", ["FFE36A"], p=0.15, seed=36)
tex("stache", "3A2010", ["4E2C16", "2A160A"], p=0.3, seed=37)
tex("cloud", "6E727C", ["868A94", "5A5E68"], p=0.3, seed=38, grad=0.4)
tex("rain", "5AA0FF", ["9CC8FF"], p=0.2, seed=39, a=220)
tex("soju", "DDF2FF", ["FFFFFF"], p=0.1, seed=40, a=150)
tex("micbody", "18181E", ["2A2A34"], p=0.12, seed=41)
tex("micgrill", "B8BEC6", ["8A9098", "DDE2E8"], p=0.45, seed=42)
# glass, gold 는 1차(make_cos.py) 것을 같이 씀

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


write("cos_top_hat", bl("tophat"), HEAD_DISPLAY)
write("cos_flower_crown", bl("flowers"), HEAD_DISPLAY)
write("cos_mustache", bl("stache"), FACE_DISPLAY)
write("cos_rain_cloud", bl("cloud"), HEAD_DISPLAY)
write("cos_soju_glass", bl("sojuglass"), HAND_DISPLAY)
write("cos_mic", bl("mic"), HAND_DISPLAY)
