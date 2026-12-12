"""얼음꽃 발자국 (cos_frost_step): 발 디딘 자리마다 바닥에 눕혀 퍼지는 눈꽃 결정 판.
사용: python make_frost_step.py <리소스팩>/assets/jurumarble
- textures/item/aura/frost_step.png : 256px 육각 눈꽃 (가지마다 잔가지, 가운데 육각판, 바깥은 하늘빛 번짐)
- models/item/cos_frost_step.json  : 바닥에 눕힌 판 (서버 ItemDisplay 가 크기를 키웠다 줄임, 상점 아이콘은 비스듬히)
"""
import json, math, os, sys
from PIL import Image, ImageDraw, ImageFilter

ROOT = sys.argv[1]
TEX = os.path.join(ROOT, "textures/item/aura"); MOD = os.path.join(ROOT, "models/item"); ITM = os.path.join(ROOT, "items")
os.makedirs(TEX, exist_ok=True)

S = 1024                     # 크게 그리고 줄임 (가는 선이 부드럽게)
C = S / 2
R = S * 0.46

def pt(r, a): return (C + math.cos(a) * r, C + math.sin(a) * r)

def flake(d, w_main, col):
    for k in range(6):
        a = k * math.pi / 3 - math.pi / 2
        d.line([pt(R * 0.10, a), pt(R, a)], fill=col, width=w_main)
        # 잔가지: 줄기를 따라 바깥으로 갈수록 짧게, 60도로 갈라짐
        for j, (f, L) in enumerate(((0.30, 0.34), (0.52, 0.30), (0.72, 0.22), (0.88, 0.12))):
            base = pt(R * f, a)
            for s in (-1, 1):
                b = a + s * math.pi / 3
                tip = (base[0] + math.cos(b) * R * L, base[1] + math.sin(b) * R * L)
                d.line([base, tip], fill=col, width=max(2, int(w_main * (0.75 - j * 0.12))))
                # 잔가지의 잔가지 (안쪽 두 개만)
                if j < 2:
                    for g in (0.45, 0.75):
                        bb = (base[0] + math.cos(b) * R * L * g, base[1] + math.sin(b) * R * L * g)
                        for s2 in (-1, 1):
                            c2 = b + s2 * math.pi / 3
                            d.line([bb, (bb[0] + math.cos(c2) * R * L * 0.28, bb[1] + math.sin(c2) * R * L * 0.28)], fill=col, width=max(2, int(w_main * 0.4)))
        # 끝 다이아몬드
        tip = pt(R, a)
        d.polygon([pt(R * 1.0 + 0, a), pt(R * 0.93, a + 0.035), pt(R * 0.86, a), pt(R * 0.93, a - 0.035)], fill=col)
    # 가운데 육각판 + 안쪽 육각 선
    d.polygon([pt(R * 0.17, k * math.pi / 3 - math.pi / 2) for k in range(6)], fill=col)
    d.polygon([pt(R * 0.27, k * math.pi / 3) for k in range(6)], outline=col, width=max(2, w_main // 2))

# 1) 번짐(하늘빛) 층
glow = Image.new("RGBA", (S, S), (0, 0, 0, 0))
flake(ImageDraw.Draw(glow), 34, (120, 205, 255, 190))
glow = glow.filter(ImageFilter.GaussianBlur(22))
# 2) 결정 몸통(연한 하늘) 층
body = Image.new("RGBA", (S, S), (0, 0, 0, 0))
flake(ImageDraw.Draw(body), 16, (190, 235, 255, 235))
body = body.filter(ImageFilter.GaussianBlur(2))
# 3) 하얀 심 층
core = Image.new("RGBA", (S, S), (0, 0, 0, 0))
flake(ImageDraw.Draw(core), 6, (255, 255, 255, 255))

out = Image.alpha_composite(Image.alpha_composite(glow, body), core)
# 바깥 바닥 서리 (아주 옅은 육각 고리)
frost = Image.new("RGBA", (S, S), (0, 0, 0, 0))
ImageDraw.Draw(frost).polygon([pt(R * 0.62, k * math.pi / 3) for k in range(6)], outline=(200, 240, 255, 90), width=8)
frost = frost.filter(ImageFilter.GaussianBlur(4))
out = Image.alpha_composite(frost, out)
out = out.resize((256, 256), Image.LANCZOS)
out.save(os.path.join(TEX, "frost_step.png"))

json.dump({"textures": {"t": "jurumarble:item/aura/frost_step", "particle": "jurumarble:item/aura/frost_step"},
           "elements": [{"from": [0, 0, 0], "to": [16, 0.01, 16],
                         "faces": {"up": {"uv": [0, 0, 16, 16], "texture": "#t"}, "down": {"uv": [0, 16, 16, 0], "texture": "#t"}}}],
           "display": {"gui": {"rotation": [62, 0, 0], "translation": [0, 3, 0], "scale": [0.95, 0.95, 0.95]}}},
          open(os.path.join(MOD, "cos_frost_step.json"), "w"), indent=1)
json.dump({"model": {"type": "minecraft:model", "model": "jurumarble:item/cos_frost_step"}}, open(os.path.join(ITM, "cos_frost_step.json"), "w"), indent=2)
print("cos_frost_step")
