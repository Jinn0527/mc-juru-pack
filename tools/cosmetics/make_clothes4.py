"""옷 6벌 (한복, 빨간 체육복, 해적 옷, 요리사 옷, 바텐더 조끼, 죄수복). python make_clothes4.py <assets/jurumarble>
갑옷 층 텍스처 64x32. 칸 위치와 저장 방식은 make_clothes2.py 와 같음. 만든 뒤 make_clothes_icons.py 로 상점 아이콘을 다시 만들 것."""
import os, sys
HERE = os.path.dirname(os.path.abspath(__file__))
src = open(os.path.join(HERE, "make_clothes2.py"), encoding="utf-8").read()
exec(src[:src.index("# ---------------------------------------------------------------- 줄무늬 잠옷")])   # 도우미만 가져옴


def side(f): return f not in ("top", "bot")


# ---------------------------------------------------------------- 한복 (노랑 저고리 + 다홍 치마, 자주 깃·끝동, 분홍 고름)
YL, YL2, JJ, WH, GR, SK, SK2, SK3 = hx("F6DC7A"), hx("E8C860"), hx("9A2A5A"), hx("FFFFFF"), hx("E0407A"), hx("D93A3A"), hx("B82C2C"), hx("EE5A50")
def skirt(gx, y):
    return SK2 if gx % 3 == 0 else (SK3 if gx % 3 == 1 and y % 5 == 2 else SK)
def hanbok(f, x, y, w, gx, gy):
    if f == "top": return YL
    if f == "bot": return SK
    if y >= 5: return SK2 if y == 5 else skirt(gx, y)                      # 치마 (가슴 바로 아래부터), 치마허리 한 줄
    if f == "front":
        if (x, y) in ((3, 0), (4, 0)): return WH                           # 동정
        if (x, y) in ((2, 0), (3, 1), (4, 2), (5, 0), (4, 1)): return JJ   # 깃
        if (x, y) in ((5, 2), (5, 3), (5, 4), (6, 3), (6, 4)): return GR   # 고름
    return YL2 if (gx + gy) % 6 == 0 else YL
l1, l2 = new()
paint(l1, BODY, hanbok)
paint(l1, ARM, lambda f, x, y, w, gx, gy: JJ if (f == "bot" or (side(f) and y >= 10)) else (YL2 if (gx + gy) % 6 == 0 else YL))
paint(l2, LEG, lambda f, x, y, w, gx, gy: SK if f in ("top", "bot") else (SK2 if y == 11 else skirt(gx, y)))
save("hanbok", l1, l2)

# ---------------------------------------------------------------- 빨간 체육복 (흰 옆줄 두 줄, 지퍼, 흰 깃)
RD, RD2, WT, ZP, DK = hx("C8242C"), hx("A81A22"), hx("F4F4F4"), hx("D8D8DC"), hx("7A1218")
def track(f, x, y, w, gx, gy):
    if not side(f): return RD
    if y <= 1: return WT if y == 0 else RD2                                # 세운 깃
    if y == 11: return DK                                                  # 밑단 고무줄
    if f == "front":
        if x == 4: return ZP                                               # 지퍼
        if (x, y) in ((1, 3), (2, 3), (1, 4), (2, 4)): return WT           # 가슴 마크
    return RD2 if (gx * 3 + gy) % 9 == 0 else RD
def stripe2(f, x, y, w, gx, gy, cuff):
    if not side(f): return RD
    if y == 11: return cuff
    if f == "r" and x in (1, 3): return WT                                 # 바깥쪽 옆줄 두 줄
    return RD2 if (gx * 3 + gy) % 9 == 0 else RD
l1, l2 = new()
paint(l1, BODY, track)
paint(l1, ARM, lambda f, x, y, w, gx, gy: stripe2(f, x, y, w, gx, gy, DK))
paint(l2, LEG, lambda f, x, y, w, gx, gy: stripe2(f, x, y, w, gx, gy, DK))
save("tracksuit", l1, l2)

# ---------------------------------------------------------------- 해적 옷 (줄무늬 셔츠 + 갈색 조끼 + 허리띠, 남색 바지 + 장화)
PR, PW, VE, VE2, BE, GD, NV, NV2, BT, BT2 = hx("C83232"), hx("F2EEE4"), hx("5A3A22"), hx("6E4A2C"), hx("1A1410"), hx("F2C230"), hx("24304A"), hx("1C263C"), hx("3A2618"), hx("543A26")
def pirate(f, x, y, w, gx, gy):
    if f == "top": return VE
    if f == "bot": return NV
    if y in (8, 9): return GD if (f == "front" and x in (3, 4)) else BE    # 허리띠 + 금 버클
    if y >= 10: return NV
    if f != "front" or x in (0, 1, 6, 7): return VE2 if (gx + gy) % 5 == 0 else VE     # 조끼 (앞은 양옆만)
    return PR if y % 2 == 0 else PW                                        # 줄무늬 셔츠
l1, l2 = new()
paint(l1, BODY, pirate)
paint(l1, ARM, lambda f, x, y, w, gx, gy: (PR if y % 2 == 0 else PW) if (f == "top" or (side(f) and y <= 8)) else None)
paint(l2, LEG, lambda f, x, y, w, gx, gy: (BT if f == "bot" else NV) if not side(f) else
      (BT2 if y == 7 else BT) if y >= 7 else (NV2 if (gx + gy) % 4 == 0 else NV))
save("pirate", l1, l2)

# ---------------------------------------------------------------- 요리사 옷 (흰 더블 단추 + 빨간 스카프, 체크 바지)
CW, CW2, CB, CR, CR2, K1, K2, SH = hx("F6F6F2"), hx("E0E0DA"), hx("7C7C88"), hx("D62A2A"), hx("B01E1E"), hx("2A2A30"), hx("F0F0F0"), hx("16161A")
def chef(f, x, y, w, gx, gy):
    if not side(f): return CW
    if y <= 1 and (f != "front" or 1 <= x <= 6): return CR if y == 0 else CR2   # 목 스카프
    if f == "front":
        if (x, y) in ((3, 2), (4, 2)): return CR                           # 스카프 매듭
        if x in (2, 5) and y in (3, 5, 7, 9): return CB                    # 단추 두 줄
        if x == 3 and y >= 3: return CW2                                   # 여밈 선
    return CW2 if y == 11 else CW
l1, l2 = new()
paint(l1, BODY, chef)
paint(l1, ARM, lambda f, x, y, w, gx, gy: CW2 if (f == "bot" or (side(f) and y >= 10)) else CW)
paint(l2, LEG, lambda f, x, y, w, gx, gy: (SH if f == "bot" else K1) if not side(f) else SH if y >= 10 else (K1 if (x + y) % 2 == 0 else K2))
save("chef", l1, l2)

# ---------------------------------------------------------------- 바텐더 (흰 셔츠 + 검은 조끼 + 나비넥타이, 팔 밴드)
VK, VK2, VB, SW, SW2, BW, GB = hx("1E1E26"), hx("2E2E3A"), hx("3A3A4C"), hx("F4F4F4"), hx("DEDEE4"), hx("8E1A2A"), hx("E8B830")
def bartender(f, x, y, w, gx, gy):
    if f == "top": return SW
    if f == "bot": return VK
    if f == "front":
        if y <= 1 and 2 <= x <= 5: return BW if (y == 0 or x in (2, 5)) else hx("5E0E1A")     # 나비넥타이
        if (y == 2 and 2 <= x <= 5) or (y == 3 and 3 <= x <= 4): return SW                    # 조끼 V 사이로 셔츠
        if x == 4 and y in (5, 7, 9): return GB                                               # 금단추
        if x == 3 and y >= 4: return VK2
        return VK
    if f == "back": return VK2 if y == 8 else VB                           # 새틴 등판 + 조임 끈
    return VK
l1, l2 = new()
paint(l1, BODY, bartender)
paint(l1, ARM, lambda f, x, y, w, gx, gy: SW if not side(f) else VK if y == 4 else SW2 if y >= 10 else SW)   # 팔 밴드, 소매 끝
paint(l2, LEG, lambda f, x, y, w, gx, gy: hx("0C0C10") if (f == "bot" or (side(f) and y >= 10)) else (VK2 if (f in ("r", "l") and x == 2) else hx("16161C")))
save("bartender", l1, l2)

# ---------------------------------------------------------------- 죄수복 (흑백 가로 줄무늬 + 번호표)
PB, PWH, PG = hx("22222A"), hx("F0F0F0"), hx("C8C8CC")
def jail(f, x, y, w, gx, gy):
    if not side(f): return PWH
    if f == "front" and 4 <= x <= 6 and 2 <= y <= 3: return PB if (x, y) in ((4, 2), (6, 2), (5, 3)) else PWH    # 번호표
    return PB if y % 4 < 2 else (PG if (gx + gy) % 7 == 0 else PWH)
l1, l2 = new()
paint(l1, BODY, jail)
paint(l1, ARM, jail)
paint(l2, LEG, lambda f, x, y, w, gx, gy: PWH if not side(f) else (PB if (y + 2) % 4 < 2 else PWH))
save("prisoner", l1, l2)
print("ok")
