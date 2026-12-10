"""황금열쇠 카드 아이템 그림 (16x16). python make_golden_key.py <assets/jurumarble>"""
import json, os, sys
from PIL import Image

A = sys.argv[1]
O, G, G2, H, K, K2 = (110, 70, 20, 255), (245, 190, 50, 255), (215, 150, 30, 255), (255, 235, 140, 255), (120, 60, 20, 255), (170, 95, 30, 255)
art = [
    "................",
    "...oooooooooo...",
    "..oHHHHHHHHHgo..",
    "..oHgggggggggo..",
    "..oHgg.kk.gggo..",
    "..oHg.kKKk.ggo..",
    "..oHg.k..k.ggo..",
    "..oHg.kKKk.ggo..",
    "..oHgg.kk..ggo..",
    "..oHggg.k.gggo..",
    "..oHggg.kkgggo..",
    "..oHggg.k.gggo..",
    "..oHggg.kkgggo..",
    "..oggggggggggo..",
    "...oooooooooo...",
    "................",
]
pal = {"o": O, "g": G, "H": H, "k": K, "K": K2, ".": None}
im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
for y, row in enumerate(art):
    for x, ch in enumerate(row):
        c = pal[ch]
        if c is None:
            # 카드 안쪽 빈칸은 진한 금색, 바깥은 투명
            inside = 3 <= x <= 12 and 2 <= y <= 13
            c = G2 if inside else None
        if c: im.putpixel((x, y), c)
os.makedirs(os.path.join(A, "textures/item"), exist_ok=True)
im.save(os.path.join(A, "textures/item/golden_key.png"))
json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": "jurumarble:item/golden_key"}},
          open(os.path.join(A, "models/item/golden_key.json"), "w"), indent=1)
json.dump({"model": {"type": "minecraft:model", "model": "jurumarble:item/golden_key"}},
          open(os.path.join(A, "items/golden_key.json"), "w"), indent=2)
print("ok")
