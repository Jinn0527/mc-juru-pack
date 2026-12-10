"""황금열쇠 카드 아이템 (3D, blender_card.py 결과로). python make_golden_key.py <assets/jurumarble> <블렌더 출력폴더>"""
import json, os, random, sys
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
src = open(os.path.join(HERE, "make_cos3.py"), encoding="utf-8").read()
ROOT, BL = sys.argv[1], sys.argv[2]
exec(src[src.index("TEX = "):src.index('tex("lens2"')])   # 폴더 + hx/tex 도우미
exec(src[src.index("def bl(n):"):src.index("def write(")])

tex("cgold", "F5C232", ["FFD860", "E8B428"], p=0.12, seed=91, grad=0.4)
tex("crim", "B07818", ["C88C20", "8C5C10"], p=0.2, seed=92)
tex("ckey", "6E3E14", ["86501C", "52300E"], p=0.2, seed=93)
tex("cgem", "D8102A", ["FF5A6A", "A00818"], p=0.2, seed=94)
tex("cstud", "4C8CFF", ["9CC4FF"], p=0.2, seed=95)

els = bl("card")
keys = []
for e in els:
    for f in e["faces"].values():
        k = f["texture"][1:]
        if k not in keys: keys.append(k)
t = {k: "jurumarble:item/cos/" + k for k in keys}
t["particle"] = t["cgold"]
display = {   # item/generated 와 같은 크기·자리 (뽑기 연출, 손, 인벤토리에서 예전 카드와 같은 크기)
    "gui": {"rotation": [0, 0, 0], "scale": [1, 1, 1]},
    "fixed": {"rotation": [0, 180, 0], "scale": [1, 1, 1]},
    "ground": {"translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
    "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 3, 1], "scale": [0.55, 0.55, 0.55]},
    "thirdperson_lefthand": {"rotation": [0, 0, 0], "translation": [0, 3, 1], "scale": [0.55, 0.55, 0.55]},
    "firstperson_righthand": {"rotation": [0, -90, 25], "translation": [1.13, 3.2, 1.13], "scale": [0.68, 0.68, 0.68]},
    "firstperson_lefthand": {"rotation": [0, 90, -25], "translation": [1.13, 3.2, 1.13], "scale": [0.68, 0.68, 0.68]},
}
json.dump({"gui_light": "front", "textures": t, "elements": els, "display": display},
          open(os.path.join(MOD, "golden_key.json"), "w"), indent=1)
json.dump({"model": {"type": "minecraft:model", "model": "jurumarble:item/golden_key"}},
          open(os.path.join(ITM, "golden_key.json"), "w"), indent=2)
print("golden_key", len(els))
