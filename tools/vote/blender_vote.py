"""미니게임 투표 카드 3D (블렌더 → 복셀 상자). blender -b --python blender_vote.py -- <출력폴더>
카드: 블렌더 x 0~16, z -3~19 (마크 x, y), 두께 블렌더 y 7.35~8.65 (마크 z). 앞뒤 같은 모양.
- vbody  : 몸통 (흰 무늬 → 서버가 색을 입힘: 보라/청록/주황, 룰렛 때 금색/어둡게)
- vgold  : 바깥 금테 + 모서리 장식 + 위쪽 왕관 고리
- vrim   : 썸네일 창 / 이름판 테두리 (어두운 금)
- vplate : 이름판 (진한 남색, 위에 서버 글씨)
- vgem   : 보석 (위 가운데 빨강, 모서리 하늘)
썸네일 그림은 복셀이 아니라 make_vote_card.py 가 창 안에 판 하나로 붙임 (x 1.7~14.3, y 8.7~16.9).
"""
import os, sys, math
COS = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../cosmetics")
__file__ = os.path.join(COS, "blender_cos3.py")   # 도우미 사슬(cos3 → cos2 → cos → drunk)이 __file__ 기준으로 서로를 읽음
_argv9 = sys.argv[:]
_m = sys.argv.index("--")
sys.argv = sys.argv[:_m + 2] + ["-none-"]
exec(open(os.path.join(COS, "blender_cos3.py"), encoding="utf-8").read())
sys.argv = _argv9


def build_vote():
    reset()
    body, gold, rim, plate = M("vbody", (.8, .8, .8, 1), .5), M("vgold", (1, .78, .2, 1), .25), \
        M("vrim", (.7, .48, .1, 1), .35), M("vplate", (.06, .05, .14, 1), .6)
    gem, gem2 = M("vgem", (.85, .05, .15, 1), .1), M("vgem2", (.3, .75, 1, 1), .1)
    # 몸통
    cube("b_body", (0.4, 7.55, -2.6), (15.6, 8.45, 18.6), body, bevel=0.5)
    # 바깥 금테 (양면으로 도드라짐)
    g = cube("g_rim", (0.0, 7.35, -3.0), (16.0, 8.65, 19.0), gold, bevel=0.45)
    cut(g, cube("cut", (0.85, 6.0, -2.15), (15.15, 10.0, 18.15), gold))
    # 썸네일 창 테두리
    w = cube("r_win", (1.1, 7.42, 8.25), (14.9, 8.58, 17.35), rim, bevel=0.2)
    cut(w, cube("cut2", (1.7, 6.0, 8.7), (14.3, 10.0, 16.9), rim))
    # 이름판 + 테두리
    cube("p_plate", (1.5, 7.48, -1.45), (14.5, 8.52, 6.95), plate, bevel=0.15)
    pr = cube("r_plate", (1.15, 7.44, -1.8), (14.85, 8.56, 7.3), rim, bevel=0.15)
    cut(pr, cube("cut3", (1.5, 6.0, -1.45), (14.5, 10.0, 6.95), rim))
    # 이름판과 창 사이 금줄 장식 (가운데 마름모)
    cube("g_bar", (3.0, 7.45, 7.62), (13.0, 8.55, 7.92), gold)
    bpy.ops.mesh.primitive_cube_add(size=1.0, location=(8, 8, 7.77), rotation=(0, math.radians(45), 0))
    d = bpy.context.object; d.name = "e_dia"; d.scale = (0.75, 1.2, 0.75); d.data.materials.append(gem)
    # 모서리 금 구슬 + 하늘 보석
    for (x, z) in ((0.45, -2.55), (15.55, -2.55), (0.45, 18.55), (15.55, 18.55)):
        sphere("g_ball%d%d" % (x, z), 0.95, (x, 8, z), gold, scale=(1, 0.85, 1))
        for y in (7.18, 8.82):
            sphere("f_st%d%d%d" % (x, z, y * 10), 0.42, (x, y, z), gem2, scale=(1, 0.6, 1))
    # 위 가운데 왕관 고리 + 빨간 보석
    bpy.ops.mesh.primitive_torus_add(major_radius=1.45, minor_radius=0.38, location=(8, 8, 19.35), rotation=(math.pi / 2, 0, 0))
    t = bpy.context.object; t.name = "g_crest"; t.data.materials.append(gold)
    sphere("e_gem", 0.95, (8, 8, 19.35), gem, scale=(1, 0.75, 1))
    # 아래 가운데 작은 고리
    bpy.ops.mesh.primitive_torus_add(major_radius=0.9, minor_radius=0.3, location=(8, 8, -3.2), rotation=(math.pi / 2, 0, 0))
    t = bpy.context.object; t.name = "g_tail"; t.data.materials.append(gold)
    return ({"vgem": ["e_"], "vgem2": ["f_"], "vgold": ["g_"], "vrim": ["r_"], "vplate": ["p_"], "vbody": ["b_"]},
            ["vgem", "vgem2", "vgold", "vrim", "vplate", "vbody"])


run("vote_card", build_vote, 0.25, (-0.5, 6.75, -4.5), (16.5, 9.25, 21.0), (8, 8, 8), 46, 10, 80)
print("vote_card done")
