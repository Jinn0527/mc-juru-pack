"""치장품 창 픽셀아트 스프라이트 (nine_slice). python make_ui.py <assets/jurumarble>"""
import json, os, random, sys
from PIL import Image

OUT = os.path.join(sys.argv[1], "textures/gui/sprites/ui")
os.makedirs(OUT, exist_ok=True)

def hx(s, a=255):
    s = s.lstrip("#"); return (int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16), a)

def save(name, img, border):
    img.save(os.path.join(OUT, name + ".png"))
    w, h = img.size
    if isinstance(border, tuple): border = {"left": border[0], "right": border[1], "top": border[2], "bottom": border[3]}
    json.dump({"gui": {"scaling": {"type": "nine_slice", "width": w, "height": h, "border": border}}},
              open(os.path.join(OUT, name + ".png.mcmeta"), "w"), indent=1)

def box(img, x0, y0, x1, y1, c):
    for y in range(y0, y1):
        for x in range(x0, x1):
            img.putpixel((x, y), c)

def frame(w, h, layers, fill, speck=None, corner=2, seed=1):
    """layers: 바깥부터 [(색, 두께)] / corner: 모서리 계단 깎기"""
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    i = 0
    for c, t in layers:
        for _ in range(t):
            box(img, i, i, w - i, h - i, c); i += 1
    box(img, i, i, w - i, h - i, fill)
    if speck:
        r = random.Random(seed)
        for y in range(i, h - i):
            for x in range(i, w - i):
                if r.random() < 0.07: img.putpixel((x, y), speck)
    for k in range(corner):           # 계단 모서리
        for (x, y) in [(k, 0), (0, k), (w - 1 - k, 0), (w - 1, k), (k, h - 1), (0, h - 1 - k), (w - 1 - k, h - 1), (w - 1, h - 1 - k)]:
            img.putpixel((x, y), (0, 0, 0, 0))
    return img

def bevel(img, x0, y0, x1, y1, hi, lo):
    """위/왼 밝게, 아래/오른 어둡게 (한 줄)"""
    for x in range(x0, x1): img.putpixel((x, y0), hi); img.putpixel((x, y1 - 1), lo)
    for y in range(y0, y1): img.putpixel((x0, y), hi); img.putpixel((x1 - 1, y), lo)

OUTL = hx("2B160C")
WOOD, WOOD_HI, WOOD_LO = hx("B8642C"), hx("DE8E4A"), hx("7C3D1A")
PAPER, PAPER_SP = hx("F1DDB0"), hx("E5CB98")

# 큰 판 (양피지 + 나무 테두리)
p = frame(48, 48, [(OUTL, 1), (WOOD, 5), (OUTL, 1)], PAPER, PAPER_SP, corner=3)
bevel(p, 1, 1, 47, 47, WOOD_HI, WOOD_LO)
bevel(p, 2, 2, 46, 46, WOOD_HI, WOOD_LO)
for x in range(8, 40, 6):  # 나무 결
    p.putpixel((x, 4), WOOD_LO); p.putpixel((x + 2, 43), WOOD_LO)
for y in range(8, 40, 6):
    p.putpixel((4, y), WOOD_LO); p.putpixel((43, y + 2), WOOD_LO)
save("panel", p, 9)

# 제목 현판
t = frame(32, 20, [(OUTL, 1), (WOOD, 2), (OUTL, 1)], hx("5A2E16"), hx("4E2812"), corner=2, seed=3)
bevel(t, 1, 1, 31, 19, WOOD_HI, WOOD_LO)
save("title", t, 5)

# 치장품 칸
def slot(fill, edge, hi, lo, speck, seed):
    s = frame(24, 24, [(OUTL, 1), (edge, 1)], fill, speck, corner=1, seed=seed)
    bevel(s, 2, 2, 22, 22, lo, hi)   # 안쪽으로 파인 느낌
    return s
save("slot", slot(hx("E2C690"), hx("9A5A2C"), hx("F4E2BA"), hx("B89060"), hx("D8BA82"), 5), 4)
save("slot_hover", slot(hx("F2DCA8"), hx("C07438"), hx("FFF0CC"), hx("C8A070"), hx("E8CC94"), 5), 4)
s = slot(hx("F6E0A0"), hx("F0B020"), hx("FFF4C8"), hx("D0A050"), hx("ECD088"), 5)
bevel(s, 1, 1, 23, 23, hx("FFD84A"), hx("F0B020"))
save("slot_sel", s, 4)
save("slot_lock", slot(hx("A89070"), hx("6A4428"), hx("B8A080"), hx("8A7050"), hx("9C8464"), 5), 4)

# 단추 (초록/빨강/회색) + 눌림 강조
def button(base, hi, lo, name):
    b = frame(32, 16, [(OUTL, 1)], base, corner=1)
    bevel(b, 1, 1, 31, 15, hi, lo)
    bevel(b, 2, 2, 30, 14, hi, lo)
    for x in range(3, 29): b.putpixel((x, 13), lo)
    save(name, b, 4)
button(hx("4E9A2E"), hx("7CCB4E"), hx("2E5E1A"), "btn_green")
button(hx("62B23A"), hx("98E064"), hx("3A7020"), "btn_green_hover")
button(hx("B0382C"), hx("E0604A"), hx("6E1C14"), "btn_red")
button(hx("C84838"), hx("F07A60"), hx("80241A"), "btn_red_hover")
button(hx("7A6A5A"), hx("948472"), hx("54483C"), "btn_off")

# 스크롤바
tr = frame(8, 16, [(OUTL, 1)], hx("6A3E20"), corner=0)
bevel(tr, 1, 1, 7, 15, hx("4A2812"), hx("8A5430"))
save("scroll_track", tr, 3)
def thumb(base, hi, lo, name):
    th = frame(8, 16, [(OUTL, 1)], base, corner=0)
    bevel(th, 1, 1, 7, 15, hi, lo)
    save(name, th, 3)
thumb(hx("C0302A"), hx("EE6050"), hx("7A1A14"), "scroll_thumb")
thumb(hx("DC4438"), hx("FF8068"), hx("8A2018"), "scroll_thumb_hover")

# 미리보기 받침 (어두운 안쪽 창)
pv = frame(24, 24, [(OUTL, 1), (hx("9A5A2C"), 1)], hx("5A3E2A"), hx("523826"), corner=1, seed=9)
bevel(pv, 2, 2, 22, 22, hx("3E2A1C"), hx("7A5638"))
save("preview", pv, 4)

# 구분선 (양 끝 말린 장식)
d = Image.new("RGBA", (24, 7), (0, 0, 0, 0))
L = hx("9A5A2C")
for x in range(6, 18): d.putpixel((x, 3), L)
for (x, y) in [(5, 3), (4, 2), (3, 1), (2, 1), (1, 2), (1, 3), (2, 4), (3, 4), (4, 3)]:
    d.putpixel((x, y), L); d.putpixel((23 - x, y), L)
save("divider", d, (7, 7, 0, 0))
# 자물쇠 아이콘 (9x10, 늘리기만)
lk = Image.new("RGBA", (9, 10), (0, 0, 0, 0))
G, GH, GL = hx("E8B830"), hx("FFE070"), hx("9A6A10")
for (x, y) in [(2,0),(3,0),(4,0),(5,0),(6,0),(1,1),(7,1),(1,2),(7,2),(1,3),(7,3)]: lk.putpixel((x, y), OUTL)
for (x, y) in [(2,1),(6,1),(2,2),(6,2),(2,3),(6,3)]: lk.putpixel((x, y), hx("B0B0B0"))
box(lk, 0, 4, 9, 10, OUTL); box(lk, 1, 5, 8, 9, G)
for x in range(1, 8): lk.putpixel((x, 5), GH); lk.putpixel((x, 8), GL)
lk.putpixel((4, 6), OUTL); lk.putpixel((4, 7), OUTL)
lk.save(os.path.join(OUT, "lock.png"))
print("ok", len(os.listdir(OUT)))
