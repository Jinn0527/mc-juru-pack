"""모자/안면/오라를 한 번에 쓰는 머리 아이템(cos_head) + 옷 3벌(갑옷 층 텍스처). python make_slots.py <assets/jurumarble>"""
import json, os, random, sys
from PIL import Image

A = sys.argv[1]
HAT = ["santa_hat", "cos_beanie", "cos_cat_ears", "cos_party_hat", "drunk_bottle", "drunk_tie", "drunk_bottle_tie", "cos_devil_horns", "cos_crown", "cos_top_hat", "cos_flower_crown", "cos_bear_ears",
       "cos_chef_hat", "cos_bunny_ears", "cos_antlers", "cos_cowboy_hat", "cos_wizard_hat", "cos_headphones", "cos_chick"]
FACE = ["cos_sunglasses", "drunk_blush", "drunk_nose", "cos_mustache", "cos_heart_glasses", "cos_mask", "cos_whiskers",
        "cos_round_glasses", "cos_eyepatch", "cos_santa_beard", "cos_glasses_3d", "cos_monocle", "cos_tears"]
AURA = ["cos_halo", "drunk_dizzy", "cos_rain_cloud", "cos_hearts", "cos_notes", "cos_question", "cos_sun", "cos_zzz", "cos_rainbow"]


def sel(idx, names):
    cases = []
    for n in names:
        m = json.load(open(os.path.join(A, "items", n + ".json"), encoding="utf-8"))["model"]
        cases.append({"when": n, "model": m})
    return {"type": "minecraft:select", "property": "minecraft:custom_model_data", "index": idx,
            "cases": cases, "fallback": {"type": "minecraft:empty"}}


json.dump({"model": {"type": "minecraft:composite", "models": [sel(0, HAT), sel(1, FACE), sel(2, AURA)]}},
          open(os.path.join(A, "items", "cos_head.json"), "w"), indent=1)

# ---------------------------------------------------------------- 옷 (64x32 갑옷 층)
def hx(s, a=255):
    s = s.lstrip("#"); return (int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16), a)


CLEAR = (0, 0, 0, 0)
# 부위별 면 (x0, y0, x1, y1)
BODY = {"top": (20, 16, 28, 20), "bot": (28, 16, 36, 20), "r": (16, 20, 20, 32), "front": (20, 20, 28, 32), "l": (28, 20, 32, 32), "back": (32, 20, 40, 32)}
ARM = {"top": (44, 16, 48, 20), "bot": (48, 16, 52, 20), "r": (40, 20, 44, 32), "front": (44, 20, 48, 32), "l": (48, 20, 52, 32), "back": (52, 20, 56, 32)}
LEG = {"top": (4, 16, 8, 20), "bot": (8, 16, 12, 20), "r": (0, 20, 4, 32), "front": (4, 20, 8, 32), "l": (8, 20, 12, 32), "back": (12, 20, 16, 32)}


def paint(im, part, fn, faces=None):
    """fn(면이름, 면 안 x, 면 안 y(0=위), 면 너비) → 색"""
    for f, (x0, y0, x1, y1) in part.items():
        if faces and f not in faces: continue
        for y in range(y0, y1):
            for x in range(x0, x1):
                c = fn(f, x - x0, y - y0, x1 - x0)
                if c: im.putpixel((x, y), c)


def save(name, l1, l2):
    for sub, im in (("humanoid", l1), ("humanoid_leggings", l2)):
        d = os.path.join(A, "textures/entity/equipment", sub); os.makedirs(d, exist_ok=True)
        im.save(os.path.join(d, name + ".png"))
    os.makedirs(os.path.join(A, "equipment"), exist_ok=True)
    json.dump({"layers": {"humanoid": [{"texture": "jurumarble:" + name}], "humanoid_leggings": [{"texture": "jurumarble:" + name}]}},
              open(os.path.join(A, "equipment", name + ".json"), "w"), indent=1)


def shade(c, k):
    return tuple(max(0, min(255, int(v * k))) for v in c[:3]) + (c[3],)


# 산타 옷
RED, RED2, WHITE, BLACK, GOLD = hx("C8202A"), hx("A8141E"), hx("F6F6F2"), hx("1A1414"), hx("F2C230")
l1, l2 = Image.new("RGBA", (64, 32), CLEAR), Image.new("RGBA", (64, 32), CLEAR)
def santa_body(f, x, y, w):
    if f in ("top", "bot"): return RED
    if y >= 10: return WHITE                                   # 밑단 털
    if y in (6, 7): return GOLD if (f == "front" and x in (3, 4)) else BLACK   # 벨트 + 버클
    if f == "front" and x in (3, 4): return WHITE              # 앞 여밈 털
    return RED2 if (x + y) % 5 == 0 else RED
paint(l1, BODY, santa_body)
paint(l1, ARM, lambda f, x, y, w: WHITE if (y >= 10 or f == "bot") else (RED2 if (x + y) % 5 == 0 else RED))
paint(l2, LEG, lambda f, x, y, w: (BLACK if y >= 8 else (RED2 if (x + y) % 5 == 0 else RED)) if f != "top" else RED)
save("santa_suit", l1, l2)

# 하와이안 셔츠 (반팔) + 베이지 반바지
r = random.Random(7)
ORG, ORG2, PINK, YEL, LEAF, CREAM = hx("F08A24"), hx("E07418"), hx("FF5C9A"), hx("FFE04A"), hx("2E9A4A"), hx("FFF4E0")
flowers = {}
for _ in range(70):   # 꽃 (+ 모양, 가운데 노랑) / 잎
    cx, cy = r.randrange(16, 56), r.randrange(16, 32)
    if r.random() < 0.3:
        flowers[(cx, cy)] = LEAF; flowers[(cx + 1, cy + 1)] = LEAF
        continue
    col = r.choice([PINK, CREAM, PINK, hx("FF3A3A")])
    for dx, dy in ((0, -1), (-1, 0), (1, 0), (0, 1)): flowers[(cx + dx, cy + dy)] = col
    flowers[(cx, cy)] = YEL
def hawaii(f, x, y, w, gx, gy):
    c = flowers.get((gx, gy))
    return c or (ORG2 if (x * 3 + y) % 7 == 0 else ORG)
l1, l2 = Image.new("RGBA", (64, 32), CLEAR), Image.new("RGBA", (64, 32), CLEAR)
for part, short in ((BODY, False), (ARM, True)):
    for f, (x0, y0, x1, y1) in part.items():
        for yy in range(y0, y1):
            for xx in range(x0, x1):
                x, y = xx - x0, yy - y0
                if short and (f == "bot" or (f != "top" and y >= 5)): continue      # 반팔
                c = hawaii(f, x, y, x1 - x0, xx, yy)
                if part is BODY and f == "front" and x in (3, 4): c = CREAM if y % 3 else hx("A86020")  # 단추줄
                if part is BODY and f == "front" and y == 0: c = CREAM          # 깃
                l1.putpixel((xx, yy), c)
BEI = hx("D8C08C")
paint(l2, LEG, lambda f, x, y, w: (shade(BEI, 0.85) if y == 5 else BEI) if (f == "top" or y <= 5) else None)
save("hawaiian_shirt", l1, l2)

# 턱시도
BK, BK2, SH, BOW, BTN = hx("1C1C24"), hx("2C2C3A"), hx("F8F8F8"), hx("B0182A"), hx("8A8A96")
l1, l2 = Image.new("RGBA", (64, 32), CLEAR), Image.new("RGBA", (64, 32), CLEAR)
def tux(f, x, y, w):
    if f != "front": return BK
    if y <= 1 and 2 <= x <= 5: return BOW if (x in (2, 5) or y == 0) else shade(BOW, 0.7)    # 나비넥타이
    if 3 <= x <= 4 and y <= 8: return BTN if y in (4, 7) else SH                             # 셔츠
    if (x == 2 or x == 5) and y <= 6: return SH if y <= 2 else BK2                          # 깃/라펠
    if (x == 1 or x == 6) and y <= 6: return BK2
    return BK
paint(l1, BODY, tux)
paint(l1, ARM, lambda f, x, y, w: SH if (f != "top" and y == 11) or f == "bot" else BK)
paint(l2, LEG, lambda f, x, y, w: hx("0C0C10") if y >= 10 else (BK2 if (f in ("r", "l") and x == 2) else BK))
save("tuxedo", l1, l2)
print("ok")
