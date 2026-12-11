"""치장품 4차 25종: 텍스처 + 마크 모델/아이템 JSON. python make_cos4.py <assets/jurumarble> [블렌더 출력폴더, 기본 tools/cosmetics/bl]
그다음 make_slots.py 를 다시 돌려야 cos_head(모자/안면/오라)에 들어감. 모양은 blender_cos4.py."""
import json, os, random, sys
from PIL import Image

ROOT = sys.argv[1]
BL = sys.argv[2] if len(sys.argv) > 2 else os.path.join(os.path.dirname(os.path.abspath(__file__)), "bl")
TEX = os.path.join(ROOT, "textures/item/cos"); MOD = os.path.join(ROOT, "models/item"); ITM = os.path.join(ROOT, "items")
os.makedirs(TEX, exist_ok=True)


def hx(s, a=255):
    s = s.lstrip("#"); return (int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16), a)


def tex(name, base, dots=(), p=0.15, seed=0, grad=0, a=255):
    r = random.Random(seed)
    im = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            c = hx(r.choice(dots), a) if dots and r.random() < p else hx(base, a)
            k = (y - 7.5) / 7.5 * grad
            im.putpixel((x, y), tuple(max(0, min(255, int(v - 40 * k))) for v in c[:3]) + (c[3],))
    im.save(os.path.join(TEX, name + ".png"))


# 이름: (바탕, 점 색들, 점 비율, 위아래 그늘, 투명도)
TEXS = {
    "chefw": ("F4F4F0", ["FFFFFF", "E4E4DE"], .25, .15, 255), "chefband": ("E0E0DA", ["D0D0CA"], .2, 0, 255),
    "bunnyw": ("F6F6F6", ["FFFFFF", "E6E6EA"], .25, .15, 255), "bunnyp": ("FF9EBC", ["FFB8CE"], .2, 0, 255),
    "antler": ("8A5C34", ["9C6C40", "74492A"], .3, .25, 255),
    "cowboy": ("9C6B3C", ["AC7A48", "8A5C30"], .3, .15, 255), "cowband": ("3E2414", ["4E3020"], .2, 0, 255),
    "wizblue": ("3A2A80", ["4A38A0", "2E2068"], .25, .2, 255), "wizband": ("F2C230", ["FFD860"], .2, 0, 255), "wizstar": ("FFE45A", ["FFF2A0"], .3, 0, 255),
    "hpband": ("1C1C22", ["2A2A32"], .2, 0, 255), "hpcup": ("D8202C", ["F04450", "B81420"], .2, .2, 255), "hppad": ("34343C", ["44444E"], .2, 0, 255),
    "chicky": ("FFDC40", ["FFE870", "F4C820"], .25, .15, 255), "chicko": ("FF8C1A", ["FFA840"], .2, 0, 255), "chicke": ("141414", [], 0, 0, 255),
    "rframe": ("201A18", ["302826"], .2, 0, 255), "lensb": ("C0E4FF", ["E0F2FF"], .15, 0, 110),
    "patch": ("141416", ["22222A"], .2, 0, 255),
    "beard": ("F6F6F6", ["FFFFFF", "E2E2E8"], .3, .1, 255),
    "g3frame": ("F4F4F4", ["FFFFFF", "E4E4E4"], .2, 0, 255), "g3red": ("F02838", ["FF5060"], .1, 0, 190), "g3cyan": ("18C8E8", ["60E0F8"], .1, 0, 190),
    "tear": ("6CBCFF", ["A8DCFF", "4CA0F0"], .25, 0, 235),
    "note1": ("FF58A8", ["FF86C0"], .2, 0, 255), "note2": ("40C0FF", ["80D8FF"], .2, 0, 255),
    "qmark": ("FFCC20", ["FFE060", "E8B010"], .2, .15, 255),
    "sun1": ("FFD830", ["FFE870"], .2, 0, 255), "sun2": ("FF9A1A", ["FFB440"], .2, 0, 255), "sune": ("3A2410", [], 0, 0, 255),
    "zzz": ("CFE4FF", ["FFFFFF", "A8CCF8"], .2, 0, 255),
    "rb1": ("E8303C", ["F45660"], .15, 0, 255), "rb2": ("FF9A1A", ["FFB648"], .15, 0, 255), "rb3": ("FFE030", ["FFEE78"], .15, 0, 255),
    "rb4": ("38C050", ["64D478"], .15, 0, 255), "rb5": ("3878F0", ["6498F8"], .15, 0, 255), "cloudw": ("FFFFFF", ["EEF2F8"], .2, 0, 255),
    "hamred": ("E8262E", ["FF5058", "C81820"], .2, .15, 255), "hamyel": ("FFD830", ["FFE870"], .2, 0, 255),
    "tambwood": ("D84050", ["E86070", "B83040"], .25, 0, 255), "tambjing": ("D8DCE4", ["F4F6FA", "B8BCC6"], .3, 0, 255), "tambskin": ("FAF2DC", ["FFFAEC"], .15, 0, 255),
    "lsbody": ("F6F6FA", ["FFFFFF"], .15, .1, 255), "lsglobe": ("FF8CCC", ["FFB4DC"], .2, 0, 205),
    "lolli1": ("FF73A8", ["FF98C0"], .15, 0, 255), "lolli2": ("FFFFFF", [], 0, 0, 255), "lollis": ("F2F2F2", [], 0, 0, 255),
    "champ": ("1A4C2A", ["246038", "123A1E"], .25, .25, 255), "champlabel": ("F4EACC", ["E8DCB8"], .2, 0, 255), "foam": ("FFFFFF", ["F0F4F8"], .2, 0, 255),
    "bung": ("D89A40", ["E8AE58", "C4862E"], .3, .15, 255), "bungd": ("7A4A1E", ["8A5A2A"], .2, 0, 255),
    "bqpaper": ("FAE6CC", ["FFF2E0", "EED8B8"], .2, 0, 255),
}
for i, (name, (base, dots, p, grad, a)) in enumerate(TEXS.items()):
    tex(name, base, dots, p, 400 + i, grad, a)
# gold · heart1 · petal1 · petal2 · vine 은 1~3차(make_cos*.py) 것을 같이 씀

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


def gui(base, **kw):
    """상점 아이콘에서 잘리지 않게 gui 만 바꾼 표시 설정"""
    d = dict(base); d["gui"] = dict(base["gui"], **kw); return d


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


# 모자
write("cos_chef_hat", bl("chef"), gui(HEAD_DISPLAY, translation=[0, -3.5, 0]))
TALL = gui(HEAD_DISPLAY, rotation=[10, 200, 0], translation=[0, -9, 0], scale=[0.8, 0.8, 0.8])     # 얇고 높은 것은 앞에서 크게
write("cos_bunny_ears", bl("bunny"), TALL)
write("cos_antlers", bl("antlers"), TALL)
write("cos_cowboy_hat", bl("cowboy"), gui(HEAD_DISPLAY, translation=[0, -3, 0], scale=[0.5, 0.5, 0.5]))
write("cos_wizard_hat", bl("wizard"), gui(HEAD_DISPLAY, translation=[0, -5.5, 0], scale=[0.48, 0.48, 0.48]))
write("cos_headphones", bl("headphones"), gui(HEAD_DISPLAY, translation=[0, -1, 0], scale=[0.6, 0.6, 0.6]))
write("cos_chick", bl("chick"), gui(HEAD_DISPLAY, translation=[0, -9, 0], scale=[0.95, 0.95, 0.95]))
# 안면
write("cos_round_glasses", bl("roundglasses"), FACE_DISPLAY)
write("cos_eyepatch", bl("eyepatch"), gui(FACE_DISPLAY, translation=[-1.5, 1.5, 0]))
write("cos_santa_beard", bl("beard"), gui(FACE_DISPLAY, translation=[0, 6, 0], scale=[0.85, 0.85, 0.85]))
write("cos_glasses_3d", bl("glasses3d"), FACE_DISPLAY)
write("cos_monocle", bl("monocle"), gui(FACE_DISPLAY, translation=[3.5, 2, 0], scale=[1.1, 1.1, 1.1]))
write("cos_tears", bl("tears"), gui(FACE_DISPLAY, translation=[0, 5, 0], scale=[1.1, 1.1, 1.1]))
# 오라
write("cos_notes", bl("notes"), gui(HEAD_DISPLAY, translation=[0, -6.5, 0], scale=[0.62, 0.62, 0.62]))
write("cos_question", bl("question"), gui(HEAD_DISPLAY, rotation=[10, 200, 0], translation=[0, -9, 0], scale=[0.8, 0.8, 0.8]))
write("cos_sun", bl("sun"), gui(HEAD_DISPLAY, rotation=[10, 200, 0], translation=[0, -9, 0], scale=[0.75, 0.75, 0.75]))
write("cos_zzz", bl("zzz"), gui(HEAD_DISPLAY, rotation=[10, 200, 0], translation=[-6, -16, 0], scale=[1.3, 1.3, 1.3]))
write("cos_rainbow", bl("rainbow"), gui(HEAD_DISPLAY, rotation=[10, 200, 0], translation=[0, -5.5, 0], scale=[0.55, 0.55, 0.55]))
# 손
write("cos_toy_hammer", bl("hammer"), HAND_DISPLAY)
write("cos_tambourine", bl("tambourine"), gui(HAND_DISPLAY, translation=[0, 2, 0], scale=[0.9, 0.9, 0.9]))
write("cos_light_stick", bl("lightstick"), HAND_DISPLAY)
write("cos_lollipop", bl("lollipop"), HAND_DISPLAY)
write("cos_champagne", bl("champagne"), HAND_DISPLAY)
write("cos_bungeoppang", bl("bung"), gui(HAND_DISPLAY, translation=[0, 1, 0], scale=[0.85, 0.85, 0.85]))
write("cos_bouquet", bl("bouquet"), gui(HAND_DISPLAY, translation=[0, 2, 0], scale=[0.95, 0.95, 0.95]))
