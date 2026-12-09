"""치장품 2차 6종 블렌더 모델 → 복셀 상자. blender -b --python blender_cos2.py -- <출력폴더> [이름들]
도우미는 blender_cos.py / ../drunk/blender_drunk.py 것을 그대로 씀 (좌표 규칙도 같음).
머리: x,y 1.6~14.4, 정수리 z=14.4, 얼굴 앞 = -y (y 1.6)."""
import os, sys, math
HERE = os.path.dirname(os.path.abspath(__file__))
_argv2 = sys.argv[:]
_i = sys.argv.index("--")
sys.argv = sys.argv[:_i + 2] + ["-none-"]          # 1차 치장품은 다시 안 만들게
exec(open(os.path.join(HERE, "blender_cos.py"), encoding="utf-8").read())
sys.argv = _argv2
ONLY = sys.argv[_i + 2:] or None

_render = render
def render(*a, **k):
    """리눅스 배포판 블렌더는 OIDN 없이 빌드돼서 디노이즈를 끄고 렌더"""
    bpy.context.scene.cycles.use_denoising = False
    return _render(*a, **k)


# ------------------------------------------------ 실크햇
def build_tophat():
    reset()
    black, band = M("hatblack", (.06, .06, .08, 1), .5), M("hatband", (.75, .05, .1, 1), .4)
    cylinder("h_brim", 6.4, 14.2, 14.9, black)
    cylinder("h_crown", 4.3, 14.9, 22.4, black, r_top=4.6)
    cylinder("b_band", 4.45, 15.0, 16.5, band)
    return {"hatband": ["b_"], "hatblack": ["h_"]}, ["hatband", "hatblack"]


# ------------------------------------------------ 꽃 화관
def build_flowers():
    reset()
    vine = M("vine", (.2, .55, .2, 1), .7)
    p1, p2, ctr = M("petal1", (1, .45, .65, 1), .6), M("petal2", (1, 1, 1, 1), .6), M("fcenter", (1, .82, .15, 1), .5)
    bpy.ops.mesh.primitive_torus_add(major_radius=6.4, minor_radius=0.55, location=(8, 8, 14.8), major_segments=48)
    t = bpy.context.object; t.name = "v_ring"; t.data.materials.append(vine)
    for k in range(8):
        a = -math.pi / 2 + k * math.pi / 4           # 앞(-y)부터
        cx, cy = 8 + 6.4 * math.cos(a), 8 + 6.4 * math.sin(a)
        pm, pre = (p1, "pa") if k % 2 == 0 else (p2, "pb")
        for j in range(5):
            b = j * 2 * math.pi / 5
            sphere("%s%d_%d" % (pre, k, j), 0.85, (cx + 1.0 * math.cos(b), cy + 1.0 * math.sin(b), 15.4), pm, scale=(1, 1, 0.6))
        sphere("c%d" % k, 0.65, (cx, cy, 15.8), ctr)
    return {"fcenter": ["c"], "petal1": ["pa"], "petal2": ["pb"], "vine": ["v_"]}, ["fcenter", "petal1", "petal2", "vine"]


# ------------------------------------------------ 콧수염 (코 밑, 끝이 말려 올라감)
def build_stache():
    reset()
    hair = M("stache", (.22, .12, .06, 1), .8)
    for side in (-1, 1):
        steps = 18
        for k in range(steps + 1):
            t = k / steps
            x = 8 + side * (0.4 + 4.6 * t)
            z = 5.5 - 0.9 * math.sin(math.pi * t) + 2.2 * t ** 4
            r = 1.05 * (1 - t) ** 0.8 + 0.3
            sphere("s_%d_%d" % (side, k), r, (x, 1.1, z), hair, scale=(1, 0.7, 1))
    return {"stache": ["s_"]}, ["stache"]


# ------------------------------------------------ 머리 위 먹구름 + 빗방울
def build_cloud():
    reset()
    cloud, rain = M("cloud", (.45, .47, .52, 1), .9), M("rain", (.35, .6, 1, 1), .2)
    for (x, y, z, r) in [(8, 8, 21.2, 2.8), (5.2, 8.4, 20.6, 2.2), (10.9, 7.6, 20.7, 2.3), (6.8, 6.2, 21.8, 1.9),
                         (9.6, 10.0, 21.6, 2.0), (3.6, 7.6, 20.2, 1.5), (12.6, 8.8, 20.3, 1.5)]:
        sphere("cl", r, (x, y, z), cloud, scale=(1, 1, 0.8))
    for (x, y, z) in [(5.0, 7.0, 17.4), (8.2, 9.4, 16.8), (11.2, 6.8, 17.6), (6.8, 10.2, 15.9), (9.8, 6.0, 16.0), (3.8, 9.2, 16.4)]:
        cube("r", (x - 0.35, y - 0.35, z - 0.9), (x + 0.35, y + 0.35, z + 0.9), rain)
    return {"cloud": ["cl"], "rain": ["r"]}, ["cloud", "rain"]


# ------------------------------------------------ 소주잔 (손)
def build_sojuglass():
    reset()
    glass, soju = mat("glass", (0.85, 0.93, 0.98, 1), 0.05, 0.95), M("soju", (.85, .95, 1, 1), .1)
    g = cylinder("gl_body", 2.9, 0, 5.8, glass, r_top=3.2)
    cut(g, cylinder("cut", 2.4, 0.9, 6.4, glass, r_top=2.7))
    cylinder("s_soju", 2.4, 0.9, 4.4, soju, r_top=2.6)
    return {"soju": ["s_"], "glass": ["gl_"]}, ["soju", "glass"]


# ------------------------------------------------ 노래방 마이크 (손)
def build_mic():
    reset()
    body, gold, grill = M("micbody", (.08, .08, .1, 1), .3), M("gold", (1, .78, .15, 1), .25), M("micgrill", (.75, .78, .82, 1), .35)
    cylinder("b_handle", 1.0, 0, 9.6, body, seg=24, r_top=1.45)
    cylinder("g_ring", 1.7, 9.6, 10.6, gold, seg=24)
    sphere("m_head", 2.6, (8, 8, 12.6), grill)
    return {"gold": ["g_"], "micgrill": ["m_"], "micbody": ["b_"]}, ["gold", "micgrill", "micbody"]


JOBS = [
    ("tophat", build_tophat, 0.4, (1.2, 1.2, 14.0), (14.8, 14.8, 22.8), (8, 8, 18), 36, 15, 35),
    ("flowers", build_flowers, 0.4, (0.0, 0.0, 14.0), (16.0, 16.0, 16.8), (8, 8, 15), 34, 35, 35),
    ("stache", build_stache, 0.3, (2.0, 0.0, 3.6), (14.0, 2.4, 8.4), (8, 1, 6), 22, 5, 70),
    ("cloud", build_cloud, 0.4, (0.8, 3.2, 14.8), (15.2, 12.8, 24.0), (8, 8, 19), 34, 15, 35),
    ("sojuglass", build_sojuglass, 0.4, (4.4, 4.4, 0.0), (11.6, 11.6, 6.0), (8, 8, 3), 22, 25, 35),
    ("mic", build_mic, 0.4, (5.2, 5.2, 0.0), (10.8, 10.8, 15.2), (8, 8, 7.5), 36, 15, 35),
]
for job in JOBS:
    if ONLY is None or job[0] in ONLY:
        run(*job)
print("cos2 done")
