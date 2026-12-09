"""주루마블 취기 치장템 리소스: 맥주잔, 홍조, 머리 넥타이, 빙글빙글 별 오라 (모델 + 텍스처)"""
import json, math, os, sys
from PIL import Image, ImageDraw

ROOT = sys.argv[1]  # .../assets/jurumarble
TEX = os.path.join(ROOT, "textures/item/drunk")
MOD = os.path.join(ROOT, "models/item")
ITM = os.path.join(ROOT, "items")
os.makedirs(TEX, exist_ok=True)


def save(img, name):
    img.save(os.path.join(TEX, name + ".png"))


# ---------- 텍스처 ----------
# 맥주 (호박색 + 거품 방울)
im = Image.new("RGBA", (16, 16), (255, 184, 40, 225))
d = ImageDraw.Draw(im)
for y in range(16):
    for x in range(16):
        r, g, b, a = im.getpixel((x, y))
        k = y / 15
        im.putpixel((x, y), (int(r - 30 * k), int(g - 40 * k), int(b), a))
for (x, y) in [(3, 12), (9, 9), (12, 13), (5, 6), (11, 4), (7, 14), (2, 3)]:
    im.putpixel((x, y), (255, 226, 140, 255))
d.line([(1, 0), (1, 15)], fill=(255, 220, 150, 120))
save(im, "beer")
# 거품
im = Image.new("RGBA", (16, 16), (250, 248, 240, 255))
for (x, y) in [(2, 3), (6, 1), (10, 5), (13, 2), (4, 9), (9, 11), (12, 13), (1, 14), (7, 7)]:
    im.putpixel((x, y), (228, 222, 205, 255))
save(im, "foam")
# 유리 손잡이 / 테두리
im = Image.new("RGBA", (16, 16), (215, 235, 248, 45))
for x in range(16):
    if x % 8 == 0:
        for y in range(16): im.putpixel((x, y), (255, 255, 255, 140))
    elif x % 8 == 1:
        for y in range(16): im.putpixel((x, y), (200, 225, 240, 80))
for x in range(16): im.putpixel((x, 0), (255, 255, 255, 200))
save(im, "glass")
# 홍조 (가운데 진하고 가장자리 투명한 분홍 타원 + 사선 세 줄)
im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
for y in range(16):
    for x in range(16):
        dx, dy = (x - 7.5) / 7.5, (y - 7.5) / 6
        r = math.hypot(dx, dy)
        if r < 1:
            a = int(190 * (1 - r) ** 0.7)
            im.putpixel((x, y), (255, 92, 120, a))
d = ImageDraw.Draw(im)
for i in range(3):
    x0 = 4 + i * 3
    d.line([(x0 + 2, 5), (x0, 10)], fill=(225, 40, 80, 230))
save(im, "blush")
# 넥타이 (빨강 + 금색 사선 줄무늬)
im = Image.new("RGBA", (16, 16), (178, 22, 34, 255))
d = ImageDraw.Draw(im)
for k in range(-16, 32, 8):
    d.line([(k, 0), (k + 16, 16)], fill=(232, 178, 40, 255), width=1)
    d.line([(k + 2, 0), (k + 18, 16)], fill=(130, 12, 24, 255), width=1)
save(im, "tie")
# 빙글빙글 별 오라: 32x32 프레임 16장 (세로로 쌓음) + 애니메이션
F, S = 16, 32
sheet = Image.new("RGBA", (S, S * F), (0, 0, 0, 0))


def star(dr, cx, cy, r, col):
    pts = []
    for i in range(10):
        ang = -math.pi / 2 + i * math.pi / 5
        rr = r if i % 2 == 0 else r * 0.45
        pts.append((cx + rr * math.cos(ang), cy + rr * math.sin(ang)))
    dr.polygon(pts, fill=col)


for f in range(F):
    fr = Image.new("RGBA", (S * 4, S * 4), (0, 0, 0, 0))   # 4배로 그리고 줄임 (부드럽게)
    dr = ImageDraw.Draw(fr)
    c = S * 2
    rot = 2 * math.pi * f / F
    # 희미한 고리
    dr.ellipse([c - 46, c - 46, c + 46, c + 46], outline=(255, 230, 120, 70), width=5)
    for i in range(5):
        a = rot + i * 2 * math.pi / 5
        x, y = c + 46 * math.cos(a), c + 46 * math.sin(a)
        col = [(255, 221, 64, 255), (255, 255, 255, 255), (255, 140, 200, 255), (255, 221, 64, 255), (140, 220, 255, 255)][i]
        star(dr, x, y, 13, col)
    sheet.paste(fr.resize((S, S), Image.LANCZOS), (0, f * S))
sheet.save(os.path.join(TEX, "dizzy.png"))
json.dump({"animation": {"frametime": 2, "interpolate": False}}, open(os.path.join(TEX, "dizzy.png.mcmeta"), "w"))


# ---------- 모델 ----------
def box(frm, to, tex, faces="nesw ud", rot=None, uv=None):
    names = {"n": "north", "e": "east", "s": "south", "w": "west", "u": "up", "d": "down"}
    e = {"from": frm, "to": to, "faces": {}}
    for ch in faces:
        if ch == " ":
            continue
        e["faces"][names[ch]] = {"uv": uv or [0, 0, 16, 16], "texture": "#" + tex}
    if rot:
        e["rotation"] = rot
    return e


HEAD_DISPLAY = {
    "head": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]},
    "gui": {"rotation": [30, 225, 0], "translation": [0, -2, 0], "scale": [0.55, 0.55, 0.55]},
    "ground": {"translation": [0, 2, 0], "scale": [0.3, 0.3, 0.3]},
    "fixed": {"translation": [0, 0, 0], "scale": [0.5, 0.5, 0.5]},
}

# 머리 = 모델 좌표 1.6 ~ 14.4 (머리 한 칸 1.6), 얼굴은 +z(남쪽)
P = 1.6
FRONT = 1.6 - 0.95  # 얼굴은 -z(북쪽), 스킨 겉옷층(0.8) 바깥
blush = [
    box([1.6 + P * 0.6, 14.4 - P * 6.2, FRONT], [1.6 + P * 2.9, 14.4 - P * 4.9, FRONT], "blush", "n"),
    box([1.6 + P * 5.1, 14.4 - P * 6.2, FRONT], [1.6 + P * 7.4, 14.4 - P * 4.9, FRONT], "blush", "n"),
]
tie = [
    # 이마에 두른 띠
    box([0.55, 14.4 - P * 2.2, 0.55], [15.45, 14.4 - P * 1.2, 15.45], "tie", "nesw"),
    # 오른쪽 매듭
    box([15.4, 14.4 - P * 2.6, 6.8], [16.6, 14.4 - P * 0.8, 9.2], "tie"),
    # 늘어진 끝 두 가닥
    box([15.7, 4.2, 7.1], [16.3, 12.0, 8.5], "tie", rot={"angle": 22.5, "axis": "x", "origin": [16, 12, 7.8]}),
    box([15.7, 5.2, 7.5], [16.3, 12.0, 8.9], "tie", rot={"angle": -22.5, "axis": "x", "origin": [16, 12, 8.2]}),
]
aura = [
    box([-4, 19.2, -4], [20, 19.2, 20], "dizzy", "ud"),
]
TEXTURES = {
    "blush": "jurumarble:item/drunk/blush",
    "tie": "jurumarble:item/drunk/tie",
    "dizzy": "jurumarble:item/drunk/dizzy",
    "particle": "jurumarble:item/drunk/tie",
}
BL = os.path.join(os.path.dirname(os.path.abspath(__file__)), "bl")
tie = json.load(open(os.path.join(BL, "tie_elements.json")))  # 블렌더 모델 → 상자
for name, elems in [("drunk_blush", blush), ("drunk_tie", blush + tie), ("drunk_dizzy", blush + tie + aura)]:
    json.dump({"textures": TEXTURES, "elements": elems, "display": HEAD_DISPLAY},
              open(os.path.join(MOD, name + ".json"), "w"), indent=1)
    json.dump({"model": {"type": "minecraft:model", "model": "jurumarble:item/" + name}},
              open(os.path.join(ITM, name + ".json"), "w"), indent=2)

# 맥주잔 (손에 듦)
mug = [
    box([4, 0, 4], [12, 10, 12], "beer"),
    box([3.6, 10, 3.6], [12.4, 12.4, 12.4], "foam"),
    box([12, 7, 7], [14.2, 8.2, 9], "glass"),
    box([12, 1.8, 7], [14.2, 3, 9], "glass"),
    box([13.2, 3, 7], [14.4, 7, 9], "glass"),
]
mug = json.load(open(os.path.join(BL, "mug_elements.json")))  # 블렌더 모델 → 상자
mug_display = {
    "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 1.5, 1.5], "scale": [0.55, 0.55, 0.55]},
    "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [0, 1.5, 1.5], "scale": [0.55, 0.55, 0.55]},
    "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
    "firstperson_lefthand": {"rotation": [0, 45, 0], "translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
    "gui": {"rotation": [25, 30, 0], "translation": [0, 0, 0], "scale": [0.75, 0.75, 0.75]},
    "ground": {"translation": [0, 2, 0], "scale": [0.4, 0.4, 0.4]},
    "fixed": {"translation": [0, 0, 0], "scale": [0.6, 0.6, 0.6]},
}
json.dump({"textures": {"beer": "jurumarble:item/drunk/beer", "foam": "jurumarble:item/drunk/foam",
                        "glass": "jurumarble:item/drunk/glass", "particle": "jurumarble:item/drunk/foam"},
           "elements": mug, "display": mug_display}, open(os.path.join(MOD, "beer_mug.json"), "w"), indent=1)
json.dump({"model": {"type": "minecraft:model", "model": "jurumarble:item/beer_mug"}},
          open(os.path.join(ITM, "beer_mug.json"), "w"), indent=2)
print("ok")
