"""치장품 3차 블렌더 모델 → 복셀 상자. blender -b --python blender_cos3.py -- <출력폴더> [이름들]
도우미는 blender_cos2.py (→ blender_cos.py → ../drunk/blender_drunk.py) 것을 그대로 씀.
얼굴 앞 = 블렌더 -y (머리 겉면 y 1.6), 눈 높이 z 6.4~9.2."""
import os, sys, math
HERE = os.path.dirname(os.path.abspath(__file__))
_argv3 = sys.argv[:]
_j = sys.argv.index("--")
sys.argv = sys.argv[:_j + 2] + ["-none-"]
exec(open(os.path.join(HERE, "blender_cos2.py"), encoding="utf-8").read())
sys.argv = _argv3
ONLY = sys.argv[_j + 2:] or None


def heart_pts(cx, cz, w, n=40):
    """하트 윤곽 (x, z), 가로 폭 w"""
    k = w / 34.0
    pts = []
    for i in range(n):
        t = 2 * math.pi * i / n
        x = 16 * math.sin(t) ** 3
        z = 13 * math.cos(t) - 5 * math.cos(2 * t) - 2 * math.cos(3 * t) - math.cos(4 * t)
        pts.append((cx + x * k, cz + z * k))
    return pts


def extrude(name, pts, y0, y1, m):
    """(x, z) 윤곽을 y0~y1 두께로 뽑은 판 (가운데 점으로 부채꼴 면)"""
    n = len(pts)
    cx = sum(p[0] for p in pts) / n; cz = sum(p[1] for p in pts) / n
    v = [(x, y0, z) for x, z in pts] + [(x, y1, z) for x, z in pts] + [(cx, y0, cz), (cx, y1, cz)]
    f = []
    for i in range(n):
        j = (i + 1) % n
        f += [(2 * n, j, i), (2 * n + 1, n + i, n + j), (i, j, n + j, n + i)]
    o = poly(name, v, f, m)
    bpy.context.view_layer.objects.active = o
    return o


# ------------------------------------------------ 하트 안경
def build_heartglasses():
    reset()
    lens, frame = mat("lens2", (1, .3, .55, 1), .1), M("hframe", (1, .9, .95, 1), .4)
    for cx in (4.9, 11.1):
        extrude("f_rim%d" % cx, heart_pts(cx, 8.0, 6.0), 0.05, 0.55, frame)
        extrude("l_%d" % cx, heart_pts(cx, 8.0, 4.8), -0.05, 0.65, lens)
    cube("f_bridge", (7.4, 0.05, 8.4), (8.6, 0.55, 9.0), frame)
    for x0, x1 in ((0.5, 1.2), (14.8, 15.5)):
        cube("f_arm%d" % x0, (x0, 0.05, 8.6), (x1, 9.0, 9.3), frame)
    cube("f_hingeL", (1.2, 0.05, 8.6), (2.2, 0.55, 9.3), frame)
    cube("f_hingeR", (13.8, 0.05, 8.6), (14.8, 0.55, 9.3), frame)
    return {"lens2": ["l_"], "hframe": ["f_"]}, ["lens2", "hframe"]


# ------------------------------------------------ 가면무도회 가면
def build_mask():
    reset()
    plate, trim, feather = M("maskp", (.45, .12, .6, 1), .3), M("gold", (1, .78, .15, 1), .25), M("feather", (1, .45, .7, 1), .8)
    # 나비 날개 모양 판
    outline = [(1.4, 8.2), (2.2, 9.8), (4.4, 10.5), (6.6, 10.0), (8.0, 9.2), (9.4, 10.0), (11.6, 10.5), (13.8, 9.8), (14.6, 8.2),
               (13.6, 6.4), (11.4, 5.7), (9.2, 6.2), (8.0, 7.0), (6.8, 6.2), (4.6, 5.7), (2.4, 6.4)]
    p = extrude("p_plate", outline, 0.0, 0.6, plate)
    for cx in (4.9, 11.1):
        bpy.ops.mesh.primitive_cylinder_add(radius=1.25, depth=4, location=(cx, 0.3, 8.0), rotation=(math.pi / 2, 0, 0))
        h = bpy.context.object; h.scale = (1.35, 1, 1)
        cut(p, h)
    # 금테 (윤곽 따라 작은 구슬)
    for i, (x, z) in enumerate(outline):
        x2, z2 = outline[(i + 1) % len(outline)]
        for t in (0, 0.5):
            sphere("t_%d_%s" % (i, t), 0.32, (x + (x2 - x) * t, 0.3, z + (z2 - z) * t), trim)
    # 오른쪽 위 깃털 (구슬을 이어 휜 깃털)
    for k in range(14):
        t = k / 13
        sphere("fe_%d" % k, 0.9 * (1 - t) + 0.25, (14.2 + 1.6 * t, 0.6 + 0.4 * t, 10.0 + 5.0 * t - 1.2 * t * t), feather)
    return {"gold": ["t_"], "feather": ["fe_"], "maskp": ["p_"]}, ["gold", "feather", "maskp"]


# ------------------------------------------------ 고양이 수염 + 분홍 코
def build_whiskers():
    reset()
    wh, nose = M("whisker", (.1, .1, .12, 1), .5), M("catnose", (1, .5, .65, 1), .4)
    for side in (-1, 1):
        for k, ang in enumerate((14, 0, -14)):
            x0 = 8 + side * 2.2
            o = cube("w_%d_%d" % (side, k), (x0 if side > 0 else x0 - 5.6, 0.0, 5.3 + 0.0), (x0 + 5.6 if side > 0 else x0, 0.45, 5.75), wh)
            o.location.z += (1 - k) * 0.9
            rot(o, "Y", -ang * side, (x0, 0.2, 5.5 + (1 - k) * 0.9))
    extrude("n_nose", [(7.0, 6.9), (9.0, 6.9), (8.0, 5.9)], -0.2, 0.6, nose)
    return {"catnose": ["n_"], "whisker": ["w_"]}, ["catnose", "whisker"]


# ------------------------------------------------ 하트 오라 (머리 둘레에 둥둥)
def build_hearts():
    reset()
    red, pink = M("heart1", (.9, .1, .25, 1), .3), M("heart2", (1, .5, .7, 1), .3)
    spots = [(2.0, 0.6, 17.4, 3.2), (13.6, 1.4, 18.6, 2.6), (8.2, 15.0, 19.4, 3.0), (0.2, 11.0, 16.2, 2.2), (15.6, 12.0, 16.6, 2.4), (7.0, -0.2, 20.2, 2.0)]
    for i, (x, y, z, w) in enumerate(spots):
        pre, m = ("a", red) if i % 2 == 0 else ("b", pink)
        extrude("%s%d" % (pre, i), heart_pts(x, z, w), y - 0.5, y + 0.5, m)
    return {"heart1": ["a"], "heart2": ["b"]}, ["heart1", "heart2"]


# ------------------------------------------------ 하트 풍선 (손)
def build_balloon():
    reset()
    red, string = M("heart1", (.9, .1, .25, 1), .25), M("bstring", (.95, .95, .95, 1), .6)
    cube("s_str", (7.7, 7.7, 0), (8.3, 8.3, 11.8), string)
    b = extrude("h_bal", heart_pts(8, 15.6, 8.4), 6.6, 9.4, red)
    md = b.modifiers.new("bv", "BEVEL"); md.width = 0.9; md.segments = 3
    apply_all(b)
    return {"heart1": ["h_"], "bstring": ["s_"]}, ["heart1", "bstring"]


# ------------------------------------------------ 곰 귀 (곰돌이 옷 세트)
def build_bearears():
    reset()
    fur, inner = M("bearfur", (.54, .35, .2, 1), .9), M("bearin", (.85, .69, .5, 1), .8)
    for x in (3.6, 12.4):
        sphere("f_%d" % x, 2.5, (x, 8.0, 15.6), fur, scale=(1, 0.55, 1))
        sphere("i_%d" % x, 1.4, (x, 7.0, 15.5), inner, scale=(1, 0.3, 1))
    return {"bearin": ["i_"], "bearfur": ["f_"]}, ["bearin", "bearfur"]


JOBS = [
    ("heartglasses", build_heartglasses, 0.25, (0.25, -0.25, 4.75), (15.75, 9.25, 11.25), (8, 2, 8), 26, 10, 60),
    ("mask", build_mask, 0.3, (0.9, -0.3, 5.1), (16.5, 1.5, 15.3), (8, 1, 9), 26, 10, 70),
    ("whiskers", build_whiskers, 0.25, (0.0, -0.5, 3.0), (16.0, 1.0, 8.0), (8, 1, 6), 22, 5, 70),
    ("hearts", build_hearts, 0.35, (-2.1, -1.4, 13.0), (18.2, 16.4, 23.1), (8, 7, 18), 40, 20, 35),
    ("bearears", build_bearears, 0.3, (0.8, 6.2, 12.8), (15.2, 9.6, 18.4), (8, 8, 15.5), 30, 15, 60),
    ("balloon", build_balloon, 0.4, (3.2, 6.0, 0.0), (12.8, 10.0, 21.2), (8, 8, 11), 40, 10, 50),
]
for job in JOBS:
    if ONLY is None or job[0] in ONLY:
        run(*job)
print("cos3 done")
