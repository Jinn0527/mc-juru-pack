"""몸을 감싸는 기운(UI 모드 Aura.java)의 무늬: 밝기(= 투명도) 픽셀아트, 위에서 아래로 16장(프레임). 색은 모드가 정점 색으로 입힘.
python make_aura_tex.py <client-mod/src/main/resources/assets/jurumarble/textures/aura>
- flame.png : 몸 둘레 불길 (16x32 × 16장, 아래가 밝고 위로 날름거림)
- halo.png  : 몸 뒤 후광 (32x64 한 장)"""
import os, sys, math
import numpy as np
from PIL import Image
OUT = sys.argv[1]; F = 16
rng = np.random.default_rng(7)


def wave_noise(w, h, t, octs, seed):
    """가로 w, 세로 h 에서 이어 붙는(주기) 잡음. t = 0~1 (한 바퀴면 처음으로 돌아옴)"""
    r = np.random.default_rng(seed)
    y, x = np.mgrid[0:h, 0:w].astype(float)
    v = np.zeros((h, w))
    for kx, ky, amp in octs:
        for _ in range(3):
            ax, ay = r.integers(-kx, kx + 1), r.integers(1, ky + 1)
            ph = r.uniform(0, 2 * math.pi)
            # 위로 흐름: ay 바퀴만큼 세로로 한 바퀴 → t 가 1 이면 제자리
            v += amp * np.sin(2 * math.pi * (ax * x / w + ay * (y / h + t)) + ph)
    return v


def quant(v, levels=(0, 40, 90, 150, 215, 255), cuts=(.18, .34, .52, .7, .86)):
    q = np.zeros(v.shape, np.uint8)
    for c, l in zip(cuts, levels[1:]): q[v >= c] = l
    return q


def flame():
    """한 장 = 굵은 불꽃 혀 하나 + 양옆 작은 혀 (16x32, 마크 텍스처처럼 굵은 픽셀)"""
    W, H = 16, 32; frames = []
    y, x = np.mgrid[0:H, 0:W].astype(float)
    up = 1 - (y + .5) / H                     # 아래 0 → 위 1
    for f in range(F):
        t = f / F
        n = wave_noise(W, H, t, [(1, 2, 1), (2, 3, .5)], 23)
        n = (n - n.min()) / (n.max() - n.min())
        sway = .9 * np.sin(2 * math.pi * (up * .8 - t * 2))       # 위로 갈수록 좌우로 흔들림
        cx = (x + .5 - W / 2 - sway * up * 3) / (W / 2)            # -1 ~ 1
        tongue = .55 + .4 * np.cos(math.pi * np.clip(cx, -1, 1)) + .18 * np.cos(3 * math.pi * cx + 2 * math.pi * t)
        height = (.78 + .17 * np.sin(2 * math.pi * t * 2 + 1)) * tongue + .1 * n
        v = np.clip((height - up) / .22, 0, 1) * (.6 + .5 * n)     # 혀 안쪽 밝게
        v = np.where(up < height * .6, np.maximum(v, .95), v)    # 아래쪽 속은 꽉 차게
        v *= np.clip(up * 5, 0, 1) * .55 + .45                    # 발밑은 옅게 (여러 장이 겹쳐 하얗게 뜨지 않게)
        frames.append(quant(np.clip(v, 0, 1), cuts=(.1, .3, .5, .7, .88)))
    return np.vstack(frames)


def halo():
    """몸 뒤 후광: 사람 모양보다 조금 큰 둥근 빛 (32x64, 가운데 진하고 바깥으로 흐려짐)"""
    W, H = 32, 64
    y, x = np.mgrid[0:H, 0:W].astype(float)
    dx, dy = (x + .5 - W / 2) / (W / 2), (y + .5 - H * .55) / (H * .5)
    d = np.sqrt(dx ** 2 + dy ** 2)
    return quant(np.clip(1.1 - d, 0, 1) ** 1.2, cuts=(.05, .15, .3, .5, .75))


for name, img in (("flame", flame()), ("halo", halo())):
    g = Image.fromarray(img, "L"); a = Image.merge("RGBA", (g, g, g, g))     # 밝기 = 진하기 (빛을 더해 그려서 검정은 안 보임)
    a.save(os.path.join(OUT, name + ".png"))
    print(name, a.size)
