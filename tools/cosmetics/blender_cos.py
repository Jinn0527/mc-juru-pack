"""치장품 10종 블렌더 모델 → 복셀 상자. blender -b --python blender_cos.py -- <출력폴더> [이름들]
도우미(복셀화/렌더)는 ../drunk/blender_drunk.py 것을 그대로 씀. 좌표: 블렌더 (x, y, z위) = 마크 (x, z, y), 얼굴 앞 = -y.
머리: x,y 1.6~14.4, 정수리 z=14.4 (머리 한 칸 = 1.6)."""
import os, sys, math
HERE = os.path.dirname(os.path.abspath(__file__))
_argv = sys.argv[:]
i = sys.argv.index("--")
sys.argv = sys.argv[:i + 2] + ["-none-"]          # 맥주잔 등은 다시 안 만들게
exec(open(os.path.join(HERE, "../drunk/blender_drunk.py"), encoding="utf-8").read())
sys.argv = _argv
ONLY = sys.argv[i + 2:] or None


def sphere(name, r, loc, m, scale=(1, 1, 1)):
    bpy.ops.mesh.primitive_uv_sphere_add(radius=r, location=loc, segments=32, ring_count=16)
    o = bpy.context.object; o.name = name; o.scale = scale; o.data.materials.append(m)
    return o


def cone(name, r0, r1, z0, z1, m, seg=48, at=(8, 8)):
    o = cylinder(name, r0, z0, z1, m, seg=seg, r_top=max(r1, 0.01))
    o.location.x += at[0] - 8; o.location.y += at[1] - 8
    return o


def cube(name, lo, hi, m, bevel=0.0):
    bpy.ops.mesh.primitive_cube_add(size=1, location=[(a + b) / 2 for a, b in zip(lo, hi)])
    o = bpy.context.object; o.name = name; o.scale = [b - a for a, b in zip(lo, hi)]
    o.data.materials.append(m)
    bpy.ops.object.transform_apply(scale=True)
    if bevel:
        md = o.modifiers.new("bv", "BEVEL"); md.width = bevel; md.segments = 4
        apply_all(o)
    return o


def cut(o, cutter, keep=False):
    bo = o.modifiers.new("b", "BOOLEAN"); bo.object = cutter; bo.operation = "DIFFERENCE"
    apply_all(o)
    if not keep: bpy.data.objects.remove(cutter)


M = lambda n, c, r=0.5: mat(n, c, r)

from mathutils import Matrix
def rot(o, axis, deg, pivot):
    """pivot 을 중심으로 돌림 (오브젝트 원점이 (0,0,0)이라 그냥 돌리면 엉뚱한 데로 감)"""
    P = Vector(pivot)
    o.matrix_world = Matrix.Translation(P) @ Matrix.Rotation(math.radians(deg), 4, axis) @ Matrix.Translation(-P) @ o.matrix_world


def poly(name, verts, faces, m):
    me = bpy.data.meshes.new(name); me.from_pydata(verts, [], faces); me.update()
    o = bpy.data.objects.new(name, me); bpy.context.collection.objects.link(o); o.data.materials.append(m)
    return o


def ear(name, cx, w, d, z0, z1, y0, m, tilt):
    """앞이 평평한 세모 귀 (밑변 w, 두께 d, 꼭짓점은 뒤쪽 위)"""
    v = [(cx - w / 2, y0, z0), (cx + w / 2, y0, z0), (cx + w / 2, y0 + d, z0), (cx - w / 2, y0 + d, z0), (cx, y0 + d * 0.6, z1)]
    o = poly(name, v, [(0, 1, 2, 3), (0, 1, 4), (1, 2, 4), (2, 3, 4), (3, 0, 4)], m)
    rot(o, "Y", tilt, (cx, y0, z0))
    return o


# ------------------------------------------------ 파티 고깔모자 (똑바로 만들고 마크에서 기울임)
def build_party():
    reset()
    pink, yel, white = M("pink", (1, .35, .6, 1)), M("yellow", (1, .85, .2, 1)), M("pom", (1, 1, 1, 1), .9)
    r0, r1, z0, z1, n = 4.3, 0.4, 14.4, 25.0, 4
    for k in range(n):
        a, b = z0 + (z1 - z0) * k / n, z0 + (z1 - z0) * (k + 1) / n
        ra, rb = r0 + (r1 - r0) * k / n, r0 + (r1 - r0) * (k + 1) / n
        cone(("p_" if k % 2 == 0 else "y_") + str(k), ra, rb, a, b, pink if k % 2 == 0 else yel)
    sphere("pom_top", 1.5, (8, 8, 25.4), white)
    bpy.ops.mesh.primitive_torus_add(major_radius=4.3, minor_radius=0.6, location=(8, 8, 14.7))
    t = bpy.context.object; t.name = "pom_rim"; t.data.materials.append(white)
    return {"pom": ["pom"], "pink": ["p_"], "yellow": ["y_"]}, ["pom", "pink", "yellow"]


# ------------------------------------------------ 왕관
def build_crown():
    reset()
    gold, gem, gem2 = M("gold", (1, .78, .15, 1), .25), M("gem", (.9, .08, .15, 1), .1), M("gem2", (.15, .4, 1, 1), .1)
    band = cylinder("g_band", 5.9, 14.0, 16.6, gold)
    cut(band, cylinder("cut", 5.2, 13.0, 17.4, gold))
    for k in range(8):
        a = k * math.pi / 4 + math.pi / 8
        x, y = 8 + 5.5 * math.cos(a), 8 + 5.5 * math.sin(a)
        cone("g_sp%d" % k, 1.15, 0.15, 16.4, 20.2, gold, seg=16, at=(x, y))
        sphere("g_ball%d" % k, 0.6, (x, y, 20.3), gold)
    for k in range(4):
        a = -math.pi / 2 + k * math.pi / 2   # 앞(-y)부터
        sphere("gem%d" % k if k % 2 == 0 else "gbl%d" % k, 0.75, (8 + 5.9 * math.cos(a), 8 + 5.9 * math.sin(a), 15.3),
               gem if k % 2 == 0 else gem2)
    return {"gem": ["gem"], "gem2": ["gbl"], "gold": ["g_"]}, ["gem", "gem2", "gold"]


# ------------------------------------------------ 방울 털모자
def build_beanie():
    reset()
    knit, cuff, pom = M("knit", (.85, .12, .15, 1), .9), M("cuff", (.97, .97, .95, 1), .9), M("pom", (1, 1, 1, 1), .9)
    cube("k_body", (0.4, 0.4, 11.0), (15.6, 15.6, 15.8), knit, bevel=1.2)
    sphere("k_dome", 1, (8, 8, 15.0), knit, scale=(7.7, 7.7, 3.0))
    cube("c_cuff", (0.0, 0.0, 10.4), (16.0, 16.0, 12.8), cuff, bevel=0.6)
    sphere("pom", 2.3, (8, 8, 18.6), pom)
    return {"pom": ["pom"], "cuff": ["c_"], "knit": ["k_"]}, ["pom", "cuff", "knit"]


# ------------------------------------------------ 고양이 귀
def build_ears():
    reset()
    fur, inner = M("fur", (.18, .18, .22, 1), .8), M("earin", (1, .6, .72, 1), .6)
    for side, x in ((-1, 4.6), (1, 11.4)):
        ear("f_%d" % side, x, 6.0, 2.6, 13.8, 21.0, 6.2, fur, 16 * side)
        ear("in_%d" % side, x, 3.8, 0.8, 14.4, 19.2, 5.8, inner, 16 * side)
    return {"earin": ["in_"], "fur": ["f_"]}, ["earin", "fur"]


# ------------------------------------------------ 천사 링
def build_halo():
    reset()
    h = M("halo", (1, .93, .45, 1), .2)
    bpy.ops.mesh.primitive_torus_add(major_radius=4.2, minor_radius=0.6, location=(8, 8, 19.4), major_segments=64)
    t = bpy.context.object; t.name = "halo"; t.data.materials.append(h)
    return {"halo": ["halo"]}, ["halo"]


# ------------------------------------------------ 악마 뿔 (구슬을 이어 휜 뿔)
def build_horns():
    reset()
    horn, tip = M("horn", (.75, .08, .1, 1), .4), M("horntip", (.3, .02, .05, 1), .4)
    for side in (-1, 1):
        steps = 22
        for k in range(steps + 1):
            t = k / steps
            x = 4.2 - 2.2 * math.sin(math.pi * t * 0.7) + 2.0 * t ** 3
            z = 14.0 + 7.4 * math.sin(math.pi * t * 0.5)
            y = 7.4 + 0.8 * t
            if side == 1: x = 16 - x
            r = 1.45 * (1 - t) ** 1.2 + 0.22
            sphere(("t_" if t > 0.68 else "h_") + "%d_%d" % (side, k), r, (x, y, z), tip if t > 0.68 else horn)
    return {"horntip": ["t_"], "horn": ["h_"]}, ["horntip", "horn"]


# ------------------------------------------------ 와인잔 (손)
def build_wine():
    reset()
    glass, wine = mat("glass", (0.85, 0.93, 0.98, 1), 0.05, 0.95), M("wine", (.55, .02, .12, 1), .15)
    cylinder("gl_base", 3.0, 0, 0.6, glass)
    cylinder("gl_stem", 0.5, 0.6, 5.6, glass, seg=16)
    bowl = sphere("gl_bowl", 3.7, (8, 8, 9.2), glass)
    cut(bowl, sphere("cut", 3.1, (8, 8, 9.2), glass))
    cut(bowl, cube("cut2", (2, 2, 11.9), (14, 14, 16), glass))
    w = sphere("w_wine", 3.15, (8, 8, 9.2), wine)
    cut(w, cube("cut3", (2, 2, 9.8), (14, 14, 16), glass))
    return {"wine": ["w_"], "glass": ["gl_"]}, ["wine", "glass"]


# ------------------------------------------------ 칵테일 (마티니잔 + 우산 + 체리)
def build_cocktail():
    reset()
    glass = mat("glass", (0.85, 0.93, 0.98, 1), 0.05, 0.95)
    drink, umb, cherry, stick = M("drink", (.2, .75, .95, 1), .2), M("umbrella", (1, .3, .55, 1)), M("cherry", (.85, 0, .1, 1), .2), M("stick", (.9, .8, .55, 1))
    cylinder("gl_base", 2.8, 0, 0.5, glass)
    cylinder("gl_stem", 0.45, 0.5, 5.0, glass, seg=16)
    c = cone("gl_cup", 0.5, 4.8, 5.0, 10.8, glass)
    cut(c, cone("cut", 0.01, 4.3, 5.6, 11.4, glass))
    cone("d_drink", 0.01, 3.9, 5.7, 9.8, drink)
    sphere("ch_cherry", 0.85, (10.6, 8, 10.6), cherry)
    st = cone("s_stick", 0.42, 0.42, 7.0, 14.0, stick, seg=8, at=(5.6, 8))
    u = cone("u_umb", 2.8, 0.15, 13.6, 15.2, umb, seg=8, at=(5.6, 8))
    for o in (st, u): rot(o, "Y", -20, (5.6, 8, 8.0))
    return {"cherry": ["ch_"], "umbrella": ["u_"], "stick": ["s_"], "drink": ["d_"], "glass": ["gl_"]}, \
           ["cherry", "umbrella", "stick", "drink", "glass"]


# ------------------------------------------------ 치킨 다리
def build_chicken():
    reset()
    meat, bone = M("meat", (.8, .45, .12, 1), .9), M("bone", (.97, .95, .88, 1), .6)
    sphere("m_meat", 1, (8, 8, 5.2), meat, scale=(3.3, 3.1, 4.8))
    cylinder("b_bone", 0.85, 8.0, 13.6, bone, seg=16)
    sphere("b_k1", 1.05, (7.1, 8, 13.9), bone)
    sphere("b_k2", 1.05, (8.9, 8, 13.9), bone)
    return {"bone": ["b_"], "meat": ["m_"]}, ["bone", "meat"]


JOBS = [
    ("party", build_party, 0.4, (2.8, 2.8, 13.6), (13.2, 13.2, 27.2), (8, 8, 19), 40, 15, 35),
    ("crown", build_crown, 0.4, (1.2, 1.2, 13.6), (14.8, 14.8, 21.2), (8, 8, 16), 34, 25, 35),
    ("beanie", build_beanie, 0.5, (-0.5, -0.5, 10.0), (16.5, 16.5, 21.0), (8, 8, 15), 50, 20, 35),
    ("ears", build_ears, 0.4, (0.0, 4.4, 13.6), (16.0, 11.6, 21.6), (8, 8, 17), 40, 15, 20),
    ("halo", build_halo, 0.3, (3.0, 3.0, 18.3), (13.0, 13.0, 20.7), (8, 8, 19), 30, 35, 30),
    ("horns", build_horns, 0.4, (-0.4, 4.4, 12.8), (16.4, 12.0, 22.0), (8, 8, 17), 40, 15, 20),
    ("wine", build_wine, 0.4, (4.0, 4.0, 0.0), (12.0, 12.0, 12.4), (8, 8, 6), 34, 15, 35),
    ("cocktail", build_cocktail, 0.4, (2.0, 2.4, 0.0), (14.0, 13.6, 15.6), (8, 8, 8), 40, 15, 35),
    ("chicken", build_chicken, 0.4, (4.4, 4.4, 0.0), (11.6, 11.6, 15.2), (8, 8, 7.5), 36, 15, 35),
]
for job in JOBS:
    if ONLY is None or job[0] in ONLY:
        run(*job)
print("cos done")
