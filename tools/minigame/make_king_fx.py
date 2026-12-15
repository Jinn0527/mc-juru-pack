"""신화 칭호 "만계지왕" 획득 연출 프레임 (shaders/post/chick_king.fsh). 사용: python make_king_fx.py <리소스팩>/assets/jurumarble

서버 ChickenManager.king 의 틱과 맞춤 (130장 = 6.5초):
0~20 정적(어두움·흑백) → 20~62 카메라 질주·솟구침 → 62~86 노른자가 둘레에서 녹아내림 → 86 금빛으로 터짐 → 사라짐
"""
import json, os, shutil, sys
PFX = os.path.join(sys.argv[1], "post_effect", "chick_king")
c01 = lambda x: max(0.0, min(1.0, x))
ease = lambda t: 1 - (1 - c01(t)) ** 3


def king(i):
    t = i / 20.0
    if i < 62:
        calm = c01(i / 3) * (1 - 0.75 * ease((i - 20) / 24))
        return (2, 0, 0, t), (0.75 * calm, 0.85 * calm, 0, -1), (0, 0, 1 + 0.05 * calm, 0)
    if i < 86:
        k = (i - 62) / 23
        return (1.25 - 0.83 * ease(k), 1, ease((i - 64) / 20), t), (0.18, 0.2 * (1 - k), 0, -1), (0.35 * k, i * 0.22, 1 + 0.06 * k * k, 0)
    k = (i - 86) / 43
    out = ease((i - 86) / 9)
    fade = 1 - c01((i - 112) / 17)
    return (0.42 + 1.6 * out, 1 - out, 1 - out, t), (0, 0, c01(1 - (i - 86) / 6), k * 2.2), (0.75 * fade, i * 0.22, 1 + 0.10 * (1 - out), c01(1 - (i - 86) / 22))


shutil.rmtree(PFX, ignore_errors=True)
os.makedirs(PFX)
for i in range(130):
    vs = king(i)
    json.dump({"targets": {"swap": {}}, "passes": [
        {"vertex_shader": "minecraft:core/screenquad", "fragment_shader": "jurumarble:post/chick_king",
         "inputs": [{"sampler_name": "In", "target": "minecraft:main", "bilinear": True}], "output": "swap",
         "uniforms": {"KingConfig": [{"name": "ABC"[j], "type": "vec4", "value": [round(float(x), 5) for x in v]} for j, v in enumerate(vs)]}},
        {"vertex_shader": "minecraft:core/screenquad", "fragment_shader": "minecraft:post/blit",
         "inputs": [{"sampler_name": "In", "target": "swap"}], "output": "minecraft:main",
         "uniforms": {"BlitConfig": [{"name": "ColorModulate", "type": "vec4", "value": [1.0, 1.0, 1.0, 1.0]}]}}]},
        open(os.path.join(PFX, "f%02d.json" % i), "w"))
print("king fx done")
