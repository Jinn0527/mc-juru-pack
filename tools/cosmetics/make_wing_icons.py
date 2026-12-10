"""상점 아이콘 (cos_wings_*): blender_wings2.py 가 만든 icon_*.png → 평평한 그림 모델.
python make_wing_icons.py <assets/jurumarble> <blender_wings2 미리보기 폴더>   (make_wings.py 의 cos_wings_* 를 덮어씀)"""
import json, os, sys
from PIL import Image
R, S = sys.argv[1:3]
for k in ("angel", "fire", "devil", "butterfly"):
    im = Image.open(os.path.join(S, "icon_" + k + ".png")).convert("RGBA").resize((128, 128), Image.LANCZOS)
    im.putalpha(im.getchannel("A").point(lambda a: 255 if a > 110 else 0))
    im.save(os.path.join(R, "textures/item/cos/wings_" + k + ".png"))
    f, g = [{"uv": uv, "texture": "#t"} for uv in ([0, 0, 16, 16], [16, 0, 0, 16])]
    t = "jurumarble:item/cos/wings_" + k
    json.dump({"textures": {"t": t, "particle": t}, "gui_light": "front",
               "elements": [{"from": [0, 0, 8], "to": [16, 16, 8], "faces": {"south": f, "north": g}}],
               "display": {"gui": {"scale": [1, 1, 1]}, "fixed": {"rotation": [0, 180, 0], "scale": [1, 1, 1]}}},
              open(os.path.join(R, "models/item/cos_wings_" + k + ".json"), "w"), indent=1)
