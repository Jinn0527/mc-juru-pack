"""Bake X-TEN's 40-frame inward flow into the unused alpha of the glass map."""
from math import pi
import numpy as np
from PIL import Image

from flare import H, W, develop, smooth, splat


def stream(tick):
    rng = np.random.default_rng(7687)
    t = tick / 39
    power = smooth(t)
    pinch = smooth((tick-31)/8)
    sweep = -.079*tick - 1.46*t**3
    # Inward-travelling waves reach the arrow on the three pre-release heartbeat cues.
    def fronts(r):
        return sum(np.exp(-((tick-beat+16*r)/2.8)**2) for beat in (8,22,33))

    def filament(s, arm):
        a = sweep + pi*.5*arm + .54 + .24*np.cos(arm*3.+tick*.105)
        turn = 1.55*np.sqrt(s+.007)+.56*s + .19*np.sin(7*s+arm*2.-tick*.14)
        angle = a + turn * (1.+.44*power) + .26*pinch
        d = (.012+.99*s) * (1.-.80*pinch) * (1.+.14*np.sin(5*s+arm+.06*tick))
        # Inclined orbital planes. A front strand overtakes its own shadow as
        # the camera travels from the side of the bow to the archer's eyeline.
        y = np.sin(angle) * (.54+.23*power)
        depth = 1.+s*.32*np.sin(angle+arm)
        return d*np.cos(angle)/depth, d*y/depth, angle

    flux = np.zeros((H,W))
    s = np.linspace(0.,1.,980)
    for arm in range(4):
        u,v,theta = filament(s, arm)
        energy = (.29+.47*power+fronts(s)*1.15) * (.23+.77*np.sin(9*s+tick*.16+arm)**2)
        energy *= smooth(s/.07)*smooth((1.-s)/.64)*smooth((t*6-.2*arm))
        for j in range(6):
            spread = (.0032+.053*s)*np.sin(8*s+arm*.84-.16*tick+1.7*j)
            offset = j*.42*spread*(1.-pinch*.87)
            x = u-offset*np.sin(theta)
            y = v+offset*np.cos(theta)
            density = np.hypot(np.gradient(x),np.gradient(y))*H
            flux += splat(x,y,density*energy*(1.28 if j==0 else .32/j**.6))

    # Stable seeds follow the same curves, streaking as they accelerate into the point.
    phase, arm, drift, spread, scatter, shine, noise = rng.random((7,850,1))
    trail = np.linspace(0,1,21)
    progress = (phase + (.71+.79*drift)*(t+.79*t*t))%1
    s = 1.-progress**1.3 + trail*(.011+.061*power)*(.34+shine)
    u,v,a = filament(s,np.floor(4*arm))
    spread = (.013+.59*s)*(spread-.5)*(.2+scatter**2*2.)*(1.-pinch*.85)
    u -= np.sin(a)*spread
    v += np.cos(a)*spread
    strength = (.03+shine**5*3.45)*smooth((1.-s)/.24)*smooth(s/.08)
    strength *= (.36+.73*np.sin(48*noise+tick*.26)**4)*(.27+power*.47+fronts(s)*.57)
    flux += splat(u,v,strength*(1.-trail)**3*.23)
    flux += splat(u[:,0],v[:,0],strength[:,0]*.96)

    # A few long sparks travel on nearly straight paths outside the vortex.
    phase, angle, scale, weight = rng.random((4,110,1))
    travel = (phase+t**1.32*(.8+scale))%1
    d = (1.-travel+trail*.17*power)*(.5+scale)*(.99-pinch*.83)
    a = angle*2*pi+.13*d+.18*t
    flux += splat(d*np.cos(a), d*np.sin(a), weight**3*(1.-trail)**2
                  *smooth(d/.16)*smooth(travel/.23)*(.09+.56*power))
    # Trim to picture-space height .8, matching the X-TEN letterbox.
    plate = Image.fromarray(develop(flux))
    return plate.resize((336,144), Image.Resampling.LANCZOS, box=(17,25,495,231))


def atlas(size):
    out = Image.new("L",size)
    for tick in range(40):
        out.paste(stream(tick),(tick%6*336, tick//6*144))
    return out
