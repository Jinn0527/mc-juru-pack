"""3D 미니 보드판 부품 (블렌더 → 복셀 상자). blender -b --python blender_miniboard.py -- <출력폴더>
- frame : 나무 테두리 + 금 모서리 장식 + 가운데 작은 주사위 (보드판은 블렌더 x,y 0~16, 판 윗면 z 1.2)
- pawn  : 말 하나 (블렌더 x,y 8,8 에 세움, 바닥 z 0) → make_miniboard.py 가 칸마다 옮겨 씀
- marker: 현재 턴 표시 (아래를 가리키는 금빛 뿔 + 구슬, x,y 8,8)
도우미는 blender_cos3.py (→ cos2 → cos → ../drunk/blender_drunk.py) 것을 그대로 씀."""
import os, sys, math
HERE = os.path.dirname(os.path.abspath(__file__))
_argv6 = sys.argv[:]
_n = sys.argv.index("--")
sys.argv = sys.argv[:_n + 2] + ["-none-"]
exec(open(os.path.join(HERE, "blender_cos3.py"), encoding="utf-8").read())
sys.argv = _argv6


def build_frame():
    reset()
    wood, wood2, gold, dice, pip = M("mwood", (.45, .27, .12, 1), .7), M("mwood2", (.32, .18, .08, 1), .7), \
        M("gold", (1, .78, .15, 1), .25), M("mdice", (.97, .97, .95, 1), .4), M("mpip", (.85, .1, .15, 1), .4)
    r = cube("w_rim", (-0.8, -0.8, 0.0), (16.8, 16.8, 1.9), wood, bevel=0.35)
    cut(r, cube("cut", (0.0, 0.0, 1.0), (16.0, 16.0, 3.0), wood))
    cube("v_foot", (-0.4, -0.4, -0.6), (16.4, 16.4, 0.0), wood2, bevel=0.2)
    for (x, y) in ((-0.4, -0.4), (16.4, -0.4), (-0.4, 16.4), (16.4, 16.4)):
        sphere("g_k%d%d" % (x, y), 0.65, (x, y, 2.0), gold)
    d = cube("d_dice", (3.6, 3.6, 1.2), (5.2, 5.2, 2.8), dice, bevel=0.3)   # 안쪽 왼쪽 위 (가운데 마을 그림 안 가리게)
    rot(d, "Z", 20, (4.4, 4.4, 2.0))
    for (dx, dy) in ((0, 0), (-0.45, -0.45), (0.45, 0.45)):   # 윗면 눈 3개
        p = sphere("p_%s%s" % (dx, dy), 0.17, (4.4 + dx, 4.4 + dy, 2.82), pip, scale=(1, 1, 0.5))
        rot(p, "Z", 20, (4.4, 4.4, 2.0))
    return {"mpip": ["p_"], "mdice": ["d_"], "gold": ["g_"], "mwood2": ["v_"], "mwood": ["w_"]}, ["mpip", "mdice", "gold", "mwood2", "mwood"]


def build_pawn():
    reset()
    m = M("pawn", (1, 1, 1, 1), .4)
    cylinder("a_base", 0.42, 0.0, 0.18, m, seg=24, r_top=0.36)
    cylinder("a_body", 0.3, 0.18, 0.95, m, seg=24, r_top=0.13)
    sphere("a_head", 0.27, (8, 8, 1.12), m)
    return {"pawn": ["a_"]}, ["pawn"]


def build_marker():
    reset()
    g = M("gold", (1, .78, .15, 1), .25)
    cone("a_tip", 0.01, 0.45, 0.0, 0.8, g, seg=16)
    sphere("a_ball", 0.3, (8, 8, 1.05), g)
    return {"gold": ["a_"]}, ["gold"]


run("frame", build_frame, 0.2, (-1.0, -1.0, -0.8), (17.0, 17.0, 3.0), (8, 8, 1), 40, 35, 35)
run("pawn", build_pawn, 0.08, (7.5, 7.5, 0.0), (8.5, 8.5, 1.44), (8, 8, 0.7), 5, 15, 35)
run("marker", build_marker, 0.1, (7.5, 7.5, 0.0), (8.5, 8.5, 1.4), (8, 8, 0.7), 5, 15, 35)
print("miniboard done")
