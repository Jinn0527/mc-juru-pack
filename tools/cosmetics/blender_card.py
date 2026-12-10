"""황금열쇠 카드 3D (블렌더 → 복셀 상자). blender -b --python blender_card.py -- <출력폴더>
카드는 블렌더 x 3~13, z 1~15 (마크 x, y), 두께는 블렌더 y (= 마크 z) 가운데 8. 양면에 같은 무늬 (뒤집어도 같아 보이게).
도우미는 blender_cos3.py (→ cos2 → cos → ../drunk/blender_drunk.py) 것을 그대로 씀."""
import os, sys, math
HERE = os.path.dirname(os.path.abspath(__file__))
_argv5 = sys.argv[:]
_m = sys.argv.index("--")
sys.argv = sys.argv[:_m + 2] + ["-none-"]
exec(open(os.path.join(HERE, "blender_cos3.py"), encoding="utf-8").read())
sys.argv = _argv5


def build_card():
    reset()
    gold, rim, key, gem, stud = M("cgold", (1, .78, .2, 1), .3), M("crim", (.75, .5, .1, 1), .3), \
        M("ckey", (.45, .25, .08, 1), .4), M("cgem", (.85, .05, .15, 1), .1), M("cstud", (.3, .55, 1, 1), .1)
    cube("g_card", (3.0, 7.45, 1.0), (13.0, 8.55, 15.0), gold, bevel=0.9)
    # 테두리 (바깥 - 안쪽), 양면으로 조금 도드라짐
    r = cube("r_rim", (3.25, 7.25, 1.25), (12.75, 8.75, 14.75), rim, bevel=0.7)
    cut(r, cube("cut", (4.1, 6.0, 2.1), (11.9, 10.0, 13.9), rim))
    for y0, y1 in ((7.0, 7.5), (8.5, 9.0)):          # 앞뒤 양면
        side = "f" if y0 < 8 else "b"
        # 열쇠: 머리 고리 + 몸통 + 이빨
        bpy.ops.mesh.primitive_torus_add(major_radius=1.55, minor_radius=0.42, location=(8, (y0 + y1) / 2, 10.6), rotation=(math.pi / 2, 0, 0))
        t = bpy.context.object; t.name = "k_bow" + side; t.data.materials.append(key)
        cube("k_shaft" + side, (7.6, y0, 3.4), (8.4, y1, 9.2), key)
        cube("k_t1" + side, (8.4, y0, 3.4), (9.7, y1, 4.2), key)
        cube("k_t2" + side, (8.4, y0, 5.0), (9.3, y1, 5.8), key)
        sphere("e_gem" + side, 0.75, (8, (y0 + y1) / 2, 10.6), gem, scale=(1, 0.6, 1))
        for (x, z) in ((4.6, 2.6), (11.4, 2.6), (4.6, 13.4), (11.4, 13.4)):
            sphere("s_%s%d%d" % (side, x, z), 0.45, (x, (y0 + y1) / 2, z), stud, scale=(1, 0.7, 1))
    return {"cgem": ["e_"], "cstud": ["s_"], "ckey": ["k_"], "crim": ["r_"], "cgold": ["g_"]}, ["cgem", "cstud", "ckey", "crim", "cgold"]


run("card", build_card, 0.25, (2.75, 6.75, 0.75), (13.25, 9.25, 15.25), (8, 8, 8), 30, 10, 70)
print("card done")
