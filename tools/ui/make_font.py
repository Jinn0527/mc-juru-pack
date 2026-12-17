"""갈무리11 (Galmuri11, OFL) → 마크 비트맵 글꼴 (jurumarble:galmuri).
TTF 는 저장소에 안 넣음: https://cdn.jsdelivr.net/npm/galmuri@2.40.3/dist/Galmuri11.ttf
사용: python make_font.py Galmuri11.ttf LICENSE.txt <assets/jurumarble>
"""
import json, os, shutil, sys
from PIL import Image, ImageDraw, ImageFont

ttf, lic, out = sys.argv[1:4]
f = ImageFont.truetype(ttf, 12)
C = 16            # 칸 크기 (글자 1픽셀 = 화면 1칸)
TOP = 2           # 칸 위 여백: 악센트(À 등)가 위로 삐져도 옆 줄 칸을 침범하지 않게
COLS = 128
EMPTY = chr(0)    # 빈 칸
ranges = [(0x21, 0x7E), (0xA1, 0xFF), (0x2010, 0x2027), (0x2190, 0x2199), (0x2600, 0x266F),
          (0x3000, 0x303F), (0x3131, 0x318E), (0xAC00, 0xD7A3), (0xFF01, 0xFF5E)]
def shape(ch):
    m = f.getmask(ch, mode="1")
    return m.size, bytes(m)
NOTDEF = shape(chr(0x10FFFD))   # 글꼴에 없는 글자는 ⊠ 상자로 그려짐 → 빼야 기본 글꼴로 넘어감
chars = []
for a, b in ranges:
    for cp in range(a, b + 1):
        ch = chr(cp)
        m = f.getmask(ch, mode="1")
        if m.size[0] and m.getbbox() and shape(ch) != NOTDEF:
            chars.append(ch)
tex = os.path.join(out, "textures/font"); os.makedirs(tex, exist_ok=True)
providers = [{"type": "space", "advances": {" ": 5, chr(0x3000): 12}}]
SHEET = COLS * 32
for si in range(0, len(chars), SHEET):
    part = chars[si:si + SHEET]
    rows = (len(part) + COLS - 1) // COLS
    img = Image.new("RGBA", (COLS * C, rows * C), (0, 0, 0, 0))
    lines = []
    for r in range(rows):
        row = part[r * COLS:(r + 1) * COLS]
        row += [EMPTY] * (COLS - len(row))
        lines.append("".join(row))
        for c, ch in enumerate(row):
            if ch != EMPTY:   # 글자마다 따로 그려 칸 밖으로 나간 픽셀은 잘라냄 (옆 칸 침범 → 숫자 밑 점 생기던 문제)
                cell = Image.new("RGBA", (C, C), (0, 0, 0, 0))
                cd = ImageDraw.Draw(cell); cd.fontmode = "1"
                cd.text((0, TOP), ch, font=f, fill=(255, 255, 255, 255))
                img.paste(cell, (c * C, r * C))
    name = f"galmuri_{si // SHEET}.png"
    img.save(os.path.join(tex, name), optimize=True)
    providers.append({"type": "bitmap", "file": f"jurumarble:font/{name}", "height": C, "ascent": 7 + TOP, "chars": lines})
providers.append({"type": "reference", "id": "minecraft:default"})
os.makedirs(os.path.join(out, "font"), exist_ok=True)
json.dump({"providers": providers}, open(os.path.join(out, "font/galmuri.json"), "w", encoding="utf-8"))
# Keep the native pixel grid. Resampling a 16px cell to 11px drops Korean strokes.
small = []
for provider in providers:
    item = provider.copy()
    if item["type"] == "space":
        item["advances"] = {" ": 3, "　": 8}
    elif item["type"] == "bitmap":
        item.update(height=C, ascent=7 + TOP)
    small.append(item)
with open(os.path.join(out, "font/sanctuary.json"), "w", encoding="utf-8") as dest:
    json.dump({"providers": small}, dest, ensure_ascii=False)
shutil.copy(lic, os.path.join(out, "font/galmuri11-ofl-license.txt"))   # 마크 리소스 경로는 소문자만
print(len(chars), "glyphs", (len(chars) + SHEET - 1) // SHEET, "sheets")
