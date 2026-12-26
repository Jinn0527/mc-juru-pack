"""Render two Korean end titles into the G/B channels of the hourglass film."""
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont

CAPTIONS = ("시간은 사라지는 게 아니라,", "즐거웠던 만큼 쌓인다.")
SCALE = 5
# The original typeface and its OFL are build inputs only.
FONT = Path(__file__).resolve().parent / "fonts/GowunBatang-Regular.ttf"


def typeset(text, size=67, tracking=5):
    font = ImageFont.truetype(str(FONT), size * SCALE)
    # Use one baseline and consistent whitespace. Punctuation hangs off the
    # line end so it doesn't visually pull the centered Hangul to the left.
    layer = Image.new("L", (1250*SCALE, 135*SCALE))
    pen = ImageDraw.Draw(layer)
    cursor = 10*SCALE
    for ch in text:
        if ch == " ":
            cursor += .38*size*SCALE
        else:
            if ch in ".,":
                cursor -= tracking*SCALE
            pen.text((round(cursor), 100*SCALE), ch, anchor="ls", fill=255,
                     font=font, stroke_width=1, stroke_fill=255)
            cursor += font.getlength(ch) + tracking*SCALE
    glyphs = layer.crop(layer.getbbox())
    return glyphs.resize((round(glyphs.width/SCALE), round(glyphs.height/SCALE)),
                         Image.Resampling.LANCZOS)


def masks():
    sky = Image.new("L", (1024, 480))
    for i, text in enumerate(CAPTIONS):
        ink = typeset(text)
        if ink.width > 995 or ink.height > 122:
            raise ValueError(f"End title exceeds safe area: {ink.size}")
        sky.paste(ink, (519 - ink.width//2, 80 + i*160 - ink.height//2))
    halo = sky.filter(ImageFilter.MaxFilter(5)).filter(ImageFilter.GaussianBlur(5.5))
    return Image.merge("RGB", (Image.new("L", sky.size), sky, halo))


if __name__ == "__main__":
    root = Path(__file__).resolve().parents[2]
    atlas = root / "client-mod/src/main/resources/assets/jurumarble_ui/textures/star/memories.png"
    with Image.open(atlas) as image:
        if image.size != (4096, 1920) or image.mode != "RGB":
            raise ValueError("Expected the 4 by 4 winter memories atlas")
        image.paste(masks(), (1024, 480))
        temp = atlas.with_suffix(".tmp.png")
        image.save(temp, compress_level=6)
    temp.replace(atlas)
