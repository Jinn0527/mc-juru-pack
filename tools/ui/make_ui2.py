"""몽실몽실 치장 상점 UI (4배 촘촘, 창에서 r=4 로 그림). python make_ui2.py <assets/jurumarble>"""
import json, math, os, sys
from PIL import Image, ImageDraw

OUT = os.path.join(sys.argv[1], "textures/gui/sprites/ui2")
os.makedirs(OUT, exist_ok=True)
R = 4      # 창 1칸 = 4픽셀
SS = 4     # 계단 없애려고 4배로 그린 뒤 줄임


def hx(s, a=255):
    s = s.lstrip("#"); return (int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16), a)


WHITE, BROWN, BROWN2 = hx("FFFFFF"), hx("8B5E3C"), hx("C9A27C")


def canvas(w, h):
    return Image.new("RGBA", (w * R * SS, h * R * SS), (0, 0, 0, 0))


def U(v): return v * R * SS


def rrect(img, x0, y0, x1, y1, rad, col):
    ImageDraw.Draw(img).rounded_rectangle([U(x0), U(y0), U(x1) - 1, U(y1) - 1], radius=U(rad), fill=col)


def finish(img, name, border=None, w=None, h=None):
    im = img.resize((img.width // SS, img.height // SS), Image.LANCZOS)
    im.save(os.path.join(OUT, name + ".png"))
    if border is not None:
        if isinstance(border, (int, float)): border = (border,) * 4
        b = {"left": int(border[0] * R), "right": int(border[1] * R), "top": int(border[2] * R), "bottom": int(border[3] * R)}
        json.dump({"gui": {"scaling": {"type": "nine_slice", "width": im.width, "height": im.height, "border": b}}},
                  open(os.path.join(OUT, name + ".png.mcmeta"), "w"))


def sticker(name, w, h, rad, fill, line=BROWN, lw=1.0, sw=1.6, border=None, shade=None, hi=None, rim=True):
    """흰 스티커 테두리 + 갈색 선 + 채움 (+ 아래 그림자 띠 / 위 하이라이트). rim=False 면 흰 테두리 없이 갈색 선부터"""
    img = canvas(w, h)
    if rim:
        rrect(img, 0, 0, w, h, rad, WHITE)
    else:
        sw = 0
    rrect(img, sw, sw, w - sw, h - sw, rad - sw, line)
    a = sw + lw
    rrect(img, a, a, w - a, h - a, rad - a, fill)
    if shade:   # 아래쪽 살짝 진한 띠 (볼록한 느낌)
        sh = canvas(w, h); rrect(sh, a, a, w - a, h - a, rad - a, shade)
        cut = canvas(w, h); rrect(cut, a, a, w - a, h - a - 1.6, rad - a, (0, 0, 0, 255))
        sh.putalpha(Image.eval(sh.getchannel("A"), lambda v: v))
        m = Image.eval(cut.getchannel("A"), lambda v: 255 - v)
        sh.putalpha(Image.composite(sh.getchannel("A"), Image.new("L", sh.size, 0), m))
        img.alpha_composite(sh)
    if hi:
        ImageDraw.Draw(img).rounded_rectangle([U(a + rad * 0.5), U(a + 1.0), U(w - a - rad * 0.5), U(a + 2.2)], radius=U(0.6), fill=hi)
    b = border if border is not None else rad + 2
    # 늘어나는 가운데 줄이 0이 되면 안 됨 (알약 모양은 위아래 가운데 1칸씩 남김)
    finish(img, name, (min(b, w / 2 - 1), min(b, w / 2 - 1), min(b, h / 2 - 1), min(b, h / 2 - 1)))


# 큰 판 (상점)
CREAM = hx("FFF4DE")
img = canvas(48, 48)
rrect(img, 0, 0, 48, 48, 12, WHITE); rrect(img, 2.2, 2.2, 45.8, 45.8, 10, BROWN); rrect(img, 3.4, 3.4, 44.6, 44.6, 9, CREAM)
d = ImageDraw.Draw(img)
for k in range(5):     # 안쪽 가는 점선 무늬 테두리
    pass
finish(img, "panel", 16)

# 구름 판 (미리보기): 안쪽 채움 모양(둥근 네모 + 테두리 위 동글 혹 12칸마다)을 정하고, 갈색 선/흰 테두리는 바깥으로 키움
def cloud_shape(img, grow, col):
    d = ImageDraw.Draw(img)
    S, P, E = 68, 12, 10.5
    rrect(img, E - grow, E - grow, S - E + grow, S - E + grow, 8 + grow, col)
    r = 4.6 + grow
    for c in range(4, S + 1, P):
        for (cx, cy) in ((c, E), (c, S - E), (E, c), (S - E, c)):
            if E - 1 <= c <= S - E + 1:
                d.ellipse([U(cx - r), U(cy - r), U(cx + r), U(cy + r)], fill=col)
img = canvas(68, 68)
cloud_shape(img, 3.6, WHITE)
cloud_shape(img, 1.3, BROWN)
cloud_shape(img, 0, hx("FFF8EA"))
finish(img, "cloud", 22)

# 탭 (알약)
sticker("tab", 40, 18, 9, hx("FFF8EC"), lw=1.0, sw=1.4, border=9, shade=hx("F3E3C8"), rim=False)
sticker("tab_hover", 40, 18, 9, hx("FFEBC8"), lw=1.0, sw=1.4, border=9, shade=hx("F4D9AA"), rim=False)
sticker("tab_sel", 40, 18, 9, hx("F9A65A"), line=hx("B8662E"), lw=1.0, sw=1.4, border=9, shade=hx("EE8E3C"), hi=hx("FFC890"), rim=False)

# 치장 칸
sticker("slot", 32, 32, 8, hx("FFFDF6"), line=BROWN2, lw=1.0, sw=1.2, border=10, shade=hx("F5E6CE"))
sticker("slot_hover", 32, 32, 8, hx("FFF3DA"), line=hx("D9A870"), lw=1.0, sw=1.2, border=10, shade=hx("F7DFB8"))
sticker("slot_sel", 32, 32, 8, hx("FFF0D2"), line=hx("F28C38"), lw=2.0, sw=1.2, border=10, shade=hx("FBDDB0"))
sticker("slot_lock", 32, 32, 8, hx("EEE4D6"), line=hx("CDB79E"), lw=1.0, sw=1.2, border=10, shade=hx("E3D6C4"))

# 단추
sticker("btn", 40, 20, 10, hx("FFA552"), line=hx("B8662E"), lw=1.2, sw=1.5, border=10, shade=hx("F28C38"), hi=hx("FFCB92"), rim=False)
sticker("btn_hover", 40, 20, 10, hx("FFB86E"), line=hx("B8662E"), lw=1.2, sw=1.5, border=10, shade=hx("F89A48"), hi=hx("FFDAB0"), rim=False)
sticker("btn_pink", 40, 20, 10, hx("F591A2"), line=hx("B85A6A"), lw=1.2, sw=1.5, border=10, shade=hx("E8798C"), hi=hx("FFC2CC"), rim=False)
sticker("btn_pink_hover", 40, 20, 10, hx("FAA6B4"), line=hx("B85A6A"), lw=1.2, sw=1.5, border=10, shade=hx("EE8A9C"), hi=hx("FFD4DB"), rim=False)
sticker("btn_off", 40, 20, 10, hx("DDD2C2"), line=hx("A89580"), lw=1.2, sw=1.5, border=10, shade=hx("CFC2AE"), rim=False)

# 해금 표시 꼬리표
sticker("tag_ok", 30, 12, 6, hx("E4F4CF"), line=hx("8DBA6A"), lw=0.8, sw=0.9, border=6)
sticker("tag_lock", 30, 12, 6, hx("FBE0DA"), line=hx("D08A80"), lw=0.8, sw=0.9, border=6)
sticker("pill", 30, 14, 7, hx("FFF8EC"), lw=0.9, sw=1.2, border=7, rim=False)

# 스크롤
sticker("track", 8, 24, 4, hx("F1E2C8"), line=BROWN2, lw=0.8, sw=0.8, border=4)
sticker("thumb", 8, 24, 4, hx("F9A65A"), line=hx("B8662E"), lw=0.8, sw=0.8, border=4, hi=hx("FFC890"))
sticker("thumb_hover", 8, 24, 4, hx("FFB873"), line=hx("B8662E"), lw=0.8, sw=0.8, border=4, hi=hx("FFD8A8"))

# 제목 꼬리표 (구멍 + 끈 느낌)
img = canvas(56, 22)
rrect(img, 0, 0, 56, 22, 7, hx("8B5E3C")); rrect(img, 1.4, 1.4, 54.6, 20.6, 5.8, hx("C48A5C"))   # 흰 테두리 없음
d = ImageDraw.Draw(img)
d.ellipse([U(5.5), U(8.5), U(10.5), U(13.5)], fill=hx("8B5E3C")); d.ellipse([U(6.5), U(9.5), U(9.5), U(12.5)], fill=hx("FFF4DE"))
d.rounded_rectangle([U(13), U(4.2), U(50), U(5.4)], radius=U(0.6), fill=hx("D8A276"))
finish(img, "title", (14, 9, 8, 8))

# 동그란 화살표 / 가운데 점
def round_btn(name, fill, kind):
    img = canvas(16, 16); d = ImageDraw.Draw(img)
    d.ellipse([0, 0, U(16) - 1, U(16) - 1], fill=BROWN)          # 흰 테두리 없음
    d.ellipse([U(1.2), U(1.2), U(14.8), U(14.8)], fill=fill)
    if kind == "l": d.polygon([(U(5), U(8)), (U(10), U(4.8)), (U(10), U(11.2))], fill=WHITE)
    if kind == "r": d.polygon([(U(11), U(8)), (U(6), U(4.8)), (U(6), U(11.2))], fill=WHITE)
    if kind == "o": d.ellipse([U(5.6), U(5.6), U(10.4), U(10.4)], fill=WHITE)
    finish(img, name)
for k in "lro":
    round_btn("rot_" + k, hx("F9A65A"), k)
    round_btn("rot_" + k + "_hover", hx("FFBE80"), k)

# 착용 표시 (주황 동그라미 + 흰 체크)
img = canvas(10, 10); d = ImageDraw.Draw(img)
d.ellipse([0, 0, U(10) - 1, U(10) - 1], fill=WHITE); d.ellipse([U(1), U(1), U(9), U(9)], fill=hx("F28C38"))
d.line([(U(3), U(5.2)), (U(4.5), U(6.8)), (U(7.2), U(3.6))], fill=WHITE, width=int(U(1.3)), joint="curve")
finish(img, "check")

# 자물쇠 (회색, 둥글둥글)
img = canvas(14, 16); d = ImageDraw.Draw(img)
d.rounded_rectangle([U(3.2), U(1), U(10.8), U(10)], radius=U(3.8), outline=hx("7A7068"), width=int(U(1.6)))
d.rounded_rectangle([U(1), U(6.5), U(13), U(15.5)], radius=U(2.5), fill=hx("7A7068"))
d.rounded_rectangle([U(1.8), U(7.3), U(12.2), U(14.7)], radius=U(2), fill=hx("B8B0A6"))
d.ellipse([U(5.8), U(9.2), U(8.2), U(11.6)], fill=hx("7A7068")); d.rectangle([U(6.6), U(11), U(7.4), U(13)], fill=hx("7A7068"))
finish(img, "lock")

# 반짝이 (장식)
img = canvas(10, 10); d = ImageDraw.Draw(img)
c = U(5)
d.polygon([(c, 0), (c + U(1.2), c - U(1.2)), (U(10), c), (c + U(1.2), c + U(1.2)), (c, U(10)), (c - U(1.2), c + U(1.2)), (0, c), (c - U(1.2), c - U(1.2))], fill=hx("FFD25A"))
finish(img, "sparkle")

# 옷걸이 아이콘 (미리보기 제목 옆)
img = canvas(14, 10); d = ImageDraw.Draw(img)
d.line([(U(1), U(8.5)), (U(7), U(4)), (U(13), U(8.5)), (U(1), U(8.5))], fill=BROWN, width=int(U(1.2)), joint="curve")
d.arc([U(5.6), U(0.4), U(8.6), U(3.4)], 180, 90, fill=BROWN, width=int(U(1.0)))
d.line([(U(7), U(3.2)), (U(7), U(4.2))], fill=BROWN, width=int(U(1.0)))
finish(img, "hanger")
print("ok", len(os.listdir(OUT)))
