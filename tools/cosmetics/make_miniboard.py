"""3D 미니 보드판 아이템 (jurumarble:mini_board). python make_miniboard.py <assets/jurumarble> <블렌더 출력폴더>
판 윗면 = tools/miniboard/board_top_src.png (보드판을 위에서 찍은 스크린샷, 위 = 북쪽). 판이 바뀌면 이 그림만 바꿔서 다시 돌리면 됨.
custom_model_data strings: [0~7] = k번째 말(턴 순서) 이 서 있는 칸 "t<번호>" (없으면 ""), [8] = 현재 턴인 사람의 칸 (그 사람 칸 문자열과 같음),
칸 문자열: 혼자면 "t<번호>", 여럿이면 "t<번호>_<자리>",
[18] = 아홉 번째 말의 칸. [9~17] = k번째 사람 UUID (머리 판용).
- mini_board       : 색깔 말 (모드 없거나 옛 모드)
- mini_board_heads : 말 대신 플레이어 머리 (UI 모드 1.0.9 의 jurumarble:board_head 특수 모델) → 옛 모드는 이 정의를 못 읽으니 서버가 1.0.9 이상에게만 줌
칸 위치는 플러그인 BoardData 와 같은 계산 (START 2056,-393 / 간격 9 / 한 변 8칸 / 서→북→동→남)."""
import copy, json, os, random, sys
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
src = open(os.path.join(HERE, "make_cos3.py"), encoding="utf-8").read()
ROOT, BL = sys.argv[1], sys.argv[2]
exec(src[src.index("TEX = "):src.index('tex("lens2"')])   # 폴더 + hx/tex 도우미
exec(src[src.index("def bl(n):"):src.index("def write(")])
MB = os.path.join(MOD, "mini_board"); os.makedirs(MB, exist_ok=True)

tex("mwood", "7A4A22", ["8C5A2C", "6A3E1A"], p=0.3, seed=101, grad=0.3)
tex("mwood2", "52301A", ["603A20"], p=0.2, seed=102)
COLORS = ["E83A3A", "3A7AF0", "3AC85A", "F5D03A", "A052E8", "30D0D8", "F5922A", "FF7AC0", "EFEFEF"]   # 빨 파 초 노 보 하늘 주황 분홍
for k, c in enumerate(COLORS): tex("pawn%d" % k, c, [], seed=110 + k, grad=0.5)

# 판 윗면 그림 (가장자리 조금 잘라 256x256)
im = Image.open(os.path.join(HERE, "../miniboard/board_top_src.png")).convert("RGBA")
w, h = im.size
im = im.crop((6, 6, w - 6, h - 6)).resize((256, 256), Image.LANCZOS)
im.save(os.path.join(TEX, "board_top.png"))

# 칸 가운데 (모델 좌표 0~16)
START_X, START_Z, STEP, PER = 2056, -393, 9, 8
span = STEP * (PER - 1)
MINX, MINZ, SIZE = START_X - span - 4, START_Z - span - 4, span + 8
tiles, x, z = [], START_X, START_Z
for dx, dz in ((-1, 0), (0, -1), (1, 0), (0, 1)):
    for _ in range(PER - 1):
        tiles.append(((x - MINX) / SIZE * 16, (z - MINZ) / SIZE * 16))
        x += dx * STEP; z += dz * STEP
TOP = 1.2
SLOT = [(-.6, -.6), (0, -.6), (.6, -.6), (-.6, 0), (.6, 0), (-.6, .6), (0, .6), (.6, .6), (0, 0)]


def moved(els, dx, dy, dz, tex_key=None):
    out = []
    for e in els:
        e = copy.deepcopy(e)
        e["from"] = [round(e["from"][0] + dx, 3), round(e["from"][1] + dy, 3), round(e["from"][2] + dz, 3)]
        e["to"] = [round(e["to"][0] + dx, 3), round(e["to"][1] + dy, 3), round(e["to"][2] + dz, 3)]
        if tex_key:
            for f in e["faces"].values(): f["texture"] = "#" + tex_key
        out.append(e)
    return out


def textures(els):
    ks = []
    for e in els:
        for f in e["faces"].values():
            k = f["texture"][1:]
            if k not in ks: ks.append(k)
    t = {k: "jurumarble:item/cos/" + k for k in ks}
    t["particle"] = t[ks[0]]
    return t


def model(path, els, extra=None):
    m = {"textures": textures(els), "elements": els}
    if extra: m.update(extra)
    json.dump(m, open(os.path.join(MOD, path + ".json"), "w"))


# 받침 + 판 윗면 (그림) + 테두리/장식
top = {"from": [0, 1.0, 0], "to": [16, TOP, 16], "faces": {
    "up": {"uv": [0, 0, 16, 16], "texture": "#board_top"},
    **{f: {"uv": [0, 0, 16, 1], "texture": "#mwood"} for f in ("north", "south", "east", "west")}}}
DISPLAY = {   # 손 위치는 테스트 서버에서 여러 값 찍어 보고 고름 (왼손: x 가 + 면 화면 밖 왼쪽으로)
    "gui": {"rotation": [40, -25, 0], "translation": [0, 0, 0], "scale": [0.52, 0.52, 0.52]},   # 인벤토리 아이콘 + 크게 보기 창 각도
    "ground": {"translation": [0, 2, 0], "scale": [0.3, 0.3, 0.3]},
    "fixed": {"rotation": [-90, 0, 0], "scale": [0.85, 0.85, 0.85]},
    "firstperson_lefthand": {"rotation": [35, -12, 0], "translation": [-3, 7, 0], "scale": [0.42, 0.42, 0.42]},
    "firstperson_righthand": {"rotation": [35, 12, 0], "translation": [-3, 7, 0], "scale": [0.42, 0.42, 0.42]},
    "thirdperson_lefthand": {"rotation": [-90, 0, 0], "translation": [0, 4, -1], "scale": [0.45, 0.45, 0.45]},
    "thirdperson_righthand": {"rotation": [-90, 0, 0], "translation": [0, 4, -1], "scale": [0.45, 0.45, 0.45]},
}
model("mini_board/base", [top] + bl("frame"), {"gui_light": "front", "display": DISPLAY})

def scaled(els, k):
    """(8, 0, 8) 기준으로 k 배 (손에 든 크기에서도 잘 보이게)"""
    out = copy.deepcopy(els)
    for e in out:
        for key in ("from", "to"):
            e[key] = [round(8 + (e[key][0] - 8) * k, 3), round(e[key][1] * k, 3), round(8 + (e[key][2] - 8) * k, 3)]
    return out


pawn, marker = scaled(bl("pawn"), 1.4), scaled(bl("marker"), 1.3)
for t, (cx, cz) in enumerate(tiles):
    for k, (ox, oz) in enumerate(SLOT):
        model("mini_board/p%d_t%d" % (k, t), moved(pawn, cx + ox - 8, TOP, cz + oz - 8, "pawn%d" % k), {"display": DISPLAY})
    # 머리 바로 위면 위에서 볼 때 얼굴을 가려서 칸 뒤쪽(북쪽)에 띄움
    model("mini_board/turn_t%d" % t, moved(marker, cx - 8, TOP + 2.4, cz - 8 - 1.5), {"display": DISPLAY})


def sel(idx, name):
    return {"type": "minecraft:select", "property": "minecraft:custom_model_data", "index": idx,
            # 서버가 같은 칸에 여럿이면 "t<칸>_<j>" 로 보냄 (머리 판용). 말 판은 자리 구분 없이 같은 모델
            "cases": [{"when": ["t%d" % t] + ["t%d_%d" % (t, j) for j in range(8)],
                       "model": {"type": "minecraft:model", "model": "jurumarble:item/mini_board/%s_t%d" % (name, t)}}
                      for t in range(len(tiles))],
            "fallback": {"type": "minecraft:empty"}}


# 크게 보기: 서버가 flags[0] 을 켜면 1인칭 손의 보드판만 화면 가운데에 크게 (다른 사람 눈/인벤토리는 그대로)
ZOOM_AT, ZOOM_TILT, ZOOM_SCALE = (0, 0.06, -1.15), 60, 1.02   # 카메라 기준 위치(블록), 나를 보게 세우는 각도, 크기


def zoomed(m, hand):
    """손 변환(팔 위치 + display)을 거꾸로 되돌리고 화면 가운데 자리로 보내는 transformation 을 씌움"""
    import numpy as np
    def rx(a): a = np.radians(a); return np.array([[1, 0, 0], [0, np.cos(a), -np.sin(a)], [0, np.sin(a), np.cos(a)]])
    def ry(a): a = np.radians(a); return np.array([[np.cos(a), 0, np.sin(a)], [0, 1, 0], [-np.sin(a), 0, np.cos(a)]])
    left = hand == "firstperson_lefthand"
    d = DISPLAY[hand]
    (ax, ay, _), (tx, ty, tz), k = d["rotation"], d["translation"], d["scale"][0]
    if left: ay, tx = -ay, -tx                                  # 왼손은 마크가 좌우를 뒤집음
    arm = np.array([-0.56 if left else 0.56, -0.52, -0.72])     # 마크의 1인칭 팔 위치
    R, t = rx(ax) @ ry(ay), np.array([tx, ty, tz]) / 16
    half = np.array([.5, .5, .5])
    # 원하는 것: T(목표 - 팔) R(기울기) S(크기) = T(t) R S(k) · T(-half) · L · T(half)
    L = R.T @ rx(ZOOM_TILT)
    sc = ZOOM_SCALE / k
    tr = R.T @ (np.array(ZOOM_AT) - arm - t) / k + half - sc * (L @ half)
    w = np.sqrt(max(0, 1 + np.trace(L))) / 2
    q = [(L[2, 1] - L[1, 2]) / (4 * w), (L[0, 2] - L[2, 0]) / (4 * w), (L[1, 0] - L[0, 1]) / (4 * w), w]
    return {"type": "minecraft:composite", "models": [m], "transformation": {
        "translation": [round(float(v), 4) for v in tr], "left_rotation": [round(float(v), 5) for v in q],
        "scale": [round(sc, 4)] * 3, "right_rotation": [0, 0, 0, 1]}}


def zoomable(m):
    return {"model": {"type": "minecraft:condition", "property": "minecraft:custom_model_data", "index": 0,
                      "on_true": {"type": "minecraft:select", "property": "minecraft:display_context",
                                  "cases": [{"when": h, "model": zoomed(m, h)} for h in ("firstperson_righthand", "firstperson_lefthand")],
                                  "fallback": {"type": "minecraft:model", "model": "jurumarble:item/mini_board/base"}},
                      "on_false": m},
            "hand_animation_on_swap": False}   # 말이 움직여 아이템이 바뀌어도 손에 넣었다 빼는 동작을 안 함


parts = [{"type": "minecraft:model", "model": "jurumarble:item/mini_board/base"}]
parts += [sel(18 if k==8 else k, "p%d" % k) for k in range(9)] + [sel(8, "turn")]
json.dump(zoomable({"type": "minecraft:composite", "models": parts}), open(os.path.join(ITM, "mini_board.json"), "w"), separators=(",", ":"))
print("mini_board", len(tiles), "tiles,", len(os.listdir(MB)), "models")


# 머리 판: 칸마다 머리. 아이템 속 바닐라 머리는 원점 가운데에 그려짐 (테스트 서버에서 확인) → 칸 가운데로 옮기고 크기 HS 로 줄여 판 위에 세움
HS = 0.22
RISE = 0.25 * HS   # 얼굴이 판 위로 올라온 높이 (블록). 머리 높이(0.5*HS)의 절반 → 입체감 + 밑면은 판 속이라 떠 보이지 않음


def head_sel(k):
    # "t<칸>" = 그 칸에 혼자 → 칸 한가운데. "t<칸>_<j>" = 여럿이 있을 때 j 번째 자리 (SLOT[j] 만큼 비켜 앉음)
    cases = []
    for t, (cx, cz) in enumerate(tiles):
      for j in [None] + list(range(8)):
        ox, oz = (0, 0) if j is None else SLOT[j]
        x, z = (cx + ox) / 16, (cz + oz) / 16
        cases.append({"when": "t%d" % t if j is None else "t%d_%d" % (t, j), "model": {
            "type": "minecraft:special", "base": "jurumarble:item/mini_board/base",
            "model": {"type": "jurumarble:board_head", "slot": k},
            # x 축으로 90° 눕혀 얼굴이 하늘을 봄 (정수리는 남쪽 = 든 사람 쪽 → 위에서 보면 얼굴이 바로 보임). 눕히면 머리가 북쪽으로 반 칸 밀려서 되돌림.
            # 높이: 머리 아래 절반은 판 속에 묻고 위 절반만 솟게 (RISE)
            "transformation": {"translation": [round(x, 4), round(TOP / 16 + RISE - 0.25 * HS, 4), round(z + 0.25 * HS, 4)],
                               "left_rotation": [0.70711, 0, 0, 0.70711], "scale": [HS, HS, HS], "right_rotation": [0, 0, 0, 1]}}})
    return {"type": "minecraft:select", "property": "minecraft:custom_model_data", "index": 18 if k==8 else k, "cases": cases,
            "fallback": {"type": "minecraft:empty"}}


hparts = [{"type": "minecraft:model", "model": "jurumarble:item/mini_board/base"}]
# 지금 차례인 사람 머리 둘레에 빨간 테두리 (깜빡이는 애니메이션 텍스처 + 스스로 빛남). 화살표 대신
im = Image.new("RGBA", (4, 8))
for y in range(8): 
    for x in range(4): im.putpixel((x, y), (255, 40, 40, 255) if y < 4 else (120, 10, 10, 90))
im.save(os.path.join(TEX, "turn_glow.png"))
json.dump({"animation": {"frametime": 7, "interpolate": True}}, open(os.path.join(TEX, "turn_glow.png.mcmeta"), "w"))
HALF = 0.25 * HS * 16   # 머리 반 폭 (px)


def ring(px, pz):
    a, b, y0, y1 = HALF + 0.1, HALF + 0.32, TOP, TOP + RISE * 16 + 0.35
    face = {f: {"uv": [0, 0, 4, 4], "texture": "#turn_glow"} for f in ("north", "south", "east", "west", "up", "down")}
    boxes = [(-b, -b, b, -a), (-b, a, b, b), (-b, -a, -a, a), (a, -a, b, a)]
    return [{"from": [round(px + x0, 3), y0, round(pz + z0, 3)], "to": [round(px + x1, 3), round(y1, 3), round(pz + z1, 3)],
             "light_emission": 15, "faces": face} for x0, z0, x1, z1 in boxes]


rcases = []
for t, (cx, cz) in enumerate(tiles):
    for j in [None] + list(range(8)):
        ox, oz = (0, 0) if j is None else SLOT[j]
        name = "mini_board/ring_t%d" % t + ("" if j is None else "_%d" % j)
        model(name, ring(cx + ox, cz + oz), {"display": DISPLAY})
        rcases.append({"when": "t%d" % t if j is None else "t%d_%d" % (t, j), "model": {"type": "minecraft:model", "model": "jurumarble:item/" + name}})
hparts += [head_sel(k) for k in range(9)] + [{"type": "minecraft:select", "property": "minecraft:custom_model_data", "index": 8,
                                             "cases": rcases, "fallback": {"type": "minecraft:empty"}}]
json.dump(zoomable({"type": "minecraft:composite", "models": hparts}), open(os.path.join(ITM, "mini_board_heads.json"), "w"), separators=(",", ":"))
print("mini_board_heads ok")
