"""TNT 런 후처리 프레임 (shaders/post/tnt_fx.fsh). 후처리 셰이더는 시간을 못 받아서 틱마다 값이 다른 json 을 서버가 갈아 끼움.
사용: python make_tnt_fx.py <리소스팩>/assets/jurumarble

TntConfig: A=(무너짐, 칸px, 가장자리만, 씨앗) B=(세로잔상, 세로늘림, 번쩍, 주황) C=(고리반지름, 고리세기, 비네트, 흑백)
- tnt_fall : 아래층으로 떨어진 순간. 세로 잔상 + 찌그러졌다 펴짐
- tnt_out  : 탈락. 화면이 블록 칸으로 쪼개져 우수수 떨어짐 (40장 = 2초)
- tnt_edge : 마지막 두 명 (반복). 화면 가장자리 칸이 계속 부스러져 떨어짐 + 주황
- tnt_pick : 아이템 주움. 금빛 고리 + 살짝 번쩍
"""
import json, math, os, shutil, sys

PFX = os.path.join(sys.argv[1], "post_effect")


def vecs(A=(0, 32, 0, 0), B=(0, 1, 0, 0), C=(0, 0, 0, 0)):
    return [A, B, C]


def fx_json(vs):
    r4 = lambda v: [round(float(x), 5) for x in v]
    return {"targets": {"swap": {}}, "passes": [
        {"vertex_shader": "minecraft:core/screenquad", "fragment_shader": "jurumarble:post/tnt_fx",
         "inputs": [{"sampler_name": "In", "target": "minecraft:main", "bilinear": True}], "output": "swap",
         "uniforms": {"TntConfig": [{"name": "ABC"[i], "type": "vec4", "value": r4(v)} for i, v in enumerate(vs)]}},
        {"vertex_shader": "minecraft:core/screenquad", "fragment_shader": "minecraft:post/blit",
         "inputs": [{"sampler_name": "In", "target": "swap"}], "output": "minecraft:main",
         "uniforms": {"BlitConfig": [{"name": "ColorModulate", "type": "vec4", "value": [1.0, 1.0, 1.0, 1.0]}]}}]}


def frames(name, n, fn):
    shutil.rmtree(os.path.join(PFX, name), ignore_errors=True)
    os.makedirs(os.path.join(PFX, name))
    for i in range(n):
        t = i / max(1, n - 1)
        json.dump(fx_json(fn(i, t)), open(os.path.join(PFX, name, "f%02d.json" % i), "w"))


ease = lambda t: 1 - (1 - t) ** 3

# 아래층으로 떨어짐: 처음엔 세로로 길게(잔상) → 착지에 납작 → 원래대로
def fall(i, t):
    st = 1.0 + 0.08 * math.cos(t * math.pi * 2.2) * (1 - t) if t > 0.25 else 1.08 - 0.32 * t
    return vecs(B=(1.0 * max(0, 1 - t * 2.5), st, 0.12 * max(0, 1 - i / 2), 0.15 * (1 - t)))
frames("tnt_fall", 10, fall)

frames("tnt_out", 40, lambda i, t: vecs(A=(min(1.0, t * 1.15), 36, 0.35, 2.0), B=(0, 1, 0.3 * max(0, 1 - i / 3), 0.4 * t), C=(0, 0, 0.5 * t, 0.5 * t)))

frames("tnt_edge", 24, lambda i, t: vecs(A=(0.2 + 0.08 * t, 28, 1.0, float(i // 6)), B=(0, 1, 0, 0.18), C=(0, 0, 0.25, 0)))

frames("tnt_pick", 8, lambda i, t: vecs(C=(0.1 + 0.9 * ease(t), 0.9 * (1 - t), 0, 0), B=(0, 1, 0.15 * max(0, 1 - i / 2), 0)))
print("tnt fx done")
