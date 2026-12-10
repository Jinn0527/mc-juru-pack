"""썸네일 합치기. python make_thumb.py <overlay.png> <출력.png> [게임장면.png]
- overlay.png : blender_thumb.py 렌더 (로고 + 아이템, 배경 투명)
- 게임장면을 안 주면 회색 체크무늬 + '게임 장면 자리' 로 빈 틀을 만듦 (나중에 장면만 넣어서 다시 돌리면 됨)
출력은 1280x720 (유튜브). 같은 이름에 _layer.png 로 '장면 위에 얹을 판' (투명) 도 같이 저장 → 포토샵 등에서 장면 위에 얹어도 됨.
"""
import sys, os
from PIL import Image, ImageDraw, ImageFilter, ImageFont

OV, OUT = sys.argv[1], sys.argv[2]
SHOT = sys.argv[3] if len(sys.argv) > 3 else None
W, H = 1280, 720
FONT_B = "/usr/share/fonts/truetype/nanum/NanumSquareRoundB.ttf"
FONT_EB = "/usr/share/fonts/truetype/nanum/NanumSquareB.ttf"


def cover(im, w, h):
    """비율 유지하며 꽉 채우고 가운데 자르기"""
    s = max(w / im.width, h / im.height)
    im = im.resize((round(im.width * s), round(im.height * s)), Image.LANCZOS)
    x, y = (im.width - w) // 2, (im.height - h) // 2
    return im.crop((x, y, x + w, y + h))


# ---- 배경 (게임 장면 또는 빈 틀)
if SHOT:
    bg = cover(Image.open(SHOT).convert("RGB"), W, H)
    # 살짝 선명 + 채도
    from PIL import ImageEnhance
    bg = ImageEnhance.Color(bg).enhance(1.18)
    bg = ImageEnhance.Contrast(bg).enhance(1.06)
    bg = bg.filter(ImageFilter.UnsharpMask(radius=2, percent=60, threshold=2))
    bg = bg.convert("RGBA")
else:
    bg = Image.new("RGBA", (W, H), (120, 120, 120, 255))
    d = ImageDraw.Draw(bg)
    for y in range(0, H, 40):
        for x in range(0, W, 40):
            if (x // 40 + y // 40) % 2: d.rectangle((x, y, x + 39, y + 39), fill=(140, 140, 140, 255))
    f = ImageFont.truetype(FONT_B, 40)
    d.text((W * 0.22, H * 0.8), "게임 장면 자리", font=f, fill=(230, 230, 230, 255), anchor="mm")

# ---- 장면 위에 얹을 판 (투명 레이어)
layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))

# 글씨 잘 보이게: 왼쪽 위에서 퍼지는 어두운 그림자 + 아래쪽 어둡게 + 가장자리 비네트
shade = Image.new("L", (W, H), 0)
sd = ImageDraw.Draw(shade)
sd.ellipse((-420, -380, 820, 420), fill=170)
shade = shade.filter(ImageFilter.GaussianBlur(120))
bottom = Image.linear_gradient("L").resize((W, H))   # 위 0 → 아래 255
bottom = bottom.point(lambda v: max(0, int((v - 150) * 1.2)))
vign = Image.radial_gradient("L").resize((W, H)).point(lambda v: max(0, int((v - 150) * 0.9)))
from PIL import ImageChops
mask = ImageChops.lighter(ImageChops.lighter(shade, bottom), vign)
dark = Image.new("RGBA", (W, H), (10, 4, 20, 255))
dark.putalpha(mask)
layer.alpha_composite(dark)

# 아이템 뒤 은은한 금빛
ov = Image.open(OV).convert("RGBA").resize((W, H), Image.LANCZOS)
glow_a = ov.getchannel("A").filter(ImageFilter.GaussianBlur(18)).point(lambda v: int(v * 0.55))
glow = Image.new("RGBA", (W, H), (255, 190, 60, 255)); glow.putalpha(glow_a)
layer.alpha_composite(glow)
# 또렷한 검은 그림자 (아래로 살짝)
sh_a = ov.getchannel("A").filter(ImageFilter.GaussianBlur(6)).point(lambda v: int(v * 0.6))
sh = Image.new("RGBA", (W, H), (0, 0, 0, 255)); sh.putalpha(sh_a)
layer.alpha_composite(sh, (6, 10))
layer.alpha_composite(ov)

# ---- 부제 띠: "마크 술자리 보드게임" (로고 아래, 살짝 기울임)
def ribbon(text, size, fill, fg, pad=(26, 12)):
    f = ImageFont.truetype(FONT_EB, size)
    l, t, r, b = f.getbbox(text)
    w, h = r - l + pad[0] * 2, b - t + pad[1] * 2
    im = Image.new("RGBA", (w + 20, h + 20), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    d.rounded_rectangle((10 + 5, 10 + 6, 10 + w + 5, 10 + h + 6), radius=h // 2, fill=(0, 0, 0, 150))
    d.rounded_rectangle((10, 10, 10 + w, 10 + h), radius=h // 2, fill=fill, outline=(255, 255, 255, 255), width=4)
    d.text((10 + pad[0] - l, 10 + pad[1] - t), text, font=f, fill=fg)
    return im

rb = ribbon("마크 술자리 보드게임", 46, (215, 30, 45, 255), (255, 255, 255, 255)).rotate(3, expand=True, resample=Image.BICUBIC)
layer.alpha_composite(rb, (130, 268))
tag = ribbon("8인 파티 · 미니게임 · 황금열쇠", 28, (255, 205, 40, 255), (60, 20, 0, 255), pad=(20, 9)).rotate(3, expand=True, resample=Image.BICUBIC)
layer.alpha_composite(tag, (160, 360))

base, ext = os.path.splitext(OUT)
layer.save(base + "_layer.png")
bg.alpha_composite(layer)
bg.convert("RGB").save(OUT, quality=95)
print("OK", OUT, base + "_layer.png")
