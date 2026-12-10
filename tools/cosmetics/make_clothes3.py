"""파티 옷 4벌 (스팽글 재킷, 파티 드레스, 아이돌 무대 의상, 곰돌이 옷). python make_clothes3.py <assets/jurumarble>
갑옷 층 텍스처 64x32. 칸 위치와 저장 방식은 make_clothes2.py 와 같음."""
import os, random, sys
HERE = os.path.dirname(os.path.abspath(__file__))
src = open(os.path.join(HERE, "make_clothes2.py"), encoding="utf-8").read()
exec(src[:src.index("# ---------------------------------------------------------------- 줄무늬 잠옷")])   # 도우미만 가져옴 (옷 3벌은 안 만듦)
r = random.Random(11)

# ---------------------------------------------------------------- 반짝이 스팽글 재킷 + 검은 바지
G1, G2, G3, SP, BK, BK2 = hx("E8B830"), hx("C8961C"), hx("FFE27A"), hx("FFFFFF"), hx("18181C"), hx("2A2A30")
spark = {}
def sequin(gx, gy):
    if (gx, gy) not in spark:
        v = r.random()
        spark[(gx, gy)] = SP if v < 0.06 else G3 if v < 0.3 else G2 if v < 0.55 else G1
    return spark[(gx, gy)]
def jacket(f, x, y, w, gx, gy):
    if f == "front" and 3 <= x <= 4: return BK2 if y % 4 else BK          # 안에 검은 셔츠
    if f == "front" and x in (2, 5) and y <= 5: return G2                 # 라펠
    return sequin(gx, gy)
l1, l2 = new()
paint(l1, BODY, jacket)
paint(l1, ARM, lambda f, x, y, w, gx, gy: BK if (f != "top" and y == 11) else sequin(gx, gy))
paint(l2, LEG, lambda f, x, y, w, gx, gy: G1 if (f in ("r", "l") and x == 1) else BK)
save("sequin_jacket", l1, l2)

# ---------------------------------------------------------------- 빨간 파티 드레스 (리본 벨트, 퍼프 소매, 무릎 위 치마)
RD, RD2, RD3, PK, PK2 = hx("D81E3C"), hx("B0142E"), hx("F04A64"), hx("FFB0C8"), hx("F088A8")
def dress(f, x, y, w, gx, gy):
    if y in (6, 7) and f not in ("top", "bot"):                          # 리본 벨트
        if f == "front" and 2 <= x <= 5: return PK2 if x in (3, 4) else PK   # 앞 리본 매듭
        return PK
    return RD3 if (gx * 7 + gy * 3) % 11 == 0 else RD
l1, l2 = new()
paint(l1, BODY, dress)
paint(l1, ARM, lambda f, x, y, w, gx, gy: None if (f == "bot" or (f != "top" and y >= 3)) else (RD2 if y == 2 else RD))
paint(l2, LEG, lambda f, x, y, w, gx, gy: (RD if f == "top" else (RD2 if y == 5 else dress(f, x, y + 8, w, gx, gy))) if y <= 5 else None)
save("party_dress", l1, l2)

# ---------------------------------------------------------------- 아이돌 무대 의상 (흰 재킷, 금단추 두 줄, 금 견장)
WH, WH2, GD, GD2, NV = hx("F6F6FA"), hx("DCDCE6"), hx("F2C230"), hx("C89A18"), hx("22264A")
def idol(f, x, y, w, gx, gy):
    if f in ("top", "bot"): return WH
    if y == 11: return GD                                                 # 금색 밑단
    if f == "front":
        if y == 0: return GD                                              # 금 깃
        if x in (2, 5) and y % 3 == 1: return GD                          # 금단추 두 줄
        if 3 <= x <= 4: return WH2
    return WH
l1, l2 = new()
paint(l1, BODY, idol)
paint(l1, ARM, lambda f, x, y, w, gx, gy: GD if f == "top" else (GD2 if (y == 0 and f != "bot") else (GD if (f != "bot" and y == 1 and x % 2 == 0) else (GD if y == 10 else WH))))
paint(l2, LEG, lambda f, x, y, w, gx, gy: GD if (f in ("r", "l") and x == 1) else (NV if y >= 11 else WH))
save("idol_stage", l1, l2)

# ---------------------------------------------------------------- 곰돌이 옷 (갈색, 배는 밝게, 손발 진하게, 꼬리)
BR, BR2, TAN, PAW = hx("8A5A34"), hx("7A4C2A"), hx("D8B080"), hx("5A3A20")
def fur(gx, gy): return BR2 if (gx * 5 + gy * 3) % 7 == 0 else BR
def bear(f, x, y, w, gx, gy):
    if f == "front" and 2 <= x <= 5 and 2 <= y <= 10 and not ((x in (2, 5)) and y in (2, 10)): return TAN    # 배
    if f == "back" and 3 <= x <= 4 and 9 <= y <= 10: return TAN           # 꼬리
    return fur(gx, gy)
l1, l2 = new()
paint(l1, BODY, bear)
paint(l1, ARM, lambda f, x, y, w, gx, gy: PAW if (y >= 10 or f == "bot") else fur(gx, gy))
paint(l2, LEG, lambda f, x, y, w, gx, gy: PAW if (y >= 10 or f == "bot") else fur(gx, gy))
save("bear_onesie", l1, l2)
print("ok")
