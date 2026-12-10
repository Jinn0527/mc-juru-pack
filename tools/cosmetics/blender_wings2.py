"""매끈한 날개 4종 (상자 아닌 진짜 메시). UI 모드가 직접 그림 (kr.jurumarble.ui.WingMesh).
blender -b --factory-startup --python blender_wings2.py -- <client-mod/src/main/resources/assets/jurumarble> <미리보기 폴더>
좌표 (블록): x = 바깥, z = 위, y = 등 뒤쪽. 뿌리가 원점. 내보낼 때 마크 좌표 (-x, z, -y).
파일 (.bin, 빅엔디안): int 정점수, 정점마다 float x y z nx ny nz u v + int RGB, int 사각형수, 사각형마다 int 4개"""
import bpy, sys, os, math, struct
import numpy as np
from mathutils import Vector
OUT, PREV = sys.argv[sys.argv.index("--") + 1:][:2]
rnd = np.random.default_rng(3)


class Mesh:
    def __init__(s): s.v, s.uv, s.c, s.q = [], [], [], []

    def grid(s, pts, uvs, cols):
        """pts[i][j] 격자 → 사각형들"""
        base = len(s.v); n, m = len(pts), len(pts[0])
        for i in range(n):
            for j in range(m):
                s.v.append(tuple(pts[i][j])); s.uv.append(uvs[i][j]); s.c.append(cols[i][j])
        for i in range(n - 1):
            for j in range(m - 1):
                a = base + i * m + j
                s.q.append((a, a + 1, a + m + 1, a + m))

    def build(s, name):
        me = bpy.data.meshes.new(name); me.from_pydata(s.v, [], s.q); me.update()
        for p in me.polygons: p.use_smooth = True
        o = bpy.data.objects.new(name, me); bpy.context.collection.objects.link(o)
        ul = me.uv_layers.new(); cl = me.color_attributes.new("Col", "FLOAT_COLOR", "POINT")
        for l in me.loops: ul.data[l.index].uv = (s.uv[l.vertex_index][0], 1 - s.uv[l.vertex_index][1])
        for i, c in enumerate(s.c): cl.data[i].color = (c[0], c[1], c[2], 1)
        return o

    def export(s, o, path):
        me = o.data
        with open(path, "wb") as f:
            f.write(struct.pack(">i", len(s.v)))
            for i, p in enumerate(s.v):
                n = me.vertices[i].normal
                if n.length < .1: n = Vector((0, 1, 0))
                r, g, b = [int(max(0, min(1, k)) * 255) for k in s.c[i]]
                f.write(struct.pack(">8fi", -p[0], p[2], -p[1], -n[0], n[2], -n[1], s.uv[i][0], s.uv[i][1], r << 16 | g << 8 | b))
            f.write(struct.pack(">i", len(s.q)))
            for q in s.q: f.write(struct.pack(">4i", *q))
        print(path, len(s.v), "verts", len(s.q), "quads")


def flight_w(t):      # 깃털 폭: 좁은 뿌리 → 넓음 → 둥근 끝
    w = min(1, .35 + t * 2.6)
    if t > .72: w *= math.sqrt(max(0, 1 - ((t - .72) / .28) ** 2))
    return w


def flame_w(t):       # 불꽃 폭: 통통한 밑동 → 뾰족한 끝
    return min(1, .45 + t * 3.2) * (1 - t) ** .75 * 1.12


def feather(M, base, ang, L, W, y=0, bend=0, arch=.02, curl=0, prof=flight_w, u0=0.0, tint=(1, 1, 1), wig=0, ph=0, n=8, m=2, root_dark=.22, uy=1):
    """base 에서 ang(도) 방향으로 길이 L 깃털 한 장. bend = 끝까지 가며 휘는 각도, arch = 볼록함, curl = 끝이 뒤로 말림, wig = S자 물결"""
    pts, uvs, cols = [], [], []
    x, z = base; a = math.radians(ang)
    tp = 0
    for i in range(n + 1):
        t = i / n
        if prof is flight_w: t = 1 - (1 - t) ** 1.8      # 둥근 끝을 촘촘하게
        th = a + math.radians(bend) * t + wig * math.sin(t * 2 * math.pi + ph)
        x += math.cos(th) * L * (t - tp); z += math.sin(th) * L * (t - tp); tp = t
        w = max(prof(t), .004) * W / 2
        nx, nz = -math.sin(th), math.cos(th)
        dark = 1 - root_dark * (1 - min(1, t / .45))
        rp, ru, rc = [], [], []
        for j in range(m + 1):
            u = j / m * 2 - 1
            rp.append((x + nx * u * w, y + uy * (arch * (1 - u * u) * prof(t) + curl * t * t), z + nz * u * w))
            ru.append((u0 + (.5 + u * .47) * .5, .01 + t * .98))
            k = dark * (1 - .06 * abs(u))
            rc.append((tint[0] * k, tint[1] * k, tint[2] * k))
        pts.append(rp); uvs.append(ru); cols.append(rc)
    M.grid(pts, uvs, cols)


def tube(M, path, radii, u0, u1, tint=(1, 1, 1), seg=8, flat=1.0):
    """점들을 따라가는 매끈한 대롱 (뼈)"""
    P = [Vector((p[0], p[2] if len(p) > 2 else 0, p[1])) for p in path]
    pts, uvs, cols = [], [], []
    for i, p in enumerate(P):
        d = (P[min(i + 1, len(P) - 1)] - P[max(i - 1, 0)]).normalized()
        e1 = d.cross(Vector((0, 1, 0))).normalized(); e2 = Vector((0, 1, 0))
        ring, ru, rc = [], [], []
        for j in range(seg + 1):
            a = 2 * math.pi * j / seg
            ring.append(p + e1 * math.cos(a) * radii[i] + e2 * math.sin(a) * radii[i] * flat)
            ru.append((u0 + (u1 - u0) * abs(j / seg * 2 - 1), .02 + .96 * i / (len(P) - 1))); rc.append(tint)
        pts.append(ring); uvs.append(ru); cols.append(rc)
    M.grid(pts, uvs, cols)


def bez(ps, n):
    """캣멀롬으로 점들을 부드럽게 잇기"""
    ps = [np.array(p, float) for p in ps]; ext = [2 * ps[0] - ps[1]] + ps + [2 * ps[-1] - ps[-2]]
    out = []
    for k in range(n):
        s = k / (n - 1) * (len(ps) - 1); i = min(int(s), len(ps) - 2); t = s - i
        a, b, c, d = ext[i:i + 4]
        out.append(.5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t ** 3))
    return out


ARM = bez([(0, 0), (.14, .20), (.36, .40), (.56, .44), (.70, .40)], 60)
def arm(t): return ARM[int(round(max(0, min(1, t)) * 59))]
def mix(a, b, t): return a + (b - a) * t


def build_angel():
    M = Mesh()
    # 날개깃: 안쪽(짧고 아래로) → 바깥(길고 옆으로)
    N = 19
    for k in range(N):
        t = k / (N - 1)
        ang = mix(-97, -62, t / .5) if t < .5 else mix(-62, 16, ((t - .5) / .5) ** 1.15)
        L = mix(.40, .56, t / .5) if t < .5 else mix(.56, .84, (t - .5) / .5) * (1 if t < .97 else .92)
        feather(M, arm(.04 + .96 * t), ang, L, .155, y=.004 + .0032 * k, bend=mix(10, -12, t), arch=.018, curl=.03, u0=0)
    # 덮깃 세 겹 (앞뒤 양면)
    for sg in (1, -1):
        for row, (n, f, w, yy) in enumerate([(17, .54, .135, .034), (17, .33, .115, .046), (18, .18, .095, .056)]):
            for k in range(n):
                t = (k + .5 * (row % 2)) / (n - 1)
                if t > 1: continue
                ang = mix(-95, -62, t / .5) if t < .5 else mix(-62, 8, ((t - .5) / .5) ** 1.15)
                L = (mix(.40, .56, t / .5) if t < .5 else mix(.56, .68, (t - .5) / .5)) * f
                feather(M, arm(.03 + .95 * t), ang, L, w, y=sg * yy + (.03 if sg > 0 else 0) * 1 + .0016 * k * sg, bend=-6, arch=.016, curl=.006, u0=.5, uy=sg, n=5, m=2,
                        root_dark=.10, tint=(1, 1, 1))
    tube(M, [(*arm(t), .02) for t in np.linspace(0, 1, 14)], [mix(.062, .03, t) * (1 if t < .95 else .5) for t in np.linspace(0, 1, 14)], .62, .88, flat=.95)
    return M


def build_fire():
    M = Mesh()
    N = 15
    for k in range(N):
        t = k / (N - 1)
        ang = mix(-100, -60, t / .5) if t < .5 else mix(-60, 30, ((t - .5) / .5) ** 1.1)
        L = mix(.42, .66, t / .5) if t < .5 else mix(.66, .86, (t - .5) / .5)
        L *= 1 + .10 * (1 if k % 2 else -1) * .8
        feather(M, arm(.03 + .97 * t), ang, L, .20, y=.003 * k, bend=mix(16, 22, t), arch=.03, curl=.05, prof=flame_w, u0=0, wig=.20, ph=k * 1.1 + 2.6, n=10, root_dark=0)
    for sg in (1, -1):
        for row, (n, f, w, yy) in enumerate([(15, .62, .15, .03), (16, .40, .125, .045), (17, .24, .10, .058)]):
            for k in range(n):
                t = (k + .5 * (row % 2)) / (n - 1)
                if t > 1: continue
                ang = mix(-98, -58, t / .5) if t < .5 else mix(-58, 26, ((t - .5) / .5) ** 1.1)
                L = (mix(.42, .66, t / .5) if t < .5 else mix(.66, .80, (t - .5) / .5)) * f
                feather(M, arm(.02 + .96 * t), ang, L, w, y=sg * yy + (.02 if sg > 0 else 0) + .0016 * k * sg, bend=14, arch=.02, curl=.012, prof=flame_w, u0=.5,
                        wig=.22, ph=k * 1.7 + row, uy=sg, n=6, m=2, root_dark=0)
    # 윗선에서 위로 날리는 작은 불꽃
    for k in range(9):
        t = .18 + .8 * k / 8
        feather(M, arm(t), mix(78, 48, t), .15 + .05 * (k % 3), .085, y=.02 + .004 * (k % 2), bend=38, arch=.02, prof=flame_w, u0=.5, wig=.3, ph=k * 2, n=6, m=2, root_dark=0)
    tube(M, [(*arm(t), .015) for t in np.linspace(0, 1, 14)], [mix(.055, .02, t) for t in np.linspace(0, 1, 14)], .62, .88)
    return M


def build_devil():
    M = Mesh()
    sh, el, wr = (0, 0), (.22, .34), (.50, .52)
    armp = bez([sh, (.08, .20), el, (.36, .47), wr], 24)
    fingers = [bez([wr, (.74, .60), (.98, .50), (1.14, .26)], 20), bez([wr, (.70, .40), (.84, .12), (.88, -.18)], 20),
               bez([wr, (.54, .26), (.58, -.06), (.54, -.36)], 20), bez([sh, (.08, -.10), (.13, -.24), (.14, -.40)], 20)]
    bow = lambda t: .05 * math.sin(math.pi * t)
    # 막: 이웃한 손가락 사이. 끝선은 안으로 파인 물결, 가운데는 뒤로 부풂
    def patch(A, B, u0, u1, scal):
        n, m = len(A), 8
        pts, uvs, cols = [], [], []
        for i in range(n):
            t = i / (n - 1); rp, ru, rc = [], [], []
            for j in range(m + 1):
                s = j / m
                tt = t * (1 - scal * math.sin(math.pi * s) ** .85)          # 끝선 파임
                fi = tt * (n - 1); a = int(min(fi, n - 2)); fr = fi - a
                pa = A[a] * (1 - fr) + A[a + 1] * fr; pb = B[a] * (1 - fr) + B[a + 1] * fr
                p = pa * (1 - s) + pb * s
                y = bow(tt) + .075 * math.sin(math.pi * s) * math.sin(math.pi * min(1, tt * .75 + .1))
                rp.append((p[0], y, p[1])); ru.append(((u0 + (u1 - u0) * s) * .75, .02 + .96 * t))
                k = 1 - .28 * (abs(s * 2 - 1) ** 3)
                rc.append((k, k, k))
            pts.append(rp); uvs.append(ru); cols.append(rc)
        M.grid(pts, uvs, cols)
    for a, b, sc, uu in [(0, 1, .24, (0, .33)), (1, 2, .26, (.33, .62))]:
        patch(fingers[a], fingers[b], *uu, sc)
    # 셋째 손가락 ~ 몸 쪽 (팔뼈 아래): 위쪽 선 = 팔, 아래로 늘어짐
    m = 10; n = 20; pts, uvs, cols = [], [], []
    for i in range(n):
        t = i / (n - 1); rp, ru, rc = [], [], []
        for j in range(m + 1):
            s = j / m
            top = armp[int(round((1 - s) * 23))]                       # s=0 손목, s=1 어깨
            f3, f4 = fingers[2][19], fingers[3][19]
            bot = np.array(f3) * (1 - s) + np.array(f4) * s + np.array([0, .16 * math.sin(math.pi * s) ** .85])
            if s == 0: p = fingers[2][int(round(t * 19))]
            elif s == 1: p = fingers[3][int(round(t * 19))]
            else:
                p = top * (1 - t) + bot * t
                side = (fingers[2][int(round(t * 19))] - (np.array(fingers[2][0]) * (1 - t) + np.array(f3) * t)) * (1 - s)   # 손가락 휨을 따라감
                p = p + side
            rp.append((p[0], bow(t) * (1 - s) + .06 * math.sin(math.pi * s) * math.sin(math.pi * min(1, t * .8 + .05)), p[1]))
            ru.append(((.62 + .38 * s) * .75, .02 + .96 * t)); k = 1 - .28 * (abs(s * 2 - 1) ** 3); rc.append((k, k, k))
        pts.append(rp); uvs.append(ru); cols.append(rc)
    M.grid(pts, uvs, cols)
    L = np.linspace(0, 1, 24)
    tube(M, [(p[0], p[1], 0) for p in armp], [mix(.058, .042, t) + .012 * math.exp(-((t - .5) / .1) ** 2) for t in L], .77, .98)
    L = np.linspace(0, 1, 20)
    for k in range(3):
        tube(M, [(p[0], p[1], bow(t)) for p, t in zip(fingers[k], L)], [mix(.036, .008, t) + .008 * math.exp(-((t - .4) / .05) ** 2) for t in L], .77, .98)
    cl = bez([wr, (.52, .62), (.58, .70), (.67, .71)], 14)
    tube(M, [(p[0], p[1], 0) for p in cl], [mix(.042, .002, t ** .8) for t in np.linspace(0, 1, 14)], .77, .98, tint=(1.0, .9, .85))
    return M


def build_butterfly():
    M = Mesh()
    def wing(outline, root, v0, v1, yoff):
        """뿌리에서 부챗살로 퍼지는 면. u = 뿌리→가장자리, v = 부챗살"""
        ed = [e * .88 for e in bez(outline, 45)]; n = 9
        pts, uvs, cols = [], [], []
        for i in range(n + 1):
            t = (i / n)
            rp, ru, rc = [], [], []
            for j, e in enumerate(ed):
                s = j / (len(ed) - 1)
                p = np.array(root) * (1 - t) + e * t
                y = yoff + .07 * t * t - .02 * t * math.cos(s * 14 * math.pi) * .25     # 살짝 휘고 맥 따라 물결
                rp.append((p[0], y, p[1])); ru.append((.02 + .96 * t, v0 + (v1 - v0) * (.01 + .98 * s))); rc.append((1, 1, 1))
            pts.append(rp); uvs.append(ru); cols.append(rc)
        M.grid(pts, uvs, cols)
    wing([(.02, .06), (.20, .52), (.52, .80), (.86, .84), (1.00, .70), (.94, .46), (.88, .28), (.72, .10), (.42, -.02), (.10, -.03)], (0, .0), 0, .5, 0)
    wing([(.06, .03), (.40, .00), (.66, -.10), (.76, -.30), (.66, -.50), (.50, -.60), (.44, -.82), (.34, -.62), (.16, -.44), (.0, -.05)], (0, -.01), .5, 1, .02)
    tube(M, [(0, .10), (.012, .05), (.015, 0), (.01, -.06), (0, -.12)], [.004, .03, .038, .03, .004], .86, .99, tint=(.5, .35, .7))
    return M


JOBS = {"angel": build_angel, "fire": build_fire, "devil": build_devil, "butterfly": build_butterfly}
for name, fn in JOBS.items():
    bpy.ops.wm.read_factory_settings(use_empty=True)
    M = fn(); o = M.build(name)
    M.export(o, os.path.join(OUT, "wing", name + ".bin"))
    # 미리보기
    mat = bpy.data.materials.new("m"); mat.use_nodes = True; nt = mat.node_tree
    img = nt.nodes.new("ShaderNodeTexImage"); img.image = bpy.data.images.load(os.path.join(OUT, "textures", "wing", name + ".png")); img.interpolation = "Closest"
    bs = nt.nodes["Principled BSDF"]; nt.links.new(img.outputs[0], bs.inputs["Base Color"]); bs.inputs["Roughness"].default_value = .8
    if name == "fire": nt.links.new(img.outputs[0], bs.inputs["Emission Color"]); bs.inputs["Emission Strength"].default_value = .7
    o.data.materials.append(mat)
    o2 = o.copy(); o2.scale = (-1, 1, 1); bpy.context.collection.objects.link(o2)
    o.rotation_euler = (0, 0, .35); o2.rotation_euler = (0, 0, -.35)
    sun = bpy.data.objects.new("s", bpy.data.lights.new("s", "SUN")); sun.data.energy = 3; sun.rotation_euler = (math.radians(50), .4, .3 + math.pi); bpy.context.collection.objects.link(sun)
    w = bpy.data.worlds.new("w"); w.use_nodes = True; w.node_tree.nodes["Background"].inputs[0].default_value = (.55, .62, .75, 1); bpy.context.scene.world = w
    cam = bpy.data.objects.new("c", bpy.data.cameras.new("c")); cam.location = (.5, 4.2, .5); cam.rotation_euler = (math.radians(86), 0, math.pi - .12); bpy.context.collection.objects.link(cam); cam.data.lens = 50
    sc = bpy.context.scene; sc.camera = cam; sc.render.engine = "CYCLES"; sc.cycles.samples = 24; sc.render.resolution_x, sc.render.resolution_y = 900, 620
    sc.view_settings.view_transform = "Standard"; sc.render.filepath = os.path.join(PREV, "wing_" + name + ".png"); bpy.ops.render.render(write_still=True)
    o.rotation_euler = o2.rotation_euler = (0, 0, 0)
    cam.data.type = "ORTHO"; cam.data.ortho_scale = {"angel": 2.9, "fire": 2.9, "devil": 2.5, "butterfly": 2.0}[name]
    zs = [v[2] for v in M.v]; cam.location = (0, 4, (max(zs) + min(zs)) / 2); cam.rotation_euler = (math.pi / 2, 0, math.pi)
    sun.data.energy = 2.2; sc.render.film_transparent = True; sc.render.image_settings.color_mode = "RGBA"
    sc.render.resolution_x = sc.render.resolution_y = 256; sc.cycles.samples = 48
    sc.render.filepath = os.path.join(PREV, "icon_" + name + ".png"); bpy.ops.render.render(write_still=True)
