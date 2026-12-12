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

# 마인크래프트 느낌 픽셀 그림: 64px 에 1픽셀 선으로 직접 찍음 (흐림 없음). 색은 흰 심 / 연하늘 / 하늘 테두리 셋
P = 64
c0 = (P - 1) / 2
core = Image.new("L", (P, P), 0)
cd = ImageDraw.Draw(core)
def q(r, a): return (round(c0 + math.cos(a) * r), round(c0 + math.sin(a) * r))
ARM = 29
for k in range(6):
    a = k * math.pi / 3 - math.pi / 2
    cd.line([q(3, a), q(ARM, a)], fill=255, width=1)
    for f, L in ((0.34, 9), (0.58, 7), (0.80, 4)):   # 60도 잔가지 세 쌍
        b0 = q(ARM * f, a)
        for sgn in (-1, 1):
            b = a + sgn * math.pi / 3
            cd.line([b0, (round(b0[0] + math.cos(b) * L), round(b0[1] + math.sin(b) * L))], fill=255, width=1)
    # 끝 작은 마름모
    t = q(ARM, a); cd.point([q(ARM - 1, a + 0.07), q(ARM - 1, a - 0.07), q(ARM + 1, a)], fill=255)
# 가운데: 작은 육각판 + 바깥 육각 고리
cd.polygon([q(3.2, k * math.pi / 3 - math.pi / 2) for k in range(6)], fill=255)
ring = [q(7, k * math.pi / 3) for k in range(6)]
cd.line(ring + [ring[0]], fill=255, width=1)
grow = core.filter(ImageFilter.MaxFilter(3))           # 선 둘레 1칸
out = Image.new("RGBA", (P, P), (0, 0, 0, 0))
px = out.load(); c_, g_ = core.load(), grow.load()
for y in range(P):
    for x in range(P):
        r = math.hypot(x - c0, y - c0)
        if c_[x, y]: px[x, y] = (255, 255, 255, 255) if r < 10 or (x * 7 + y * 3) % 6 == 0 else (205, 242, 255, 255)
        elif g_[x, y]: px[x, y] = (90, 180, 240, 150)
out.save(os.path.join(TEX, "frost_step.png"))

json.dump({"textures": {"t": "jurumarble:item/aura/frost_step", "particle": "jurumarble:item/aura/frost_step"},
           "elements": [{"from": [0, 0, 0], "to": [16, 0.01, 16],
                         "faces": {"up": {"uv": [0, 0, 16, 16], "texture": "#t"}, "down": {"uv": [0, 16, 16, 0], "texture": "#t"}}}],
           "display": {"gui": {"rotation": [62, 0, 0], "translation": [0, 3, 0], "scale": [0.95, 0.95, 0.95]}}},
          open(os.path.join(MOD, "cos_frost_step.json"), "w"), indent=1)
json.dump({"model": {"type": "minecraft:model", "model": "jurumarble:item/cos_frost_step"}}, open(os.path.join(ITM, "cos_frost_step.json"), "w"), indent=2)
print("cos_frost_step")
