"""컬링 후처리 프레임 (shaders/post/curling_fx.fsh). 후처리 셰이더는 시간을 못 받아서 틱마다 값이 다른 json 을 서버가 갈아 끼움.
사용: python make_curl_fx.py <리소스팩>/assets/jurumarble

CurlConfig: A=(서리, 금반지름, 금세기, 번쩍) B=(흔들x, 흔들y, 차가운색, 물결) C=(물결반지름, 씨앗, 비네트, 흑백)
            D=(줌블러, 확대, 속도선, 속도선위상) E=(서리테두리, 빨간경고, 색번짐, 주변흐림)
            F=(레터박스, 스포트라이트, 와이프위치(<0 끔), 팀색물들이기) G=(팀색 r,g,b, 심장박동)

- curl_release  : 놓는 순간 가운데로 빨려드는 줌 블러 + 살짝 당김
- curl_slide    : 미끄러지는 동안 (서버가 매 틱 골라 씀) s<속도0~4>f<붓질0~4>w<경고0/1>p<위상0~3>
- curl_tee      : 하우스(티라인) 들어가는 순간 색 번짐 + 번쩍 (서버는 그동안 슬로모)
- curl_focus    : 하우스 안에서 멈추기 직전 (반복) 주변 흐림 + 심장 박동
- curl_wipe_r/b : 점수 내는 팀이 바뀜 → 팀색 빛 띠가 화면을 쓸고 감
- curl_measure  : 측정 탑뷰 스포트라이트 (마지막 장 유지)
- curl_plus     : 측정 +1 때 작은 번쩍
- curl_tension  : 마지막 스톤 (반복) 레터박스 + 차가운 색 + 서리 숨쉬기
- curl_win_r/b  : 승리 팀색 물들이기 + 고리 물결 + 번쩍
- curl_button, curl_near : 버튼 정중앙 / 1위 스톤 물결
"""
import json, math, os, shutil, sys

PFX = os.path.join(sys.argv[1], "post_effect")
RED, BLUE = (1.0, 0.27, 0.22), (0.28, 0.55, 1.0)
SEED = 3.7


def vecs(A=(0, 0, 0, 0), B=(0, 0, 0, 0), C=(0, SEED, 0, 0), D=(0, 1, 0, 0), E=(0, 0, 0, 0), F=(0, 0, -1, 0), G=(0, 0, 0, 0)):
    return [A, B, C, D, E, F, G]


def fx_json(vs, shader="curling_fx", block="CurlConfig"):
    r4 = lambda v: [round(float(x), 5) for x in v]
    return {"targets": {"swap": {}}, "passes": [
        {"vertex_shader": "minecraft:core/screenquad", "fragment_shader": "jurumarble:post/" + shader,
         "inputs": [{"sampler_name": "In", "target": "minecraft:main", "bilinear": True}], "output": "swap",
         "uniforms": {block: [{"name": "ABCDEFG"[i], "type": "vec4", "value": r4(v)} for i, v in enumerate(vs)]}},
        {"vertex_shader": "minecraft:core/screenquad", "fragment_shader": "minecraft:post/blit",
         "inputs": [{"sampler_name": "In", "target": "swap"}], "output": "minecraft:main",
         "uniforms": {"BlitConfig": [{"name": "ColorModulate", "type": "vec4", "value": [1.0, 1.0, 1.0, 1.0]}]}}]}


def fresh(name):
    shutil.rmtree(os.path.join(PFX, name), ignore_errors=True)
    os.makedirs(os.path.join(PFX, name))


def frames(name, n, fn, shader="curling_fx", block="CurlConfig"):
    fresh(name)
    for i in range(n):
        t = i / max(1, n - 1)
        json.dump(fx_json(fn(i, t), shader, block), open(os.path.join(PFX, name, "f%02d.json" % i), "w"))


ease = lambda t: 1 - (1 - t) ** 3
fade_out = lambda t, a=0.7: 1.0 if t < a else max(0.0, 1 - (t - a) / (1 - a))

for old in ("curl_hit", "curl_lose"):   # 안 씀
    shutil.rmtree(os.path.join(PFX, old), ignore_errors=True)

# 1. 놓는 순간
frames("curl_release", 10, lambda i, t: vecs(D=(0.09 * (1 - ease(t)), 1 - 0.07 * (1 - ease(t)), 0, 0), A=(0, 0, 0, 0.12 * max(0, 1 - i / 2))))

# 2. 미끄러지는 동안 (조합)
fresh("curl_slide")
for s in range(5):
    for f in range(5):
        for w in range(2):
            for p in range(4):
                pulse = 0.75 + 0.25 * math.sin(p * math.pi / 2)
                v = vecs(D=(0, 1, s / 4 * 0.9, p), E=(f / 4 * 0.85 * pulse, w * 0.55 * (0.7 + 0.3 * math.sin(p * math.pi / 2)), 0, 0))
                json.dump(fx_json(v), open(os.path.join(PFX, "curl_slide", "s%df%dw%dp%d.json" % (s, f, w, p)), "w"))

# 5. 하우스 들어가는 순간
frames("curl_tee", 14, lambda i, t: vecs(E=(0, 0, 0.018 * (1 - ease(t)), 0), A=(0, 0, 0, 0.22 * max(0, 1 - i / 3)), B=(0, 0, 0.3 * (1 - t), 0), C=(0, SEED, 0.3 * (1 - t), 0)))

# 6. 멈추기 직전 (반복): 쿵-쿵 박동에 맞춰 어두워지고 살짝 당김
def focus(i, t):
    beat = math.exp(-((t - 0.1) * 14) ** 2) + 0.6 * math.exp(-((t - 0.3) * 14) ** 2)
    return vecs(E=(0, 0, 0, 0.9), G=(0, 0, 0, 0.25 + 0.3 * beat), D=(0, 1 - 0.015 * beat, 0, 0))
frames("curl_focus", 24, focus)

# 7. 역전 와이프
for tag, c in (("r", RED), ("b", BLUE)):
    frames("curl_wipe_" + tag, 16, lambda i, t, c=c: vecs(F=(0, 0, -0.3 + 1.8 * t, 0), G=(c[0], c[1], c[2], 0)))

# 9. 측정 스포트라이트 (서서히 켜지고 마지막 장 유지) + +1 번쩍
frames("curl_measure", 10, lambda i, t: vecs(F=(0.07 * ease(t), 0.85 * ease(t), -1, 0)))
frames("curl_plus", 6, lambda i, t: vecs(A=(0, 0, 0, 0.3 * (1 - t))))   # 스포트라이트(측정) 위에 겹쳐서 번쩍만

# 10. 마지막 스톤 (반복)
def tension(i, t):
    s = 0.5 + 0.5 * math.sin(t * math.pi * 2)
    return vecs(A=(0.3 + 0.08 * s, 0, 0, 0), B=(0, 0, 0.35, 0), C=(0, SEED, 0.55, 0.3), F=(0.1, 0, -1, 0))
frames("curl_tension", 32, tension)

# 11. 승리 (팀색)
for tag, c in (("r", RED), ("b", BLUE)):
    frames("curl_win_" + tag, 50, lambda i, t, c=c: vecs(
        A=(0, 0, 0, 0.4 * max(0, 1 - i / 4)), B=(0, 0, 0, 0.5 * fade_out(t, 0.7)), C=((i % 25) / 25 * 1.5, SEED, 0.2, 0),
        F=(0, 0, -1, 0.7 * min(1, i / 6) * fade_out(t, 0.75)), G=(c[0], c[1], c[2], 0)))

# 버튼 / 1위 (예전 그대로)
frames("curl_button", 44, lambda i, t: vecs(A=(0, 0, 0, 0.55 * max(0, 1 - i / 4)), B=(0, 0, 0, 1.0 * fade_out(t, 0.75)), C=((i % 22) / 22 * 1.5, SEED, 0.25, 0)))
frames("curl_near", 24, lambda i, t: vecs(A=(0, 0, 0, 0.18 * max(0, 1 - i / 3)), B=(0, 0, 0, 0.7 * fade_out(t, 0.6)), C=(ease(t) * 1.3, SEED, 0.15, 0)))
# ===== 패배 (curl_end.fsh, EndConfig: A=(확대, 색빠짐, 소용돌이, 소용돌이반지름) B=(아이리스반지름, 바깥어둡기, 비네트, 배경늘어짐)) =====
# 서버 카메라가 VD0 → VD1 로 물러나는 동안 화면은 같은 비율로 당겨서 사람 크기는 그대로, 배경만 늘어남 (서버 CurlingGame 과 숫자 맞춤)
VD0, VD1, VN = 2.6, 7.0, 40
frames("curl_vertigo", VN, lambda i, t: [(VD0 / (VD0 + (VD1 - VD0) * t), 0.55 * t, 0, 1), (9, 0, 0.35 * t, 0.12 * t)], "curl_end", "EndConfig")

def drain(i, t):   # 위로 솟으며 하우스가 배수구처럼 돌고, 검은 원이 진 팀 쪽으로 조여 옴 (마지막 장 유지 = 깜깜)
    if t < 0.25: iris = 1.3
    elif t < 0.7: iris = 1.3 - (1.3 - 0.24) * ease((t - 0.25) / 0.45)
    elif t < 0.85: iris = 0.24
    else: iris = 0.24 * (1 - ease((t - 0.85) / 0.15))
    return [(1, 0.55 + 0.35 * t, 5.5 * ease(t), 0.95), (iris, 1, 0.4, 0)]
frames("curl_drain", 56, drain, "curl_end", "EndConfig")
# ===== 결정적 순간 (curl_show.fsh, ShowConfig: A=(만화경, 조각, 회전, 확대) B=(집중선, 안쪽반지름, 씨앗, 망점) C=(베기, 각도, 번쩍, 색빠짐) D=(빛줄기, 위상, 플레어, 반짝이) E=(색rgb, 물들이기)) =====
GOLD = (1.0, 0.78, 0.3)
Z4 = (0, 0, 0, 0)
def show(name, n, fn): frames(name, n, fn, "curl_show", "ShowConfig")

def kaleido(i, t):   # 버튼: 화면이 금빛 만화경으로 쪼개졌다가 돌면서 풀림
    m = 1.0 if t < 0.35 else max(0.0, 1 - ease((t - 0.35) / 0.65))
    return [(m, 6, t * 2.4, 1 - 0.05 * m), Z4, (0, 0, 0.3 * max(0, 1 - i / 3), 0), (0, t * 4, 0, 0.35 * m), (GOLD[0], GOLD[1], GOLD[2], 0.22 * m)]
show("curl_kaleido", 34, kaleido)

def manga(i, t):     # 1위 스톤: 만화 집중선 + 망점, 쾅 하고 살짝 당김
    f = fade_out(t, 0.6)
    return [(0, 6, 0, 1 - 0.07 * (1 - ease(min(1, t * 3)))), (0.85 * f, 0.22 + 0.08 * ease(t), float(i // 2), 0.35 * f), (0, 0, 0.35 * max(0, 1 - i / 2), 0), Z4, (1, 1, 1, 0)]
show("curl_manga", 26, manga)

for tag, c in (("r", RED), ("b", BLUE)):   # 역전: 화면이 비스듬히 베여 엇갈렸다가 붙음, 틈은 팀 색
    def slash(i, t, c=c):
        o = ease(min(1, t / 0.18)) if t < 0.18 else (1.0 if t < 0.55 else 1 - ease((t - 0.55) / 0.45))
        return [Z4, Z4, (o, 0.55, 0.45 * max(0, 1 - i / 2), 0.25 * o), Z4, (c[0], c[1], c[2], 0.15 * o)]
    show("curl_slash_" + tag, 22, slash)

for tag, c in (("r", RED), ("b", BLUE)):   # 승리: 위에서 쏟아지는 빛줄기 + 가로 플레어 + 반짝이 + 팀 색
    def win(i, t, c=c):
        f = fade_out(t, 0.8)
        return [Z4, Z4, (0, 0, 0.7 * max(0, 1 - i / 4), 0), (1.0 * f, t * 5, (0.5 + 0.25 * math.sin(t * 20)) * f, 0.9 * f), (c[0], c[1], c[2], 0.3 * f)]
    show("curl_glory_" + tag, 70, win)

for old in ("curl_wipe_r", "curl_wipe_b", "curl_win_r", "curl_win_b"):   # 예전 것 지움
    shutil.rmtree(os.path.join(PFX, old), ignore_errors=True)
# ===== 마지막 스톤 투구 (curl_deliver.fsh, DelConfig: A=(듀오톤, 색단계, 입자, 확대) B=(방향흐림, 각도, 선명반지름, 비네트) C=(셔터, 날개회전, 색빠짐, 번쩍) D=(팀색, 차가운색) E=(씨앗)) =====
# 서버 CurlingGame.delivery 와 길이 맞춤: 준비 20 · 킥 22 · 릴리스 20 (릴리스 12번째 장에서 셔터가 다 닫힘)
def deliver(name, n, fn): frames(name, n, fn, "curl_deliver", "DelConfig")
def foc(i, t):   # 준비: 터널 시야가 점점 좁아짐 + 심장 박동(0, 9번째 장)에 맞춰 살짝 당김
    beat = math.exp(-(i - 1) ** 2 / 2.0) + math.exp(-(i - 10) ** 2 / 2.0)
    return [(0, 0, 0.05, 1 - 0.05 * ease(t) - 0.02 * beat), (0, 0, 0, 0.55 + 0.25 * ease(t)), Z4, Z4,
            (i, 0.05 * ease(min(1, i / 5)), 0.34 - 0.1 * ease(t), 0.65)]
deliver("curl_del_a", 20, foc)
def kick(i, t):  # 킥: 터널이 풀리며 옆으로 끌리는 흐림
    return [(0, 0, 0.04 * (1 - t), 0.93 + 0.07 * ease(t)), (0.012 + 0.07 * t * t, 3.14159, 0.16, 0.8 - 0.4 * t), Z4, Z4, (i + 40, 0, 0, 0)]
deliver("curl_del_b", 22, kick)
def rel(i, t):   # 릴리스: 차갑게 멈춘 듯 → 손에서 떠나는 순간(12) 번쩍 + 툭 밀리는 줌 + 색 돌아옴
    flash = {12: 0.55, 13: 0.25, 14: 0.1}.get(i, 0)
    punch = 0.06 * (1 - ease((i - 12) / 6)) if 12 <= i <= 18 else 0
    cold = 0.55 if i < 12 else 0.0
    return [(0, 0, 0.05 if i < 12 else 0, 1 - punch), (0, 0, 0, 0.5 if i < 12 else 0.2 * (1 - t)), (0, 0, 0.35 if i < 12 else 0, flash), (1, 1, 1, cold), (i + 80, 0, 0, 0)]
deliver("curl_del_c", 20, rel)
for old in ("curl_del_a_r", "curl_del_a_b", "curl_del_b_r", "curl_del_b_b"):
    shutil.rmtree(os.path.join(PFX, old), ignore_errors=True)
print("curl fx ok")
