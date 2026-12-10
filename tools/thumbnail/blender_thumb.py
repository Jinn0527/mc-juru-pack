"""유튜브 썸네일 오버레이 (배경은 투명 = 게임 장면 넣을 자리).
blender -b -P blender_thumb.py -- <assets/jurumarble> <출력.png> [샘플수] [가로]
팩의 아이템 모델(json)을 그대로 블렌더로 불러와 (마크 픽셀 텍스처, 가장 가까운 픽셀) 3D 로고 '주루마블'과 함께 렌더.
"""
import bpy, json, math, os, sys
from mathutils import Vector

argv = sys.argv[sys.argv.index("--") + 1:]
ROOT, OUT = argv[0], argv[1]
SAMPLES = int(argv[2]) if len(argv) > 2 else 96
W = int(argv[3]) if len(argv) > 3 else 1920
FONT = "/usr/share/fonts/truetype/nanum/NanumSquareRoundB.ttf"

bpy.ops.wm.read_factory_settings(use_empty=True)
sc = bpy.context.scene
sc.render.engine = "CYCLES"
sc.cycles.samples = SAMPLES
sc.cycles.use_denoising = False
sc.render.film_transparent = True
sc.render.resolution_x, sc.render.resolution_y = W, W * 9 // 16
sc.view_settings.view_transform = "Standard"
sc.view_settings.look = "Medium High Contrast" if "Medium High Contrast" in [i.identifier for i in bpy.types.ColorManagedViewSettings.bl_rna.properties["look"].enum_items] else "None"

world = bpy.data.worlds.new("w"); sc.world = world
world.use_nodes = True
world.node_tree.nodes["Background"].inputs[0].default_value = (0.35, 0.3, 0.45, 1)
world.node_tree.nodes["Background"].inputs[1].default_value = 0.35

_mats = {}


def tex_path(ref):
    ns, p = ref.split(":") if ":" in ref else ("minecraft", ref)
    return os.path.join(ROOT, "textures", p + ".png")


def mat_for(ref):
    if ref in _mats: return _mats[ref]
    img = bpy.data.images.load(tex_path(ref))
    w, h = img.size
    m = bpy.data.materials.new(ref)
    m.use_nodes = True
    nt = m.node_tree
    bsdf = nt.nodes["Principled BSDF"]
    t = nt.nodes.new("ShaderNodeTexImage"); t.image = img; t.interpolation = "Closest"
    frames = max(1, h // w)   # 애니메이션 텍스처면 첫 칸만
    if frames > 1:
        mp = nt.nodes.new("ShaderNodeMapping"); tc = nt.nodes.new("ShaderNodeTexCoord")
        mp.inputs["Scale"].default_value[1] = 1 / frames
        mp.inputs["Location"].default_value[1] = 1 - 1 / frames
        nt.links.new(tc.outputs["UV"], mp.inputs["Vector"]); nt.links.new(mp.outputs["Vector"], t.inputs["Vector"])
    nt.links.new(t.outputs["Color"], bsdf.inputs["Base Color"])
    nt.links.new(t.outputs["Alpha"], bsdf.inputs["Alpha"])
    bsdf.inputs["Roughness"].default_value = 0.45
    if any(k in ref for k in ("gold", "cgold", "crim", "cstud", "ckey")):
        bsdf.inputs["Metallic"].default_value = 0.85; bsdf.inputs["Roughness"].default_value = 0.3
    if "glass" in ref:
        bsdf.inputs["Roughness"].default_value = 0.08
    if "gem" in ref:
        bsdf.inputs["Roughness"].default_value = 0.1
    _mats[ref] = m
    return m


# 마크 면 꼭짓점 순서: 왼위, 오위, 오아래, 왼아래 (밖에서 볼 때) ↔ uv (u0,v0) (u1,v0) (u1,v1) (u0,v1)
def corners(f, a, b):
    x0, y0, z0 = a; x1, y1, z1 = b
    return {
        "north": [(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)],
        "south": [(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)],
        "east": [(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)],
        "west": [(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)],
        "up": [(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)],
        "down": [(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)],
    }[f]


def auto_uv(f, a, b):
    x0, y0, z0 = a; x1, y1, z1 = b
    if f in ("up", "down"): return [x0, z0, x1, z1]
    if f in ("north", "south"): return [x0, 16 - y1, x1, 16 - y0]
    return [z0, 16 - y1, z1, 16 - y0]


def load_model(path):
    m = json.load(open(os.path.join(ROOT, "models", path + ".json")))
    return m


def import_model(ref, name):
    """jurumarble:item/xxx → 블렌더 오브젝트 (1블록 = 1, 가운데 = 원점, 마크 y↑ → 블렌더 z↑, 마크 남쪽(+z) → 블렌더 -y)"""
    path = ref.split(":")[1]
    m = load_model(path)
    texs = dict(m.get("textures", {}))
    def resolve(k):
        k = k.lstrip("#")
        seen = 0
        while k in texs and texs[k].startswith("#") and seen < 8: k = texs[k][1:]; seen += 1
        return texs.get(k, k)
    verts, faces, uvs, mats = [], [], [], []
    mat_index = {}
    for e in m["elements"]:
        a, b = e["from"], e["to"]
        for f, fd in e["faces"].items():
            ref_t = resolve(fd["texture"])
            if ref_t not in mat_index: mat_index[ref_t] = len(mat_index)
            uv = fd.get("uv") or auto_uv(f, a, b)
            u0, v0, u1, v1 = [c / 16 for c in uv]
            cs = corners(f, a, b)
            base = len(verts)
            for (x, y, z) in cs:
                verts.append(((x - 8) / 16, -(z - 8) / 16, y / 16))
            faces.append((base, base + 3, base + 2, base + 1))   # 블렌더 법선 바깥쪽 (좌표계 뒤집혀서 역순)
            uvq = [(u0, 1 - v0), (u1, 1 - v0), (u1, 1 - v1), (u0, 1 - v1)]
            uvs.append([uvq[0], uvq[3], uvq[2], uvq[1]])
            mats.append(mat_index[ref_t])
    me = bpy.data.meshes.new(name)
    me.from_pydata(verts, [], faces)
    uvl = me.uv_layers.new()
    for pi, poly in enumerate(me.polygons):
        for li, loop in enumerate(poly.loop_indices):
            uvl.data[loop].uv = uvs[pi][li]
        poly.material_index = mats[pi]
    for ref_t in sorted(mat_index, key=mat_index.get):
        me.materials.append(mat_for(ref_t))
    ob = bpy.data.objects.new(name, me)
    bpy.context.collection.objects.link(ob)
    return ob


def place(ob, loc, rot_deg, scale):
    ob.location = loc
    ob.rotation_euler = [math.radians(r) for r in rot_deg]
    ob.scale = (scale, scale, scale)


# ---------------------------------------------------------------- 로고
def logo(text, loc, size, rot):
    def mk(name, offset, extrude, bevel, mat, dy):
        cu = bpy.data.curves.new(name, "FONT")
        cu.body = text
        cu.font = bpy.data.fonts.load(FONT)
        cu.align_x = "CENTER"; cu.align_y = "CENTER"
        cu.size = size
        cu.offset = offset
        cu.extrude = extrude
        cu.bevel_depth = bevel
        cu.bevel_resolution = 3
        cu.space_character = 0.92
        ob = bpy.data.objects.new(name, cu)
        bpy.context.collection.objects.link(ob)
        ob.data.materials.append(mat)
        ob.location = (loc[0], loc[1] + dy, loc[2])
        ob.rotation_euler = [math.radians(r) for r in rot]
        return ob
    gold = bpy.data.materials.new("logo_gold"); gold.use_nodes = True
    g = gold.node_tree.nodes["Principled BSDF"]
    g.inputs["Base Color"].default_value = (1.0, 0.62, 0.06, 1)
    g.inputs["Metallic"].default_value = 1.0
    g.inputs["Roughness"].default_value = 0.28
    red = bpy.data.materials.new("logo_red"); red.use_nodes = True
    r = red.node_tree.nodes["Principled BSDF"]
    r.inputs["Base Color"].default_value = (0.32, 0.015, 0.02, 1)
    r.inputs["Roughness"].default_value = 0.5
    white = bpy.data.materials.new("logo_white"); white.use_nodes = True
    wn = white.node_tree.nodes["Principled BSDF"]
    wn.inputs["Base Color"].default_value = (1, 1, 1, 1)
    front = mk("logo_front", 0.0, 0.10 * size, 0.025 * size, gold, 0)
    mid = mk("logo_mid", 0.045 * size, 0.10 * size, 0.01 * size, white, 0.06 * size)
    back = mk("logo_back", 0.12 * size, 0.18 * size, 0.0, red, 0.18 * size)
    return front, mid, back


# ---------------------------------------------------------------- 장면 (카메라는 -y 쪽에서 +y 를 봄)
cam_data = bpy.data.cameras.new("cam"); cam_data.lens = 50
cam = bpy.data.objects.new("cam", cam_data); bpy.context.collection.objects.link(cam)
cam.location = (0, -14, 0); cam.rotation_euler = (math.radians(90), 0, 0)
sc.camera = cam
# 화면 가로 폭 ≈ 36/50*14 = 10 (x: -5~5), 세로 ≈ 5.6 (z: -2.8~2.8)

logo("주루마블", (-1.85, 0, 1.45), 1.55, (90 + 4, -4, 4))

board = import_model("jurumarble:item/mini_board/base", "board")
place(board, (2.6, 1.5, -1.2), (24, 0, -28), 4.0)
card = import_model("jurumarble:item/golden_key", "card")
place(card, (0.9, -1.2, -1.15), (8, -16, 14), 2.2)
mug = import_model("jurumarble:item/beer_mug", "mug")
place(mug, (3.75, -1.0, -1.45), (6, 0, 24), 1.9)
soju = import_model("jurumarble:item/cos_soju_glass", "soju")
place(soju, (-0.45, -1.6, -1.85), (4, 0, -12), 1.35)
dice = import_model("jurumarble:item/dice", "dice")
place(dice, (2.55, -2.0, 1.25), (28, 18, 35), 0.55)
dice2 = import_model("jurumarble:item/dice", "dice2")
place(dice2, (3.75, -2.6, 1.95), (-20, 40, 10), 0.42)

# 조명
def light(kind, loc, energy, size=1.0, color=(1, 1, 1), rot=None, target=None):
    ld = bpy.data.lights.new(kind + str(len(bpy.data.lights)), kind)
    ld.energy = energy; ld.color = color
    if kind == "AREA": ld.size = size
    ob = bpy.data.objects.new(ld.name, ld); bpy.context.collection.objects.link(ob)
    ob.location = loc
    if target:
        d = Vector(target) - Vector(loc)
        ob.rotation_euler = d.to_track_quat("-Z", "Y").to_euler()
    elif rot: ob.rotation_euler = [math.radians(r) for r in rot]
    return ob

light("SUN", (0, 0, 10), 3.2, rot=(50, 15, -30), color=(1, 0.96, 0.88))
light("AREA", (-6, -8, 5), 900, size=6, color=(1, 0.9, 0.8), target=(-2, 0, 1))
light("AREA", (7, -6, -1), 600, size=5, color=(0.7, 0.8, 1), target=(3, 0, -1))
light("AREA", (0, 6, 4), 700, size=8, color=(1, 0.7, 0.4), target=(0, 0, 0))   # 뒤에서 테두리 빛

sc.render.filepath = OUT
sc.render.image_settings.file_format = "PNG"
sc.render.image_settings.color_mode = "RGBA"
bpy.ops.render.render(write_still=True)
print("THUMB OK", OUT)
