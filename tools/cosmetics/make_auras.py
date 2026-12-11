"""몸을 감싸는 오라 9종의 그림. python make_auras.py <assets/jurumarble>
오라 자체는 서버(BoardGame DrunkLook)가 파티클로 그림 → 여기선 상점에 쓰는 그림만 만듦:
- aura_<이름>     : 상점 칸 아이콘 (작은 사람 + 둘레 기운, 32px)
- aura_<이름>_bg  : 미리보기에서 캐릭터 뒤에 까는 기운 (사람 없이, 64px)
- aura_circle     : 발밑 마법진 (256px 판, 서버가 ItemDisplay 로 발밑에 눕혀 돌림. 아이콘·미리보기도 이 모델을 비스듬히 봄)
이름: frost 냉기 · cherry 벚꽃 바람 · flame 불꽃 기운 · spark 번개 기운 · dark 어둠의 기운 · soul 영혼 불꽃 · gold 황금 기운 · rainbow 무지개 기운
"""
import colorsys, json, math, os, random, sys
from PIL import Image, ImageDraw, ImageFilter

ROOT = sys.argv[1]
TEX = os.path.join(ROOT, "textures/item/aura"); MOD = os.path.join(ROOT, "models/item"); ITM = os.path.join(ROOT, "items")
os.makedirs(TEX, exist_ok=True)


def hx(s, a=255):
    s = s.lstrip("#"); return (int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16), a)


def person(n):
    """n x n 칸 안의 작은 사람 (칸 좌표 → 부위). 32 기준으로 그리고 n 에 맞춰 늘림"""
    k = n / 32.0
    parts = {"head": (12, 7, 20, 15), "body": (12, 15, 20, 23), "armL": (9, 15, 12, 22), "armR": (20, 15, 23, 22), "legL": (12, 23, 16, 29), "legR": (16, 23, 20, 29)}
    mask = {}
    for name, (x0, y0, x1, y1) in parts.items():
        for y in range(int(y0 * k), int(y1 * k)):
            for x in range(int(x0 * k), int(x1 * k)): mask[(x, y)] = name
    return mask


def aura(n, cols, seed, rainbow=False, with_person=True):
    """사람 둘레로 타오르는 기운. cols = 안쪽 → 바깥쪽 색 3개"""
    mask = person(n)
    pts = list(mask)
    im = Image.new("RGBA", (n, n), (0, 0, 0, 0))
    k = n / 32.0
    cx, cy = n / 2, n * 0.56
    for y in range(n):
        for x in range(n):
            if (x, y) in mask: continue
            d = min(math.hypot(x - px, y - py) for px, py in pts) / k
            ang = math.atan2(y - cy, x - cx)
            wob = 0.9 * math.sin(ang * 5 + seed) + 0.6 * math.sin(ang * 9 + seed * 2.3) + 0.4 * math.sin(ang * 14 + seed * 0.7)
            th = 3.3 + wob + max(0.0, (cy - y) / cy) * 3.4          # 위로 갈수록 길게 타오름
            if d > th: continue
            t = d / th
            if rainbow:
                r, g, b = colorsys.hsv_to_rgb((ang / (2 * math.pi) + 0.25) % 1.0, 0.75 - 0.35 * (1 - t), 1.0)
                c = (int(r * 255), int(g * 255), int(b * 255))
            else:
                c = cols[0][:3] if t < 0.34 else cols[1][:3] if t < 0.7 else cols[2][:3]
            im.putpixel((x, y), c + (int(255 - 120 * t),))
    if with_person:
        shade = {"head": hx("5A5C70"), "body": hx("3C3E50"), "armL": hx("464860"), "armR": hx("464860"), "legL": hx("30323F"), "legR": hx("383A4A")}
        for (x, y), part in mask.items(): im.putpixel((x, y), shade[part])
    else:
        inner = (255, 255, 255) if rainbow else cols[0][:3]
        for (x, y) in mask: im.putpixel((x, y), inner + (150,))
    return im


def dots(im, seed, col, shape, count):
    """기운 가장자리에 반짝이 (shape: dot · plus · petal · zig)"""
    r = random.Random(seed)
    n = im.size[0]; k = n // 32
    for _ in range(count):
        a = r.uniform(0, 2 * math.pi); rad = r.uniform(9.5, 14) * k
        x, y = int(n / 2 + rad * math.cos(a) * 0.8), int(n * 0.5 + rad * math.sin(a))
        px = [(0, 0)]
        if shape == "plus": px = [(0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)]
        elif shape == "petal": px = [(0, 0), (1, 0), (1, 1)]
        elif shape == "zig": px = [(0, 0), (1, 1), (0, 2), (1, 3)]
        for dx, dy in px:
            for sx in range(k):
                for sy in range(k):
                    X, Y = x + dx * k + sx, y + dy * k + sy
                    if 0 <= X < n and 0 <= Y < n: im.putpixel((X, Y), col)


AURAS = {   # 이름: (안쪽, 가운데, 바깥 색, 반짝이 색, 반짝이 모양, 개수)
    "frost": ("F4FCFF", "A8DCFF", "5AA8F0", "FFFFFF", "plus", 6),
    "cherry": ("FFF0F6", "FFB7D5", "F07AAE", "FF8FC0", "petal", 8),
    "flame": ("FFF27A", "FF9A1A", "E0301C", "FFD23C", "dot", 6),
    "spark": ("FFFFFF", "FFF27A", "F0B020", "FFFFFF", "zig", 5),
    "dark": ("B070E8", "5A1E8C", "1E0A34", "D8A0FF", "dot", 6),
    "soul": ("E0FFFF", "58E0E8", "1890A8", "C0FFFF", "dot", 6),
    "gold": ("FFFBD8", "FFD23C", "E89A10", "FFFFFF", "plus", 6),
    "rainbow": ("FFFFFF", "FFFFFF", "FFFFFF", "FFFFFF", "plus", 6),
}


def flat_item(name, tex):
    json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": "jurumarble:item/aura/" + tex}}, open(os.path.join(MOD, name + ".json"), "w"), indent=1)
    json.dump({"model": {"type": "minecraft:model", "model": "jurumarble:item/" + name}}, open(os.path.join(ITM, name + ".json"), "w"), indent=2)


for i, (name, (c0, c1, c2, sp, shape, cnt)) in enumerate(AURAS.items()):
    cols = (hx(c0), hx(c1), hx(c2))
    icon = aura(32, cols, 3 + i * 1.7, rainbow=name == "rainbow")
    dots(icon, 50 + i, hx(sp), shape, cnt)
    icon.save(os.path.join(TEX, name + ".png"))
    bg = aura(64, cols, 3 + i * 1.7, rainbow=name == "rainbow", with_person=False)
    dots(bg, 50 + i, hx(sp), shape, cnt + 3)
    bg.save(os.path.join(TEX, name + "_bg.png"))
    flat_item("aura_" + name, name)
    flat_item("aura_" + name + "_bg", name + "_bg")
    print("aura_" + name)

# ---------------------------------------------------------------- 발밑 마법진 (크게 그려서 줄임)
B = 1024
im = Image.new("RGBA", (B, B), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
C = B / 2; R = B * 0.47
LINE, VIO = (150, 238, 255, 255), (200, 120, 255, 255)


def ring(r, w, col):
    d.ellipse((C - r, C - r, C + r, C + r), outline=col, width=int(w))


def poly_at(n, r, rot, w, col):
    pts = [(C + r * math.cos(rot + 2 * math.pi * i / n), C + r * math.sin(rot + 2 * math.pi * i / n)) for i in range(n)]
    d.line(pts + [pts[0]], fill=col, width=int(w), joint="curve")
    return pts


ring(R, B * 0.03, LINE); ring(R * 0.84, B * 0.016, VIO); ring(R * 0.42, B * 0.02, LINE); ring(R * 0.34, B * 0.01, VIO)
tri = poly_at(3, R * 0.82, -math.pi / 2, B * 0.02, LINE) + poly_at(3, R * 0.82, math.pi / 2, B * 0.02, LINE)     # 육각별
for (x, y) in tri:
    rr = R * 0.075
    d.ellipse((x - rr, y - rr, x + rr, y + rr), fill=(60, 30, 120, 240), outline=VIO, width=int(B * 0.012))
rnd = random.Random(12)
for i in range(24):                    # 두 고리 사이의 룬 글자 (짧은 획 몇 개)
    a = 2 * math.pi * i / 24
    bx, by = C + R * 0.92 * math.cos(a), C + R * 0.92 * math.sin(a)
    ux, uy = math.cos(a), math.sin(a); vx, vy = -uy, ux
    for _ in range(rnd.randint(2, 3)):
        s0, t0, s1, t1 = (rnd.uniform(-0.03, 0.03) * R for _ in range(4))
        d.line((bx + ux * s0 + vx * t0, by + uy * s0 + vy * t0, bx + ux * s1 + vx * t1, by + uy * s1 + vy * t1), fill=LINE, width=int(B * 0.011))
for i in range(8):                     # 가운데 여덟 갈래 별
    a = math.pi / 8 + 2 * math.pi * i / 8
    rr = R * (0.3 if i % 2 == 0 else 0.18)
    d.line((C, C, C + rr * math.cos(a), C + rr * math.sin(a)), fill=VIO if i % 2 else LINE, width=int(B * 0.016))
glow = im.filter(ImageFilter.GaussianBlur(B * 0.022))
glow = Image.alpha_composite(glow, glow)            # 빛 번짐을 두 겹으로 진하게
disc = Image.new("RGBA", (B, B), (0, 0, 0, 0)); dd = ImageDraw.Draw(disc)
for k in range(40, 0, -1):             # 은은한 보랏빛 바닥
    r = R * k / 40
    dd.ellipse((C - r, C - r, C + r, C + r), fill=(110, 60, 230, int(90 * (1 - k / 40) + 60)))
out = Image.alpha_composite(Image.alpha_composite(disc, glow), im).resize((256, 256), Image.LANCZOS)
out.save(os.path.join(TEX, "circle.png"))
json.dump({"textures": {"t": "jurumarble:item/aura/circle", "particle": "jurumarble:item/aura/circle"},
           "elements": [{"from": [0, 0, 0], "to": [16, 0.01, 16], "faces": {
               "up": {"uv": [0, 0, 16, 16], "texture": "#t"}, "down": {"uv": [0, 16, 16, 0], "texture": "#t"}}}],
           "display": {"gui": {"rotation": [62, 0, 0], "translation": [0, 3, 0], "scale": [0.95, 0.95, 0.95]}}},
          open(os.path.join(MOD, "aura_circle.json"), "w"), indent=1)
json.dump({"model": {"type": "minecraft:model", "model": "jurumarble:item/aura_circle"}}, open(os.path.join(ITM, "aura_circle.json"), "w"), indent=2)
print("aura_circle")
