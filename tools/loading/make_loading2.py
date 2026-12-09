from PIL import Image, ImageDraw, ImageFilter
import math, random, sys
OUT, PREV, LOGO = sys.argv[1:4]
W, H = 1920, 1080; random.seed(7)
img = Image.new("RGB", (W, H)); px = img.load()
for y in range(H):
    t = y / H
    for x in range(W):
        d = math.hypot((x - W / 2) / W, (y - H * 0.42) / H)
        g = max(0, 1 - d * 2.0) ** 2
        px[x, y] = (int(12 + 10 * t + 40 * g), int(22 + 14 * t + 55 * g), int(52 + 30 * t + 85 * g))
img = img.convert("RGBA")
ov = Image.new("RGBA", (W, H), (0, 0, 0, 0)); d = ImageDraw.Draw(ov)
cols, rows, mx, my = 14, 8, 70, 60
cw, ch = (W - 2 * mx) / cols, (H - 2 * my) / rows
cells = [(i, 0) for i in range(cols)] + [(cols - 1, j) for j in range(1, rows)] + [(i, rows - 1) for i in range(cols - 2, -1, -1)] + [(0, j) for j in range(rows - 2, 0, -1)]
for k, (i, j) in enumerate(cells):
    x0, y0 = mx + i * cw + 6, my + j * ch + 6
    d.rounded_rectangle([x0, y0, x0 + cw - 12, y0 + ch - 12], radius=14, outline=(200, 225, 255, 40 if k % 3 else 70), width=3)
    d.rounded_rectangle([x0 + 4, y0 - 4, x0 + cw - 16, y0 + 8], radius=6, fill=(255, 255, 255, 55))  # 칸 위 눈
img.alpha_composite(ov)
snow = Image.new("RGBA", (W, H), (0, 0, 0, 0)); s = ImageDraw.Draw(snow)
for _ in range(420):
    x, y, r = random.uniform(0, W), random.uniform(0, H), random.choice([1.5, 2, 2.5, 3, 4])
    s.ellipse([x - r, y - r, x + r, y + r], fill=(255, 255, 255, random.randint(70, 200)))
img.alpha_composite(snow.filter(ImageFilter.GaussianBlur(0.8)))
logo = Image.open(LOGO).convert("RGBA")
lw = 1180; logo = logo.resize((lw, int(logo.height * lw / logo.width)), Image.LANCZOS)
lx, ly = (W - lw) // 2, int(H * 0.43 - logo.height / 2)
sh = Image.new("RGBA", (W, H), (0, 0, 0, 0))
blk = Image.new("RGBA", logo.size, (0, 0, 20, 255)); blk.putalpha(logo.split()[3].point(lambda v: v * 2 // 3))
sh.alpha_composite(blk, (lx + 10, ly + 18))
img.alpha_composite(sh.filter(ImageFilter.GaussianBlur(14)))
img.alpha_composite(logo, (lx, ly))
img.convert("RGB").save(OUT, optimize=True); img.convert("RGB").resize((960, 540)).save(PREV); print("ok")
