"""치킨게임 대박 연출 후처리 프레임 (shaders/post/chick_fx.fsh). 후처리는 시간을 못 받아서 서버가 틱마다 json 을 갈아 끼움.
사용: python make_chick_fx.py <리소스팩>/assets/jurumarble

ChickConfig: A=(흔들림px, 확대, 레터박스, 비네트) B=(금빛, 햇살, 햇살 회전, 반짝이) C=(번쩍, 집중선, 씨앗, 채도)
- chick_giant  (100장 = 5초): 땅 울림(흔들림·어두워짐·레터박스) → 20장째 컷(번쩍) → 커지는 동안 집중선·햇살 → 60장째 팡파레 → 사라짐
                서버 ChickenManager.giant 의 틱(20 = 카메라 컷, 60 = 다 커짐)과 맞춤
- chick_jackpot (24장): 10마리 대박. 번쩍 + 금빛 햇살 빠르게 돌고 반짝이
"""
import json, math, os, shutil, sys

PFX = os.path.join(sys.argv[1], "post_effect")


def fx_json(vs):
    r4 = lambda v: [round(float(x), 5) for x in v]
    return {"targets": {"swap": {}}, "passes": [
        {"vertex_shader": "minecraft:core/screenquad", "fragment_shader": "jurumarble:post/chick_fx",
         "inputs": [{"sampler_name": "In", "target": "minecraft:main", "bilinear": True}], "output": "swap",
         "uniforms": {"ChickConfig": [{"name": "ABC"[i], "type": "vec4", "value": r4(v)} for i, v in enumerate(vs)]}},
        {"vertex_shader": "minecraft:core/screenquad", "fragment_shader": "minecraft:post/blit",
         "inputs": [{"sampler_name": "In", "target": "swap"}], "output": "minecraft:main",
         "uniforms": {"BlitConfig": [{"name": "ColorModulate", "type": "vec4", "value": [1.0, 1.0, 1.0, 1.0]}]}}]}


def frames(name, n, fn):
    shutil.rmtree(os.path.join(PFX, name), ignore_errors=True)
    os.makedirs(os.path.join(PFX, name))
    for i in range(n):
        json.dump(fx_json(fn(i)), open(os.path.join(PFX, name, "f%02d.json" % i), "w"))


ease = lambda t: 1 - (1 - max(0.0, min(1.0, t))) ** 3
lin = lambda a, b, t: a + (b - a) * max(0.0, min(1.0, t))


def giant(i):
    seed = float(i)
    if i < 20:   # 땅 울림
        t = i / 19
        return [(1 + 6 * t, 1.0, ease(t * 1.4), 0.65 * t), (0, 0, 0, 0), (0, 0, seed, 1 - 0.35 * t)]
    if i < 60:   # 컷 → 커지는 중
        t = (i - 20) / 40
        flash = max(0.0, 1 - (i - 20) / 4)
        zoom = 1 + 0.08 * max(0.0, 1 - (i - 20) / 5)
        return [(1.2 * (1 - t), zoom, 1, 0.45), (0.15 + 0.15 * t, 0.25 + 0.35 * t, i * 0.05, 0.3 * t),
                (flash, 0.7 * (1 - t) + 0.15, seed, 1.0 + 0.2 * t)]
    t = (i - 60) / 39   # 팡파레 → 사라짐
    flash = 0.8 * max(0.0, 1 - (i - 60) / 4)
    zoom = 1 + 0.06 * max(0.0, 1 - (i - 60) / 5)
    fade = 1 - max(0.0, (i - 88) / 11)
    return [(0, zoom, fade, 0.35 * fade), (0.35 * fade, 0.9 * fade, i * 0.07, 1.0 * fade), (flash, 0, seed, 1 + 0.35 * fade)]


frames("chick_giant", 100, giant)


def jackpot(i):
    t = i / 23
    fade = 1 - t
    return [(0, 1 + 0.05 * max(0.0, 1 - i / 4), 0, 0.2 * fade), (0.3 * fade, 0.8 * fade, i * 0.15, 1.0 * fade),
            (0.7 * max(0.0, 1 - i / 3), 0.4 * max(0.0, 1 - i / 8), float(i), 1 + 0.3 * fade)]


frames("chick_jackpot", 24, jackpot)
print("chick fx done")
