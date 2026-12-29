"""Bake 192 light masks into 48 RGBA tiles. Geometry follows ArcheryLens at 70° FOV."""
from math import sin, cos, radians, hypot, tan, pi
from pathlib import Path
import numpy as np
from PIL import Image
from scipy.ndimage import gaussian_filter

W, H = 512, 256
DEST = Path(__file__).resolve().parents[2] / 'assets/jurumarble/textures/effect/archery_flare.png'


def smooth(t):
    t = np.clip(t, 0, 1)
    return t*t*(3-2*t)


def splat(x, y, power):
    """Energy-conserving subpixel splats in units of picture height, positive Y up."""
    px, py, a = np.broadcast_arrays(W*.5-.5 + H*x, H*.5-.5 - H*y, power)
    valid = (px >= 1) & (px < W-2) & (py >= 1) & (py < H-2) & (a > 0)
    px, py, a = px[valid], py[valid], a[valid]
    ix, iy = px.astype(int), py.astype(int)
    index = ix+iy*W
    dx, dy = px-ix, py-iy
    out = np.zeros(W*H)
    for offset, fraction in [(0,(1-dx)*(1-dy)), (1,dx*(1-dy)), (W,(1-dx)*dy), (W+1,dx*dy)]:
        out += np.bincount(index + offset, a*fraction, minlength=W*H)
    return out.reshape(H, W)


def develop(frame):
    # A fine hot core, atmospheric scatter, and a broad out-of-focus halo.
    fine = gaussian_filter(frame, .54)
    light = .8*fine + gaussian_filter(frame, 1.75)*1.45 + gaussian_filter(frame, 5.8)*2.0
    # Compand and quantize the shadows to keep the pack small.
    return np.uint8(np.clip(np.round(120*np.log1p(2.5*light)),0,255))


def flight(tick, x):
    # Local axes: right, up, downrange. Match the camera rail and the left-to-right bank.
    start, slow, impact = (72,86,151) if x else (36,48,65)
    age = tick-start
    if tick >= 202:
        return head_on(tick-202)
    if tick < slow:
        p = smooth(age/(slow-start))
        if x:
            angle, radius, h, pivot = radians(-39+29*p), 1.92-.68*p, 1.08-.85*p, .32
        else:
            angle, radius, h, pivot = radians(-12-23*p), 1.50-.49*p, -.48+.38*p, .26
    else:
        t = (tick-slow)/(impact-1-slow)
        p = smooth(t)
        if x:
            roll, end = smooth(t/.64), smooth((t-.57)/.43)
            angle = radians(-18-84*roll+42*end)
            radius, h, pivot = 1.12-.45*roll-.24*end, .17-.54*sin(pi*p)+.12*end, .41-.19*roll-.18*end
        else:
            angle, radius, h, pivot = radians(-35-38*p), .91-.50*p, .77+.27*sin(pi*p)-.52*p, .39-.32*p
    dist = hypot(radius,h)
    focal = .5/tan(radians(35))
    def project(s, r, spin):
        # s measures length aft of the point. Hide the far side behind the shaft.
        lateral, height = r*np.cos(spin), r*np.sin(spin)
        z = pivot-s
        away = z*cos(angle)-lateral*sin(angle)
        u = z*sin(angle)+lateral*cos(angle)
        v = (away*h+height*radius)/dist
        depth = dist+(away*radius-height*h)/dist
        front = lateral*sin(angle)+height*h/radius
        occ = np.where(front > 0, 1., .55*smooth((np.abs(height)-.013)/.034))
        scale = focal/np.maximum(.05,depth)
        return u*scale,v*scale,occ*(depth>.08)
    charge = smooth(age/6)
    gather = smooth((tick-impact+16)/15)
    def spiral(s, offset):
        spin = s*(13.2 if x else 7.8) + offset - 4.3*np.log1p(age*.17) - age*.061 - 3.*gather
        width = (.032+.112*smooth(s/.6))*(1.-.72*gather)*(.87+.12*np.sin(5*s+age*.19))
        return width,spin
    light = np.zeros((H,W))
    s = np.linspace(.02,1.72,1700)
    for k in range(3 if x else 2):
        radius0, twist = spiral(s,2*pi*k/(3 if x else 2))
        for strand in range(4):
            trail = strand*.063 + .055*strand*np.sin(9*s+k+age*.1)
            r = radius0*(1+strand*.091)
            u,v,visible = project(s, r, twist+trail)
            flicker = .48+.52*np.sin(7*s-.13*age+2*k)**2
            weight = (.46 if strand==0 else .087)*flicker*visible*charge
            weight *= smooth((s-.018)/.16)*smooth((1.48-.78*gather-s)/.5)
            weight *= smooth((.16+age*.19-s)/.38)
            light += splat(u,v,weight)
    # Fireflies shed from the wake have stable identities and independent motion.
    rng = np.random.default_rng(954)
    seed, speed, phase, scatter, power = rng.random((5,290))
    s = (seed*1.9+age*(.006+.022*speed))%1.9
    r, angle0 = spiral(s, np.floor(phase*3)*2*pi/3)
    u,v,vis = project(s, r*(.98+1.6*scatter),angle0+phase*1.4)
    light += splat(u,v,charge*vis*(.09+2.6*power**7)*smooth(s/.36)*smooth((1.82-s)/.44))
    return develop(light)


def head_on(tick):
    # Fixed lens at the bull's-eye. The spinning wake opens out behind the point.
    t = tick / 36.
    z = .295 + 20.*(1.-t)**2.55
    focal = .5/tan(radians(35))
    blade = .09*focal/(z+.25)
    speed = smooth((tick-11)/24)
    phase = -.092*tick - 2.45*t**3
    rng = np.random.default_rng(4391)

    def wake(s, arm):
        # Thin pressure fronts trace the cone. Foreshortening broadens the
        # inner part as the arrow closes the last metre on the lens.
        core = focal*(.082+.37*s)/(z+.17+1.07*s)
        vapor = (.061+.26*speed)*s**1.6
        radius = core+vapor
        twist = phase + arm*2*pi/3 + (2.75-.64*speed)*s + .18*np.sin(5.*s+arm*2.3)
        radius *= 1.+.136*np.sin(twist*2.-phase+3.*s)+.06*np.sin(s*8.+arm)
        return radius, twist

    s = np.linspace(0.,1.,1000)
    light = np.zeros((H,W))
    for arm in range(3):
        r, a = wake(s, arm)
        for j in range(6):
            # Split the leading edge into progressively fainter filaments.
            twist = a + j*(.037+.021*np.sin(s*9.+arm+phase*.61))
            radius = r*(1.+.031*j*np.sin(6.*s+arm+phase*.9))
            u,v = radius*np.cos(twist), radius*np.sin(twist)
            density = np.hypot(np.gradient(u),np.gradient(v))*H
            fade = smooth(s/.14)*smooth((1.-s)/.51)
            spec = .57+.43*np.sin(6.*s+arm+phase*.37)**2
            weight = density*fade*spec*(.34+.66*speed)*(2.75 if j==0 else .68/j**.52)
            light += splat(u,v,weight)

        # Slower, translucent wisps peel off the coherent main shock.
        for j in range(3):
            twist = a + .24 + s*(.62+.11*j) + .087*np.sin(s*7.+j+phase)
            radius = r*(.82+.11*np.sin(5.*s+arm*3.+phase)+.031*j)
            u,v = radius*np.cos(twist), radius*np.sin(twist)
            density = np.hypot(np.gradient(u),np.gradient(v))*H
            weight = density*(.31+.18*speed)*smooth(s/.55)*smooth((1.-s)/.36)
            light += splat(u,v,weight)

    # Persistent motes peel off individual filaments and stream past the lens.
    seed,arm,scatter,spin,power,drift = rng.random((6,740))
    pos = (seed+t*(.46+.33*drift))%1.
    radius, twist = wake(pos,np.floor(arm*3))
    twist += (spin-.5)*(.043+2.2*scatter**2)
    radius *= .84+1.31*scatter**2
    dots = (.09+6.1*power**6)*smooth(pos/.3)*smooth((1.-pos)/.4)
    dots *= (.18+.95*speed)*(.32+.68*np.sin(tick*.21+seed*31.)**4)
    light += splat(radius*np.cos(twist),radius*np.sin(twist),dots)

    # Light streaks lengthen as their sources clear the edge of the glass.
    seed,angle,power,rate,reach = rng.random((5,185,1))
    path = (seed+t*.38+t**3*(.52+rate*.6))%1.
    streak = np.linspace(0.,1.,51)
    distance = (.015+.16*speed)+path**1.87*1.07
    length = (.025+.28*speed)*reach*(.34+path)
    radius = distance-length*streak
    a = angle*2*pi+.15*t+.015*streak*reach
    weight = (.05+.68*power**3)*(1.-streak)**2
    weight *= (.14+.86*speed)*smooth(path/.5)*smooth((1.-path)/.18)
    light += splat(radius*np.cos(a),radius*np.sin(a),weight)

    # Keep the blade legible even during the brightest flare.
    y,x = np.ogrid[:H,:W]
    d = np.hypot(x+.5-W*.5,y+.5-H*.5)/H
    gain = (.10+.90*smooth((d-blade*.56)/(.008+blade*.48)))
    return np.uint8(develop(light)*gain)


def burst(tick):
    # Ballistic fragments, a fast fan of incandescent slivers then slow glitter.
    rng = np.random.default_rng(610)
    a, z, speed, drag, delay, life, power, spin = rng.random((8,670,1))
    angle = a*2*pi
    age = tick-np.floor(delay**3*8)
    streak = np.linspace(0,1,44)
    t = np.maximum(age+.62-(1.4+speed)*streak*np.exp(-age*.07),0)
    depth = 1-(z-.42)*.9*(1-np.exp(-.09*t))
    radius = (.014+.145*speed**2)*(1-np.exp(-t*(.043+.08*drag)))/(.043+.08*drag)
    arc = angle + (spin-.5)*t*.023
    u = np.cos(arc)*radius/depth
    v = (np.sin(arc)*radius - .00034*t*t)/depth
    fade = smooth((life*36+11-age)/10)*smooth((age+1)*.9)
    twinkle = .36+.64*np.sin(power*67+tick*.19)**4
    # Keep the actual score visible. No particles emerge on top of the point.
    strength = fade*(.13+2.6*power**4)*twinkle*smooth((radius-.040)/.092)
    light = splat(u,v,strength*(.24*(1-streak)**3+.012))
    tips = strength[:,0]*(.26+.74*power[:,0])*(1+1.7*np.exp(-tick*.17))
    light += splat(u[:,0],v[:,0],tips)
    for axis in [0,pi/2]:
        length = .027*(1+power)*np.linspace(-1,1,40)
        light += splat(u[:,:1]+cos(axis)*length, v[:,:1]+sin(axis)*length,
                       np.maximum(tips[:,None]-.86,0)*.2*np.exp(-np.abs(length)*94))
    return develop(light)


def build():
    atlas = np.zeros((6*H,8*W,4),np.uint8)
    for i in range(144):
        # 0..78 X loose through orbit, 79..95 ten orbit, 96..143 shared impact.
        tile, channel = divmod(i,3)
        y,x = divmod(tile,8)
        mask = flight(72+i,True) if i<79 else flight(48+i-79,False) if i<96 else burst(i-96)
        atlas[y*H:(y+1)*H,x*W:(x+1)*W,channel] = mask
    # The fourth channel pairs the missing chase and reverse frames with those same tiles.
    for tile in range(48):
        y,x = divmod(tile,8)
        mask = flight(36+tile, False) if tile<12 else flight(202+tile-12, True)
        atlas[y*H:(y+1)*H,x*W:(x+1)*W,3] = mask
    DEST.parent.mkdir(exist_ok=True,parents=True)
    Image.fromarray(atlas).save(DEST,compress_level=6)


if __name__ == '__main__':
    build()
