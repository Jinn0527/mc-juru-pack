"""치장품 4차 25종 블렌더 모델 → 복셀 상자. blender -b --python blender_cos4.py -- <출력폴더> [이름들]
도우미는 blender_cos3.py (→ cos2 → cos → ../drunk/blender_drunk.py) 것을 그대로 씀. 좌표 규칙도 같음:
머리 x,y 1.6~14.4, 정수리 z 14.4, 얼굴 앞 = -y (겉면 y 1.6), 눈 높이 z 6.4~9.2 (눈 가운데 x 4.9 / 11.1). 손에 드는 건 (8, 8) 가운데, 바닥 z 0.
- 모자: chef 요리사 모자 · bunny 토끼 귀 · antlers 루돌프 뿔 · cowboy 카우보이 모자 · wizard 마법사 모자 · headphones 헤드폰 · chick 머리 위 병아리
- 안면: roundglasses 동그란 안경 · eyepatch 안대 · beard 산타 수염 · glasses3d 3D 안경 · monocle 외알 안경 · tears 눈물
- 오라: notes 음표 · question 물음표 · sun 해님 · zzz 졸음 · rainbow 무지개
- 손: hammer 뿅망치 · tambourine 탬버린 · lightstick 응원봉 · lollipop 막대사탕 · champagne 샴페인 · bung 붕어빵 · bouquet 꽃다발
"""
import os, sys, math
HERE = os.path.dirname(os.path.abspath(__file__))
_argv4 = sys.argv[:]
_k4 = sys.argv.index("--")
sys.argv = sys.argv[:_k4 + 2] + ["-none-"]          # 3차까지는 다시 안 만들게
exec(open(os.path.join(HERE, "blender_cos3.py"), encoding="utf-8").read())
sys.argv = _argv4
ONLY = sys.argv[_k4 + 2:] or None


# ------------------------------------------------ 도우미
def chain(pre, pts, r0, r1, m, scale=(1, 1, 1)):
    """점들을 따라 공을 이어 붙인 굵은 줄 (r0 → r1 로 가늘어짐)"""
    n = len(pts)
    for i, p in enumerate(pts):
        sphere("%s%d" % (pre, i), r0 + (r1 - r0) * i / max(1, n - 1), p, m, scale=scale)


def curve(p0, p1, p2, n):
    """2차 베지어 곡선 위의 점 n 개"""
    return [tuple((1 - t) ** 2 * a + 2 * (1 - t) * t * b + t * t * c for a, b, c in zip(p0, p1, p2)) for t in [i / (n - 1) for i in range(n)]]


def circle_pts(cx, cz, r, n=28):
    return [(cx + r * math.cos(2 * math.pi * i / n), cz + r * math.sin(2 * math.pi * i / n)) for i in range(n)]


def axcyl(name, axis, r, a0, a1, c1, c2, m, r2=None, seg=32):
    """누운 원통. axis "X": x a0~a1, 가운데 (y c1, z c2) / "Y": y a0~a1, 가운데 (x c1, z c2)"""
    bm = bmesh.new()
    bmesh.ops.create_cone(bm, cap_ends=True, segments=seg, radius1=r, radius2=r2 or r, depth=a1 - a0)
    bmesh.ops.rotate(bm, verts=bm.verts, cent=(0, 0, 0), matrix=Matrix.Rotation(math.pi / 2, 3, "Y" if axis == "X" else "X"))
    mid = (a0 + a1) / 2
    bmesh.ops.translate(bm, verts=bm.verts, vec=(mid, c1, c2) if axis == "X" else (c1, mid, c2))
    return obj_from_bm(name, bm, m)


def arc_band(name, cx, cz, r_in, r_out, y0, y1, m, a0=0, a1=180, n=40):
    """x-z 평면의 고리 조각 (두께 y0~y1). a0~a1 도, 360 이면 닫힌 고리"""
    full = abs(a1 - a0) >= 360
    cnt = n if full else n + 1
    v = []
    for i in range(cnt):
        a = math.radians(a0 + (a1 - a0) * i / n)
        c, s = math.cos(a), math.sin(a)
        v += [(cx + r_out * c, y0, cz + r_out * s), (cx + r_out * c, y1, cz + r_out * s), (cx + r_in * c, y1, cz + r_in * s), (cx + r_in * c, y0, cz + r_in * s)]
    f = []
    for i in range(n):
        a, b = 4 * i, 4 * ((i + 1) % cnt)
        for k in range(4):
            k2 = (k + 1) % 4
            f.append((a + k, b + k, b + k2, a + k2))
    if not full:
        e = 4 * n
        f += [(0, 1, 2, 3), (e + 3, e + 2, e + 1, e)]
    return poly(name, v, f, m)


def turn(o, axis, deg, pivot):
    """방금 만든 걸 돌릴 때: 위치·크기가 반영된 뒤에 돌림"""
    bpy.context.view_layer.update()
    rot(o, axis, deg, pivot)


def mirror_x():
    """글자처럼 좌우가 있는 모양용: 블렌더 (x, y, z) → 마크 (x, z, y) 로 옮기면 앞에서 볼 때 좌우가 뒤집히므로, 미리 x = 8 기준으로 뒤집어 둠"""
    bpy.context.view_layer.update()
    flip = Matrix.Translation((8, 0, 0)) @ Matrix.Scale(-1, 4, (1, 0, 0)) @ Matrix.Translation((-8, 0, 0))
    for o in bpy.data.objects:
        if o.type == "MESH": o.matrix_world = flip @ o.matrix_world
    bpy.context.view_layer.update()


def arms(m, z0=8.6, z1=9.3, pre="f_arm"):
    """안경 다리 (머리 양옆으로 귀까지)"""
    for x0, x1 in ((0.5, 1.2), (14.8, 15.5)):
        cube("%s%d" % (pre, x0 * 10), (x0, 0.05, z0), (x1, 9.0, z1), m)
    cube(pre + "hL", (1.2, 0.05, z0), (2.2, 0.55, z1), m)
    cube(pre + "hR", (13.8, 0.05, z0), (14.8, 0.55, z1), m)


# ================================================ 모자
def build_chef():
    reset()
    w, band = M("chefw", (.97, .97, .95, 1), .8), M("chefband", (.86, .86, .84, 1), .8)
    cylinder("b_band", 4.9, 14.2, 17.3, band)
    sphere("p_puff", 5.9, (8, 8, 19.7), w, scale=(1, 1, 0.55))
    for k in range(8):
        a = k * math.pi / 4
        sphere("p_l%d" % k, 2.4, (8 + 3.9 * math.cos(a), 8 + 3.9 * math.sin(a), 19.5), w, scale=(1, 1, 0.9))
    return {"chefband": ["b_"], "chefw": ["p_"]}, ["chefw", "chefband"]


def build_bunny():
    reset()
    fur, inn = M("bunnyw", (.97, .97, .97, 1), .9), M("bunnyp", (1, .62, .74, 1), .8)
    for sx, tilt in ((5.0, -9), (11.0, 9)):
        f = sphere("f_%d" % sx, 1.55, (sx, 8.0, 19.5), fur, scale=(1, 0.55, 3.3))
        i = sphere("i_%d" % sx, 0.95, (sx, 7.3, 19.5), inn, scale=(1, 0.35, 2.9))
        for o in (f, i): turn(o, "Y", tilt, (sx, 8, 14.4))
    return {"bunnyp": ["i_"], "bunnyw": ["f_"]}, ["bunnyp", "bunnyw"]


def build_antlers():
    reset()
    br = M("antler", (.55, .36, .2, 1), .8)
    for s in (-1, 1):
        chain("a%d_" % (s + 1), curve((8 + s * 2.4, 8, 14.0), (8 + s * 5.8, 8, 16.4), (8 + s * 5.2, 8.3, 23.0), 16), 0.85, 0.5, br)
        chain("b%d_" % (s + 1), curve((8 + s * 4.5, 8, 16.6), (8 + s * 2.6, 7.6, 17.4), (8 + s * 2.4, 7.4, 20.0), 8), 0.62, 0.42, br)
        chain("c%d_" % (s + 1), curve((8 + s * 5.4, 8.1, 19.2), (8 + s * 7.3, 7.8, 19.8), (8 + s * 7.4, 7.6, 22.2), 8), 0.62, 0.42, br)
    return {"antler": ["a", "b", "c"]}, ["antler"]


def build_cowboy():
    reset()
    tan, band = M("cowboy", (.62, .42, .24, 1), .8), M("cowband", (.25, .14, .08, 1), .6)
    b = cylinder("h_brim", 7.6, 14.3, 15.1, tan); b.scale = (1, 0.86, 1)
    for s in (-1, 1):            # 양옆으로 말려 올라간 챙
        pts = [(8 + s * (7.0 + 0.5 * math.sin(math.pi * t)), 3.2 + 9.6 * t, 15.2 + 1.2 * math.sin(math.pi * t)) for t in [i / 11 for i in range(12)]]
        chain("h_r%d_" % (s + 1), pts, 0.75, 0.75, tan)
    cr = cylinder("h_crown", 4.5, 15.0, 20.2, tan, r_top=3.9)
    cut(cr, cube("cutc", (7.1, 2.0, 19.3), (8.9, 14.0, 21.0), tan))      # 꼭대기 골
    cylinder("b_band", 4.62, 15.1, 16.3, band)
    return {"cowband": ["b_"], "cowboy": ["h_"]}, ["cowband", "cowboy"]


def build_wizard():
    reset()
    blue, band, star = M("wizblue", (.2, .16, .5, 1), .7), M("wizband", (.95, .75, .2, 1), .3), M("wizstar", (1, .9, .35, 1), .3)
    cylinder("h_brim", 7.2, 14.3, 15.0, blue)
    segs = [(4.7, 3.8, 15.0, 17.6, 0.0), (3.8, 2.9, 17.6, 20.0, 0.3), (2.9, 1.9, 20.0, 22.2, 0.9), (1.9, 1.0, 22.2, 24.0, 1.9), (1.0, 0.3, 24.0, 25.6, 3.1)]
    for k, (r0, r1, z0, z1, off) in enumerate(segs):       # 끝이 뒤로 휜 고깔
        cone("h_c%d" % k, r0, r1, z0, z1, blue, at=(8, 8 + off))
    cylinder("b_band", 4.85, 15.0, 16.4, band)
    for k, (ang, z) in enumerate([(-125, 18.2), (-50, 17.4), (-80, 20.8), (120, 19.2), (40, 18.6), (-150, 21.6)]):
        r0, r1, z0, z1, off = next(sg for sg in segs if sg[2] <= z <= sg[3])
        r = r0 + (r1 - r0) * (z - z0) / (z1 - z0)
        sphere("s_%d" % k, 0.72, (8 + r * math.cos(math.radians(ang)), 8 + off + r * math.sin(math.radians(ang)), z), star)
    return {"wizstar": ["s_"], "wizband": ["b_"], "wizblue": ["h_"]}, ["wizstar", "wizband", "wizblue"]


def build_headphones():
    reset()
    band, cup, pad = M("hpband", (.1, .1, .12, 1), .5), M("hpcup", (.85, .12, .18, 1), .4), M("hppad", (.2, .2, .24, 1), .8)
    arc_band("b_band", 8, 8.4, 6.9, 7.7, 6.9, 9.1, band, 8, 172)
    for s in (-1, 1):
        a, b, c = 8 + s * 6.5, 8 + s * 6.9, 8 + s * 7.9
        axcyl("p_%d" % (s + 1), "X", 2.5, min(a, b), max(a, b), 8, 8.2, pad)
        axcyl("c_%d" % (s + 1), "X", 2.9, min(b, c), max(b, c), 8, 8.2, cup)
    return {"hpcup": ["c_"], "hppad": ["p_"], "hpband": ["b_"]}, ["hpcup", "hppad", "hpband"]


def build_chick():
    reset()
    y, o, e = M("chicky", (1, .86, .25, 1), .8), M("chicko", (1, .55, .1, 1), .5), M("chicke", (.08, .08, .08, 1), .4)
    sphere("y_body", 2.7, (8, 8.4, 16.6), y, scale=(1, 1.05, 0.85))
    sphere("y_head", 2.0, (8, 6.6, 19.3), y)
    sphere("y_wl", 1.2, (5.5, 8.6, 16.8), y, scale=(0.6, 1.2, 0.9)); sphere("y_wr", 1.2, (10.5, 8.6, 16.8), y, scale=(0.6, 1.2, 0.9))
    sphere("y_tuft", 0.6, (8, 6.6, 21.4), y, scale=(0.6, 0.6, 1.2))
    sphere("o_beak", 0.72, (8, 4.5, 19.0), o, scale=(1, 1.2, 0.7))
    sphere("e_l", 0.42, (7.0, 4.95, 19.9), e); sphere("e_r", 0.42, (9.0, 4.95, 19.9), e)
    return {"chicke": ["e_"], "chicko": ["o_"], "chicky": ["y_"]}, ["chicke", "chicko", "chicky"]


# ================================================ 안면
def build_roundglasses():
    reset()
    frame, lens = M("rframe", (.12, .1, .1, 1), .4), mat("lensb", (.75, .9, 1, 1), .1)
    for cx in (4.9, 11.1):
        arc_band("f_rim%d" % cx, cx, 8.0, 2.0, 2.65, 0.05, 0.55, frame, 0, 360)
        extrude("l_%d" % cx, circle_pts(cx, 8.0, 2.05), 0.15, 0.45, lens)
    cube("f_bridge", (7.3, 0.05, 8.3), (8.7, 0.55, 8.9), frame)
    arms(frame)
    return {"lensb": ["l_"], "rframe": ["f_"]}, ["rframe", "lensb"]


def build_eyepatch():
    reset()
    bk = M("patch", (.07, .07, .08, 1), .6)
    extrude("p_patch", [(2.9, 9.6), (6.9, 9.6), (7.4, 8.4), (6.4, 6.3), (4.9, 5.7), (3.4, 6.3), (2.4, 8.4)], -0.15, 0.5, bk)
    s = cube("p_strap", (1.2, 0.0, 9.3), (14.8, 0.42, 9.95), bk)
    turn(s, "Y", -9, (4.9, 0.2, 9.6))                      # 오른쪽 위로 비스듬히
    cube("p_armL", (0.9, 0.0, 8.8), (1.5, 9.2, 9.45), bk)
    cube("p_armR", (14.5, 0.0, 10.9), (15.1, 9.2, 11.55), bk)
    return {"patch": ["p_"]}, ["patch"]


def build_beard():
    reset()
    w = M("beard", (.97, .97, .97, 1), .95)
    k = 0
    for i in range(9):
        x = 2.2 + 11.6 * i / 8; u = (x - 8) / 5.8
        z_low = 3.6 - 5.4 * (1 - u * u)                    # 가운데가 아래로 길게
        z_top = 5.0 if abs(u) < 0.72 else 8.6              # 양옆은 구레나룻까지
        z = z_low + 1.1
        while z <= z_top:
            sphere("w_%d" % k, 1.3, (x, 1.0, z), w, scale=(1, 0.6, 1)); k += 1
            z += 1.25
    for cx in (6.3, 9.7):                                  # 콧수염
        sphere("w_m%d" % cx, 1.5, (cx, 0.6, 5.7), w, scale=(1.35, 0.6, 0.75))
    return {"beard": ["w_"]}, ["beard"]


def build_glasses3d():
    reset()
    fr, red, cy = M("g3frame", (.96, .96, .96, 1), .6), mat("g3red", (.95, .15, .2, 1), .1), mat("g3cyan", (.1, .8, .9, 1), .1)
    p = cube("f_plate", (1.6, 0.05, 6.3), (14.4, 0.5, 9.9), fr)
    cut(p, extrude("cutn", [(6.9, 6.2), (9.1, 6.2), (8.0, 7.3)], -1.0, 2.0, fr))     # 코 자리
    cube("r_lens", (2.6, -0.02, 7.0), (7.0, 0.57, 9.2), red)
    cube("c_lens", (9.0, -0.02, 7.0), (13.4, 0.57, 9.2), cy)
    arms(fr, 8.9, 9.6)
    return {"g3red": ["r_"], "g3cyan": ["c_"], "g3frame": ["f_"]}, ["g3red", "g3cyan", "g3frame"]


def build_monocle():
    reset()
    gold, lens = M("gold", (1, .78, .15, 1), .25), mat("lensb", (.75, .9, 1, 1), .1)
    arc_band("g_rim", 11.1, 8.0, 2.1, 2.8, 0.0, 0.6, gold, 0, 360)
    extrude("l_lens", circle_pts(11.1, 8.0, 2.15), 0.15, 0.45, lens)
    chain("g_ch", curve((13.4, 0.3, 6.4), (15.3, 0.5, 4.6), (14.4, 1.0, 1.8), 14), 0.34, 0.34, gold)
    return {"lensb": ["l_"], "gold": ["g_"]}, ["gold", "lensb"]


def build_tears():
    reset()
    t = M("tear", (.45, .75, 1, 1), .2)
    for cx, out in ((4.9, -1), (11.1, 1)):
        cube("t_s%d" % cx, (cx - 0.55, 1.0, 3.6), (cx + 0.55, 1.85, 6.5), t)
        sphere("t_d%d" % cx, 0.95, (cx, 1.35, 3.2), t, scale=(1, 0.6, 1.15))
        sphere("t_e%d" % cx, 0.6, (cx + out * 1.9, 1.35, 4.6), t, scale=(1, 0.7, 1.25))
    return {"tear": ["t_"]}, ["tear"]


# ================================================ 오라 (머리 둘레)
def note(pre, x, y, z, s, m, double=False):
    sphere(pre + "h", 1.0 * s, (x, y, z), m, scale=(1.15, 0.6, 0.85))
    cube(pre + "s", (x + 0.6 * s, y - 0.32 * s, z), (x + 1.1 * s, y + 0.32 * s, z + 3.6 * s), m)
    if double:
        sphere(pre + "h2", 1.0 * s, (x + 2.7 * s, y, z), m, scale=(1.15, 0.6, 0.85))
        cube(pre + "s2", (x + 3.3 * s, y - 0.32 * s, z), (x + 3.8 * s, y + 0.32 * s, z + 3.6 * s), m)
        cube(pre + "b", (x + 0.6 * s, y - 0.32 * s, z + 2.8 * s), (x + 3.8 * s, y + 0.32 * s, z + 3.6 * s), m)
    else:
        cube(pre + "f", (x + 1.1 * s, y - 0.32 * s, z + 2.5 * s), (x + 2.1 * s, y + 0.32 * s, z + 3.6 * s), m)


def build_notes():
    reset()
    n1, n2 = M("note1", (1, .35, .65, 1), .3), M("note2", (.25, .75, 1, 1), .3)
    spots = [(1.0, 0.8, 16.6, 1.0, False), (11.4, 1.6, 18.6, 0.85, True), (7.2, 14.8, 19.2, 1.0, False), (-0.8, 10.8, 15.6, 0.8, False), (14.4, 11.6, 16.4, 0.8, False)]
    for i, (x, y, z, s, d) in enumerate(spots):
        note(("a%d" if i % 2 == 0 else "b%d") % i, x, y, z, s, n1 if i % 2 == 0 else n2, d)
    mirror_x()
    return {"note1": ["a"], "note2": ["b"]}, ["note1", "note2"]


def build_question():
    reset()
    q = M("qmark", (1, .8, .15, 1), .4)
    pts = [(8 + 2.3 * math.cos(math.radians(190 - 250 * i / 14)), 8, 21.4 + 2.3 * math.sin(math.radians(190 - 250 * i / 14))) for i in range(15)]
    ex, ez = pts[-1][0], pts[-1][2]
    pts += [(ex + (8 - ex) * t, 8, ez + (18.2 - ez) * t) for t in (0.33, 0.66, 1.0)]
    chain("q_", pts, 0.85, 0.85, q, scale=(1, 0.8, 1))
    sphere("q_dot", 0.95, (8, 8, 16.2), q, scale=(1, 0.8, 1))
    mirror_x()
    return {"qmark": ["q_"]}, ["qmark"]


def build_sun():
    reset()
    s1, s2, e = M("sun1", (1, .85, .2, 1), .4), M("sun2", (1, .6, .1, 1), .4), M("sune", (.2, .12, .05, 1), .5)
    sphere("s_core", 2.5, (8, 8, 20.6), s1, scale=(1, 0.75, 1))
    for k in range(8):
        r = cube("r_%d" % k, (7.5, 7.5, 23.7), (8.5, 8.5, 25.3), s2)
        turn(r, "Y", 45 * k, (8, 8, 20.6))
    sphere("e_l", 0.38, (7.1, 6.2, 21.2), e); sphere("e_r", 0.38, (8.9, 6.2, 21.2), e)
    return {"sune": ["e_"], "sun1": ["s_"], "sun2": ["r_"]}, ["sune", "sun1", "sun2"]


def zed(pre, x, z, s, m, y0=7.5, y1=8.5):
    t = 0.28 * s
    cube(pre + "t", (x, y0, z + s - t), (x + s, y1, z + s), m)
    cube(pre + "b", (x, y0, z), (x + s, y1, z + t), m)
    d = cube(pre + "d", (x + s / 2 - t / 2, y0, z + s / 2 - (s - t) * 0.64), (x + s / 2 + t / 2, y1, z + s / 2 + (s - t) * 0.64), m)
    turn(d, "Y", 42, (x + s / 2, 8, z + s / 2))            # 왼쪽 아래 → 오른쪽 위 빗금


def build_zzz():
    reset()
    m = M("zzz", (.8, .9, 1, 1), .4)
    zed("z1", 9.2, 15.6, 1.9, m); zed("z2", 11.3, 18.4, 2.6, m); zed("z3", 13.3, 21.8, 3.4, m)
    mirror_x()
    return {"zzz": ["z"]}, ["zzz"]


def build_rainbow():
    reset()
    cols = [("rb1", (.9, .15, .2, 1)), ("rb2", (1, .6, .1, 1)), ("rb3", (1, .9, .2, 1)), ("rb4", (.2, .75, .3, 1)), ("rb5", (.2, .45, .95, 1))]
    groups = {}
    for k, (key, c) in enumerate(cols):
        r_out = 9.6 - 0.8 * k
        arc_band(key + "_", 8, 14.6, r_out - 0.8, r_out, 7.2, 8.8, M(key, c, .5), 0, 180)
        groups[key] = [key + "_"]
    cw = M("cloudw", (1, 1, 1, 1), .9)
    for s in (-1, 1):
        for j, (dx, dz, r) in enumerate(((0, 0, 1.7), (1.3, 0.3, 1.3), (-1.3, 0.2, 1.3), (0.2, 0.9, 1.2))):
            sphere("cw_%d%d" % (s + 1, j), r, (8 + s * 7.6 + dx, 8, 14.8 + dz), cw, scale=(1, 0.8, 0.8))
    groups["cloudw"] = ["cw_"]
    return groups, ["cloudw"] + [k for k, _ in cols]


# ================================================ 손
def build_hammer():
    reset()
    red, yel = M("hamred", (.92, .15, .18, 1), .4), M("hamyel", (1, .85, .2, 1), .4)
    cylinder("y_handle", 0.85, 0, 9.6, yel, seg=24)
    cylinder("r_grip", 1.05, 0.4, 3.0, red, seg=24)
    for i, (x0, x1, r, m, pre) in enumerate([(3.2, 4.0, 2.9, yel, "y_"), (4.0, 5.6, 2.9, red, "r_"), (5.6, 6.4, 2.3, red, "r_"), (6.4, 9.6, 2.65, red, "r_"),
                                             (9.6, 10.4, 2.3, red, "r_"), (10.4, 12.0, 2.9, red, "r_"), (12.0, 12.8, 2.9, yel, "y_")]):
        axcyl("%sh%d" % (pre, i), "X", r, x0, x1, 8, 11.9, m)
    return {"hamyel": ["y_"], "hamred": ["r_"]}, ["hamyel", "hamred"]


def build_tambourine():
    reset()
    wood, jing, skin = M("tambwood", (.85, .25, .3, 1), .5), M("tambjing", (.85, .87, .9, 1), .25), M("tambskin", (.98, .95, .85, 1), .7)
    arc_band("w_hoop", 8, 5.6, 4.1, 5.0, 6.8, 9.2, wood, 0, 360)
    extrude("s_skin", circle_pts(8, 5.6, 4.2), 7.0, 7.4, skin)
    for k in range(6):
        a = math.radians(30 + 60 * k)
        sphere("j_%d" % k, 0.8, (8 + 4.55 * math.cos(a), 8, 5.6 + 4.55 * math.sin(a)), jing, scale=(1, 1.7, 1))
    return {"tambjing": ["j_"], "tambwood": ["w_"], "tambskin": ["s_"]}, ["tambjing", "tambwood", "tambskin"]


def build_lightstick():
    reset()
    body, globe, gold, red = M("lsbody", (.97, .97, .99, 1), .4), mat("lsglobe", (1, .55, .8, 1), .15), M("gold", (1, .78, .15, 1), .25), M("heart1", (.9, .1, .25, 1), .3)
    cylinder("b_handle", 0.95, 0, 7.2, body, seg=24)
    cylinder("g_ring", 1.5, 7.2, 8.0, gold, seg=24)
    sphere("s_globe", 3.0, (8, 8, 10.8), globe)
    extrude("h_emb", heart_pts(8, 10.9, 2.8), 4.75, 5.4, red)          # 앞에 하트
    cone("g_top", 0.9, 0.2, 13.7, 14.9, gold)
    return {"heart1": ["h_"], "gold": ["g_"], "lsglobe": ["s_"], "lsbody": ["b_"]}, ["heart1", "gold", "lsglobe", "lsbody"]


def build_lollipop():
    reset()
    c1, c2, st = M("lolli1", (1, .45, .65, 1), .3), M("lolli2", (1, 1, 1, 1), .3), M("lollis", (.96, .96, .96, 1), .5)
    cylinder("s_stick", 0.5, 0, 8.4, st, seg=16)
    axcyl("a_candy", "Y", 3.7, 7.0, 9.0, 8, 11.6, c1)
    pts = []
    for i in range(44):
        t = i / 43; a = t * 2.1 * 2 * math.pi; r = 0.3 + 3.1 * t
        pts.append((8 + r * math.cos(a), 8, 11.6 + r * math.sin(a)))
    chain("b_sw", pts, 0.4, 0.4, c2, scale=(1, 2.7, 1))       # 앞뒤로 비치는 소용돌이
    return {"lolli2": ["b_"], "lolli1": ["a_"], "lollis": ["s_"]}, ["lolli2", "lolli1", "lollis"]


def build_champagne():
    reset()
    gr, gold, lab, foam = M("champ", (.1, .3, .16, 1), .3), M("gold", (1, .78, .15, 1), .25), M("champlabel", (.96, .92, .8, 1), .6), M("foam", (1, 1, 1, 1), .9)
    cylinder("c_body", 2.3, 0, 7.4, gr, seg=32)
    cylinder("c_sh", 2.3, 7.4, 10.2, gr, seg=32, r_top=0.95)
    cylinder("c_neck", 0.95, 10.2, 12.0, gr, seg=24)
    cylinder("g_foil", 1.1, 11.4, 13.4, gold, seg=24)
    cylinder("l_label", 2.42, 2.4, 5.4, lab, seg=32)
    for j, (dx, dy, dz, r) in enumerate(((0, 0, 13.9, 0.9), (0.6, 0.3, 14.6, 0.6), (-0.5, -0.2, 14.7, 0.55), (0.1, -0.5, 15.2, 0.45))):
        sphere("f_%d" % j, r, (8 + dx, 8 + dy, dz), foam)
    return {"foam": ["f_"], "gold": ["g_"], "champlabel": ["l_"], "champ": ["c_"]}, ["foam", "gold", "champlabel", "champ"]


def build_bung():
    reset()
    b, d = M("bung", (.85, .6, .25, 1), .7), M("bungd", (.5, .3, .12, 1), .7)
    sphere("b_body", 1.0, (8, 8, 8.6), b, scale=(3.3, 1.25, 4.7))
    extrude("b_tail", [(8, 5.2), (4.6, 0.2), (8, 1.4), (11.4, 0.2)], 7.3, 8.7, b)
    for sx in (-1, 1):
        sphere("b_fin%d" % (sx + 1), 0.8, (8 + sx * 3.3, 8, 8.8), b, scale=(1.2, 0.8, 1.2))
    for sy, pre in ((-1, "d_f"), (1, "d_k")):                # 앞뒤 양면에 눈 + 비늘
        sphere(pre + "eye", 0.5, (6.9, 8 + sy * 1.05, 11.0), d)
        for j, (x, z) in enumerate(((7.0, 8.4), (9.0, 8.4), (8.0, 6.8), (8.0, 10.0), (9.3, 6.6), (6.7, 6.6))):
            sphere("%ss%d" % (pre, j), 0.42, (x, 8 + sy * 1.12, z), d, scale=(1.2, 0.6, 0.7))
    return {"bungd": ["d_"], "bung": ["b_"]}, ["bungd", "bung"]


def build_bouquet():
    reset()
    paper, red, pink, white, leaf = M("bqpaper", (.98, .9, .8, 1), .8), M("heart1", (.9, .1, .25, 1), .3), M("petal1", (1, .45, .65, 1), .6), M("petal2", (1, 1, 1, 1), .6), M("vine", (.2, .55, .2, 1), .7)
    cylinder("p_wrap", 0.9, 0, 7.6, paper, seg=24, r_top=3.6)
    cylinder("r_rib", 1.8, 2.4, 3.3, red, seg=24)
    spots = [(8, 8, 9.4, 1.7, "fa", red), (5.9, 7.2, 8.6, 1.4, "fb", pink), (10.1, 7.4, 8.7, 1.4, "fb", pink), (7.2, 10.0, 8.7, 1.4, "fa", red),
             (9.4, 9.8, 8.5, 1.3, "fc", white), (8.2, 5.8, 8.4, 1.3, "fc", white)]
    for j, (x, y, z, r, pre, m) in enumerate(spots):
        sphere("%s%d" % (pre, j), r, (x, y, z), m, scale=(1, 1, 0.85))
    for j in range(6):
        a = math.radians(30 + 60 * j)
        sphere("lf%d" % j, 1.0, (8 + 3.3 * math.cos(a), 8 + 3.3 * math.sin(a), 7.8), leaf, scale=(1, 1, 0.5))
    return {"heart1": ["r_", "fa"], "petal1": ["fb"], "petal2": ["fc"], "vine": ["lf"], "bqpaper": ["p_"]}, ["heart1", "petal1", "petal2", "vine", "bqpaper"]


# 이름, 만드는 함수, 복셀 크기, 범위 아래/위, 카메라 (보는 점, 거리, 높이각, 방위각)
JOBS = [
    ("chef", build_chef, 0.4, (1.2, 1.2, 14.0), (14.8, 14.8, 23.2), (8, 8, 18.5), 36, 15, 35),
    ("bunny", build_bunny, 0.3, (2.0, 6.4, 14.0), (14.0, 9.6, 25.1), (8, 8, 19), 36, 10, 60),
    ("antlers", build_antlers, 0.3, (-0.4, 6.4, 13.6), (16.4, 9.6, 24.1), (8, 8, 19), 38, 10, 65),
    ("cowboy", build_cowboy, 0.4, (-0.4, 1.0, 14.0), (16.4, 15.0, 20.8), (8, 8, 17), 38, 25, 40),
    ("wizard", build_wizard, 0.4, (0.4, 0.4, 14.0), (15.6, 15.6, 26.0), (8, 8.5, 20), 44, 12, 40),
    ("headphones", build_headphones, 0.3, (-0.4, 4.8, 4.9), (16.4, 11.4, 16.6), (8, 8, 10.5), 40, 12, 60),
    ("chick", build_chick, 0.25, (4.5, 3.5, 14.25), (11.5, 11.5, 22.25), (8, 7.5, 18), 26, 12, 60),
    ("roundglasses", build_roundglasses, 0.25, (0.25, -0.25, 4.75), (15.75, 9.25, 11.25), (8, 2, 8), 26, 10, 60),
    ("eyepatch", build_eyepatch, 0.25, (0.5, -0.5, 5.25), (15.5, 9.5, 12.0), (8, 2, 8.5), 26, 10, 60),
    ("beard", build_beard, 0.3, (0.6, -0.6, -3.0), (15.6, 2.1, 10.2), (8, 1, 3.5), 30, 5, 70),
    ("glasses3d", build_glasses3d, 0.25, (0.25, -0.25, 5.5), (15.75, 9.25, 10.5), (8, 2, 8), 26, 10, 60),
    ("monocle", build_monocle, 0.25, (8.0, -0.5, 1.0), (16.0, 1.5, 11.25), (12, 1, 6), 22, 5, 70),
    ("tears", build_tears, 0.25, (1.75, 0.5, 1.5), (14.25, 2.25, 7.0), (8, 1, 4.5), 22, 5, 70),
    ("notes", build_notes, 0.35, (-2.2, -0.4, 14.1), (18.45, 16.05, 23.55), (8, 8, 18.5), 44, 18, 40),
    ("question", build_question, 0.3, (4.4, 6.8, 14.8), (11.6, 9.2, 25.0), (8, 8, 20), 30, 8, 75),
    ("sun", build_sun, 0.3, (2.6, 5.6, 15.5), (13.4, 10.4, 26.0), (8, 8, 20.6), 32, 8, 70),
    ("zzz", build_zzz, 0.25, (-1.5, 7.25, 15.25), (7.5, 8.75, 25.75), (3, 8, 20.5), 30, 5, 80),
    ("rainbow", build_rainbow, 0.4, (-2.8, 6.4, 12.8), (18.8, 9.6, 24.8), (8, 8, 18.5), 46, 8, 75),
    ("hammer", build_hammer, 0.4, (2.8, 4.8, 0.0), (13.2, 11.2, 15.2), (8, 8, 7.5), 38, 12, 60),
    ("tambourine", build_tambourine, 0.3, (2.6, 6.2, 0.4), (13.4, 9.8, 10.9), (8, 8, 5.6), 30, 10, 60),
    ("lightstick", build_lightstick, 0.35, (4.5, 4.5, 0.0), (11.5, 11.5, 15.05), (8, 8, 7.5), 36, 12, 60),
    ("lollipop", build_lollipop, 0.3, (4.1, 6.5, 0.0), (11.9, 9.5, 15.6), (8, 8, 8), 36, 8, 70),
    ("champagne", build_champagne, 0.35, (5.2, 5.2, 0.0), (10.8, 10.8, 16.1), (8, 8, 8), 38, 12, 50),
    ("bung", build_bung, 0.3, (4.1, 6.2, 0.0), (11.9, 9.8, 13.8), (8, 8, 7), 32, 8, 70),
    ("bouquet", build_bouquet, 0.4, (3.6, 3.6, 0.0), (12.4, 12.4, 11.6), (8, 8, 6), 32, 22, 55),
]
for job in JOBS:
    if ONLY is None or job[0] in ONLY:
        run(*job)
print("cos4 done")
