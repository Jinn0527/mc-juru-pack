"""컬링 · 미니골프 리소스. python make_sports.py <assets/jurumarble> [블렌더 출력폴더, 기본 tools/sports/bl]
아이템 (모두 ItemDisplay 로 서버가 띄움, 손에 드는 건 퍼터·스톤뿐):
- curling_stone : 컬링 스톤 (custom_model_data colors[0] = 손잡이 색)
- curling_house : 하우스(과녁) 원판 — 바닥에 눕힌 얇은 판, 서버가 크기를 키움
- golf_ball     : 골프공 (colors[0] = 가운데 띠 색)
- golf_putter   : 퍼터 (활 아이템에 씌움 → 활처럼 당겨서 힘 조절)
- golf_flag     : 깃발 / golf_cup : 컵 구멍 (바닥에 눕힌 판)
후처리 (shaders/post/xten_fx.fsh 를 그대로 쓰고 값만 다른 프레임):
- sport_hit/f00~f19   : 부딪힘 (번쩍 + 충격파 + 흔들림)
- sport_ace/f00~f39   : 홀인원 · 버튼 정중앙 (번쩍 + 금빛 + 빛줄기)
- sport_near/f00~f19  : 아깝다 / 가까이 섬 (부드러운 금빛)
- sport_splash/f00~f15: 물에 빠짐 (푸른빛 + 흔들림)
- sport_tension       : 마지막 한 수 긴장 (레터박스 + 흑백기 + 터널) — 켜고 끄기만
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
    "firstperson_righthand": {"rotation": [-25, -90, 0], "translation": [1, -9, -2], "scale": [0.7, 0.7, 0.7]},
    "firstperson_lefthand": {"rotation": [-25, 90, 0], "translation": [1, -9, -2], "scale": [0.7, 0.7, 0.7]},
    "thirdperson_righthand": {"rotation": [180, 0, 0], "translation": [0, -6, 1.5], "scale": [0.85, 0.85, 0.85]},
    "thirdperson_lefthand": {"rotation": [180, 0, 0], "translation": [0, -6, 1.5], "scale": [0.85, 0.85, 0.85]}})
item("golf_putter", "putter")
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

# ---- 후처리 프레임 (xten_fx 셰이더: A=(줌블러, 색번짐, 채도빼기, 레터박스) B=(번쩍, 충격파반지름, 충격파세기, 빛줄기)
#                                       C=(흔들x, 흔들y, 금빛+/푸른-, 빛줄기회전) D=(확대, 터널, -, -))
def fx_json(A, B, C, D=(1, 0, 0, 0)):
    r4 = lambda v: [round(x, 5) for x in v]
    return {"targets": {"swap": {}}, "passes": [
        {"vertex_shader": "minecraft:core/screenquad", "fragment_shader": "jurumarble:post/xten_fx",
         "inputs": [{"sampler_name": "In", "target": "minecraft:main", "bilinear": True}], "output": "swap",
         "uniforms": {"XtenConfig": [{"name": "A", "type": "vec4", "value": r4(A)}, {"name": "B", "type": "vec4", "value": r4(B)},
                                     {"name": "C", "type": "vec4", "value": r4(C)}, {"name": "D", "type": "vec4", "value": r4(D)}]}},
        {"vertex_shader": "minecraft:core/screenquad", "fragment_shader": "minecraft:post/blit",
         "inputs": [{"sampler_name": "In", "target": "swap"}], "output": "minecraft:main",
         "uniforms": {"BlitConfig": [{"name": "ColorModulate", "type": "vec4", "value": [1.0, 1.0, 1.0, 1.0]}]}}]}


def frames(name, n, fn):
    os.makedirs(os.path.join(PFX, name), exist_ok=True)
    rr = random.Random(hash(name) & 0xffff)
    for i in range(n):
        t = i / (n - 1)
        A, B, C, D = fn(i, t, rr)
        json.dump(fx_json(A, B, C, D), open(os.path.join(PFX, name, "f%02d.json" % i), "w"))


ease = lambda t: 1 - (1 - t) ** 3


def hit(i, t, r):
    k = (1 - t) ** 2
    return ((0.16 * k, 0.018 * k, 0.0, 0.0), (0.55 * max(0, 1 - i / 3), 0.04 + 1.1 * ease(t), 0.09 * k, 0.0),
            ((r.random() - .5) * 0.03 * k, (r.random() - .5) * 0.03 * k, 0.25 * k, 0.0), (1 - 0.04 * k, 0, 0, 0))
frames("sport_hit", 20, hit)


def ace(i, t, r):
    k = (1 - t) ** 1.5
    fade = 1 if t < 0.7 else (1 - (t - 0.7) / 0.3)
    return ((0.2 * max(0, 1 - i / 8), 0.02 * max(0, 1 - i / 6), -0.3 * fade, 0.0),
            (1.0 * max(0, 1 - i / 5), 0.03 + 1.3 * ease(min(1, i / 16)), 0.1 * max(0, 1 - i / 16), 1.6 * fade),
            ((r.random() - .5) * 0.025 * max(0, 1 - i / 10), (r.random() - .5) * 0.025 * max(0, 1 - i / 10), 0.85 * fade, i * 0.06),
            (1 - 0.05 * k, 0, 0, 0))
frames("sport_ace", 40, ace)


def near(i, t, r):
    s = math.sin(math.pi * t)
    return ((0.03 * s, 0.003 * s, -0.1 * s, 0.0), (0.12 * max(0, 1 - i / 4), 0, 0, 0.5 * s),
            (0, 0, 0.45 * s, i * 0.05), (1 - 0.02 * s, 0, 0, 0))
frames("sport_near", 20, near)


def splash(i, t, r):
    k = (1 - t) ** 2
    return ((0.06 * k, 0.012 * k, 0.2 * k, 0.0), (0.25 * max(0, 1 - i / 3), 0.05 + 0.9 * ease(t), 0.05 * k, 0),
            ((r.random() - .5) * 0.035 * k, (r.random() - .5) * 0.035 * k, -0.9 * k, 0), (1, 0.25 * k, 0, 0))
frames("sport_splash", 16, splash)

json.dump(fx_json((0.015, 0.002, 0.35, 0.085), (0, 0, 0, 0), (0, 0, -0.18, 0), (1, 0.28, 0, 0)), open(os.path.join(PFX, "sport_tension.json"), "w"))
print("sports ok")
