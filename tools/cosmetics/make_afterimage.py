"""잔상 (메이플 잔상처럼 반투명 사람 그림자). python make_afterimage.py <assets/jurumarble>
- cos_afterimage   : 아이콘/미리보기용 (진하게)
- cos_afterimage_1~3 : 게임용, 점점 투명하게 (플러그인이 차례로 바꿔 끼우며 사라지게 함)
모델은 사람 크기의 절반 (1칸 = 픽셀 2개) → 디스플레이에서 1.8배."""
import json, os, sys
from PIL import Image

A = sys.argv[1]
TEX = os.path.join(A, "textures/item/cos"); MOD = os.path.join(A, "models/item"); ITM = os.path.join(A, "items")

# 몸 (마크 플레이어 모양, 머리 8px = 4칸)
PARTS = [((6, 12, 6), (10, 16, 10)),      # 머리
         ((6, 6, 7), (10, 12, 9)),        # 몸통
         ((4, 6, 7), (6, 12, 9)), ((10, 6, 7), (12, 12, 9)),    # 팔
         ((6, 0, 7), (8, 6, 9)), ((8, 0, 7), (10, 6, 9))]       # 다리


def tex(name, alpha):
    im = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            k = y / 15                      # 위 하늘색 → 아래 보라
            c = (int(120 + 90 * k), int(220 - 120 * k), 255)
            edge = x in (0, 15) or y in (0, 15)
            im.putpixel((x, y), c + (min(255, int(alpha * (1.5 if edge else 1))),))
    im.save(os.path.join(TEX, name + ".png"))


def model(name, texname):
    els = [{"from": list(a), "to": list(b), "light_emission": 15,
            "faces": {f: {"uv": [0, 0, 16, 16], "texture": "#t"} for f in ("north", "south", "east", "west", "up", "down")}}
           for a, b in PARTS]
    m = {"textures": {"t": "jurumarble:item/cos/" + texname, "particle": "jurumarble:item/cos/" + texname}, "elements": els}
    m["gui_light"] = "front"      # 상점 창에서 정면 실루엣이 어둡지 않게 (미리보기는 _1, _2 도 씀)
    json.dump(m, open(os.path.join(MOD, name + ".json"), "w"), indent=1)
    json.dump({"model": {"type": "minecraft:model", "model": "jurumarble:item/" + name}}, open(os.path.join(ITM, name + ".json"), "w"), indent=2)


tex("ghost", 170)
model("cos_afterimage", "ghost")
for i, a in enumerate((140, 85, 40), 1):
    tex("ghost%d" % i, a)
    model("cos_afterimage_%d" % i, "ghost%d" % i)
print("ok")
