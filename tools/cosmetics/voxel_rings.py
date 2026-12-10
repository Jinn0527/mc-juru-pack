"""허리 튜브 5종 (줄무늬/수박/도넛/오리/홍학): 날개와 같은 복셀 방식. UI 모드가 그림 (BodyFx.waist → WingMesh).
python voxel_rings.py <client-mod/src/main/resources/assets/jurumarble/wing> <assets/jurumarble> [미리보기.png]
칸 (i, j, k): i = 옆, j = 위, k = 등 뒤쪽, 튜브 한가운데가 원점. 한 칸 = 1/32 블록 = 몸 반 픽셀"""
import os, sys, math, json
HERE = os.path.dirname(os.path.abspath(__file__))
src = open(os.path.join(HERE, "voxel_wings.py"), encoding="utf-8").read()
exec(src[:src.index("prev = []")])     # Vox, export, hexs, bez, mix

RX, RZ, R = 15.0, 13.5, 6.0            # 고리 반지름(옆, 앞뒤), 튜브 굵기 (칸)
TAU = math.pi * 2


def shade(pal, x): return pal[int(max(0, min(len(pal) - 1, round(x))))]


def ring(V, paint, r=lambda a: R):
    """paint(a, b, lum, i, j, k) → 색. a = 고리 둘레 각도(앞 0), b = 튜브 단면 각도(밖 0, 위 90도), lum = 0~1 밝기"""
    for i in range(-24, 25):
        for k in range(-24, 25):
            x, z = i + .5, k + .5
            f = math.hypot(x / RX, z / RZ); g = math.hypot(x / RX ** 2, z / RZ ** 2) / f
            d = (f - 1) / g; a = math.atan2(x, -z); rr = r(a)
            for j in range(-8, 8):
                y = j + .5
                if math.hypot(d, y) > rr: continue
                b = math.atan2(y, d)
                lum = .5 + .42 * math.sin(b) + .06 * (x / 22)
                V.put(i, j, k, paint(a, b, lum, i, j, k))


def ball(V, c, rad, paint):
    cx, cy, cz = c; rx, ry, rz = rad if isinstance(rad, tuple) else (rad,) * 3
    for i in range(int(cx - rx) - 2, int(cx + rx) + 2):
        for j in range(int(cy - ry) - 2, int(cy + ry) + 2):
            for k in range(int(cz - rz) - 2, int(cz + rz) + 2):
                x, y, z = (i + .5 - cx) / rx, (j + .5 - cy) / ry, (k + .5 - cz) / rz
                if x * x + y * y + z * z <= 1:
                    c2 = paint(x, y, z, i, j, k)
                    if c2 is not None: V.put(i, j, k, c2)


def eyes(V, y, z, x):
    """옆에 붙은 까만 눈 2×3 + 하얀 반짝이. x = 눈 바깥 칸 (오른쪽), 왼쪽은 -1-x"""
    for s in (x, -1 - x):
        for k in (z, z + 1):
            for j in (y, y + 1, y + 2): V.put(s, j, k, (24, 18, 28))
        V.put(s, y + 2, z, (255, 255, 255))


def stripe():
    V = Vox()
    red = hexs("#7d1020", "#a81a28", "#d02a34", "#ea4046", "#ff5e5e", "#ff8f88")
    wh = hexs("#9fa6bc", "#c3c9d8", "#e0e4ec", "#f2f4f8", "#fdfdff", "#ffffff")
    N = 10
    def paint(a, b, lum, i, j, k):
        t = (a / TAU * N + .25) % 1
        x = lum * 5
        if min(t % .5, .5 - t % .5) < .035: x -= .9                       # 이음매
        if .62 < math.sin(b) < .90 and math.cos(b) > 0 and (t % .5) > .12 and (t % .5) < .30: x += 1.2   # 반짝
        return shade(red if t < .5 else wh, x)
    ring(V, paint)
    # 공기 마개 (오른쪽 뒤 위)
    for di in range(2):
        for dk in range(2):
            for dj in range(2): V.put(10 + di, 5 + dj, 9 + dk, (255, 255, 255) if dj else (200, 206, 220))
    return V


def melon():
    V = Vox()
    gr = hexs("#0f3a1c", "#17552a", "#207238", "#2f9148", "#49b05c", "#6bcb78")
    dk = hexs("#08240f", "#0c3217", "#12431f", "#1a5628", "#246a34", "#328044")
    rd = hexs("#8d1428", "#b81f36", "#dd3346", "#f04c58", "#ff6a70", "#ff8c8c")
    def paint(a, b, lum, i, j, k):
        x = lum * 5; c = math.cos(b); s = math.sin(b)
        if c < .18:                                         # 안쪽 = 빨간 속
            t = (a / TAU * 16) % 1; row = int((b + math.pi) / .55)
            t = ((a / TAU * 16) + .5 * (row % 2)) % 1
            if abs(t - .5) < .13 and abs((b / .55) % 1 - .5) < .24: return (34, 20, 22)   # 씨
            return shade(rd, x + .6)
        if c < .36: return shade(hexs("#c9d8a0", "#e6eec4", "#f6f8de"), lum * 2)           # 흰 껍질
        w = .5 + .5 * math.sin(a * 13 + math.sin(b * 5 + a * 3) * .7)
        return shade(dk if w > .62 else gr, x)
    ring(V, paint)
    return V


def donut():
    V = Vox()
    br = hexs("#7a4416", "#9c5c22", "#bf7a34", "#d9974a", "#ecb368", "#f8cf90")
    pk = hexs("#b83a78", "#d9549a", "#f072b4", "#fb8ec8", "#ffaad8", "#ffc8e6")
    sp = hexs("#fff3a0", "#7fe0ff", "#ffffff", "#8df08a", "#ff5a5a", "#b58cff")
    r2 = np.random.default_rng(3); spr = {}
    for _ in range(90):                                   # 스프링클: 윗면에 길이 2 막대
        a = r2.uniform(0, TAU); q = r2.uniform(-.8, .8)
        x, z = (RX + q * R) * math.sin(a), -(RZ + q * R) * math.cos(a)
        c = sp[int(r2.integers(len(sp)))]; i, k = int(math.floor(x)), int(math.floor(z))
        di, dk = [(1, 0), (0, 1), (1, 1), (1, -1)][int(r2.integers(4))]
        if any((i + m, k + n) in spr for m in range(-2, 4) for n in range(-2, 4)): continue
        spr[(i, k)] = spr[(i + di, k + dk)] = c
    def paint(a, b, lum, i, j, k):
        edge = -.6 + 1.5 * math.sin(a * 7) + .9 * math.sin(a * 12 + 1)   # 흘러내리는 크림
        if j + .5 > edge: return spr[(i, k)] if (i, k) in spr and j >= 3 else shade(pk, lum * 5 + (.6 if j < edge + 1 else 0))
        return shade(br, lum * 5 + 1.0 + (.8 if abs(j + .5 - edge) < 1.6 else 0))
    ring(V, paint)
    return V


YE = hexs("#a86a08", "#d08d0c", "#eeb018", "#fccb2c", "#ffe052", "#fff08c")
def duck():
    V = Vox()
    ring(V, lambda a, b, lum, i, j, k: shade(YE, lum * 4.6 + .5))
    orange = hexs("#b84a08", "#e0680c", "#ff8a1e", "#ffa844")
    for s in (-1, 1):                                     # 날개
        ball(V, (s * 20.5, 1.5, 1), (2.2, 4.2, 7), lambda x, y, z, i, j, k: shade(YE, 2.3 + y * 1.6 - (1.2 if (k + j) % 5 == 0 else 0)))
    ball(V, (0, 5, 19), (3.5, 4, 5), lambda x, y, z, i, j, k: shade(YE, 2.8 + y * 2))        # 꼬리
    ball(V, (0, 9, 23), (2, 2.5, 2.5), lambda x, y, z, i, j, k: shade(YE, 3.5 + y))
    ball(V, (0, 6, -17.5), (5, 5, 4.5), lambda x, y, z, i, j, k: shade(YE, 2.6 + y))          # 목
    ball(V, (0, 12.5, -18), (7, 6.6, 6.6), lambda x, y, z, i, j, k: shade(YE, 3.0 + y * 1.9))   # 머리
    ball(V, (0, 11, -25.5), (4.2, 1.7, 3.2), lambda x, y, z, i, j, k: shade(orange, 2 + y * 1.6))  # 부리
    ball(V, (0, 9.7, -25), (3.2, 1.3, 2.4), lambda x, y, z, i, j, k: shade(orange, .6))
    for s in (-1, 1):
        i = 4 if s > 0 else -5
        for di in (0, 1):
            for dj in range(3):
                q = (i + (di if s > 0 else -di), 13 + dj)
                kk = min(k for (a, b, k) in V.c if (a, b) == q)
                V.put(*q, kk, (255, 255, 255) if dj == 2 and di == 0 else (26, 20, 30))
        for dj in range(2):
            q = (6 if s > 0 else -7, 10 + dj - 1)
            ks = [k for (a, b, k) in V.c if (a, b) == q]
            if ks: V.put(*q, min(ks), (255, 150, 120))
    for j, k in ((19, -18), (20, -18), (20, -17), (21, -17)): V.put(0, j, k, YE[4]); V.put(-1, j, k, YE[4])   # 머리털
    return V


def flamingo():
    V = Vox()
    P = hexs("#a82a62", "#d0467f", "#ec689c", "#fb88b4", "#ffa6ca", "#ffc6dd")
    ring(V, lambda a, b, lum, i, j, k: shade(P, lum * 4.6 + .4))
    for s in (-1, 1):
        ball(V, (s * 20.5, 2, 2), (2.2, 4.4, 7.5), lambda x, y, z, i, j, k: shade(P, 2.6 + y * 1.8 - (1.3 if (k + j) % 4 == 0 else 0)))
    for n, (x, l) in enumerate(((0, 6), (-3, 4.5), (3, 4.5))):     # 꼬리 깃
        ball(V, (x, 6, 19), (1.8, 4, l), lambda x_, y, z, i, j, k: shade(P, 3 + y * 2))
    neck = bez([(3, -15), (7, -19.5), (11, -19), (14, -16.5), (17, -17), (18.5, -19)], 60)   # (위, 앞뒤), 얼굴을 안 가리는 높이
    for t, (y, z) in enumerate(neck):
        ball(V, (0, y, z), mix(4.2, 2.6, t / 59), lambda x, yy, zz, i, j, k: shade(P, 3 + (.9 if k + .5 < z else -.7) + yy * .4))
    ball(V, (0, 18.5, -20), (3.9, 3.8, 4.2), lambda x, y, z, i, j, k: shade(P, 3.2 + y * 1.5))
    beak = bez([(18.2, -23.5), (17.6, -26), (15.6, -27.8), (13.4, -27.6)], 30)
    for t, (y, z) in enumerate(beak):
        c = (255, 244, 238) if t < 17 else (34, 28, 36)
        ball(V, (0, y, z), mix(2.1, 1.2, t / 29), lambda *_: c)
    for s in (3, -4):
        for j in (19, 20): V.put(s, j, -22, (26, 20, 30))
        V.put(s, 20, -21, (255, 255, 255)); V.put(s, 19, -21, (26, 20, 30))
    return V


def picture(V, turn=0):
    """앞쪽 위에서 비스듬히 본 그림 (아이콘). turn = 옆으로 돌린 각도"""
    px = {}
    for (i, j, k), c in V.c.items():
        top = (i, j + 1, k) not in V.c
        sh = 1.0 if top else .86 if (i, j, k - 1) not in V.c else .7
        ca, sa = math.cos(math.radians(turn)), math.sin(math.radians(turn))
        x0, z0 = (i + .5) * ca + (k + .5) * sa, -(i + .5) * sa + (k + .5) * ca
        y0 = -j * .92 - z0 * .42
        for d, e in ((0, 0), (.5, 0)) + (((0, .5), (.5, .5)) if turn else ()):
            q = (int(math.floor(x0 + e)), int(math.floor(y0 + d)))
            dep = -z0 * .8 + j * .6
            if q not in px or px[q][0] < dep: px[q] = (dep, tuple(int(x * sh) for x in c))
    xs, ys = [q[0] for q in px], [q[1] for q in px]
    im = Image.new("RGBA", (max(xs) - min(xs) + 1, max(ys) - min(ys) + 1))
    for (x, y), (_, c) in px.items(): im.putpixel((x - min(xs), y - min(ys)), c + (255,))
    return im


pics = []
for name, fn in (("stripe", stripe), ("melon", melon), ("donut", donut), ("duck", duck), ("flamingo", flamingo)):
    V = fn(); export(V, os.path.join(OUT, "ring_" + name + ".bin"), False)
    im = picture(V, 38 if name in ("duck", "flamingo") else 0); pics.append(im)
    side = max(im.size) + 4; ic = Image.new("RGBA", (side, side)); ic.paste(im, ((side - im.width) // 2, (side - im.height) // 2))
    ic.save(os.path.join(PACK, "textures/item/cos/ring_" + name + ".png"))
    f, g = [{"uv": uv, "texture": "#t"} for uv in ([0, 0, 16, 16], [16, 0, 0, 16])]; t = "jurumarble:item/cos/ring_" + name
    json.dump({"textures": {"t": t, "particle": t}, "gui_light": "front", "elements": [{"from": [0, 0, 8], "to": [16, 16, 8], "faces": {"south": f, "north": g}}],
               "display": {"gui": {"scale": [1, 1, 1]}, "fixed": {"rotation": [0, 180, 0], "scale": [1, 1, 1]}}}, open(os.path.join(PACK, "models/item/cos_ring_" + name + ".json"), "w"), indent=1)
    json.dump({"model": {"type": "minecraft:model", "model": "jurumarble:item/cos_ring_" + name}}, open(os.path.join(PACK, "items/cos_ring_" + name + ".json"), "w"), indent=2)
if len(sys.argv) > 3:
    o = Image.new("RGB", (1500, 900), (120, 150, 190))
    for n, im in enumerate(pics):
        im = im.resize((im.width * 8, im.height * 8), Image.NEAREST); o.paste(im, (n % 3 * 500 + 20, n // 3 * 450 + 20), im)
    o.save(sys.argv[3])
