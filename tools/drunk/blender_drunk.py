"""블렌더(배경 모드)로 맥주잔/머리 넥타이를 모델링 → 미리보기 렌더 → 마크 모델용 상자(element)로 변환.
실행: blender -b --python blender_drunk.py -- <출력폴더>
좌표는 마크 아이템 모델 단위(0~16) 그대로 씀. 블렌더 Z(위) = 마크 Y.
"""
import bpy, bmesh, json, math, os, sys
from mathutils import Vector
from mathutils.bvhtree import BVHTree

OUT = sys.argv[sys.argv.index("--") + 1]
os.makedirs(OUT, exist_ok=True)


def reset():
    bpy.ops.wm.read_factory_settings(use_empty=True)


def mat(name, rgba, rough=0.4, transmission=0.0):
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    b = m.node_tree.nodes["Principled BSDF"]
    b.inputs["Base Color"].default_value = rgba
    b.inputs["Roughness"].default_value = rough
    if transmission:
        b.inputs["Transmission Weight"].default_value = transmission
        b.inputs["IOR"].default_value = 1.45
    return m


def obj_from_bm(name, bm, m):
    me = bpy.data.meshes.new(name)
    bm.to_mesh(me)
    bm.free()
    o = bpy.data.objects.new(name, me)
    bpy.context.collection.objects.link(o)
    o.data.materials.append(m)
    return o


def cylinder(name, r, z0, z1, m, seg=48, r_top=None):
    bm = bmesh.new()
    bmesh.ops.create_cone(bm, cap_ends=True, segments=seg, radius1=r, radius2=r_top or r, depth=z1 - z0)
    bmesh.ops.translate(bm, verts=bm.verts, vec=(8, 8, (z0 + z1) / 2))
    return obj_from_bm(name, bm, m)


def apply_all(o):
    bpy.context.view_layer.objects.active = o
    for md in list(o.modifiers):
        bpy.ops.object.modifier_apply(modifier=md.name)


# ---------------------------------------------------------------- 맥주잔
def build_mug():
    reset()
    glass = mat("glass", (0.85, 0.93, 0.98, 1), 0.05, 0.95)
    beer = mat("beer", (0.95, 0.55, 0.08, 1), 0.1, 0.4)
    foam = mat("foam", (0.98, 0.97, 0.93, 1), 0.8)
    # 유리 몸통: 바깥 원통 - 안쪽 원통 (바닥 두께 1.2, 벽 0.7), 위로 살짝 넓어짐
    outer = cylinder("glass_body", 4.0, 0, 11, glass)
    inner = cylinder("cut", 3.35, 1.2, 12, glass)
    bo = outer.modifiers.new("b", "BOOLEAN"); bo.object = inner; bo.operation = "DIFFERENCE"
    apply_all(outer); bpy.data.objects.remove(inner)
    # 세로 홈 (클래식 맥주잔 손자국 무늬): 8개 홈을 파냄
    for i in range(0):  # 홈은 상자 수만 늘려서 뺌 (텍스처로 표현)
        a = i * math.pi / 4
        bpy.ops.mesh.primitive_cylinder_add(radius=0.55, depth=7, location=(8 + 4.25 * math.cos(a), 8 + 4.25 * math.sin(a), 5.5))
        g = bpy.context.object
        bo = outer.modifiers.new("g", "BOOLEAN"); bo.object = g; bo.operation = "DIFFERENCE"
        apply_all(outer); bpy.data.objects.remove(g)
    # 손잡이: 토러스 반쪽 (+X 쪽)
    bpy.ops.mesh.primitive_torus_add(major_radius=2.6, minor_radius=0.75, location=(12.1, 8, 5.6), rotation=(math.pi / 2, 0, 0))
    h = bpy.context.object; h.name = "glass_handle"; h.data.materials.append(glass)
    bpy.ops.mesh.primitive_cube_add(size=8, location=(8.5, 8, 5.6))
    c = bpy.context.object
    bo = h.modifiers.new("b", "BOOLEAN"); bo.object = c; bo.operation = "DIFFERENCE"
    apply_all(h); bpy.data.objects.remove(c)
    # 맥주
    cylinder("beer", 3.3, 1.2, 9.4, beer)
    # 거품: 위 원판 + 넘치는 방울
    cylinder("foam_top", 3.6, 9.4, 11.6, foam, r_top=4.3)
    for (x, y, z, r) in [(8, 8, 11.2, 1.9), (10.3, 7.2, 11.4, 1.5), (6.2, 9.4, 11.5, 1.6), (11.6, 9.8, 10.3, 1.0),
                         (4.3, 6.6, 10.6, 1.1), (8.8, 11.4, 11.3, 1.2), (12.05, 10.2, 8.6, 0.8)]:
        bpy.ops.mesh.primitive_uv_sphere_add(radius=r, location=(x, y, z), segments=24, ring_count=12)
        s = bpy.context.object; s.name = "foam_drip"; s.data.materials.append(foam)
    return {"glass": ["glass_body", "glass_handle"], "foam": ["foam_top", "foam_drip"], "beer": ["beer"]}, ["foam", "glass", "beer"]


# ---------------------------------------------------------------- 머리 넥타이
P = 1.6           # 머리 한 칸
H0, H1 = 1.6, 14.4  # 머리 상자


def tie_blade(name, m, top, length, w_top, w_bot, tilt, side_x):
    """넥타이 한 가닥: 위는 좁고 아래로 넓어지다 뾰족한 끝 (두께 0.5). 머리 오른쪽(+X)에서 늘어짐"""
    bm = bmesh.new()
    half = 0.25
    prof = [(-w_top / 2, 0), (w_top / 2, 0), (w_bot / 2, -length + w_bot * 0.5), (0, -length), (-w_bot / 2, -length + w_bot * 0.5)]
    front = [bm.verts.new((0, x, z)) for x, z in prof]
    back = [bm.verts.new((0, x, z)) for x, z in prof]
    for v in front: v.co.x = half
    for v in back: v.co.x = -half
    bm.faces.new(front); bm.faces.new(list(reversed(back)))
    n = len(prof)
    for i in range(n):
        bm.faces.new([front[i], front[(i + 1) % n], back[(i + 1) % n], back[i]])
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    o = obj_from_bm(name, bm, m)
    o.rotation_euler = (math.radians(tilt), 0, 0)
    o.location = (side_x, 8 + (tilt / 30.0), top)
    return o


def build_tie():
    reset()
    red = mat("tie", (0.7, 0.05, 0.07, 1), 0.5)
    # 이마 띠: 머리를 감싸는 사각 고리 (스킨 겉옷층 바깥 0.55~15.45)
    zb, zt = H1 - P * 2.25, H1 - P * 1.15
    bpy.ops.mesh.primitive_cube_add(size=1, location=(8, 8, (zb + zt) / 2))
    band = bpy.context.object; band.name = "tie_band"; band.scale = (15.1, 15.1, zt - zb); band.data.materials.append(red)
    bpy.ops.mesh.primitive_cube_add(size=1, location=(8, 8, (zb + zt) / 2))
    cut = bpy.context.object; cut.scale = (14.0, 14.0, 5)
    bo = band.modifiers.new("b", "BOOLEAN"); bo.object = cut; bo.operation = "DIFFERENCE"
    bpy.context.view_layer.objects.active = band; bpy.ops.object.transform_apply(scale=True); apply_all(band)
    bpy.data.objects.remove(cut)
    # 매듭 (오른쪽, 살짝 뒤쪽)
    bpy.ops.mesh.primitive_uv_sphere_add(radius=1.25, location=(15.9, 9.4, (zb + zt) / 2), segments=20, ring_count=10)
    k = bpy.context.object; k.name = "tie_knot"; k.scale = (0.75, 1.0, 0.95); k.data.materials.append(red)
    # 두 가닥 (넓은 쪽 / 좁은 쪽), 바람에 날린 듯 각도 다르게
    tie_blade("tie_blade", red, zb + 0.6, 9.5, 1.4, 3.6, 18, 16.0)
    tie_blade("tie_blade2", red, zb + 0.4, 7.2, 1.1, 2.6, -14, 16.3)
    return {"tie": ["tie_band", "tie_knot", "tie_blade", "tie_blade2"]}, ["tie"]


# ---------------------------------------------------------------- 빨간 코 (얼굴 앞 = 블렌더 -Y)
def build_nose():
    reset()
    red = mat("nose", (0.85, 0.05, 0.05, 1), 0.3)
    bpy.ops.mesh.primitive_uv_sphere_add(radius=1.7, location=(8, 0.5, 6.9), segments=32, ring_count=16)
    n = bpy.context.object; n.name = "nose"; n.scale = (1.05, 1.0, 0.95); n.data.materials.append(red)
    return {"nose": ["nose"]}, ["nose"]


# ---------------------------------------------------------------- 머리 위 소주병 (비스듬히 꽂힘)
def build_bottle():
    reset()
    green = mat("bottle", (0.1, 0.6, 0.25, 1), 0.05, 0.8)
    label = mat("label", (0.95, 0.95, 0.9, 1), 0.6)
    cap = mat("cap", (0.1, 0.45, 0.15, 1), 0.3)
    parts = []
    def cyl(name, r, z0, z1, m, r_top=None):
        o = cylinder(name, r, z0, z1, m, seg=32, r_top=r_top); parts.append(o); return o
    base = 13.6
    cyl("bottle_body", 2.2, base, base + 6.5, green)
    cyl("label", 2.3, base + 1.6, base + 4.6, label)
    cyl("bottle_shoulder", 2.2, base + 6.5, base + 8.3, green, r_top=0.85)
    cyl("bottle_neck", 0.85, base + 8.3, base + 10.6, green)
    cyl("cap", 0.98, base + 10.6, base + 11.6, cap)
    return {"label": ["label"], "cap": ["cap"], "bottle": ["bottle_"]}, ["cap", "label", "bottle"]


# ---------------------------------------------------------------- 3D 별 (가운데 8,8,8)
def build_star():
    reset()
    gold = mat("star", (1.0, 0.75, 0.1, 1), 0.25)
    bm = bmesh.new()
    pts = []
    for i in range(10):
        a = math.pi / 2 + i * math.pi / 5
        r = 7.2 if i % 2 == 0 else 3.0
        pts.append((8 + r * math.cos(a), 8 + r * math.sin(a)))
    # 가운데가 볼록한 별: 테두리는 얇고(±1) 가운데는 두껍게(±2.6)
    c_f = bm.verts.new((8, 8 + 0.0, 8 + 2.6))
    c_b = bm.verts.new((8, 8, 8 - 2.6))
    ring_f = [bm.verts.new((x, y, 8 + 1.0)) for x, y in pts]
    ring_b = [bm.verts.new((x, y, 8 - 1.0)) for x, y in pts]
    n = len(pts)
    for i in range(n):
        j = (i + 1) % n
        bm.faces.new([c_f, ring_f[i], ring_f[j]])
        bm.faces.new([c_b, ring_b[j], ring_b[i]])
        bm.faces.new([ring_f[j], ring_f[i], ring_b[i], ring_b[j]])
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    o = obj_from_bm("star", bm, gold)
    # 별 면이 마크 앞(북쪽)을 보게: 블렌더 Z(두께) → 블렌더 Y(마크 Z)
    import mathutils
    piv = Vector((8, 8, 8))
    o.data.transform(mathutils.Matrix.Translation(piv) @ mathutils.Matrix.Rotation(math.radians(90), 4, "X") @ mathutils.Matrix.Translation(-piv))
    return {"star": ["star"]}, ["star"]


# ---------------------------------------------------------------- 3D 거품 방울 (속 빈 구)
def build_bubble():
    reset()
    m = mat("bubble", (0.9, 0.95, 1.0, 1), 0.05, 0.9)
    outer = cylinder("tmp", 1, 0, 1, m); bpy.data.objects.remove(outer)
    bpy.ops.mesh.primitive_uv_sphere_add(radius=6.5, location=(8, 8, 8), segments=32, ring_count=16)
    o = bpy.context.object; o.name = "bubble"; o.data.materials.append(m)
    bpy.ops.mesh.primitive_uv_sphere_add(radius=5.6, location=(8, 8, 8), segments=32, ring_count=16)
    c = bpy.context.object
    bo = o.modifiers.new("b", "BOOLEAN"); bo.object = c; bo.operation = "DIFFERENCE"
    apply_all(o); bpy.data.objects.remove(c)
    # 반짝이 (왼쪽 위 앞)
    bpy.ops.mesh.primitive_uv_sphere_add(radius=1.4, location=(5.6, 3.0, 11.0), segments=16, ring_count=8)
    h = bpy.context.object; h.name = "shine"; h.data.materials.append(mat("shine", (1, 1, 1, 1), 0.1))
    return {"shine": ["shine"], "bubble": ["bubble"]}, ["shine", "bubble"]


# ---------------------------------------------------------------- 렌더 (원본 메쉬 미리보기)
def render(path, target, dist, elev=20, az=35):
    scn = bpy.context.scene
    scn.render.engine = "CYCLES"
    scn.cycles.samples = 48
    scn.cycles.device = "CPU"
    scn.render.resolution_x = scn.render.resolution_y = 640
    scn.render.film_transparent = True
    w = bpy.data.worlds.new("w"); scn.world = w; w.use_nodes = True
    w.node_tree.nodes["Background"].inputs[0].default_value = (0.35, 0.37, 0.45, 1)
    a, e = math.radians(az), math.radians(elev)
    cam = bpy.data.objects.new("cam", bpy.data.cameras.new("cam"))
    bpy.context.collection.objects.link(cam)
    t = Vector(target)
    cam.location = t + Vector((math.cos(a) * math.cos(e), -math.sin(a) * math.cos(e), math.sin(e))) * dist
    cam.rotation_euler = (t - cam.location).to_track_quat("-Z", "Y").to_euler()
    scn.camera = cam
    sun = bpy.data.objects.new("sun", bpy.data.lights.new("sun", "SUN"))
    sun.data.energy = 4; sun.rotation_euler = (math.radians(40), math.radians(10), math.radians(30))
    bpy.context.collection.objects.link(sun)
    scn.render.filepath = path
    bpy.ops.render.render(write_still=True)
    bpy.data.objects.remove(cam); bpy.data.objects.remove(sun)


# ---------------------------------------------------------------- 상자 변환 (복셀 → 탐욕 병합)
def inside_fn(names):
    trees = []
    dg = bpy.context.evaluated_depsgraph_get()
    for o in bpy.data.objects:
        if o.type == "MESH" and any(o.name.startswith(n) for n in names):
            bm = bmesh.new(); bm.from_object(o, dg); bm.transform(o.matrix_world)
            trees.append(BVHTree.FromBMesh(bm)); bm.free()

    D = Vector((0.5773, 0.5774, 0.5775))  # 축과 안 맞는 방향 (모서리 스치는 오류 방지)

    def inside(p):
        # 광선 교차 횟수 홀짝 판정 (가장 가까운 면 법선 판정은 멀리 있는 점에서 틀림)
        for t in trees:
            n, o = 0, p.copy()
            while True:
                hit = t.ray_cast(o, D, 100)
                if hit[0] is None: break
                n += 1
                o = hit[0] + D * 1e-4
                if n > 50: break
            if n % 2 == 1:
                return True
        return False
    return inside


def voxelize(groups, order, res, lo, hi):
    """groups: 재질키 → 오브젝트 이름 접두사들. order: 겹칠 때 우선순위"""
    tests = {k: inside_fn(v) for k, v in groups.items()}
    nx, ny, nz = [int(round((hi[i] - lo[i]) / res)) for i in range(3)]
    grid = {}
    for i in range(nx):
        for j in range(ny):
            for k in range(nz):
                p = Vector((lo[0] + (i + .5) * res, lo[1] + (j + .5) * res, lo[2] + (k + .5) * res))
                for key in order:
                    if tests[key](p):
                        grid[(i, j, k)] = key
                        break
    # 완전히 둘러싸인 칸은 안 보이므로 버림 (다른 재질에 둘러싸여도 버림)
    def nb(c):
        i, j, k = c
        return [(i + 1, j, k), (i - 1, j, k), (i, j + 1, k), (i, j - 1, k), (i, j, k + 1), (i, j, k - 1)]
    opaque = lambda key: key not in ("glass",)
    visible = {c: v for c, v in grid.items() if not all(n in grid and opaque(grid[n]) and opaque(v) for n in nb(c))}
    boxes, used = [], set()
    for c in sorted(visible):
        if c in used: continue
        key = visible[c]; i, j, k = c
        free = lambda q: q in visible and visible[q] == key and q not in used
        # 세로(블렌더 z = 마크 y) 먼저 늘림 → 원통이 기둥 몇 개로 합쳐짐
        z1 = k
        while free((i, j, z1 + 1)): z1 += 1
        x1 = i
        while all(free((x1 + 1, j, z)) for z in range(k, z1 + 1)): x1 += 1
        y1 = j
        while all(free((x, y1 + 1, z)) for x in range(i, x1 + 1) for z in range(k, z1 + 1)): y1 += 1
        for x in range(i, x1 + 1):
            for y in range(j, y1 + 1):
                for z in range(k, z1 + 1): used.add((x, y, z))
        a = [lo[0] + i * res, lo[1] + j * res, lo[2] + k * res]
        b = [lo[0] + (x1 + 1) * res, lo[1] + (y1 + 1) * res, lo[2] + (z1 + 1) * res]
        boxes.append((key, a, b))
    return boxes, len(visible)


def to_elements(boxes):
    """블렌더(x, y, z위) → 마크(x, y위, z). 블렌더 -Y 가 마크 -Z(=얼굴 앞)가 되도록 y 그대로 z 로."""
    els = []
    for key, a, b in boxes:
        frm = [round(a[0], 3), round(a[2], 3), round(a[1], 3)]
        to = [round(b[0], 3), round(b[2], 3), round(b[1], 3)]
        faces = {}
        for f, (u0, u1, v0, v1) in {"north": (0, 1, 2, 2), "south": (0, 1, 2, 2), "east": (2, 2, 1, 1), "west": (2, 2, 1, 1),
                                    "up": (0, 0, 2, 2), "down": (0, 0, 2, 2)}.items():
            # 월드 좌표로 텍스처를 붙여서 상자가 나뉘어도 무늬가 이어짐
            if f in ("north", "south"): uu, vv = (frm[0], to[0]), (16 - to[1], 16 - frm[1])
            elif f in ("east", "west"): uu, vv = (frm[2], to[2]), (16 - to[1], 16 - frm[1])
            else: uu, vv = (frm[0], to[0]), (frm[2], to[2])
            def wrap(lo_, hi_):
                s = lo_ % 16; e = s + (hi_ - lo_)
                if e > 16: s, e = 16 - (hi_ - lo_), 16
                return [round(max(0, s), 3), round(min(16, e), 3)]
            U, V = wrap(*uu), wrap(*vv)
            faces[f] = {"uv": [U[0], V[0], U[1], V[1]], "texture": "#" + key}
        els.append({"from": frm, "to": to, "faces": faces})
    return els


def run(name, build, res, lo, hi, cam_target, cam_dist, elev, az):
    groups, order = build()
    render(os.path.join(OUT, name + "_blender.png"), cam_target, cam_dist, elev, az)
    boxes, nvis = voxelize(groups, order, res, lo, hi)
    els = to_elements(boxes)
    json.dump(els, open(os.path.join(OUT, name + "_elements.json"), "w"))
    print(f"[{name}] 보이는 칸 {nvis}, 상자 {len(els)}")


import sys as _s
ONLY = _s.argv[_s.argv.index("--") + 2:] if len(_s.argv) > _s.argv.index("--") + 2 else None
def want(n): return ONLY is None or n in ONLY
if want("bottle"): run("bottle", build_bottle, 0.4, (5.2, 5.2, 13.6), (10.8, 10.8, 25.6), (8, 8, 19), 40, 12, 60)
if want("star"): run("star", build_star, 0.5, (0, 0, 0), (16, 16, 16), (8, 8, 8), 34, 15, 70)
if want("bubble"): run("bubble", build_bubble, 1.0, (0, 0, 0), (16, 16, 16), (8, 8, 8), 34, 15, 70)
if want("mug"): run("mug", build_mug, 0.55, (2, 2, 0), (16, 14, 13.5), (9, 8, 6), 34, 18, 35)
if want("tie"): run("tie", build_tie, 0.4, (0, 0, 2), (17.6, 16, 14), (11, 8, 9), 44, 15, 55)
print("done")
