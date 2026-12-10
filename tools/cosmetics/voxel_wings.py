"""복셀 날개 4종: 같은 크기(반 픽셀) 큐브 + 칸마다 픽셀아트 명암 + 구석 그늘(AO). UI 모드가 그림 (kr.jurumarble.ui.WingMesh).
python voxel_wings.py <client-mod/src/main/resources/assets/jurumarble/wing> <assets/jurumarble> [미리보기.png]
칸 (i, j, k): i = 바깥, j = 위, k = 등 뒤쪽. 뿌리가 원점. 파일(.bin, 빅엔디안)은 마크 좌표 (-x, z, -y):
int 정점수, 정점마다 float x y z + int RGB, int 사각형수(정점 4개씩 차례로)"""
import os, sys, math, json, struct
import numpy as np
from PIL import Image
OUT, PACK = sys.argv[1:3]
H = 1 / 32          # 큐브 한 변 (블록)
rng = np.random.default_rng(5)


def hexs(*cs): return [tuple(int(c[k:k + 2], 16) for k in (1, 3, 5)) for c in cs]


def bez(ps, n):
    ps = [np.array(p, float) for p in ps]; ext = [2 * ps[0] - ps[1]] + ps + [2 * ps[-1] - ps[-2]]
    out = []
    for k in range(n):
        s = k / (n - 1) * (len(ps) - 1); i = min(int(s), len(ps) - 2); t = s - i
        a, b, c, d = ext[i:i + 4]
        out.append(.5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t ** 3))
    return np.array(out)


def mix(a, b, t): return a + (b - a) * t


class Vox:
    def __init__(s): s.c = {}

    def put(s, i, j, k, col): s.c[(i, j, k)] = tuple(int(max(0, min(255, x))) for x in col)

    def stroke(s, line, width, color, layers, over=True):
        """line (n×2 점) 을 따라 폭 width(t) 로 칠함. color(t, u, i, j) → 색 (u: -1~1 가로 위치). layers = 칠할 k 들"""
        line = np.asarray(line); n = len(line)
        tan = np.gradient(line, axis=0); tan /= np.linalg.norm(tan, axis=1)[:, None] + 1e-9
        w = np.array([width(t) for t in np.linspace(0, 1, n)]); r = w.max() + H
        lo = np.floor((line.min(0) - r) / H).astype(int); hi = np.ceil((line.max(0) + r) / H).astype(int)
        for i in range(lo[0], hi[0] + 1):
            for j in range(lo[1], hi[1] + 1):
                p = np.array([(i + .5) * H, (j + .5) * H]); d = p - line
                q = int(np.argmin((d ** 2).sum(1)))
                al = d[q] @ tan[q]
                if (q == 0 or q == n - 1) and abs(al) > H * .6: continue
                side = tan[q][0] * d[q][1] - tan[q][1] * d[q][0]
                if abs(side) > max(w[q], H * .5): continue
                col = color(q / (n - 1), side / max(w[q], H * .5), i, j)
                if col is None: continue
                for k in layers:
                    if over or (i, j, k) not in s.c: s.put(i, j, k, col)


def curve(base, ang, L, bend=0, wig=0, ph=0, n=40):
    p = np.array(base, float); out = [p.copy()]
    for i in range(n - 1):
        t = i / (n - 1); th = math.radians(ang + bend * t) + wig * math.sin(t * 2 * math.pi + ph)
        p = p + np.array([math.cos(th), math.sin(th)]) * L / (n - 1); out.append(p.copy())
    return np.array(out)


ARM = bez([(0, 0), (.14, .20), (.36, .40), (.56, .46), (.72, .42)], 80)
def arm(t): return ARM[int(round(max(0, min(1, t)) * 79))]


def flight(W):      # 둥근 깃털
    def f(t):
        w = min(1, .55 + t * 2)
        if t > .8: w *= math.sqrt(max(0, 1 - ((t - .8) / .23) ** 2))
        return W / 2 * w
    return f


def flame(W): return lambda t: W / 2 * min(1, .7 + t * 2.5) * (1 - t) ** .6


def build_angel():
    V = Vox()
    P = hexs("#7d8fc2", "#9fb0dc", "#bccbec", "#d6e1f6", "#ecf2fd", "#ffffff")
    C = hexs("#a4acd0", "#d3d7ea", "#e9e9f3", "#f8f5ee", "#fffcf2", "#ffffff")
    def paint(pal, lo, hi, seed):
        def f(t, u, i, j):
            x = mix(lo, hi, min(1, t * 1.15))
            if u < -.5: x -= 2.2                       # 아래쪽 가장자리 = 옆 깃털과 갈라지는 그늘선
            elif u > .55: x += .5
            if abs(u) < .25 and t < .8: x += .6         # 깃대
            if t > .93: x -= .6
            return pal[int(max(0, min(5, round(x))))]
        return f
    N = 13
    for k in range(N):
        t = k / (N - 1)
        ang = mix(-98, -66, t / .45) if t < .45 else mix(-66, 20, ((t - .45) / .55) ** 1.1)
        L = mix(.44, .70, t / .45) if t < .45 else mix(.70, .92, (t - .45) / .55) * (.93 if k == N - 1 else 1)
        V.stroke(curve(arm(.05 + .95 * t), ang, L, bend=mix(8, -10, t)), flight(.17), paint(P, .4, 4.5, k), [k % 2])
    for sg in (1, -1):
        for row, (n, f, W) in enumerate([(12, .56, .135), (13, .30, .12)]):
            for k in range(n):
                t = (k + .5 * (row % 2)) / (n - 1)
                if t > 1: continue
                ang = mix(-96, -64, t / .45) if t < .45 else mix(-64, 6, ((t - .45) / .55) ** 1.1)
                L = (mix(.36, .56, t / .45) if t < .45 else mix(.56, .66, (t - .45) / .55)) * f
                V.stroke(curve(arm(.03 + .95 * t), ang, L), flight(W), paint(C, 1.6 + row * .8, 4.6, k * 3 + row), [2 + row] if sg > 0 else [-1 - row])
    tip = lambda t, u, i, j: C[int(max(0, min(5, round(4.2 + u * 1.3))))]
    V.stroke(ARM, lambda t: mix(.055, .03, t), tip, [4, -3])
    V.stroke(ARM, lambda t: mix(.075, .042, t), tip, [-2, -1, 0, 1, 2, 3])
    return V


def build_fire():
    V = Vox()
    P = hexs("#6d0a0c", "#a5150d", "#d4300e", "#f0590f", "#fb8a1c", "#ffb52e", "#ffdc5c", "#fff5b8")
    def paint(lo, hi, seed, edge=1.3):
        def f(t, u, i, j):
            nz = math.sin(i * .9 + seed * 2.1) * .5 + math.sin(j * 1.1 + i * .4 + seed) * .5
            x = mix(lo, hi, t ** .9) + nz * .55 - edge * max(0, abs(u) - .45) / .55 + (.5 if abs(u) < .3 else 0)
            return P[int(max(0, min(7, round(x))))]
        return f
    N = 10
    for k in range(N):
        t = k / (N - 1)
        ang = mix(-100, -62, t / .45) if t < .45 else mix(-62, 30, ((t - .45) / .55) ** 1.05)
        L = (mix(.40, .64, t / .45) if t < .45 else mix(.64, .88, (t - .45) / .55)) * (1.08 if k % 2 else .92)
        V.stroke(curve(arm(.04 + .96 * t), ang, L, bend=mix(14, 22, t), wig=.16, ph=k * 1.1 + 2.6), flame(.27), paint(5.8, .9, k), [k % 2])
    for sg in (1, -1):
        for row, (n, f, W) in enumerate([(9, .58, .20), (10, .34, .16)]):
            for k in range(n):
                t = (k + .5 * (row % 2)) / (n - 1)
                if t > 1: continue
                ang = mix(-98, -60, t / .45) if t < .45 else mix(-60, 24, ((t - .45) / .55) ** 1.05)
                L = (mix(.40, .64, t / .45) if t < .45 else mix(.64, .78, (t - .45) / .55)) * f
                V.stroke(curve(arm(.02 + .96 * t), ang, L, bend=14, wig=.2, ph=k * 1.7 + row), flame(W), paint(7.2, 2.6 + row, k * 5 + row), [2 + row] if sg > 0 else [-1 - row])
    for k in range(6):      # 윗선에서 날리는 불꽃
        t = .22 + .74 * k / 5
        V.stroke(curve(arm(t), mix(84, 52, t), .18 + .06 * (k % 2), bend=40, wig=.12, ph=k * 2), flame(.15), paint(6.2, 1.6, k), [k % 2, 1])
    hot = lambda t, u, i, j: P[int(max(0, min(7, round(6.6 + u * .6 + math.sin(i * 1.3 + j) * .5))))]
    V.stroke(ARM, lambda t: mix(.05, .022, t), hot, [4, -3])
    V.stroke(ARM, lambda t: mix(.07, .035, t), hot, [-2, -1, 0, 1, 2, 3])
    return V


def inside(poly, x, y):
    r = False; n = len(poly); j = n - 1
    for i in range(n):
        (a, b), (c, d) = poly[i], poly[j]
        if (b > y) != (d > y) and x < (c - a) * (y - b) / (d - b) + a: r = not r
        j = i
    return r


def dist(line, p): return math.sqrt(((np.asarray(line) - p) ** 2).sum(1).min())


def build_devil():
    V = Vox()
    P = hexs("#22060f", "#3a0915", "#560d1c", "#741224", "#93182b", "#b02435")
    B = hexs("#0e070c", "#1b0d15", "#2c1721", "#432531", "#5d3744")
    K = hexs("#8a7a66", "#b5a385", "#ddd0b0", "#f2ead2")
    wr = (.50, .54)
    armp = bez([(0, 0), (.08, .20), (.22, .34), (.36, .48), wr], 60)
    F = [bez([wr, (.74, .64), (.98, .54), (1.16, .28)], 60), bez([wr, (.70, .42), (.84, .12), (.88, -.20)], 60),
         bez([wr, (.54, .26), (.57, -.06), (.52, -.40)], 60), bez([(0, 0), (.06, -.12), (.10, -.26), (.10, -.42)], 60)]
    edge = []
    for a, b in ((0, 1), (1, 2), (2, 3)):      # 끝선: 안으로 파인 호
        p, q = F[a][-1], F[b][-1]; c = (p + q) / 2; up = np.array(wr) - c; up /= np.linalg.norm(up)
        edge.append(np.array([p * (1 - s) + q * s + up * .15 * math.sin(math.pi * s) ** .8 for s in np.linspace(0, 1, 40)]))
    poly = list(armp) + list(F[0]) + [p for e in edge for p in e] + list(F[3][::-1])
    bones = np.concatenate(F[:3] + [armp]); rim = np.concatenate(edge)
    for i in range(-2, 40):
        for j in range(-16, 26):
            p = np.array([(i + .5) * H, (j + .5) * H])
            if not inside(poly, *p): continue
            db, de = dist(bones, p), dist(rim, p)
            x = 1.2 + min(1, db / .13) * 2.6                                   # 뼈 옆은 어둡고 가운데는 밝게
            if de < .035: x = .6
            elif de < .075: x -= 1.2
            x += (p[1] + .4) * .9
            w = math.sin(p[0] * 34 + math.sin(p[1] * 17) * 2.2) + math.sin(p[1] * 29 + p[0] * 13)
            if w > 1.35 and db > .05: x -= 1.3                                 # 실핏줄
            x += ((i * 5 + j * 11) % 4 - 1.5) * .12
            c = P[int(max(0, min(5, round(x))))]
            k = 1 if db > .10 else 0                                           # 가운데가 한 칸 뒤로 부풂
            V.put(i, j, k, c)
            if db > .07: V.put(i, j, 0 if k else 1, c)
    bone = lambda t, u, i, j: B[int(max(0, min(4, round(2.4 + u * 1.6))))]
    for f in F[:3]:
        V.stroke(f, lambda t: mix(.042, .014, t), bone, [0, 1]); V.stroke(f, lambda t: mix(.026, .006, t), bone, [-1, 2])
    V.stroke(armp, lambda t: mix(.062, .05, t), bone, [-1, 0, 1, 2]); V.stroke(armp, lambda t: mix(.036, .03, t), bone, [-2, 3])
    claw = lambda t, u, i, j: K[int(max(0, min(3, round(t * 3 + u * .6))))]
    V.stroke(bez([(.50, .56), (.51, .66), (.57, .74), (.67, .75)], 40), lambda t: mix(.05, .012, t), claw, [0, 1])
    for f in F[:3]: V.stroke(bez([f[-1], f[-1] + (f[-1] - f[-8]) * .8], 12), lambda t: mix(.022, .006, t), claw, [0, 1])
    return V


def build_butterfly():
    V = Vox()
    BORDER = hexs("#150a2e", "#221046", "#351b66")
    U = hexs("#6a1f8f", "#b13aa8", "#e45cb4", "#ff86c8", "#ffa9d8", "#f49be6", "#c777ea", "#8f55dd", "#5f37b8")
    L = hexs("#5a1f95", "#8e3db8", "#c062dc", "#e08cec", "#e9a6f2", "#c78ff0", "#9a78ea", "#6f59d6", "#4b3cae")
    def wing(outline, root, pal, sect, k0):
        ed = bez(outline, 181) * .90; root = np.array(root)
        lo, hi = np.floor(ed.min(0) / H).astype(int) - 1, np.ceil(ed.max(0) / H).astype(int) + 1
        for i in range(lo[0], hi[0]):
            for j in range(lo[1], hi[1]):
                p = np.array([(i + .5) * H, (j + .5) * H])
                if not inside(list(ed), *p): continue
                de = dist(ed, p); dr = np.linalg.norm(p - root); t = dr / (dr + de + 1e-6)
                q = int(np.argmin(((ed - p) ** 2).sum(1)))
                d = p - root; e = ed - root
                q = int(np.argmax((e @ d) / (np.linalg.norm(e, axis=1) + 1e-6)))     # 같은 방향의 가장자리
                s = q / 180; R = np.linalg.norm(e[q]); t = min(1, dr / R)
                c = pal[int(min(8, max(0, t * 9 + ((i + j) % 2) * .35 - .2)))]
                fr = (s * sect) % 1
                if dr > .14 and abs(fr - .5) * dr * 2.2 / sect > .5 * dr * 2.2 / sect - .012: c = tuple(x * .62 for x in c)      # 맥
                if abs(fr - .5) < .22 and .56 < t < .74: c = (255, 222, 120) if t > .60 else (255, 244, 190)               # 노란 무늬
                thick = de < .085
                if thick: c = BORDER[2] if de > .062 else BORDER[1] if de > .03 else BORDER[0]
                if .030 < de < .066 and abs(fr - .5) < .13 and dr > .45: c = (255, 250, 255)                                              # 흰 점
                V.put(i, j, k0, c)
                if thick: V.put(i, j, k0 + 1, c)                                                                             # 테두리는 두 겹
    wing([(.06, -.04), (.42, -.04), (.66, -.12), (.78, -.32), (.68, -.52), (.52, -.62), (.45, -.86), (.35, -.64), (.17, -.46), (.0, -.06)], (0, -.02), L, 6, 0)
    wing([(.0, .04), (.20, .52), (.52, .82), (.86, .86), (1.02, .72), (.96, .48), (.90, .28), (.74, .08), (.42, -.04), (.08, -.05)], (0, .0), U, 7, 1)
    for j in range(-6, 5):
        for k in range(-1, 4):
            for i in range(0, 1 + (abs(j + 1) < 4 and 0 <= k <= 2)): V.put(i, j, k, hexs("#2a1a44", "#1b1030")[(j + 1) % 2])
    return V


AO = [.62, .78, .90, 1.0]
SHADE = {(0, 0, 1): .97, (0, 0, -1): .97, (0, 1, 0): 1.0, (0, -1, 0): .70, (1, 0, 0): .84, (-1, 0, 0): .84}


def export(V, path, glow):
    vs, cs = [], []
    for (i, j, k), col in V.c.items():
        for n, sh in SHADE.items():
            if (i + n[0], j + n[1], k + n[2]) in V.c: continue
            ax = [a for a in range(3) if n[a]][0]; ua, va = (ax + 1) % 3, (ax + 2) % 3
            quad, cq = [], []
            for du, dv in ((0, 0), (1, 0), (1, 1), (0, 1)):
                p = [i, j, k]; p[ax] += 1 if n[ax] > 0 else 0; p[ua] += du; p[va] += dv
                b = [i + n[0], j + n[1], k + n[2]]
                def has(a, bb):
                    q = list(b); q[ua] += a; q[va] += bb; return tuple(q) in V.c
                su, sv = du * 2 - 1, dv * 2 - 1
                s1, s2, s3 = has(su, 0), has(0, sv), has(su, sv)
                ao = AO[0 if s1 and s2 else 3 - (s1 + s2 + s3)]
                f = mix(1, ao * sh, .55) if glow else ao * sh
                quad.append(p); cq.append([x * f for x in col])
            if n[ax] < 0: quad.reverse(); cq.reverse()
            if sum(cq[0]) + sum(cq[2]) < sum(cq[1]) + sum(cq[3]): quad = quad[1:] + quad[:1]; cq = cq[1:] + cq[:1]     # 대각선을 그늘에 맞춤
            vs += quad; cs += cq
    with open(path, "wb") as f:
        f.write(struct.pack(">i", len(vs)))
        for (x, y, z), c in zip(vs, cs):
            r, g, b = [int(max(0, min(255, round(q)))) for q in c]
            f.write(struct.pack(">3fi", -x * H, y * H, -z * H, r << 16 | g << 8 | b))
    print(os.path.basename(path), len(V.c), "voxels", len(vs) // 4, "quads")


def flat(V):
    """뒤에서 본 한 쌍 그림 (아이콘·미리보기)"""
    top = {}
    for (i, j, k), c in V.c.items():
        if (i, j) not in top or top[(i, j)][0] < k: top[(i, j)] = (k, c)
    mi = max(i for i, _ in top) + 1; a, b = min(j for _, j in top), max(j for _, j in top) + 1
    im = Image.new("RGBA", (mi * 2, b - a))
    for (i, j), (k, c) in top.items():
        sh = 1 if (i, j + 1) not in top or top[(i, j + 1)][0] <= k else .8
        c = tuple(int(x * sh) for x in c) + (255,)
        im.putpixel((mi + i, b - 1 - j), c); im.putpixel((mi - 1 - i, b - 1 - j), c)
    return im


prev = []
for name, fn in (("fire", build_fire), ("angel", build_angel), ("devil", build_devil), ("butterfly", build_butterfly)):
    V = fn(); export(V, os.path.join(OUT, name + ".bin"), name == "fire")
    im = flat(V); prev.append(im)
    side = max(im.size) + 4; ic = Image.new("RGBA", (side, side)); ic.paste(im, ((side - im.width) // 2, (side - im.height) // 2))
    ic.save(os.path.join(PACK, "textures/item/cos/wings_" + name + ".png"))
    f, g = [{"uv": uv, "texture": "#t"} for uv in ([0, 0, 16, 16], [16, 0, 0, 16])]; t = "jurumarble:item/cos/wings_" + name
    json.dump({"textures": {"t": t, "particle": t}, "gui_light": "front", "elements": [{"from": [0, 0, 8], "to": [16, 16, 8], "faces": {"south": f, "north": g}}],
               "display": {"gui": {"scale": [1, 1, 1]}, "fixed": {"rotation": [0, 180, 0], "scale": [1, 1, 1]}}}, open(os.path.join(PACK, "models/item/cos_wings_" + name + ".json"), "w"), indent=1)
if len(sys.argv) > 3:
    o = Image.new("RGB", (1640, 1000), (120, 150, 190))
    for n, im in enumerate(prev):
        im = im.resize((im.width * 8, im.height * 8), Image.NEAREST); o.paste(im, (n % 2 * 820 + (820 - im.width) // 2, n // 2 * 480 + 20), im)
    o.save(sys.argv[3])
