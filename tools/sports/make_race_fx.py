"""달리기 경주 후처리 프레임 (shaders/post/race_fx.fsh). 후처리 셰이더는 시간을 못 받아서 틱마다 값이 다른 json 을 서버가 갈아 끼움.
사용: python make_race_fx.py <리소스팩>/assets/jurumarble

RaceConfig: A=(흔들x, 흔들y, 확대, 번쩍) B=(반전, RGB갈라짐, 레인띠, 띠위상) C=(그림자, 사진판독, 슬릿위치(<0 끔), 화면돌기)
            D=(좌우바꾸기, 겹쳐보임, 물결, 눈꺼풀) E=(색 r,g,b, 물들이기) F=(컷인 어둡기, 금빛 선, 띠 기울기, 띠 반높이)
            G=(집중선, 집중선 위상, 모자이크 칸 px, 망점 만화) H=(열화상, 미니어처, 심장박동, TV 중계) I=(잔상 블러, 방향 x, 방향 y, TV 위상)
- race_overtake : 역전. 만화 집중선 + 쿵 확대
- race_comic    : 방해 특수기 맞은 직후 0.5초 정지. 망점 만화 한 컷
- race_mosaic   : 순간이동. 화면이 네모 칸으로 부서졌다 다시 모임
- race_sprint   : 막판 스퍼트. 망원 열화상
- race_mini     : 출발 전 트랙 소개. 미니어처(틸트시프트)
- race_heart    : 결승 앞 접전. 두근 박자로 붉은 테두리 + 쿵쿵
- race_replay   : 사진 판독 전 다시보기. TV 중계 화면
- race_iso      : 1등 골인. 1등과 같은 거리만 컬러, 나머지 흑백 (따로 셰이더 race_iso, 깊이 버퍼 씀)
- race_cutin  : 특수기 컷인. 비스듬한 띠 바깥이 어두워지고 금빛 선 두 줄이 양쪽에서 그어짐 (서버 RaceGame.CUT 와 길이 맞춤)

- race_start  : 출발 총성. 화면이 레인 8줄로 갈라져 어긋났다가 제자리로 + 번쩍
- race_giant  : 정장 거인 등장. 위에서 그림자가 드리우고, 착지하는 순간 쿵 흔들림
- race_zap    : 번개. 해골 번쩍(엑스레이)에 맞춰 파란 음화 깜빡 + 덜덜 떨림
- race_slip   : 바나나. 화면이 휘청 돌았다가 돌아옴
- race_rocket : 로켓. 주황빛 + RGB 떨림 + 레인 띠 떨림
- race_nap    : 낮잠. 눈꺼풀이 위아래에서 스르르 감겼다 번쩍 뜸
- race_swap   : 순간이동. 화면 왼쪽 반과 오른쪽 반이 밀려 자리를 바꾸고 보라 이음매
- race_drunk  : 술. 겹쳐 보임 + 물결
- race_photo  : 결승 사진 판독. 세피아 + 슬릿 스캔 + 빨간 판독선 (마지막 장 유지)
- race_win    : 1등. 금빛 + 레인 띠가 물결치며 춤
"""
import json, math, os, shutil, sys

PFX = os.path.join(sys.argv[1], "post_effect")


def vecs(A=(0, 0, 1, 0), B=(0, 0, 0, 0), C=(0, 0, -1, 0), D=(0, 0, 0, 0), E=(1, 1, 1, 0), F=(0, 0, -0.12, 0.26), G=(0, 0, 0, 0), H=(0, 0, 0, 0), I=(0, 1, 0, 0)):
    return [A, B, C, D, E, F, G, H, I]


def fx_json(vs):
    r4 = lambda v: [round(float(x), 5) for x in v]
    return {"targets": {"swap": {}}, "passes": [
        {"vertex_shader": "minecraft:core/screenquad", "fragment_shader": "jurumarble:post/race_fx",
         "inputs": [{"sampler_name": "In", "target": "minecraft:main", "bilinear": True}], "output": "swap",
         "uniforms": {"RaceConfig": [{"name": "ABCDEFGHI"[i], "type": "vec4", "value": r4(v)} for i, v in enumerate(vs)]}},
        {"vertex_shader": "minecraft:core/screenquad", "fragment_shader": "minecraft:post/blit",
         "inputs": [{"sampler_name": "In", "target": "swap"}], "output": "minecraft:main",
         "uniforms": {"BlitConfig": [{"name": "ColorModulate", "type": "vec4", "value": [1.0, 1.0, 1.0, 1.0]}]}}]}


def frames(name, n, fn):
    d = os.path.join(PFX, name)
    shutil.rmtree(d, ignore_errors=True)
    os.makedirs(d)
    for i in range(n):
        t = i / max(1, n - 1)
        json.dump(fx_json(fn(i, t)), open(os.path.join(d, "f%02d.json" % i), "w"))


ease = lambda t: 1 - (1 - t) ** 3
fade = lambda t, a=0.7: 1.0 if t < a else max(0.0, 1 - (t - a) / (1 - a))
ORANGE, GOLD, BLUE, AMBER = (1.0, 0.6, 0.25), (1.0, 0.82, 0.35), (0.6, 0.75, 1.0), (1.0, 0.8, 0.45)


def start(i, t):
    k = 1 - ease(t)
    return vecs(A=(0, 0, 1 - 0.06 * k, 0.5 * max(0, 1 - i / 2)), B=(0, 0.004 * k, 0.09 * k * k, i * 0.9))
frames("race_start", 14, start)


def giant(i, t):
    LAND = 14
    sh = 0.85 * ease(min(1, i / LAND)) if i <= LAND else 0.85 * fade((i - LAND) / (40 - LAND), 0.55)
    j = i - LAND
    shake = 0.02 * math.exp(-j / 4.0) if j >= 0 else 0.0
    sx = shake * math.sin(j * 2.3) if j >= 0 else 0
    sy = shake * math.cos(j * 3.1) if j >= 0 else 0
    return vecs(A=(sx, sy, 1 - (0.04 * math.exp(-j / 3.0) if j >= 0 else 0), 0.25 if j == 0 else 0), C=(sh, 0, -1, 0))
frames("race_giant", 40, giant)


def zap(i, t):   # 번개 (서버 RaceGame.zap 과 박자 맞춤): 2틱마다 해골이 보일 때 화면이 파란 음화(엑스레이), 덜덜 떨림
    xray = (i // 2) % 2 == 1 and i < 37
    k = max(0.0, 1 - i / 40.0)
    return vecs(A=(0.008 * k * math.sin(i * 2.7), 0.006 * k * math.cos(i * 3.9), 1, 0.6 if i == 0 else 0),
                B=(0.92 if xray else 0, 0.012 * k, 0, 0), E=(0.55, 0.8, 1.0, 0.45 if xray else 0.1 * k))
frames("race_zap", 45, zap)


def slip(i, t):
    roll = 0.32 * math.sin(t * math.pi * 3) * (1 - t)
    return vecs(A=(0, 0, 1 - 0.08 * math.sin(t * math.pi) , 0), C=(0, 0, -1, roll))
frames("race_slip", 22, slip)


def rocket(i, t):
    f = fade(t, 0.75)
    return vecs(A=(0.003 * math.sin(i * 3.3) * f, 0.003 * math.cos(i * 2.1) * f, 1 - 0.05 * f, 0.3 if i == 0 else 0),
                B=(0, 0.007 * f * (0.6 + 0.4 * math.sin(i * 1.7)), 0.012 * f, i * 1.3), E=(ORANGE[0], ORANGE[1], ORANGE[2], 0.25 * f),
                I=(0.07 * f, 1, 0, 0))   # 옆에서 따라가는 카메라: 배경이 옆으로 길게 끌림
frames("race_rocket", 26, rocket)


def nap(i, t):
    if t < 0.3: lid = 0.88 * ease(t / 0.3)
    elif t < 0.85: lid = 0.88 + 0.06 * math.sin((t - 0.3) * 30)
    else: lid = 0.88 * (1 - ease((t - 0.85) / 0.15))
    return vecs(A=(0, 0, 1, 0.2 if i == 49 else 0), D=(0, 0, 0, max(0, lid)), E=(BLUE[0], BLUE[1], BLUE[2], 0.3 * min(1, t * 3) * fade(t, 0.85)))
frames("race_nap", 50, nap)


def swap(i, t):
    if i < 10: s = ease(i / 9)
    elif i < 14: s = 1.0
    else: s = 0.0
    return vecs(A=(0, 0, 1, 0.45 if i == 14 else (0.15 if i == 15 else 0)), B=(0, 0.005 * math.sin(s * math.pi), 0, 0), D=(s, 0, 0, 0))
frames("race_swap", 18, swap)


def drunk(i, t):
    f = min(1, t * 4) * fade(t, 0.8)
    return vecs(D=(0, 0.014 * f * (0.6 + 0.4 * math.sin(i * 0.35)), (0.6 + 0.4 * math.sin(i * 0.2)) * f, 0), E=(AMBER[0], AMBER[1], AMBER[2], 0.2 * f))
frames("race_drunk", 60, drunk)


def photo(i, t):
    s = ease(min(1, i / 5))
    return vecs(A=(0, 0, 1, 0.7 if i == 0 else (0.3 if i == 1 else 0)), C=(0, s, 0.5, 0))
frames("race_photo", 12, photo)


def win(i, t):
    f = fade(t, 0.75)
    return vecs(A=(0, 0, 1 - 0.03 * f, 0.45 * max(0, 1 - i / 3)), B=(0, 0.003 * f, 0.03 * f, i * 0.45), E=(GOLD[0], GOLD[1], GOLD[2], 0.35 * f))
frames("race_win", 50, win)


def cutin(i, t):
    N = 36
    dark = 0.62 * ease(min(1, i / 4)) * (1 if i < N - 5 else max(0, (N - 1 - i) / 4))
    line = ease(min(1, i / 7))
    glow = 1 if i < N - 5 else max(0, (N - 1 - i) / 4)
    return vecs(A=(0, 0, 1 - 0.03 * (1 - ease(min(1, i / 6))), 0.35 if i == 0 else 0), F=(dark, line * glow, -0.12, 0.26))
frames("race_cutin", 36, cutin)


def skate(i, t):   # 스케이트보드: 화면이 서핑하듯 좌우로 기울고, 레인 띠가 물결처럼 흐름
    f = min(1, t * 5) * fade(t, 0.75)
    return vecs(A=(0, 0, 1 - 0.04 * f, 0.25 if i == 0 else 0), B=(0, 0.002 * f, 0.02 * f, i * 0.6), C=(0, 0, -1, 0.09 * math.sin(i * 0.33) * f))
frames("race_skate", 40, skate)

def cheer_(i, t):  # 응원단: 관중석 카메라 플래시가 여기저기 터지고, 함성에 맞춰 화면이 쿵쿵
    f = fade(t, 0.75)
    flashes = {0: 0.5, 3: 0.25, 7: 0.35, 11: 0.2, 15: 0.3, 20: 0.22, 26: 0.28, 31: 0.18, 37: 0.15}
    beat = math.exp(-((i % 8) / 2.0) ** 2)
    return vecs(A=(0, 0, 1 - 0.035 * beat * f, flashes.get(i, 0) * f), E=(1.0, 0.85, 0.5, 0.22 * f))
frames("race_cheer", 44, cheer_)


def cannon(i, t):  # 대포: 펑! 화면이 확 밀려났다 돌아오며 충격파 물결 + 흔들림 + 번쩍
    k = math.exp(-i / 4.0)
    return vecs(A=(0.02 * k * math.sin(i * 2.9), 0.015 * k * math.cos(i * 3.7), 1 + 0.14 * k, 0.6 if i == 0 else (0.25 if i == 1 else 0)),
                B=(0, 0.01 * k, 0, 0), D=(0, 0, 1.2 * k, 0))
frames("race_cannon", 24, cannon)


def cannon_fly(i, t):  # 대포 비행 (펑 다음): 배경 잔상이 옆으로 길게 끌리다 착지에서 끝
    f = fade(t, 0.8)
    k = math.exp(-i / 4.0)
    return vecs(A=(0.02 * k * math.sin(i * 2.9), 0.015 * k * math.cos(i * 3.7), 1 + 0.14 * k, 0.6 if i == 0 else (0.25 if i == 1 else 0)),
                B=(0, 0.01 * k, 0, 0), D=(0, 0, 1.2 * k, 0), I=(0.1 * f * min(1, i / 3.0), 1, 0.35, 0))
frames("race_cannon_fly", 28, cannon_fly)

def energy(i, t):  # 에너지 드링크: 꿀꺽(18틱) 동안 연두빛 → 망원 열화상으로 컷, 주자가 점점 뜨거워짐
    if i < 18:
        beat = math.exp(-((i % 10) / 1.6) ** 2)
        return vecs(A=(0, 0, 1 - 0.03 * beat, 0), E=(0.6, 1.0, 0.35, 0.15 + 0.2 * beat))
    j = i - 18
    f = fade((j) / 41.0, 0.8)
    beat = math.exp(-((j % 10) / 1.6) ** 2)
    return vecs(A=(0, 0, 0.5 - 0.02 * beat * f, 0.35 if j == 0 else 0), H=(f * min(1, j / 3.0), 0, 0, 0), B=(0, 0.002 * f, 0, 0))
frames("race_energy", 60, energy)

def hole(i, t):    # 지름길: 땅속으로 빠지며 위에서 어둠이 화면을 덮었다가, 튀어나올 때 걷히며 쿵
    if i <= 11: sh = ease(i / 11.0) * 1.0
    elif i <= 22: sh = 1.0
    else: sh = max(0.0, 1 - ease((i - 22) / 8.0))
    j = i - 24
    k = math.exp(-j / 3.0) if j >= 0 else 0
    return vecs(A=(0.012 * k * math.sin(j * 2.5), 0.012 * k, 1 + 0.06 * k, 0.3 if j == 0 else 0), C=(sh, 0, -1, 0))
frames("race_hole", 36, hole)

def magnet(i, t):  # 자석: 화면이 앞으로 빨려 들며 잔상이 늘어졌다 붙음 + 파란 기운
    pull = math.sin(min(1, t * 1.25) * math.pi)
    return vecs(A=(0, 0, 1 - 0.1 * pull, 0), B=(0, 0.006 * pull, 0, 0), D=(0, 0.03 * pull, 0, 0), E=(0.5, 0.75, 1.0, 0.25 * pull))
frames("race_magnet", 30, magnet)


def reverse(i, t):  # 거꾸로: 화면이 한 바퀴 통째로 뒤집히며(가운데서 거꾸로 섰다가) 돌아옴 + RGB 갈라짐
    N = 30
    a = 2 * math.pi * ease(min(1, i / 22.0))
    tw = math.sin(min(1, i / 22.0) * math.pi)
    return vecs(A=(0, 0, 1 - 0.42 * tw, 0.5 if i == 0 else (0.35 if i == 23 else 0)), B=(0, 0.012 * tw, 0, 0), C=(0, 0, -1, a), E=(1.0, 0.6, 1.0, 0.25 * tw))
frames("race_reverse", 30, reverse)


def overtake(i, t):  # 역전: 집중선이 쫙 + 쿵 확대 후 서서히 풀림
    f = fade(t, 0.65)
    k = math.exp(-i / 3.0)
    return vecs(A=(0, 0, 1 - 0.08 * k - 0.03 * f, 0.4 if i == 0 else 0), G=(f, i // 2, 0, 0), B=(0, 0.004 * k, 0, 0))
frames("race_overtake", 28, overtake)


def comic(i, t):  # 방해 맞은 직후 정지 한 컷: 망점 만화, 쿵 들어왔다 마지막에 풀림
    s = 1.0 if i < 10 else max(0.0, 1 - (i - 9) / 3.0)
    return vecs(A=(0, 0, 1 - 0.05 * math.exp(-i / 2.0), 0.5 if i == 0 else 0), G=(0, 0, 0, s))
frames("race_comic", 13, comic)


def mosaic(i, t):  # 순간이동: 9틱까지 칸이 커지며 부서짐 → 12틱 나타날 때 다시 모임
    if i <= 9: px = 1 + 55 * ease(i / 9.0) ** 2
    elif i <= 12: px = 56
    else: px = max(0, 56 * (1 - ease((i - 12) / 6.0)))
    return vecs(A=(0, 0, 1, 0.35 if i == 12 else 0), G=(0, 0, px if px > 1.5 else 0, 0), E=(0.75, 0.45, 1.0, 0.25 * min(1, px / 20.0)))
frames("race_mosaic", 20, mosaic)


def sprint_(i, t):  # 막판 스퍼트: 결승선에서 망원으로 당긴 열화상
    f = min(1, i / 4.0) * fade(t, 0.82)
    return vecs(A=(0.0015 * math.sin(i * 1.3), 0.001 * math.cos(i * 1.7), 0.48, 0.3 if i == 0 else 0), H=(f, 0, 0, 0))
frames("race_sprint", 40, sprint_)


def mini(i, t):  # 출발 전 트랙 소개: 미니어처
    f = min(1, i / 6.0) * fade(t, 0.85)
    return vecs(H=(0, f, 0, 0))
frames("race_mini", 50, mini)


def heart(i, t):  # 접전: 두근(쿵) 두근(쿵) 16틱 박자, 테두리가 조여 왔다 풀림
    p = i % 16
    beat = math.exp(-(p / 1.4) ** 2) + 0.7 * math.exp(-((p - 4) / 1.4) ** 2)
    f = min(1, i / 6.0) * fade(t, 0.9)
    return vecs(A=(0, 0, 1 - 0.035 * beat * f, 0), H=(0, 0, (0.35 + 0.65 * beat) * f, 0))
frames("race_heart", 48, heart)


def replay(i, t):  # 사진 판독 전 다시보기: TV 중계 화면
    f = min(1, i / 3.0) * (1 if i < 57 else max(0, (59 - i) / 2.0))
    return vecs(A=(0, 0, 1, 0.25 if i == 0 else 0), B=(0, 0.0025 * f, 0, 0), H=(0, 0, 0, f), I=(0, 1, 0, i))
frames("race_replay", 60, replay)


def iso_json(k):
    r4 = lambda v: [round(float(x), 5) for x in v]
    return {"targets": {"swap": {}}, "passes": [
        {"vertex_shader": "minecraft:core/screenquad", "fragment_shader": "jurumarble:post/race_iso",
         "inputs": [{"sampler_name": "In", "target": "minecraft:main", "bilinear": True},
                    {"sampler_name": "Depth", "target": "minecraft:main", "use_depth_buffer": True}], "output": "swap",
         "uniforms": {"IsoConfig": [{"name": "K", "type": "vec4", "value": r4(k)}]}},
        {"vertex_shader": "minecraft:core/screenquad", "fragment_shader": "minecraft:post/blit",
         "inputs": [{"sampler_name": "In", "target": "swap"}], "output": "minecraft:main",
         "uniforms": {"BlitConfig": [{"name": "ColorModulate", "type": "vec4", "value": [1.0, 1.0, 1.0, 1.0]}]}}]}


d = os.path.join(PFX, "race_iso")
shutil.rmtree(d, ignore_errors=True)
os.makedirs(d)
for i in range(44):   # 1등 골인: 1등과 같은 거리만 컬러 (서서히 빠지고, 끝에 돌아옴)
    s = ease(min(1, i / 6.0)) * (1 if i < 38 else max(0, (43 - i) / 5.0))
    json.dump(iso_json((s, 0.35, 0.62, s)), open(os.path.join(d, "f%02d.json" % i), "w"))

print("race fx ok")
