"""Typeset the group-photo caption in the ceremony's own Gowun Batang font."""
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

HERE = Path(__file__).resolve().parent
OUTPUT = HERE.parents[1] / "client-mod/src/main/resources/assets/jurumarble_ui/textures/film/promise.png"
CAPTION = "우리, 다음에도 다시 여기서 만나자."


def main():
    font = ImageFont.truetype(str(HERE / "fonts/GowunBatang-Regular.ttf"), 92)
    layer = Image.new("RGBA", (1792, 192), (255, 246, 227, 0))
    pen = ImageDraw.Draw(layer)
    tracking = 3
    cursor = (layer.width - sum(font.getlength(c) + tracking for c in CAPTION) + tracking) / 2
    if cursor < 2:
        raise ValueError("Caption too wide for the safe area in ReunionFilm")
    for char in CAPTION:
        pen.text((cursor, layer.height // 2 - 2), char, font=font, fill=(255, 246, 227, 255),
                 anchor="lm", stroke_width=1, stroke_fill=(255, 246, 227, 255))
        cursor += font.getlength(char) + tracking
    OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    layer.save(OUTPUT, optimize=True)


if __name__ == "__main__":
    main()
