"""마크 모델 JSON(상자들)을 블렌더로 불러와 텍스처 입혀 렌더 → 게임에서 어떻게 보일지 미리보기.
blender -b --python blender_preview.py -- <model.json> <out.png> <texdir> [head]"""
import bpy, json, math, os, sys
from mathutils import Vector

a = sys.argv[sys.argv.index("--") + 1:]
MODEL, OUT, TEXDIR = a[0], a[1], a[2]
HEAD = len(a) > 3
bpy.ops.wm.read_factory_settings(use_empty=True)
d = json.load(open(MODEL))
mats = {}


def mat(key):
    if key in mats: return mats[key]
    tex = d["textures"][key].split("/")[-1]
    m = bpy.data.materials.new(key); m.use_nodes = True
    nt = m.node_tree; b = nt.nodes["Principled BSDF"]
    img = nt.nodes.new("ShaderNodeTexImage")
    img.image = bpy.data.images.load(os.path.join(TEXDIR, tex + ".png"))
    img.interpolation = "Closest"
    nt.links.new(img.outputs["Color"], b.inputs["Base Color"])
    nt.links.new(img.outputs["Alpha"], b.inputs["Alpha"])
    b.inputs["Roughness"].default_value = 0.6
    mats[key] = m
    return m


import bmesh
bm = bmesh.new()
uvl = bm.loops.layers.uv.new()
keys = []
for e in d["elements"]:
    f, t = e["from"], e["to"]
    # 마크(x, y위, z) → 블렌더(x, z, y위)
    X = (f[0], t[0]); Y = (f[2], t[2]); Z = (f[1], t[1])
    rot = e.get("rotation")
    if rot:
        from mathutils import Matrix
        o_ = rot["origin"]; O = Vector((o_[0], o_[2], o_[1]))
        R = Matrix.Rotation(-math.radians(rot["angle"]), 3, {"x": "X", "y": "Z", "z": "Y"}[rot["axis"]])
        V = lambda x, y, z: bm.verts.new(O + R @ (Vector((X[x], Y[y], Z[z])) - O))
    else:
        V = lambda x, y, z: bm.verts.new((X[x], Y[y], Z[z]))
    faces = {
        "north": [(1, 0, 0), (0, 0, 0), (0, 0, 1), (1, 0, 1)],
        "south": [(0, 1, 0), (1, 1, 0), (1, 1, 1), (0, 1, 1)],
        "west": [(0, 0, 0), (0, 1, 0), (0, 1, 1), (0, 0, 1)],
        "east": [(1, 1, 0), (1, 0, 0), (1, 0, 1), (1, 1, 1)],
        "up": [(0, 0, 1), (0, 1, 1), (1, 1, 1), (1, 0, 1)],
        "down": [(0, 1, 0), (0, 0, 0), (1, 0, 0), (1, 1, 0)],
    }
    for name, corners in faces.items():
        if name not in e["faces"]: continue
        fc = e["faces"][name]
        key = fc["texture"][1:]
        if key not in keys: keys.append(key)
        vs = [V(*c) for c in corners]
        face = bm.faces.new(vs)
        face.material_index = keys.index(key)
        u0, v0, u1, v1 = [x / 16 for x in fc["uv"]]
        for lp, (uu, vv) in zip(face.loops, [(u0, 1 - v1), (u1, 1 - v1), (u1, 1 - v0), (u0, 1 - v0)]):
            lp[uvl].uv = (uu, vv)
me = bpy.data.meshes.new("m"); bm.to_mesh(me)
o = bpy.data.objects.new("m", me); bpy.context.collection.objects.link(o)
for k in keys: me.materials.append(mat(k))

if HEAD:  # 머리(스킨색) 상자 1.6~14.4
    bpy.ops.mesh.primitive_cube_add(size=12.8, location=(8, 8, 8))
    h = bpy.context.object
    hm = bpy.data.materials.new("skin"); hm.use_nodes = True
    hm.node_tree.nodes["Principled BSDF"].inputs["Base Color"].default_value = (0.78, 0.55, 0.4, 1)
    h.data.materials.append(hm)

scn = bpy.context.scene
scn.render.engine = "CYCLES"; scn.cycles.samples = 48
scn.render.resolution_x = scn.render.resolution_y = 640
w = bpy.data.worlds.new("w"); scn.world = w; w.use_nodes = True
w.node_tree.nodes["Background"].inputs[0].default_value = (0.4, 0.42, 0.5, 1)
cam = bpy.data.objects.new("cam", bpy.data.cameras.new("cam")); bpy.context.collection.objects.link(cam)
t = Vector((9, 8, 12)) if HEAD else Vector((8, 8, 8))
az, el, dist = (math.radians(-60), math.radians(15), 62) if HEAD else (math.radians(-55), math.radians(18), 36)
cam.location = t + Vector((math.cos(az) * math.cos(el), math.sin(az) * math.cos(el), math.sin(el))) * dist
cam.rotation_euler = (t - cam.location).to_track_quat("-Z", "Y").to_euler()
scn.camera = cam
sun = bpy.data.objects.new("sun", bpy.data.lights.new("sun", "SUN")); sun.data.energy = 4
sun.rotation_euler = (math.radians(40), math.radians(10), math.radians(-60)); bpy.context.collection.objects.link(sun)
scn.render.filepath = OUT
bpy.ops.render.render(write_still=True)
