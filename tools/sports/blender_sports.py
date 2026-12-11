"""컬링 스톤 · 골프공 · 퍼터 · 깃발 3D (블렌더 → 복셀 상자). blender -b --python blender_sports.py -- <출력폴더> [이름...]
좌표: 블렌더 x, y = 마크 x, z (0~16 이 한 블록), 블렌더 z = 마크 y (위). 도우미는 ../cosmetics/blender_cos3.py 사슬 그대로.
- stone  : 화강암 몸통 + 가운데 검은 띠, 위에 색 원판 + 손잡이 (shandle = 흰색 → 서버가 사람마다 색을 입힘)
- ball   : 흰 골프공 + 가운데 띠 (gband = 흰색 → 사람마다 색)
- putter : 퍼터 (손에 드는 아이템, 활 대신)
- driver · iron · wedge : 필드 골프 클럽 (드라이버 둥근 검은 머리, 아이언·웨지 은색 날)
- flag   : 깃대 + 빨간 깃발 (컵에 꽂음)
"""
import os, sys, math
COS = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../cosmetics")
__file__ = os.path.join(COS, "blender_cos3.py")   # 도우미 사슬(cos3 → cos2 → cos → drunk)이 __file__ 기준으로 서로를 읽음
_argv7 = sys.argv[:]
_m = sys.argv.index("--")
ONLY7 = sys.argv[_m + 2:]
sys.argv = sys.argv[:_m + 2] + ["-none-"]
exec(open(os.path.join(COS, "blender_cos3.py"), encoding="utf-8").read())
sys.argv = _argv7


def bevel(o, w, seg=4):
    b = o.modifiers.new("bv", "BEVEL"); b.width = w; b.segments = seg; b.limit_method = "NONE"
    apply_all(o)
    return o


def build_stone():
    reset()
    gr, band, handle, cap = M("sgranite", (.55, .55, .58, 1), .5), M("sband", (.12, .12, .14, 1), .4), \
        M("shandle", (.9, .9, .9, 1), .3), M("scap", (.95, .95, .95, 1), .2)
    bevel(cylinder("g_body", 7.0, 0.3, 5.7, gr), 1.7)              # 둥근 퍽
    cylinder("b_band", 7.3, 2.55, 3.45, band)                        # 가운데 검은 띠 (위 순서가 이김)
    cylinder("h_plate", 3.4, 5.3, 6.0, handle)                       # 위 색 원판
    bevel(cylinder("h_post", 1.25, 5.6, 7.6, handle), 0.4)           # 손잡이 기둥
    bevel(cube("h_bar", (6.9, 7.15, 6.7), (13.4, 8.85, 8.4), handle, bevel=0.0), 0.55)   # 손잡이 막대
    cylinder("c_cap", 0.9, 7.4, 8.6, cap)                            # 손잡이 위 단추
    return ({"scap": ["c_"], "shandle": ["h_"], "sband": ["b_"], "sgranite": ["g_"]},
            ["scap", "shandle", "sband", "sgranite"])


def build_ball():
    reset()
    ball, band = M("gball", (.96, .96, .96, 1), .3), M("gband", (.9, .9, .9, 1), .3)
    cylinder("b_band", 2.75, 2.25, 2.95, band)
    sphere("g_ball", 2.6, (8, 8, 2.6), ball)
    return {"gband": ["b_"], "gball": ["g_"]}, ["gband", "gball"]


def build_putter():
    reset()
    shaft, grip, head, face = M("pshaft", (.8, .82, .86, 1), .2), M("pgrip", (.08, .08, .09, 1), .6), \
        M("phead", (.35, .37, .42, 1), .25), M("pface", (.9, .75, .2, 1), .2)
    cylinder("s_shaft", 0.33, 2.2, 26.6, shaft)
    cylinder("g_grip", 0.6, 18.6, 27.0, grip)
    bevel(cube("h_head", (4.0, 7.0, 0.2), (11.0, 9.0, 2.6), head), 0.5)
    cube("f_face", (4.6, 6.85, 0.7), (10.4, 7.0, 2.1), face)          # 치는 면 금색 줄
    cylinder("s_hosel", 0.5, 1.8, 3.4, shaft)
    return ({"pface": ["f_"], "pgrip": ["g_"], "pshaft": ["s_"], "phead": ["h_"]},
            ["pface", "pgrip", "pshaft", "phead"])


def _shaft():
    shaft, grip = M("pshaft", (.8, .82, .86, 1), .2), M("pgrip", (.08, .08, .09, 1), .6)
    cylinder("s_shaft", 0.33, 2.6, 26.6, shaft)
    cylinder("g_grip", 0.6, 18.6, 27.0, grip)
    cylinder("s_hosel", 0.55, 1.6, 4.2, shaft)
    return shaft


def build_driver():
    reset()
    _shaft()
    head, crown, face = M("dhead", (.07, .07, .08, 1), .25), M("dcrown", (.75, .77, .8, 1), .2), M("dface", (.25, .26, .3, 1), .3)
    bevel(cube("h_head", (3.0, 5.4, 0.2), (11.2, 10.8, 4.2), head), 1.6)       # 둥근 큰 머리
    bevel(cube("c_crown", (5.0, 6.6, 3.9), (10.0, 9.6, 4.45), crown), 0.5)    # 위 은색 줄
    cube("f_face", (4.6, 5.25, 1.1), (9.6, 5.5, 3.3), face)                    # 치는 면
    return ({"dcrown": ["c_"], "dface": ["f_"], "pgrip": ["g_"], "pshaft": ["s_"], "dhead": ["h_"]},
            ["dcrown", "dface", "pgrip", "pshaft", "dhead"])


def build_iron(wedge=False):
    reset()
    _shaft()
    head, groove = M("ihead", (.78, .8, .84, 1), .15), M("igroove", (.35, .36, .4, 1), .3)
    top = 4.4 if wedge else 3.4
    bevel(cube("h_blade", (3.6, 7.1, 0.2), (11.0, 8.9, top), head), 0.45)       # 얇은 날
    bevel(cube("h_sole", (3.8, 7.0, 0.2), (10.8, 9.6 if wedge else 9.2, 1.0), head), 0.35)
    for n in range(3 if wedge else 2):                                          # 면의 홈
        cube("r_groove%d" % n, (5.0, 6.95, 1.2 + n * 0.9), (10.0, 7.1, 1.45 + n * 0.9), groove)
    return ({"igroove": ["r_"], "pgrip": ["g_"], "pshaft": ["s_"], "ihead": ["h_"]},
            ["igroove", "pgrip", "pshaft", "ihead"])


def build_flag():
    reset()
    pole, flag, knob = M("fpole", (.95, .95, .95, 1), .3), M("fflag", (.9, .1, .12, 1), .5), M("fknob", (1, .8, .15, 1), .2)
    cylinder("p_pole", 0.38, 0.0, 29.0, pole)
    # 바람에 살짝 휜 깃발: 얇은 판 세 조각
    for n, (x0, x1, dy) in enumerate(((8.35, 11.0, 0.0), (11.0, 13.6, 0.35), (13.6, 16.2, 0.1))):
        cube("f_flag%d" % n, (x0, 7.75 + dy, 22.0 - n * 0.35), (x1, 8.25 + dy, 28.0 - n * 0.55), flag)
    sphere("k_knob", 0.85, (8, 8, 29.3), knob)
    return {"fknob": ["k_"], "fflag": ["f_"], "fpole": ["p_"]}, ["fknob", "fflag", "fpole"]


def want7(n): return not ONLY7 or n in ONLY7
if want7("stone"): run("stone", build_stone, 0.25, (0.25, 0.25, 0.0), (15.75, 15.75, 8.75), (8, 8, 4), 34, 25, 40)
if want7("ball"): run("ball", build_ball, 0.2, (5.0, 5.0, 0.0), (11.0, 11.0, 5.4), (8, 8, 3), 16, 25, 40)
if want7("putter"): run("putter", build_putter, 0.25, (3.5, 6.5, 0.0), (11.5, 9.5, 27.25), (8, 8, 13), 50, 15, 40)
if want7("driver"): run("driver", build_driver, 0.25, (2.5, 4.75, 0.0), (11.75, 11.25, 27.25), (8, 8, 13), 50, 15, 40)
if want7("iron"): run("iron", build_iron, 0.25, (3.25, 6.5, 0.0), (11.5, 9.75, 27.25), (8, 8, 13), 50, 15, 40)
if want7("wedge"): run("wedge", lambda: build_iron(True), 0.25, (3.25, 6.5, 0.0), (11.5, 10.0, 27.25), (8, 8, 13), 50, 15, 40)
if want7("flag"): run("flag", build_flag, 0.25, (7.25, 7.25, 0.0), (16.5, 8.75, 30.25), (10, 8, 15), 50, 10, 60)
print("sports done")
