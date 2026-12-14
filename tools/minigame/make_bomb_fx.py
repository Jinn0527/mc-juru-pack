"""폭탄 돌리기 후처리 프레임 (shaders/post/bomb_fx.fsh). 후처리 셰이더는 시간을 못 받아서 틱마다 값이 다른 json 을 서버가 갈아 끼움.
사용: python make_bomb_fx.py <리소스팩>/assets/jurumarble

BombConfig: A=(번쩍, 충격파반지름, 충격파세기, -) B=(흔들x, 흔들y, 붉은맥박, 터널조임)
            C=(필름타들어감, 잿빛, 필름입자, 위상) D=(색갈라짐, 확대, 심장박동, 불씨)
- bomb_pulse/l<1~3>f<nn> : 폭탄 든 사람만 (반복). 남은 시간이 줄수록 단계↑ = 박동 빨라지고 시야가 좁아짐
- bomb_pass  : 폭탄 받은 순간. 주황 번쩍 + 색 갈라짐 덜컥
- bomb_dread : 터지기 직전 (전원, 반복). 색이 빠지고 박동
- bomb_blast : 펑. 하얀 번쩍 → 충격파 → 필름이 가장자리부터 타들어감 → 잿빛 + 불씨 (60장 = 3초)
"""
import json, math, os, shutil, sys

PFX = os.path.join(sys.argv[1], "post_effect")


def vecs(A=(0, 0, 0, 0), B=(0, 0, 0, 0), C=(0, 0, 0, 0), D=(0, 1, 0, 0)):
    return [A, B, C, D]


def fx_json(vs):
    r4 = lambda v: [round(float(x), 5) for x in v]
    return {"targets": {"swap": {}}, "passes": [
        {"vertex_shader": "minecraft:core/screenquad", "fragment_shader": "jurumarble:post/bomb_fx",
         "inputs": [{"sampler_name": "In", "target": "minecraft:main", "bilinear": True}], "output": "swap",
         "uniforms": {"BombConfig": [{"name": "ABCD"[i], "type": "vec4", "value": r4(v)} for i, v in enumerate(vs)]}},
        {"vertex_shader": "minecraft:core/screenquad", "fragment_shader": "minecraft:post/blit",
         "inputs": [{"sampler_name": "In", "target": "swap"}], "output": "minecraft:main",
         "uniforms": {"BlitConfig": [{"name": "ColorModulate", "type": "vec4", "value": [1.0, 1.0, 1.0, 1.0]}]}}]}


def fresh(name):
    shutil.rmtree(os.path.join(PFX, name), ignore_errors=True)
    os.makedirs(os.path.join(PFX, name))


def frames(name, n, fn, fmt="f%02d"):
    fresh(name)
    for i in range(n):
        t = i / max(1, n - 1)
        json.dump(fx_json(fn(i, t)), open(os.path.join(PFX, name, (fmt % i) + ".json"), "w"))


ease = lambda t: 1 - (1 - t) ** 3
beat = lambda t: math.exp(-((t - 0.08) * 16) ** 2) + 0.65 * math.exp(-((t - 0.3) * 16) ** 2)

# 1. 폭탄 든 사람 맥박 (단계마다 한 박자 길이가 다름: 1=24틱, 2=16틱, 3=9틱)
fresh("bomb_pulse")
for lv, n in ((1, 24), (2, 16), (3, 9)):
    for i in range(n):
        b = beat(i / n)
        v = vecs(B=(0, 0, 0.18 * lv + 0.22 * b * lv / 3, 0.35 * lv + 0.5 * b), D=(0, 1 - 0.012 * b * lv, 0.12 * lv * b, 0))
        json.dump(fx_json(v), open(os.path.join(PFX, "bomb_pulse", "l%df%02d.json" % (lv, i)), "w"))

# 2. 받은 순간
frames("bomb_pass", 8, lambda i, t: vecs(A=(0.35 * max(0, 1 - i / 2), 0, 0, 0), B=(0.006 * math.sin(i * 2.7) * (1 - t), 0.004 * math.cos(i * 3.1) * (1 - t), 0.4 * (1 - t), 0),
                                         D=(0.02 * (1 - ease(t)), 1 - 0.03 * (1 - ease(t)), 0, 0)))

# 3. 터지기 직전 (전원, 반복 10틱)
frames("bomb_dread", 10, lambda i, t: vecs(B=(0, 0, 0.15 + 0.2 * beat(t), 0.2), C=(0, 0.45, 0.25, i), D=(0, 1, 0.35 * beat(t), 0)))


# 4. 펑 (3초)
def blast(i, t):
    shake = max(0.0, 1 - i / 18)
    flash = 1.0 if i < 2 else max(0.0, 1 - (i - 2) / 5)
    wave_r = 1.5 * ease(min(1, i / 16))
    wave = max(0.0, 1 - i / 22)
    burn = 0.0 if i < 6 else 0.34 * ease(min(1, (i - 6) / 28))
    ash = min(1.0, max(0, (i - 4) / 14))
    out = 1.0 if i < 48 else max(0.0, 1 - (i - 48) / 11)   # 마지막 0.6초에 서서히 원래대로
    return vecs(A=(flash, wave_r, 1.4 * wave, 0),
                B=(0.02 * math.sin(i * 2.3) * shake, 0.016 * math.cos(i * 3.7) * shake, 0, 0),
                C=(burn * out, 0.9 * ash * out, 0.4 * out, i),
                D=(0.03 * shake, 1 - 0.06 * shake, 0, 0.9 * ash * out))
frames("bomb_blast", 60, blast)
print("bomb fx done")
