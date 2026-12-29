"""Bake a radial glass fracture for the X impact. RGB = edge, frost, pane ID. A = draw sequence."""
from math import pi, cos, sin, hypot
from pathlib import Path
from random import Random

import numpy as np
from PIL import Image, ImageDraw
from scipy.ndimage import distance_transform_edt, gaussian_filter, label

W, H, SS = 2048, 1024, 3
DEST = Path(__file__).resolve().parents[2] / "assets/jurumarble/textures/effect/archery_fracture.png"


def facets(segments, rng):
    # The mask is a barrier to a four-connected flood. Extend the nearest ID
    # through the barrier so a shader can sample a flat field right to the seam.
    barrier = Image.new("L", (W, H))
    draw = ImageDraw.Draw(barrier)
    for line in segments:
        draw.line([(round(W/2+x), round(H/2-y)) for x, y in line], fill=255, width=1)
    cells, count = label(np.asarray(barrier) == 0)
    nearest = distance_transform_edt(cells == 0, return_distances=False, return_indices=True)
    cells = cells[tuple(nearest)]
    borders = np.vstack([np.column_stack((a[a != b], b[a != b]))
                         for a, b in [(cells[:, :-1], cells[:, 1:]), (cells[:-1], cells[1:])]])
    adjacent = [set() for _ in range(count+1)]
    for a, b in np.unique(borders, axis=0):
        adjacent[a].add(b)
        adjacent[b].add(a)
    # Prefer differences of at least a quarter scale across major edges.
    ids = np.zeros(count+1, dtype=int)
    for cell in np.argsort(-np.bincount(cells.ravel())):
        neighbors = [ids[n] for n in adjacent[cell] if ids[n]]
        options = [rng.randrange(5, 251) for _ in range(32)]
        if neighbors:
            def contrast(v):
                return min(74, min(abs(v-n) for n in neighbors))
            ids[cell] = max(options, key=contrast)
        else:
            ids[cell] = options[0]
    return ids.astype(np.uint8)[cells]


def build():
    rng = Random(925531)
    u, pick = rng.uniform, rng.choice
    energy = Image.new("L", (W*SS, H*SS))
    pen = ImageDraw.Draw(energy)
    edges = []

    def stroke(line, width, strength, split=False):
        if split:
            edges.append(line)
        coords = [(round((W/2+x)*SS), round((H/2-y)*SS)) for x, y in line]
        pen.line(coords, fill=int(255*strength), width=max(1, round(width*SS)), joint="curve")

    def fissure(a, b, width, split=True):
        dx, dy = b[0]-a[0], b[1]-a[1]
        length = hypot(dx, dy)
        pieces = max(2, int(length/u(7., 23.)))
        line = [a]
        for k in range(1, pieces):
            t = (k + u(-.28, .28))/pieces
            kink = u(-.06, .06)/pieces
            line.append((a[0]+t*dx+kink*dy, a[1]+t*dy-kink*dx))
        line.append(b)
        stroke(line, width, u(.73, 1.), split)
        if length > 38 and rng.random() < .66:
            # A second bevel tapers to a point on the thicker cracks.
            x, y = a
            t = u(.17, .71)
            slope = u(.012, .067)*pick([-1, 1])
            stroke([a, (x+t*dx+dy*slope, y+t*dy-dx*slope), b], width*.47, u(.39, .84))
        return line

    # Radial blades have slightly changing directions. The axis-aligned
    # distances in the texture are pixels, positive Y points up.
    polar = lambda a, r: (r*cos(a), r*sin(a))
    angles = [2*pi*(i+u(-.37, .37))/21 for i in range(21)]
    spokes = []
    for i, angle in enumerate(angles):
        limit = pick([4, 5, 6]) if i in (0, 3, 7, 8, 10, 13, 16, 18) else 8
        points = [(0, 0)]
        drift = u(-.09, .09)
        for k, radius in enumerate((20, 45, 78, 135, 218, 359, 630, 1300)):
            if k >= limit:
                break
            a = angle + drift*k*.23 + u(-.064, .064)
            b = polar(a, radius*u(.81, 1.12))
            w = u(1.5, 2.9) if limit == 8 else u(1, 1.9)
            fissure(points[-1], b, w)
            if k > 2 and rng.random() < .69:
                # A fork inherits its parent's direction before deviating.
                v = a + pick([-1, 1])*u(.18, .72)
                x, y = points[-1]
                dx, dy = polar(v, radius*u(.18, .65))
                m = (x+dx*.36, y+dy*.36)
                fissure((x, y), m, w*.75)
                fissure(m, (x+dx+dy*.14, y+dy-dx*.14), w*.49)
            points.append(b)
        spokes.append(points)

    # Stagger the cross-cracks to avoid a regular spiderweb.
    for j, ray in enumerate(spokes):
        other = spokes[j-1]
        for k in range(1, min(len(ray), len(other))):
            if rng.random() > (0, .95, .87, .73, .55, .42, .19, .1, 0)[k]:
                continue
            a, b = ray[k], other[k]
            if rng.random() < .25:
                b = other[max(k-1, 1)]
            # Recessed intersections and diagonals form shard tips.
            t = u(.27, .78)
            m = tuple(round((a[i]*t+b[i]*(1-t))*u(.87, 1.025), 2) for i in (0, 1))
            fissure(a, m, u(.9, 1.65))
            fissure(m, b, u(.8, 1.55))
            if k > 1 and rng.random() < .36:
                fissure(m, pick([ray[k-1], other[k-1]]), u(.62, 1.1))

    # The larger blades shed thin needles towards the rim, while the edge
    # of the first pressure wave links several pairs of blades.
    saved = rng.getstate()
    rng.seed(3021)
    for j, ray in enumerate(spokes):
        for a, b in zip(ray[3:], ray[4:]):
            dx, dy = b[0]-a[0], b[1]-a[1]
            length = hypot(dx, dy)
            if length < 32 or rng.random() > .69:
                continue
            t = u(.14, .73)
            x, y = a[0]+t*dx, a[1]+t*dy
            skew = u(.18, .64)*pick([-1, 1])
            vx = (dx-dy*skew)/length
            vy = (dy+dx*skew)/length
            size = min(291, length*u(.32, 1.6))
            for k in range(5):
                step = size*.20
                slide = u(-.24, .24)
                x1 = x+step*(vx+vy*slide)
                y1 = y+step*(vy-vx*slide)
                stroke([(x, y), (x1, y1)], u(1.15, 1.75)-.19*k, .76-.092*k)
                if k < 3 and rng.random() < .24:
                    stroke([(x, y), (x+step*(vx-vy*.4), y+step*(vy+vx*.4))], .75, .61)
                x, y = x1, y1
        if j in (1, 6, 10, 11, 14, 15, 17, 19, 20):
            other = spokes[j-1]
            k = min(len(ray)-1, len(other)-1, pick([4, 5, 5]))
            a, b = ray[k], other[k]
            h = u(.45, .63)
            m = (a[0]*.45+b[0]*h, a[1]*.45+b[1]*h)
            fissure(a, m, u(.79, 1.22))
            fissure(m, b, u(.76, 1.19))
    rng.setstate(saved)

    # A crushed cone of splinters and diffuse whitening at the point.
    for _ in range(430):
        a = u(0, 2*pi)
        radius = 5 + 132*rng.random()**3
        x, y = polar(a, radius)
        length = u(3, 38)*(.4 + radius/78)
        dx, dy = polar(a+u(-.83, .83), length)
        w = u(.38, 1.29)
        stroke([(x, y), (x+dx, y+dy)], w, u(.28, 1.))
        if rng.random() < .29:
            stroke([(x, y), (x+.63*dx-.11*dy, y+.63*dy+.11*dx),
                    (x+dx, y+dy)], w*.64, u(.48, 1.))
    energy = energy.resize((W, H), Image.Resampling.LANCZOS)
    sharp = np.asarray(energy, dtype=np.float32)
    frost = .85*gaussian_filter(sharp, 2.) + .52*gaussian_filter(sharp, 6.)
    masks = np.dstack((sharp, frost, facets(edges, rng)))
    DEST.parent.mkdir(parents=True, exist_ok=True)
    import charge
    image = Image.fromarray(np.uint8(np.clip(masks, 0, 255)))
    image.putalpha(charge.atlas(image.size))
    image.save(DEST)


if __name__ == "__main__":
    build()
