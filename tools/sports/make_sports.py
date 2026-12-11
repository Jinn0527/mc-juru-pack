"""컬링 · 미니골프 리소스. python make_sports.py <assets/jurumarble> [블렌더 출력폴더, 기본 tools/sports/bl]
아이템 (모두 ItemDisplay 로 서버가 띄움, 손에 드는 건 퍼터·스톤뿐):
- curling_stone : 컬링 스톤 (custom_model_data colors[0] = 손잡이 색)
- curling_house : 하우스(과녁) 원판 — 바닥에 눕힌 얇은 판, 서버가 크기를 키움
- golf_ball     : 골프공 (colors[0] = 가운데 띠 색)
- golf_putter   : 퍼터 (활 아이템에 씌움 → 활처럼 당겨서 힘 조절)
- golf_driver · golf_iron · golf_wedge : 필드 골프 클럽 (퍼터처럼 활에 씌움)
- golf_flag     : 깃발 / golf_cup : 컵 구멍 (바닥에 눕힌 판)
후처리 (전용 셰이더 shaders/post/curling_fx.fsh · golf_fx.fsh, 값만 다른 프레임은 아래에서 만듦):
- 컬링 curl_hit(얼음 금 + 서리 + 흔들림) · curl_button(하우스 고리 물결 금빛) · curl_near(물결 한 번)
        curl_tension(가장자리 서리, 반복) · curl_lose(화면이 꽁꽁 얼어붙음)
- 골프 golf_ace(꽃가루 + 햇살 + 빛 번짐) · golf_birdie · golf_lip(화면 출렁 + 빨간 테두리) · golf_splash(물결 + 렌즈 물방울)
        golf_tension(미니어처처럼 위아래 흐림 + 심장 박동, 반복) · golf_lose(흑백 + 비, 반복)
"""
import json, os, sys, math, random
from PIL import Image, ImageDraw, ImageFilter

ROOT = sys.argv[1]
HERE = os.path.dirname(os.path.abspath(__file__))
BL = sys.argv[2] if len(sys.argv) > 2 else os.path.join(HERE, "bl")
TEX = os.path.join(ROOT, "textures/item/sports"); MOD = os.path.join(ROOT, "models/item/sports"); ITM = os.path.join(ROOT, "items")
PFX = os.path.join(ROOT, "post_effect")
for d in (TEX, MOD, ITM, PFX): os.makedirs(d, exist_ok=True)


def hx(h): return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def tex(name, base, dots=(), p=0.15, seed=0, grad=0.0):
    r = random.Random(seed)
    im = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            c = hx(r.choice(dots)) if dots and r.random() < p else hx(base)
            k = (y - 7.5) / 7.5 * grad
            im.putpixel((x, y), tuple(max(0, min(255, int(v - 40 * k))) for v in c) + (255,))
    im.save(os.path.join(TEX, name + ".png"))


tex("sgranite", "8E8F95", ["A5A6AC", "75767C", "B8B8BC", "5E5F66"], p=0.45, seed=301)
tex("sband", "26272C", ["33343A", "1C1D21"], p=0.3, seed=302)
tex("shandle", "F2F2F2", ["FFFFFF", "DADADA"], p=0.2, seed=303, grad=0.25)
tex("scap", "EDEDED", ["FFFFFF"], p=0.2, seed=304)
tex("gball", "F7F7F7", ["DCDCDC", "FFFFFF"], p=0.35, seed=311)
tex("gband", "F0F0F0", ["FFFFFF"], p=0.2, seed=312)
tex("pshaft", "C9CDD4", ["EEF1F5", "A8ADB6"], p=0.3, seed=321, grad=0.3)
tex("pgrip", "17181B", ["24262A", "0E0F11"], p=0.4, seed=322)
tex("phead", "5A5E68", ["70747E", "474A52"], p=0.3, seed=323)
tex("pface", "E8B830", ["FFD860"], p=0.2, seed=324)
tex("dhead", "16171A", ["24252A", "0C0C0E"], p=0.35, seed=341, grad=0.3)
tex("dcrown", "BFC3CA", ["E2E5EA", "9EA3AC"], p=0.3, seed=342)
tex("dface", "3E414A", ["565A64", "2C2E35"], p=0.35, seed=343)
tex("ihead", "C8CCD3", ["EEF1F5", "A3A8B2"], p=0.35, seed=344, grad=0.35)
tex("igroove", "565A63", ["6C7079"], p=0.2, seed=345)
tex("fpole", "F4F4F4", ["FFFFFF", "DDDDDD"], p=0.2, seed=331)
tex("fflag", "D81C24", ["F03A40", "B0141C"], p=0.25, seed=332, grad=0.3)
tex("fknob", "F5C232", ["FFD860"], p=0.2, seed=333)


def els_of(name):
    els = json.load(open(os.path.join(BL, name + "_elements.json")))
    def touch(a, b):
        return all(a["from"][i] <= b["to"][i] + 1e-3 and b["from"][i] <= a["to"][i] + 1e-3 for i in range(3))
    def small(a): return max(a["to"][i] - a["from"][i] for i in range(3)) < 0.9
    return [a for a in els if not small(a) or any(b is not a and touch(a, b) for b in els)]


def model(name, els, tint_keys=(), display=None):
    keys = []
    for e in els:
        for f in e["faces"].values():
            k = f["texture"][1:]
            if k not in keys: keys.append(k)
            if k in tint_keys: f["tintindex"] = 0
    t = {k: "jurumarble:item/sports/" + k for k in keys}
    t["particle"] = t[keys[0]]
    m = {"textures": t, "elements": els}
    if display: m["display"] = display
    json.dump(m, open(os.path.join(MOD, name + ".json"), "w"))


def item(name, path, tint_default=None):
    m = {"type": "minecraft:model", "model": "jurumarble:item/sports/" + path}
    if tint_default is not None:
        m["tints"] = [{"type": "minecraft:custom_model_data", "index": 0, "default": tint_default}]
    json.dump({"model": m}, open(os.path.join(ITM, name + ".json"), "w"), indent=1)


GUI = {"gui": {"rotation": [30, 225, 0], "scale": [0.62, 0.62, 0.62]}}
model("stone", els_of("stone"), ("shandle",), {**GUI,
      "firstperson_righthand": {"rotation": [15, -20, 0], "translation": [2.5, -1.5, 0], "scale": [0.32, 0.32, 0.32]},
      "firstperson_lefthand": {"rotation": [15, 20, 0], "translation": [2.5, -1.5, 0], "scale": [0.32, 0.32, 0.32]},
      "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 1, 1], "scale": [0.5, 0.5, 0.5]}})
item("curling_stone", "stone", 0xE03030)
model("ball", els_of("ball"), ("gband",), {"gui": {"rotation": [20, 30, 0], "translation": [0, 3, 0], "scale": [1.6, 1.6, 1.6]}})
item("golf_ball", "ball", 0xE03030)
# 퍼터: 손에 쥐면 헤드가 발 쪽으로 (활 대신 들고 당김)
model("putter", els_of("putter"), (), {
    "gui": {"rotation": [0, 0, -45], "translation": [0, 0, 0], "scale": [0.55, 0.55, 0.55]},
    # 1인칭은 안 그림: 화면은 공 뒤 카메라, 채는 옆의 골퍼 마네킹이 들고 있음
    "firstperson_righthand": {"scale": [0, 0, 0]},
    "firstperson_lefthand": {"scale": [0, 0, 0]},
    "thirdperson_righthand": {"rotation": [180, 0, 0], "translation": [0, -6, 1.5], "scale": [0.85, 0.85, 0.85]},
    "thirdperson_lefthand": {"rotation": [180, 0, 0], "translation": [0, -6, 1.5], "scale": [0.85, 0.85, 0.85]}})
item("golf_putter", "putter")
# 필드 골프 클럽 (퍼터와 같은 손 자세)
for _c in ("driver", "iron", "wedge"):
    model(_c, els_of(_c), (), json.loads(json.dumps(json.load(open(os.path.join(MOD, "putter.json")))["display"])))
    item("golf_" + _c, _c)
model("flag", els_of("flag"))
item("golf_flag", "flag")

# ---- 바닥에 눕힌 판 (하우스, 컵): 16x16 판 하나, 위아래 양면
def flat(name, png):
    json.dump({"textures": {"t": "jurumarble:item/sports/" + png, "particle": "jurumarble:item/sports/" + png},
               "elements": [{"from": [0, 0, 0], "to": [16, 0.01, 16], "faces": {
                   "up": {"uv": [0, 0, 16, 16], "texture": "#t"}, "down": {"uv": [0, 16, 16, 0], "texture": "#t"}}}]},
              open(os.path.join(MOD, name + ".json"), "w"))


# 하우스: 바깥부터 파랑(12피트) · 흰 · 빨강 · 흰 단추. 512px, 가장자리 투명, 십자선
S = 512
im = Image.new("RGBA", (S * 2, S * 2), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
c = S
for r, col in ((1.00, (28, 92, 210, 235)), (0.665, (250, 252, 255, 235)), (0.335, (214, 32, 40, 235)), (0.10, (250, 252, 255, 240))):
    R = r * (S - 8) * 2 / 2
    d.ellipse((c - R, c - R, c + R, c + R), fill=col)
for r in (1.0, 0.665, 0.335, 0.10):   # 고리 사이 얇은 선
    R = r * (S - 8)
    d.ellipse((c - R, c - R, c + R, c + R), outline=(20, 30, 60, 160), width=4)
d.line((c, 6, c, 2 * S - 6), fill=(30, 40, 70, 120), width=4)
d.line((6, c, 2 * S - 6, c), fill=(30, 40, 70, 120), width=4)
im.resize((S, S), Image.LANCZOS).save(os.path.join(TEX, "house.png"))
flat("house", "house")
item("curling_house", "house")

# 컵: 검은 구멍 + 흰 테
im = Image.new("RGBA", (256, 256), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
d.ellipse((6, 6, 250, 250), fill=(245, 245, 245, 255))
d.ellipse((26, 26, 230, 230), fill=(10, 10, 12, 255))
d.ellipse((60, 50, 200, 150), fill=(28, 28, 32, 255))
im.resize((64, 64), Image.LANCZOS).save(os.path.join(TEX, "cup.png"))
flat("cup", "cup")
item("golf_cup", "cup")

# ---- 후처리 프레임: 게임마다 전용 셰이더 (shaders/post/curling_fx.fsh, golf_fx.fsh). 후처리 셰이더는 시간을 못 받아서
#      틱마다 값이 다른 json 을 서버가 갈아 끼움 (post_effect/<이름>/fNN.json)
import shutil
for old in ("sport_hit", "sport_ace", "sport_near", "sport_splash"):   # 예전(양궁 셰이더 재활용) 지움
    shutil.rmtree(os.path.join(PFX, old), ignore_errors=True)
if os.path.exists(os.path.join(PFX, "sport_tension.json")): os.remove(os.path.join(PFX, "sport_tension.json"))


def fx_json(shader, block, vecs):
    r4 = lambda v: [round(float(x), 5) for x in v]
    names = "ABCDE"
    return {"targets": {"swap": {}}, "passes": [
        {"vertex_shader": "minecraft:core/screenquad", "fragment_shader": "jurumarble:post/" + shader,
         "inputs": [{"sampler_name": "In", "target": "minecraft:main", "bilinear": True}], "output": "swap",
         "uniforms": {block: [{"name": names[i], "type": "vec4", "value": r4(v)} for i, v in enumerate(vecs)]}},
        {"vertex_shader": "minecraft:core/screenquad", "fragment_shader": "minecraft:post/blit",
         "inputs": [{"sampler_name": "In", "target": "swap"}], "output": "minecraft:main",
         "uniforms": {"BlitConfig": [{"name": "ColorModulate", "type": "vec4", "value": [1.0, 1.0, 1.0, 1.0]}]}}]}


def frames(name, n, shader, block, fn):
    shutil.rmtree(os.path.join(PFX, name), ignore_errors=True)
    os.makedirs(os.path.join(PFX, name))
    rr = random.Random(sum(map(ord, name)))
    for i in range(n):
        t = i / (n - 1)
        json.dump(fx_json(shader, block, fn(i, t, rr)), open(os.path.join(PFX, name, "f%02d.json" % i), "w"))


ease = lambda t: 1 - (1 - t) ** 3
fade_out = lambda t, a=0.7: 1.0 if t < a else max(0.0, 1 - (t - a) / (1 - a))

# ===== 컬링 (CurlConfig: A=(서리, 금반지름, 금세기, 번쩍) B=(흔들x, 흔들y, 차가운색, 물결) C=(물결반지름, 씨앗, 비네트, 흑백)) =====
SEED = 3.7
def curl_hit(i, t, r):      # 세게 부딪힘: 화면에 얼음 금이 쩍 + 가장자리 서리 + 흔들림
    k = (1 - t) ** 2
    return ((0.42 * fade_out(t, 0.5), 0.12 + 1.0 * ease(min(1, i / 6)), 1.0 * fade_out(t, 0.55), 0.45 * max(0, 1 - i / 3)),
            ((r.random() - .5) * 0.035 * k, (r.random() - .5) * 0.035 * k, 0.55 * fade_out(t, 0.4), 0.0),
            (0.0, SEED, 0.35 * k, 0.15 * k))
frames("curl_hit", 22, "curling_fx", "CurlConfig", curl_hit)

def curl_button(i, t, r):   # 버튼 정중앙: 하우스 고리 물결이 세 번 퍼지며 금빛
    return ((0.0, 0.0, 0.0, 0.55 * max(0, 1 - i / 4)),
            (0, 0, 0.0, 1.0 * fade_out(t, 0.75)),
            ((i % 22) / 22 * 1.5, SEED, 0.25, 0.0))
frames("curl_button", 44, "curling_fx", "CurlConfig", curl_button)

def curl_near(i, t, r):     # 1위 스톤: 물결 한 번
    return ((0.0, 0.0, 0.0, 0.18 * max(0, 1 - i / 3)), (0, 0, 0.0, 0.7 * fade_out(t, 0.6)), (ease(t) * 1.3, SEED, 0.15, 0.0))
frames("curl_near", 24, "curling_fx", "CurlConfig", curl_near)

def curl_tension(i, t, r):  # 마지막 스톤 (반복): 가장자리 서리가 숨 쉬듯
    s = 0.5 + 0.5 * math.sin(t * math.pi * 2)
    return ((0.3 + 0.08 * s, 0, 0, 0), (0, 0, 0.35, 0), (0, SEED, 0.55, 0.3))
frames("curl_tension", 32, "curling_fx", "CurlConfig", curl_tension)

def curl_lose(i, t, r):     # 꼴찌: 화면이 서서히 꽁꽁 얼어붙음 (끝에 잔금)
    return ((0.15 + 0.8 * ease(t), 0.5 * max(0, t - 0.7) / 0.3, 0.6 * max(0, t - 0.7) / 0.3, 0),
            (0, 0, 0.85 * ease(min(1, t * 2)), 0), (0, SEED + 1, 0.5, 0.55 * ease(t)))
frames("curl_lose", 60, "curling_fx", "CurlConfig", curl_lose)

# ===== 골프 (GolfConfig: A=(꽃가루, 시간, 햇살, 빛번짐) B=(물결, 물결반지름, 물빛, 물방울) C=(틸트시프트, 초점y, 비네트, 확대)
#                         D=(출렁임, 위상, 빨간테두리, 번쩍) E=(흑백, 비, 비시간, -)) =====
Z = (0, 0, 0, 0)
def golf_ace(i, t, r):      # 홀인원: 꽃가루 + 햇살 + 빛 번짐 + 번쩍, 살짝 당겼다 놓음
    f = fade_out(t, 0.75)
    return ((min(1, i / 4) * f, t * 3.2, 1.0 * f, 0.8 * f), Z, (0, 0.5, 0.2 * f, 1 - 0.06 * (1 - ease(min(1, i / 12)))),
            (0, 0, 0, 1.0 * max(0, 1 - i / 5)), Z)
frames("golf_ace", 50, "golf_fx", "GolfConfig", golf_ace)

def golf_birdie(i, t, r):   # 버디·이글: 꽃가루 조금 + 빛 번짐
    f = fade_out(t, 0.6)
    return ((0.45 * min(1, i / 4) * f, t * 2.4, 0.45 * f, 0.5 * f), Z, (0, 0.5, 0, 1), (0, 0, 0, 0.35 * max(0, 1 - i / 4)), Z)
frames("golf_birdie", 36, "golf_fx", "GolfConfig", golf_birdie)

def golf_lip(i, t, r):      # 컵 맞고 튕김: 화면이 출렁 + 빨간 테두리
    k = (1 - t) ** 1.5
    return (Z, Z, (0, 0.5, 0.25 * k, 1), (0.011 * k, i * 0.9, 0.85 * k, 0.0), (0.3 * k, 0, 0, 0))
frames("golf_lip", 18, "golf_fx", "GolfConfig", golf_lip)

def golf_splash(i, t, r):   # 물에 빠짐: 물결 + 물빛 + 렌즈에 물방울
    k = (1 - t) ** 1.5
    return (Z, (1.0 * k, 0.05 + 1.2 * ease(t), 0.75 * k, 1.0 - 0.6 * t), (0, 0.5, 0.2 * k, 1), (0, 0, 0, 0.3 * max(0, 1 - i / 3)), Z)
frames("golf_splash", 26, "golf_fx", "GolfConfig", golf_splash)

def golf_tension(i, t, r):  # 마지막 퍼팅 (반복): 미니어처처럼 위아래 흐림 + 심장 박동처럼 살짝 당김
    beat = math.exp(-((t - 0.1) * 14) ** 2) + 0.6 * math.exp(-((t - 0.3) * 14) ** 2)
    return (Z, Z, (0.011, 0.42, 0.55, 1 - 0.012 * beat), Z, (0.25, 0, 0, 0))
frames("golf_tension", 32, "golf_fx", "GolfConfig", golf_tension)

def golf_lose(i, t, r):     # 꼴찌: 흑백 + 비 + 렌즈 물방울 (반복)
    return (Z, (0, 0, 0.15, 0.6), (0, 0.5, 0.5, 1), Z, (0.8, 1.0, t * 1.0, 0))
frames("golf_lose", 30, "golf_fx", "GolfConfig", golf_lose)
print("sports ok")
