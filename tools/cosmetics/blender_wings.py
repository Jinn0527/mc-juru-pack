"""날개 4종 (천사/악마/나비/불꽃): 오른쪽 날개 한 짝만 만듦 → 복셀 상자. blender -b --python blender_wings.py -- <출력폴더> [이름들]
날개 뿌리 = 모델 가운데 (블렌더 x 8, z 9.5), 날개는 +x 쪽(8~16)으로 펼쳐짐, 두께는 블렌더 y(= 마크 z) 7.6~8.4.
도우미는 blender_cos3.py (→ cos2 → cos → ../drunk/blender_drunk.py) 것을 그대로 씀."""
import os, sys, math
HERE = os.path.dirname(os.path.abspath(__file__))
_argv4 = sys.argv[:]
_k = sys.argv.index("--")
sys.argv = sys.argv[:_k + 2] + ["-none-"]
exec(open(os.path.join(HERE, "blender_cos3.py"), encoding="utf-8").read())
sys.argv = _argv4
ONLY = sys.argv[_k + 2:] or None

ARM = [(8.3, 10.0), (12.5, 14.0), (16.5, 15.0)]   # 날개 뼈: 뿌리 → 손목 → 끝 (블렌더 x, z)


def arm_at(t):
    """뼈 위의 점 (t 0~1)"""
    segs = [(ARM[i], ARM[i + 1]) for i in range(len(ARM) - 1)]
    lens = [math.dist(p, q) for p, q in segs]
    d = t * sum(lens)
    for (p, q), L in zip(segs, lens):
        if d <= L: return (p[0] + (q[0] - p[0]) * d / L, p[1] + (q[1] - p[1]) * d / L)
        d -= L
    return ARM[-1]


def feather(name, base, ang, length, width, m, y=8.0):
    """base 에서 ang(도, +x 기준 위로 +) 방향으로 뻗은 납작한 깃털 (타원체)"""
    a = math.radians(ang)
    cx, cz = base[0] + math.cos(a) * length / 2, base[1] + math.sin(a) * length / 2
    o = sphere(name, 1, (cx, y, cz), m, scale=(length / 2, 0.28, width / 2))
    bpy.context.view_layer.update()    # 크기를 matrix_world 에 반영한 뒤 돌려야 늘인 모양이 안 사라짐
    rot(o, "Y", -ang, (cx, y, cz))
    return o


def feathered(prim_mats, cov_mat, n=9):
    """깃털 날개: 뼈를 따라 아래로 늘어진 첫째깃(바깥일수록 길고 바깥을 향함) + 뼈 위 짧은 덮깃"""
    for k in range(n):
        t = k / (n - 1)
        pre, m = prim_mats[k % len(prim_mats)]
        feather("%s%d" % (pre, k), arm_at(t), -100 + 80 * t, 4.0 + 4.5 * t, 1.6, m)
    for k in range(n - 1):
        t = (k + 0.5) / (n - 1)
        feather("cv%d" % k, arm_at(t), -95 + 70 * t, 2.4 + 1.6 * t, 1.8, cov_mat, y=7.5)
    for k in range(13):
        x, z = arm_at(k / 12)
        sphere("cvb%d" % k, 0.75, (x, 7.6, z), cov_mat, scale=(1, 0.6, 1))


def stretch(sx, sz, piv=(8.3, 8.0, 10.0)):
    """만든 모양을 뿌리 기준으로 가로 sx, 세로 sz 배"""
    from mathutils import Matrix
    M_ = Matrix.Translation(Vector(piv)) @ Matrix.Diagonal((sx, 1, sz, 1)) @ Matrix.Translation(-Vector(piv))
    for o in bpy.data.objects:
        if o.type == "MESH": o.data.transform(M_ @ o.matrix_world); o.matrix_world = Matrix()


def build_angel():
    reset()
    white, cream = M("awhite", (.97, .97, 1, 1), .7), M("acream", (1, .95, .85, 1), .7)
    feathered([("pw", white)], cream)
    stretch(1.0, 1.5)
    return {"acream": ["cv"], "awhite": ["pw"]}, ["acream", "awhite"]


def build_fire():
    reset()
    yel, org, red = M("fyel", (1, .85, .2, 1), .4), M("forange", (1, .5, .1, 1), .4), M("fred", (.9, .15, .05, 1), .4)
    feathered([("po", org), ("pr", red)], yel)
    stretch(1.0, 1.5)
    return {"fyel": ["cv"], "forange": ["po"], "fred": ["pr"]}, ["fyel", "forange", "fred"]


def build_devil():
    reset()
    mem, bone = M("dmem", (.35, .02, .06, 1), .5), M("dbone", (.12, .02, .04, 1), .5)
    outline = [(8.2, 10.6), (12.0, 13.6), (16.0, 15.4), (15.0, 12.2), (15.6, 9.0), (14.0, 8.6), (13.4, 5.0), (11.0, 6.8), (8.4, 6.4)]
    extrude("m_mem", outline, 7.75, 8.25, mem)

    def bone_line(name, a, b, r):
        steps = max(2, int(math.dist(a, b) / 0.35))
        for i in range(steps + 1):
            t = i / steps
            sphere("%s_%d" % (name, i), r, (a[0] + (b[0] - a[0]) * t, 8.0, a[1] + (b[1] - a[1]) * t), bone)
    w = (12.0, 13.6)
    bone_line("b_arm", (8.3, 10.4), w, 0.5)
    for i, tip in enumerate([(16.0, 15.4), (15.6, 9.0), (13.4, 5.0)]):
        bone_line("b_f%d" % i, w, tip, 0.32)
    cone("b_claw", 0.45, 0.05, 13.4, 15.2, bone, seg=8, at=(12.0, 8.0))
    stretch(2.0, 1.25)
    return {"dbone": ["b_"], "dmem": ["m_"]}, ["dbone", "dmem"]


def ellipse_pts(cx, cz, rx, rz, tilt, n=36):
    t0 = math.radians(tilt)
    out = []
    for i in range(n):
        a = 2 * math.pi * i / n
        x, z = rx * math.cos(a), rz * math.sin(a)
        out.append((cx + x * math.cos(t0) - z * math.sin(t0), cz + x * math.sin(t0) + z * math.cos(t0)))
    return out


def build_butterfly():
    reset()
    pink, purple, spot = M("bpink", (1, .62, .82, 1), .5), M("bpurple", (.55, .3, .85, 1), .5), M("bwhite", (1, 1, 1, 1), .5)
    extrude("e_up", ellipse_pts(12.0, 12.2, 4.3, 3.5, 25), 7.8, 8.2, purple)       # 보라 테두리 (조금 크고 얇게)
    extrude("e_lo", ellipse_pts(11.0, 6.6, 3.2, 2.7, -25), 7.8, 8.2, purple)
    extrude("p_up", ellipse_pts(11.8, 12.0, 3.5, 2.7, 25), 7.6, 8.4, pink)          # 분홍 속 (조금 작고 두껍게)
    extrude("p_lo", ellipse_pts(10.8, 6.8, 2.4, 1.9, -25), 7.6, 8.4, pink)
    for i, (x, z, r) in enumerate([(13.6, 13.4, .7), (12.0, 11.0, .55), (14.4, 11.4, .45), (11.4, 6.4, .5)]):
        sphere("s%d" % i, r, (x, 8.0, z), spot, scale=(1, 0.75, 1))
    sphere("e_root", 0.9, (8.4, 8.0, 9.4), purple)
    stretch(1.5, 1.15)
    return {"bwhite": ["s"], "bpink": ["p_"], "bpurple": ["e_"]}, ["bwhite", "bpink", "bpurple"]


JOBS = [   # 날개가 커서 모델 칸(0~16) 밖까지 씀 (마크는 -16~32 허용)
    ("angel", build_angel, 0.35, (7.6, 7.0, 0.4), (25.8, 9.0, 19.6), (16, 8, 11), 40, 5, 80),
    ("fire", build_fire, 0.35, (7.6, 7.0, 0.4), (25.8, 9.0, 19.6), (16, 8, 11), 40, 5, 80),
    ("devil", build_devil, 0.35, (7.6, 7.4, 3.0), (24.4, 8.6, 17.2), (16, 8, 11), 40, 5, 80),
    ("butterfly", build_butterfly, 0.35, (7.4, 7.4, 2.4), (21.6, 8.6, 17.2), (14, 8, 11), 36, 5, 80),
]
for job in JOBS:
    if ONLY is None or job[0] in ONLY:
        run(*job)
print("wings done")
