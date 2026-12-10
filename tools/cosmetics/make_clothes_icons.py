"""옷 아이콘: 갑옷 층 텍스처의 앞면(몸통·팔·다리)을 사람 모양으로 붙여 64x64 아이템 그림으로. python make_clothes_icons.py <assets/jurumarble>
아이템 jurumarble:icon_<옷이름> 이 생김 (치장 상점 칸 아이콘)."""
import json, os, sys
from PIL import Image

A = sys.argv[1]
EQ = os.path.join(A, "textures/entity/equipment")
OUT_T = os.path.join(A, "textures/item/cos_icon"); os.makedirs(OUT_T, exist_ok=True)
OUTLINE = (60, 40, 26, 255)

for f in sorted(os.listdir(os.path.join(A, "equipment"))):
    name = f[:-5]
    body = Image.open(os.path.join(EQ, "humanoid", name + ".png")).convert("RGBA")
    legs = Image.open(os.path.join(EQ, "humanoid_leggings", name + ".png")).convert("RGBA")
    fig = Image.new("RGBA", (16, 24), (0, 0, 0, 0))
    arm = body.crop((44, 20, 48, 32))
    fig.alpha_composite(arm, (0, 0)); fig.alpha_composite(arm.transpose(Image.FLIP_LEFT_RIGHT), (12, 0))
    fig.alpha_composite(body.crop((20, 20, 28, 32)), (4, 0))
    leg = legs.crop((4, 20, 8, 32))
    fig.alpha_composite(leg, (4, 12)); fig.alpha_composite(leg.transpose(Image.FLIP_LEFT_RIGHT), (8, 12))
    big = fig.resize((32, 48), Image.NEAREST)
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    img.alpha_composite(big, (16, 8))
    # 바깥 테두리 2칸 (아이콘 크기에서 1픽셀)
    a = img.getchannel("A").point(lambda v: 255 if v > 0 else 0)
    ring = Image.new("L", img.size, 0)
    for dx in (-2, -1, 0, 1, 2):
        for dy in (-2, -1, 0, 1, 2):
            if abs(dx) + abs(dy) <= 2: ring.paste(255, (0, 0), a.transform(a.size, Image.AFFINE, (1, 0, -dx, 0, 1, -dy)))
    out = Image.new("RGBA", img.size, (0, 0, 0, 0))
    out.paste(OUTLINE, (0, 0), ring)
    out.alpha_composite(img)
    out.save(os.path.join(OUT_T, name + ".png"))
    json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": "jurumarble:item/cos_icon/" + name}},
              open(os.path.join(A, "models/item/icon_" + name + ".json"), "w"), indent=1)
    json.dump({"model": {"type": "minecraft:model", "model": "jurumarble:item/icon_" + name}},
              open(os.path.join(A, "items/icon_" + name + ".json"), "w"), indent=2)
    print(name)
