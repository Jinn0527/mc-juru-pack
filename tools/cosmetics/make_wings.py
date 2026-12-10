"""날개 4종: 텍스처 + 모델. python make_wings.py <assets/jurumarble> <블렌더 출력폴더>
- cos_wing_<종류>  : 오른쪽 한 짝 (게임에서 등 뒤 디스플레이 2개가 좌우로 뒤집어 씀)
- cos_wings_<종류> : 양쪽 한 쌍 (치장 상점 아이콘/미리보기용)"""
import copy, json, os, random, sys
from PIL import Image
HERE = os.path.dirname(os.path.abspath(__file__))
src = open(os.path.join(HERE, "make_cos3.py"), encoding="utf-8").read()
ROOT, BL = sys.argv[1], sys.argv[2]
exec(src[src.index("TEX = "):src.index('tex("lens2"')])   # 폴더 + hx/tex 도우미만
exec(src[src.index("def bl(n):"):src.index("def write(")])

tex("awhite", "F8F8FF", ["FFFFFF", "E6E8F2"], p=0.25, seed=71)
tex("acream", "FFF2D8", ["FFFFFF", "F2E0BE"], p=0.25, seed=72)
tex("fyel", "FFD83A", ["FFF08A", "FFC020"], p=0.3, seed=73)
tex("forange", "FF8A1E", ["FFB040", "F06A10"], p=0.3, seed=74, grad=0.5)
tex("fred", "E8281A", ["FF5A2A", "B81408"], p=0.3, seed=75, grad=0.5)
tex("dmem", "5A0A14", ["6E1020", "460810"], p=0.25, seed=76)
tex("dbone", "201018", ["301A24"], p=0.15, seed=77)
tex("bpink", "FF9ED0", ["FFC0E0", "F088C0"], p=0.2, seed=78)
tex("bpurple", "8A4CD8", ["A070F0", "7038C0"], p=0.2, seed=79)
tex("bwhite", "FFFFFF", [], seed=80)


def keys(els):
    ks = []
    for e in els:
        for f in e["faces"].values():
            k = f["texture"][1:]
            if k not in ks: ks.append(k)
    return ks


def mirror(els):
    out = []
    for e in els:
        m = copy.deepcopy(e)
        m["from"][0], m["to"][0] = 16 - e["to"][0], 16 - e["from"][0]
        f = m["faces"]
        if "east" in f or "west" in f: f["east"], f["west"] = e["faces"].get("west"), e["faces"].get("east")
        for k in ("north", "south", "up", "down"):
            if k in f: u = f[k]["uv"]; f[k]["uv"] = [u[2], u[1], u[0], u[3]]
        m["faces"] = {k: v for k, v in f.items() if v is not None}
        out.append(m)
    return out


def save(name, els, display, front=False):
    t = {k: "jurumarble:item/cos/" + k for k in keys(els)}
    t["particle"] = t[keys(els)[0]]
    m = {"textures": t, "elements": els, "display": display}
    if front: m["gui_light"] = "front"     # 상점 창에서 정면으로 볼 때 어둡지 않게
    json.dump(m, open(os.path.join(MOD, name + ".json"), "w"), indent=1)
    json.dump({"model": {"type": "minecraft:model", "model": "jurumarble:item/" + name}}, open(os.path.join(ITM, name + ".json"), "w"), indent=2)
    print(name, len(els))


PAIR = {"gui": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.45, 0.45, 0.45]},
        "fixed": {"rotation": [0, 180, 0], "scale": [0.45, 0.45, 0.45]}}
for kind in ("angel", "fire", "devil", "butterfly"):
    els = bl(kind)
    if kind == "fire":
        for e in els: e["light_emission"] = 15     # 어두운 데서도 빛남
    save("cos_wing_" + kind, els, {})
    save("cos_wings_" + kind, els + mirror(els), PAIR, front=True)
