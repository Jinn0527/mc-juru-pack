import sys
from PIL import Image, ImageFilter
from collections import deque
src, out = sys.argv[1], sys.argv[2]
im = Image.open(src).convert("RGBA"); W, H = im.size; px = im.load()
def bg(c): return c[3] < 40 or (c[0] > 238 and c[1] > 238 and c[2] > 238)
seen = bytearray(W * H); q = deque()
for x in range(W):
    for y in (0, H - 1): q.append((x, y))
for y in range(H):
    for x in (0, W - 1): q.append((x, y))
while q:
    x, y = q.popleft()
    i = y * W + x
    if seen[i] or not bg(px[x, y]): continue
    seen[i] = 1
    for dx, dy in ((1,0),(-1,0),(0,1),(0,-1)):
        nx, ny = x + dx, y + dy
        if 0 <= nx < W and 0 <= ny < H and not seen[ny * W + nx]: q.append((nx, ny))
mask = Image.new("L", (W, H), 255); m = mask.load()
for y in range(H):
    for x in range(W):
        if seen[y * W + x]: m[x, y] = 0
mask = mask.filter(ImageFilter.MinFilter(3)).filter(ImageFilter.GaussianBlur(1.2))
from PIL import ImageChops
im.putalpha(ImageChops.multiply(mask, im.split()[3]))
bb = mask.point(lambda v: 255 if v > 10 else 0).getbbox(); im = im.crop(bb)
im.save(out); print(im.size)
