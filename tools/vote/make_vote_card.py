"""미니게임 투표 카드 (jurumarble:vote_card). python make_vote_card.py <assets/jurumarble>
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
}

# ---- 카드 몸통 텍스처 (흰색 바탕 → 서버가 색을 입힘). 1px 테두리 밝게, 안쪽 살짝 어둡게
fw, fh = 32, 44
im = Image.new("RGBA", (fw, fh), (205, 205, 205, 255)); d = ImageDraw.Draw(im)
d.rectangle((0, 0, fw - 1, fh - 1), outline=(255, 255, 255, 255), width=2)
d.rectangle((2, 2, fw - 3, fh - 3), outline=(235, 235, 235, 255), width=1)
for y in range(4, fh - 4):
    for x in range(4, fw - 4):
        v = 175 + int(20 * (1 - y / fh))
        im.putpixel((x, y), (v, v, v, 255))
im.save(os.path.join(TEX, "frame.png"))
# 옆면/가장자리 금색
Image.new("RGBA", (4, 4), (240, 190, 60, 255)).save(os.path.join(TEX, "edge.png"))
# 썸네일 둘레 검은 틀
Image.new("RGBA", (4, 4), (18, 14, 24, 255)).save(os.path.join(TEX, "inner.png"))


def placeholder(gid, name):
    p = os.path.join(TEX, gid.lower() + ".png")
    if os.path.exists(p) and Image.open(p).info.get("jm") != "placeholder":
        return   # 사람이 넣은 썸네일은 그대로 둠
    W, H = 256, 144
    img = Image.new("RGB", (W, H))
    px = img.load()
    for y in range(H):
        for x in range(W):
            t = y / H
            px[x, y] = (int(40 + 30 * t), int(36 + 20 * t), int(60 + 40 * t))
    d = ImageDraw.Draw(img)
    for x in range(-H, W, 22): d.line((x, H, x + H, 0), fill=(52, 46, 78), width=8)
    f = ImageFont.truetype(FONT, 30 if len(name) <= 7 else 22)
    d.text((W / 2, H / 2 - 12), name, font=f, fill=(255, 255, 255), anchor="mm", stroke_width=3, stroke_fill=(20, 10, 30))
    f2 = ImageFont.truetype(FONT, 16)
    d.text((W / 2, H / 2 + 26), "썸네일 자리", font=f2, fill=(190, 180, 220), anchor="mm")
    from PIL import PngImagePlugin
    meta = PngImagePlugin.PngInfo(); meta.add_text("jm", "placeholder")
    img.save(p, pnginfo=meta)


for gid, name in GAMES.items(): placeholder(gid, name)
placeholder("_unknown", "미니게임")

# ---- 모델: 카드 16 x 22 (가운데 8,8), 두께 1. 앞뒤 같은 모양 (돌려도 보임)
def face(tex, uv, tint=False):
    f = {"texture": "#" + tex, "uv": uv}
    if tint: f["tintindex"] = 0
    return f

def card_model(thumb):
    els = [
        {"from": [0, -3, 7.5], "to": [16, 19, 8.5], "faces": {
            "north": face("frame", [0, 0, 16, 16], True), "south": face("frame", [0, 0, 16, 16], True),
            "east": face("edge", [0, 0, 1, 16]), "west": face("edge", [0, 0, 1, 16]),
            "up": face("edge", [0, 0, 16, 1]), "down": face("edge", [0, 0, 16, 1])}},
    ]
    for z0, z1, side in ((7.3, 7.5, "north"), (8.5, 8.7, "south")):
        els.append({"from": [0.8, 8.2, z0], "to": [15.2, 17.4, z1], "faces": {side: face("inner", [0, 0, 16, 16])}})
        zz = (z0 - 0.05, z0) if side == "north" else (z1, z1 + 0.05)
        uv = [16, 0, 0, 16] if side == "south" else [0, 0, 16, 16]
        els.append({"from": [1.3, 8.7, zz[0]], "to": [14.7, 16.9, zz[1]], "faces": {side: face("thumb", uv)}})
    return {"textures": {"frame": "jurumarble:item/vote/frame", "edge": "jurumarble:item/vote/edge",
                         "inner": "jurumarble:item/vote/inner", "thumb": "jurumarble:item/vote/" + thumb,
                         "particle": "jurumarble:item/vote/edge"},
            "elements": els,
            "display": {"fixed": {"rotation": [0, 0, 0], "scale": [1, 1, 1]},
                        "gui": {"rotation": [0, 0, 0], "scale": [0.7, 0.7, 0.7]}}}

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
