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
# 빨간 코 (진한 빨강 + 위쪽 하이라이트)
im = Image.new("RGBA", (16, 16), (200, 20, 25, 255))
for y in range(16):
    for x in range(16):
        k = y / 15
        im.putpixel((x, y), (int(235 - 70 * k), int(40 - 25 * k), int(40 - 20 * k), 255))
for (x, y) in [(5, 3), (6, 3), (5, 4), (10, 6)]:
    im.putpixel((x, y), (255, 200, 200, 255))
save(im, "nose")
# 넥타이 (빨강 + 금색 사선 줄무늬)
im = Image.new("RGBA", (16, 16), (178, 22, 34, 255))
d = ImageDraw.Draw(im)
for k in range(-16, 32, 8):
    d.line([(k, 0), (k + 16, 16)], fill=(232, 178, 40, 255), width=1)
    d.line([(k + 2, 0), (k + 18, 16)], fill=(130, 12, 24, 255), width=1)
save(im, "tie")
# 별 / 거품 스프라이트 (ItemDisplay 로 머리 주위에 띄움)
def star_pts(cx, cy, r, ri):
    pts = []
    for i in range(10):
        ang = -math.pi / 2 + i * math.pi / 5
        rr = r if i % 2 == 0 else ri
        pts.append((cx + rr * math.cos(ang), cy + rr * math.sin(ang)))
    return pts


big = Image.new("RGBA", (128, 128), (0, 0, 0, 0)); d = ImageDraw.Draw(big)
d.polygon(star_pts(64, 68, 62, 26), fill=(150, 90, 0, 255))
d.polygon(star_pts(64, 66, 54, 22), fill=(255, 205, 40, 255))
d.polygon(star_pts(56, 56, 22, 9), fill=(255, 246, 170, 255))
big.resize((16, 16), Image.LANCZOS).point(lambda v: v).save(os.path.join(TEX, "star.png"))
big = Image.new("RGBA", (128, 128), (0, 0, 0, 0)); d = ImageDraw.Draw(big)
d.ellipse([8, 8, 120, 120], fill=(235, 245, 255, 70), outline=(255, 255, 255, 230), width=10)
d.ellipse([32, 28, 58, 50], fill=(255, 255, 255, 240))
big.resize((16, 16), Image.LANCZOS).save(os.path.join(TEX, "bubble.png"))
for n in ("star", "bubble"):
    json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": "jurumarble:item/drunk/" + n}},
              open(os.path.join(MOD, "drunk_" + n + ".json"), "w"), indent=1)
    json.dump({"model": {"type": "minecraft:model", "model": "jurumarble:item/drunk_" + n}},
              open(os.path.join(ITM, "drunk_" + n + ".json"), "w"), indent=2)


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
tie = [
    # 이마에 두른 띠
    box([0.55, 14.4 - P * 2.2, 0.55], [15.45, 14.4 - P * 1.2, 15.45], "tie", "nesw"),
    # 오른쪽 매듭
    box([15.4, 14.4 - P * 2.6, 6.8], [16.6, 14.4 - P * 0.8, 9.2], "tie"),
    # 늘어진 끝 두 가닥
    box([15.7, 4.2, 7.1], [16.3, 12.0, 8.5], "tie", rot={"angle": 22.5, "axis": "x", "origin": [16, 12, 7.8]}),
    box([15.7, 5.2, 7.5], [16.3, 12.0, 8.9], "tie", rot={"angle": -22.5, "axis": "x", "origin": [16, 12, 8.2]}),
]
TEXTURES = {
    "tie": "jurumarble:item/drunk/tie",
    "nose": "jurumarble:item/drunk/nose",
    "particle": "jurumarble:item/drunk/tie",
}
BL = os.path.join(os.path.dirname(os.path.abspath(__file__)), "bl")
tie = json.load(open(os.path.join(BL, "tie_elements.json")))  # 블렌더 모델 → 상자
nose = json.load(open(os.path.join(BL, "nose_elements.json")))
for name, elems in [("drunk_nose", nose), ("drunk_tie", nose + tie)]:  # 홍조는 사람마다 얼굴 위치가 달라서 뺌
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
