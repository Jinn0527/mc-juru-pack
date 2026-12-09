"""갈무리11 (Galmuri11, OFL) → 마크 비트맵 글꼴 (jurumarble:galmuri).
TTF 는 저장소에 안 넣음: https://cdn.jsdelivr.net/npm/galmuri@2.40.3/dist/Galmuri11.ttf
사용: python make_font.py Galmuri11.ttf LICENSE.txt <assets/jurumarble>
"""
import json, os, shutil, sys
from PIL import Image, ImageDraw, ImageFont

ttf, lic, out = sys.argv[1:4]
f = ImageFont.truetype(ttf, 12)
C = 14            # 칸 크기 (글자 1픽셀 = 화면 1칸)
COLS = 128
ranges = [(0x21, 0x7E), (0xA1, 0xFF), (0x2010, 0x2027), (0x2190, 0x2199), (0x2600, 0x266F),
          (0x3000, 0x303F), (0x3131, 0x318E), (0xAC00, 0xD7A3), (0xFF01, 0xFF5E)]
chars = []
for a, b in ranges:
    for cp in range(a, b + 1):
        ch = chr(cp)
        m = f.getmask(ch, mode="1")
        if m.size[0] and m.getbbox():
            chars.append(ch)
tex = os.path.join(out, "textures/font"); os.makedirs(tex, exist_ok=True)
providers = [{"type": "space", "advances": {" ": 5, "　": 12}}]
SHEET = COLS * 32
for si in range(0, len(chars), SHEET):
    part = chars[si:si + SHEET]
    rows = (len(part) + COLS - 1) // COLS
    img = Image.new("RGBA", (COLS * C, rows * C), (0, 0, 0, 0))
    d = ImageDraw.Draw(img); d.fontmode = "1"
    lines = []
    for r in range(rows):
        row = part[r * COLS:(r + 1) * COLS]
        row += ["\u0000"] * (COLS - len(row))
        lines.append("".join(row))
        for c, ch in enumerate(row):
            if ch != "\u0000":
                d.text((c * C, r * C - 0), ch, font=f, fill=(255, 255, 255, 255))
    name = f"galmuri_{si // SHEET}.png"
    img.save(os.path.join(tex, name), optimize=True)
    providers.append({"type": "bitmap", "file": f"jurumarble:font/{name}", "height": C, "ascent": 7, "chars": lines})
providers.append({"type": "reference", "id": "minecraft:default"})
os.makedirs(os.path.join(out, "font"), exist_ok=True)
json.dump({"providers": providers}, open(os.path.join(out, "font/galmuri.json"), "w", encoding="utf-8"))
shutil.copy(lic, os.path.join(out, "font/Galmuri11-OFL-LICENSE.txt"))
print(len(chars), "glyphs", (len(chars) + SHEET - 1) // SHEET, "sheets")
