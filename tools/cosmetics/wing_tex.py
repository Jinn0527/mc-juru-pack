"""매끈한 날개 4종의 텍스처. python wing_tex.py <client-mod/src/main/resources/assets/jurumarble/textures/wing>
깃털(angel/fire): u = 폭, v = 뿌리(0)→끝(1). 왼쪽 절반 = 큰 깃, 오른쪽 절반 = 덮깃."""
import os, sys
import numpy as np
from PIL import Image
from scipy.ndimage import gaussian_filter
OUT = sys.argv[1]
os.makedirs(OUT, exist_ok=True)
rng = np.random.default_rng(7)


def lerp(stops, t):
    """stops = [(위치, (r,g,b)), ...] 를 t 로"""
    xs = [s[0] for s in stops]
    return np.stack([np.interp(t, xs, [s[1][k] for s in stops]) for k in range(3)], -1)


def save(name, a):
    Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), "RGB").save(os.path.join(OUT, name + ".png"))
    open(os.path.join(OUT, name + ".png.mcmeta"), "w").write('{"texture":{"blur":true}}\n')   # 가까이서 봐도 픽셀 안 보이게


def feather_tex(stops, edge, shaft, W=64, H=256, barb=0.10):
    v, u = np.mgrid[0:H, 0:W].astype(float)
    v = (v + .5) / H; u = (u + .5) / W * 2 - 1
    c = lerp(stops, v)
    lines = np.sin((v * 62 - np.abs(u) * 7) * 2 * np.pi)             # 깃가지 결 (가운데서 비스듬히)
    n = gaussian_filter(rng.normal(size=(H, W)), (6, 2)); n /= n.std()
    c *= (1 + barb * .35 * lines + barb * .3 * n)[..., None]
    e = np.clip((np.abs(u) - .62) / .38, 0, 1)[..., None] ** 1.5      # 가장자리
    c = c * (1 - e) + np.array(edge) * e
    s = np.exp(-(u / .07) ** 2)[..., None] * (1 - v[..., None] * .7)  # 깃대
    return c * (1 - .75 * s) + np.array(shaft) * .75 * s


angel = np.concatenate([
    feather_tex([(0, (150, 164, 200)), (.3, (196, 207, 232)), (.65, (232, 238, 250)), (1, (252, 253, 255))], (172, 186, 216), (255, 250, 236), barb=.07),
    feather_tex([(0, (186, 196, 222)), (.45, (232, 236, 246)), (1, (255, 254, 250))], (190, 201, 226), (255, 252, 244), barb=.06),
], 1)
save("angel", angel)

fire = np.concatenate([
    feather_tex([(0, (255, 244, 170)), (.22, (255, 214, 70)), (.5, (255, 138, 26)), (.8, (232, 52, 16)), (1, (150, 16, 10))], (214, 44, 14), (255, 246, 190), barb=.16),
    feather_tex([(0, (255, 252, 214)), (.4, (255, 226, 96)), (.75, (255, 160, 34)), (1, (244, 84, 18))], (250, 128, 26), (255, 255, 225), barb=.14),
], 1)
save("fire", fire)

# 악마: 왼쪽 3/4 = 막 (u 뿌리→끝, v 위→아래), 오른쪽 1/4 = 뼈
S = 256
y, x = np.mgrid[0:S, 0:192].astype(float); x = (x + .5) / 192; y = (y + .5) / S
n = gaussian_filter(rng.normal(size=(S, 192)), 9); n /= n.std()
m = lerp([(0, (74, 10, 22)), (.5, (128, 18, 34)), (1, (58, 6, 18))], np.clip(y + n * .05, 0, 1))
# 실핏줄: 노이즈의 0 등고선
v1 = gaussian_filter(rng.normal(size=(S, 192)), (9, 14)); v1 /= v1.std()
vein = np.exp(-(v1 / .06) ** 2) + .6 * np.exp(-((gaussian_filter(rng.normal(size=(S, 192)), 6) * 22) / .1) ** 2)
m = m * (1 - .45 * np.clip(vein, 0, 1)[..., None]) * (1 + .06 * n[..., None])
by, bx = np.mgrid[0:S, 0:64].astype(float)
bn = gaussian_filter(rng.normal(size=(S, 64)), (10, 2)); bn /= bn.std()
b = lerp([(0, (46, 14, 24)), (1, (22, 8, 14))], by / S) * (1 + .12 * bn[..., None])
save("devil", np.concatenate([m, b], 1))

# 나비: 왼쪽 위 절반 = 윗날개, 아래 절반 = 아랫날개 (u 뿌리→끝). 테두리는 정점 색으로 어둡게, 여기는 무늬
H, W = 256, 256
def wing_tex(seed, stops, dots):
    r = np.random.default_rng(seed)
    v, u = np.mgrid[0:H, 0:W].astype(float); u = (u + .5) / W; v = (v + .5) / H   # u = 뿌리→가장자리, v = 부챗살 방향
    c = lerp(stops, u)
    ray = np.abs(((v * dots) % 1) - .5) * 2 / dots
    c *= (1 - .55 * np.exp(-((1 - ray * dots) / .07) ** 2) * np.clip((u - .08) / .2, 0, 1))[..., None]      # 날개맥
    for k in range(dots):
        dv = (v - (k + .5) / dots) * dots
        d = (dv / .28) ** 2 + ((u - .91) / .028) ** 2                                                       # 가장자리 흰 점
        a = np.clip(1.25 - d, 0, 1)[..., None]; c = c * (1 - a) + np.array((255, 246, 255)) * a
        d = (dv / .3) ** 2 + ((u - .70) / .075) ** 2                                                        # 안쪽 물방울 무늬
        a = np.clip(1.4 - d, 0, 1)[..., None] * .8; c = c * (1 - a) + np.array((255, 214, 120)) * a
    return c
up = wing_tex(1, [(0, (120, 40, 150)), (.12, (236, 92, 178)), (.5, (255, 156, 214)), (.72, (214, 104, 226)), (.84, (110, 48, 190)), (.88, (48, 18, 92)), (1, (30, 10, 64))], 7)
lo = wing_tex(2, [(0, (110, 40, 160)), (.15, (206, 96, 226)), (.5, (240, 160, 244)), (.72, (150, 96, 236)), (.84, (84, 52, 190)), (.88, (44, 20, 96)), (1, (28, 12, 66))], 6)
save("butterfly", np.concatenate([up, lo], 0))
print("tex ok")
