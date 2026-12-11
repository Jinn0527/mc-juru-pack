"""미니게임 투표 카드 (jurumarble:vote_card). python make_vote_card.py <assets/jurumarble> [blender_vote.py 출력폴더, 기본 tools/vote/bl]
- custom_model_data strings[0] = 미니게임 ID → 그 게임 썸네일 (textures/item/vote/<id 소문자>.png, 16:9, 예: anvil_rain.png)
- custom_model_data colors[0]  = 테두리 색 (서버가 룰렛 불빛도 이 색으로 바꿈)
썸네일은 지금 비워 둔 자리 그림 (게임 이름 + '썸네일 자리'). 실제 장면을 같은 이름으로 덮어쓰면 끝 (128x72 권장, 다른 크기도 됨).
이미 있는 썸네일 파일은 덮어쓰지 않음 (자리 그림만 새로 만듦).
"""
import json, os, sys
from PIL import Image, ImageDraw, ImageFont, ImageFilter

ROOT = sys.argv[1]
TEX = os.path.join(ROOT, "textures/item/vote"); MOD = os.path.join(ROOT, "models/item/vote"); ITM = os.path.join(ROOT, "items")
os.makedirs(TEX, exist_ok=True); os.makedirs(MOD, exist_ok=True)
FONT = "/usr/share/fonts/truetype/nanum/NanumSquareRoundB.ttf"

GAMES = {   # 서버 MiniGameVote.INFO 와 같은 ID
    "ANVIL_RAIN": "모루 비 피하기", "ARCHERY": "올림픽 양궁", "BOMB": "폭탄 돌리기", "CHICKENGAME": "치킨게임",
    "CHOSUNG": "초성 퀴즈", "COLOR_RUN": "컬러런", "HIDE_SEEK": "숨바꼭질", "HOLE_WALL": "벽 통과",
    "LIAR": "AI 라이어 게임", "MAFIA": "마피아 게임", "MICRO": "산타가 말하길", "MUGUNGHWA": "무궁화 꽃이 피었습니다",
    "SPLEEF": "스플리프", "TNT_RUN": "TNT 런", "TWENTY_Q": "AI 스무고개",
    "CURLING": "얼음 컬링", "MINI_GOLF": "미니골프", "GOLF": "필드 골프",
}

# ---- 카드 텍스처 (몸통은 밝은 무늬 → 서버가 색을 입힘)
import random
def tex(name, base, dots=(), p=0.15, seed=0, grad=0.0):
    r = random.Random(seed)
    hx = lambda h: tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))
    im = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            c = hx(r.choice(dots)) if dots and r.random() < p else hx(base)
            k = (y - 7.5) / 7.5 * grad
            im.putpixel((x, y), tuple(max(0, min(255, int(v - 40 * k))) for v in c) + (255,))
    im.save(os.path.join(TEX, name + ".png"))

tex("vbody", "E6E6E6", ["FFFFFF", "D2D2D2"], p=0.18, seed=201, grad=0.3)
tex("vgold", "F5C232", ["FFD860", "E8B428", "FFF0A0"], p=0.15, seed=202, grad=0.4)
tex("vrim", "B07818", ["C88C20", "8C5C10"], p=0.2, seed=203)
tex("vplate", "17132E", ["1F1A3E", "120F24"], p=0.25, seed=204)
tex("vgem", "D8102A", ["FF5A6A", "A00818"], p=0.25, seed=205)
tex("vgem2", "4CB8FF", ["9CDCFF", "2C90E0"], p=0.25, seed=206)
for old in ("frame.png", "edge.png", "inner.png"):
    if os.path.exists(os.path.join(TEX, old)): os.remove(os.path.join(TEX, old))


# ---- 갈무리11 픽셀 글꼴 (팩의 jurumarble:galmuri 비트맵 그대로) 로 글씨 그리기
_GLYPH = {}
for _p in json.load(open(os.path.join(ROOT, "font/galmuri.json")))["providers"]:
    if _p["type"] != "bitmap": continue
    _im = Image.open(os.path.join(ROOT, "textures", _p["file"].split(":")[1] )).convert("RGBA")
    _cw, _ch = _im.width // len(_p["chars"][0]), _im.height // len(_p["chars"])
    for _r, _row in enumerate(_p["chars"]):
        for _c, _chr in enumerate(_row):
            if _chr in _GLYPH: continue
            g = _im.crop((_c * _cw, _r * _ch, (_c + 1) * _cw, (_r + 1) * _ch))
            bb = g.getchannel("A").getbbox()
            _GLYPH[_chr] = (g, (bb[2] if bb else _cw // 3))


def gtext(img, cx, cy, text, scale, fill, outline=None):
    """가운데 (cx, cy) 에 픽셀 글씨. 글자 사이 1px, 공백 5px (글꼴 json 과 같음)"""
    widths = [(_GLYPH[ch][1] + 1) if ch in _GLYPH else 5 for ch in text]
    w = (sum(widths) - 1) * scale
    h = 16 * scale
    canvas = Image.new("RGBA", (w + 4 * scale, h + 4 * scale), (0, 0, 0, 0))
    x = 2 * scale
    for ch, cw in zip(text, widths):
        if ch in _GLYPH:
            g = _GLYPH[ch][0].resize((16 * scale, 16 * scale), Image.NEAREST)
            col = Image.new("RGBA", g.size, fill); col.putalpha(g.getchannel("A"))
            canvas.alpha_composite(col, (x, 2 * scale))
        x += cw * scale
    if outline:
        a = canvas.getchannel("A")
        from PIL import ImageFilter
        ring = a.filter(ImageFilter.MaxFilter(2 * scale + 1))
        out = Image.new("RGBA", canvas.size, outline); out.putalpha(ring)
        out.alpha_composite(canvas); canvas = out
    bb = canvas.getchannel("A").getbbox() or (0, 0, 1, 1)
    canvas = canvas.crop(bb)
    img.alpha_composite(canvas, (int(cx - canvas.width / 2), int(cy - canvas.height / 2)))


def placeholder(gid, name):
    p = os.path.join(TEX, gid.lower() + ".png")
    if os.path.exists(p) and Image.open(p).info.get("jm") != "placeholder":
        return   # 사람이 넣은 썸네일은 그대로 둠
    W, H = 256, 144
    img = Image.new("RGBA", (W, H))
    px = img.load()
    for y in range(H):
        for x in range(W):
            t = y / H
            px[x, y] = (int(40 + 30 * t), int(36 + 20 * t), int(60 + 40 * t), 255)
    d = ImageDraw.Draw(img)
    for x in range(-H, W, 22): d.line((x, H, x + H, 0), fill=(52, 46, 78, 255), width=8)
    gtext(img, W / 2, H / 2 - 12, name, 3 if len(name) <= 6 else 2, (255, 255, 255, 255), (20, 10, 30, 255))
    gtext(img, W / 2, H / 2 + 30, "썸네일 자리", 1, (190, 180, 220, 255))
    from PIL import PngImagePlugin
    meta = PngImagePlugin.PngInfo(); meta.add_text("jm", "placeholder")
    img.convert("RGB").save(p, pnginfo=meta)


for gid, name in GAMES.items(): placeholder(gid, name)
placeholder("_unknown", "미니게임")

# ---- 모델: blender_vote.py 결과 (장식 카드) + 창 안에 썸네일 판 (앞뒤)
BL = sys.argv[2] if len(sys.argv) > 2 else os.path.join(os.path.dirname(os.path.abspath(__file__)), "bl")
ELS = json.load(open(os.path.join(BL, "vote_card_elements.json")))
for e in ELS:
    for f in e["faces"].values():
        if f["texture"] == "#vbody": f["tintindex"] = 0


def card_model(thumb):
    els = [dict(e) for e in ELS]
    els.append({"from": [1.7, 8.7, 7.45], "to": [14.3, 16.9, 7.45], "faces": {"north": {"texture": "#thumb", "uv": [0, 0, 16, 16]}}})
    els.append({"from": [1.7, 8.7, 8.55], "to": [14.3, 16.9, 8.55], "faces": {"south": {"texture": "#thumb", "uv": [16, 0, 0, 16]}}})
    t = {k: "jurumarble:item/vote/" + k for k in ("vbody", "vgold", "vrim", "vplate", "vgem", "vgem2")}
    t["thumb"] = "jurumarble:item/vote/" + thumb
    t["particle"] = t["vgold"]
    return {"textures": t, "elements": els,
            "display": {"fixed": {"rotation": [0, 0, 0], "scale": [1, 1, 1]},
                        "gui": {"rotation": [0, 0, 0], "scale": [0.6, 0.6, 0.6]}}}

cases = []
for gid in list(GAMES) + ["_unknown"]:
    json.dump(card_model(gid.lower()), open(os.path.join(MOD, "card_" + gid.lower() + ".json"), "w"))
    if gid != "_unknown":
        cases.append({"when": gid, "model": {"type": "minecraft:model", "model": "jurumarble:item/vote/card_" + gid.lower(),
                                              "tints": [{"type": "minecraft:custom_model_data", "index": 0, "default": 7349440}]}})
json.dump({"model": {"type": "minecraft:select", "property": "minecraft:custom_model_data", "index": 0, "cases": cases,
                     "fallback": {"type": "minecraft:model", "model": "jurumarble:item/vote/card__unknown",
                                  "tints": [{"type": "minecraft:custom_model_data", "index": 0, "default": 7349440}]}}},
          open(os.path.join(ITM, "vote_card.json"), "w"), indent=1)
print("vote_card", len(cases), "games")
