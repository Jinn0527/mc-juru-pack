"""옷 3벌 추가 (줄무늬 잠옷, 축구 유니폼, 체크 셔츠 + 청바지). python make_clothes2.py <assets/jurumarble>
갑옷 층 텍스처 64x32 (humanoid = 몸통/팔, humanoid_leggings = 다리). 칸 위치는 make_slots.py 와 같음."""
import json, os, sys
from PIL import Image

A = sys.argv[1]
CLEAR = (0, 0, 0, 0)
BODY = {"top": (20, 16, 28, 20), "bot": (28, 16, 36, 20), "r": (16, 20, 20, 32), "front": (20, 20, 28, 32), "l": (28, 20, 32, 32), "back": (32, 20, 40, 32)}
ARM = {"top": (44, 16, 48, 20), "bot": (48, 16, 52, 20), "r": (40, 20, 44, 32), "front": (44, 20, 48, 32), "l": (48, 20, 52, 32), "back": (52, 20, 56, 32)}
LEG = {"top": (4, 16, 8, 20), "bot": (8, 16, 12, 20), "r": (0, 20, 4, 32), "front": (4, 20, 8, 32), "l": (8, 20, 12, 32), "back": (12, 20, 16, 32)}


def hx(s, a=255):
    s = s.lstrip("#"); return (int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16), a)


def paint(im, part, fn):
    """fn(면이름, 면 안 x, 면 안 y(0=위), 면 너비, 그림 x, 그림 y) → 색 (None = 비움)"""
    for f, (x0, y0, x1, y1) in part.items():
        for y in range(y0, y1):
            for x in range(x0, x1):
                c = fn(f, x - x0, y - y0, x1 - x0, x, y)
                if c: im.putpixel((x, y), c)


def save(name, l1, l2):
    for sub, im in (("humanoid", l1), ("humanoid_leggings", l2)):
        d = os.path.join(A, "textures/entity/equipment", sub); os.makedirs(d, exist_ok=True)
        im.save(os.path.join(d, name + ".png"))
    os.makedirs(os.path.join(A, "equipment"), exist_ok=True)
    json.dump({"layers": {"humanoid": [{"texture": "jurumarble:" + name}], "humanoid_leggings": [{"texture": "jurumarble:" + name}]}},
              open(os.path.join(A, "equipment", name + ".json"), "w"), indent=1)


def new(): return Image.new("RGBA", (64, 32), CLEAR), Image.new("RGBA", (64, 32), CLEAR)


# ---------------------------------------------------------------- 줄무늬 잠옷 (하늘색 + 흰 세로줄, 단추)
SKY, SKY2, WH, BTN = hx("8EC8F0"), hx("78B4E0"), hx("F4FAFF"), hx("F6D24A")
def pj(f, x, y, w, gx, gy):
    if f in ("top", "bot"): return SKY
    return WH if gx % 3 == 0 else (SKY2 if gy % 4 == 0 else SKY)
l1, l2 = new()
paint(l1, BODY, lambda f, x, y, w, gx, gy: (BTN if y in (2, 5, 8) else WH) if (f == "front" and x == 4 and y < 11) else
      (WH if f == "front" and y == 0 and 2 <= x <= 5 else pj(f, x, y, w, gx, gy)))
paint(l1, ARM, lambda f, x, y, w, gx, gy: WH if (f != "top" and y == 11) else pj(f, x, y, w, gx, gy))
paint(l2, LEG, lambda f, x, y, w, gx, gy: WH if (f != "top" and y == 11) else pj(f, x, y, w, gx, gy))
save("pajamas", l1, l2)

# ---------------------------------------------------------------- 축구 유니폼 (빨강 반팔, 등번호 10, 흰 반바지, 빨간 양말)
RD, RD2, W2, NUM = hx("D8202C"), hx("B8141F"), hx("F6F6F6"), hx("FFFFFF")
TEN = ["1.111", "1.1.1", "1.1.1", "1.1.1", "1.111"]          # 3x5 숫자 두 개 (1, 0)
def soccer_body(f, x, y, w, gx, gy):
    if f in ("top", "bot"): return RD
    if f == "back" and 1 <= y <= 5 and 1 <= x <= 5 and TEN[y - 1][x - 1] == "1": return NUM
    if f == "front" and y == 0 and 3 <= x <= 4: return W2             # 브이넥
    if f in ("r", "l") and x in (1, 2): return W2                    # 옆줄
    return RD2 if y == 11 else RD
l1, l2 = new()
paint(l1, BODY, soccer_body)
paint(l1, ARM, lambda f, x, y, w, gx, gy: None if (f == "bot" or (f != "top" and y >= 4)) else (W2 if y == 3 else RD))
paint(l2, LEG, lambda f, x, y, w, gx, gy: (W2 if y <= 4 else (None if y <= 6 else (W2 if y == 7 else RD))) if f != "top" else W2)
save("soccer_kit", l1, l2)

# ---------------------------------------------------------------- 체크 셔츠 + 청바지
C1, C2, C3 = hx("C0262E"), hx("2A1A1C"), hx("7A1C22")
JE, JE2, ST = hx("3E5E96"), hx("324E80"), hx("D8A84A")
def check(gx, gy):
    a, b = (gx // 2) % 2, (gy // 2) % 2
    return C2 if a and b else (C3 if a or b else C1)
l1, l2 = new()
paint(l1, BODY, lambda f, x, y, w, gx, gy: (hx("E8E0D0") if y % 3 == 1 else C2) if (f == "front" and x == 4 and y < 12) else check(gx, gy))
paint(l1, ARM, lambda f, x, y, w, gx, gy: C2 if (f != "top" and y == 11) else check(gx, gy))
paint(l2, LEG, lambda f, x, y, w, gx, gy: ST if (f == "front" and y == 0) else (JE2 if (gx + gy) % 5 == 0 else JE))
save("flannel", l1, l2)
print("ok")
