"""Render the ten archery cues from scratch. Run with Python, numpy, scipy and FFmpeg.
Times are seconds, filters are specified in Hz. Stereo effects are for the listener,
not positioned at the far end of the shooting range.
"""
from pathlib import Path
import subprocess

import numpy as np
from scipy import signal

OUT = Path(__file__).resolve().parents[2] / "assets/jurumarble/sounds/archery"
RATE = 44100
rng = np.random.default_rng(8042)
uniform = rng.uniform


def clock(seconds):
    return np.arange(round(RATE * seconds)) / RATE


def smooth(t, a, b):
    x = np.clip((t - a) / (b - a), 0, 1)
    return x * x * (3 - 2 * x)


def knock(t, attack, decay):
    return smooth(t, 0, attack) * np.exp(-np.maximum(0, t - attack) / decay)


def tone(t, freq, phase=0):
    return np.sin(2 * np.pi / RATE * np.cumsum(np.broadcast_to(freq, t.shape)) + phase)


def band(samples, lo, hi):
    sos = signal.butter(2, (lo, hi), btype="bandpass", fs=RATE, output="sos")
    y = signal.sosfilt(sos, samples)
    return y / max(1e-9, y.std())


def air(t, lo, hi):
    return band(rng.normal(size=len(t)), lo, hi)


def wander(t, spacing):
    p = np.arange(0, t[-1] + spacing, spacing)
    return np.interp(t, p, rng.normal(size=len(p)))


def add(dest, source, offset):
    start = round(offset * RATE)
    n = min(len(source), len(dest) - start)
    if n > 0:
        dest[start:start + n] += source[:n]


def space(x, decay, amount, width=False):
    # Early reflections precede a diffuse, progressively darker tail.
    t = clock(min(4 * decay, len(x) / RATE))

    def echo():
        early = np.zeros_like(t)
        for ms, weight in [(24, 1), (38, -.67), (65, .45), (94, .31)]:
            early[int((ms + uniform(-2, 2)) * .001 * RATE)] = weight
        beds = (air(t, 135, 2400) * np.exp(-t / decay)
                + .35 * air(t, 2300, 7400) * np.exp(-2.4 * t / decay))
        beds *= smooth(t, .031, .093)
        ir = .17 * early + beds / np.sqrt(np.sum(beds ** 2))
        tail = signal.fftconvolve(x, ir)[:len(x)]
        return x + amount * tail * (x.std() / tail.std())

    return np.column_stack((echo(), echo())) if width else echo()


def draw():
    t = clock(1.25)
    pull = smooth(t, 0, 1.19)
    # Fibres catching, then a strained final creak as the bow comes to full draw.
    x = (.31 * air(t, 650, 2600) + .16 * air(t, 3400, 9000)) * (
        .6 + wander(t, .04) * .15) * np.sin(np.pi * pull) ** .6
    x += .35 * air(t, 110, 320) * knock(t, .028, .11)
    for start, end, strength in [(.015, .23, .9), (.27, .72, .65), (.8, 1.09, 1)]:
        s = start
        while s < end:
            u = clock(.085)
            f = uniform(270, 400) + s * 175
            grain = (.32 * tone(u, f) + .18 * tone(u, f * 2.41)
                     + .36 * air(u, 800, 5000))
            add(x, strength * uniform(.18, .6) * grain * knock(u, .0008, .006), s)
            s += uniform(.004, .013) * (1 + 3 * ((s - start) / (end - start)) ** 3)
    x += .061 * tone(t, 111 + 118 * pull + 4 * wander(t, .032)) * knock(t - .41, .36, .26)
    x += .44 * air(t, 150, 360) * knock(t - 1.087, .002, .022)
    return space(x, .073, .22)


def pulse():
    t = clock(.32)
    x = np.zeros_like(t)
    for start, gain, base in [(0, 1, 56), (.123, .62, 71)]:
        u = t - start
        f = base + 57 * np.exp(-np.maximum(u, 0) / .023)
        x += gain * ((tone(t, f) + .33 * tone(t, 2.11 * f)) * knock(u, .015, .043)
                     + .32 * air(t, 84, 248) * knock(u, .01, .021))
    return x


def release():
    t = clock(.55)
    # Slightly dispersive pluck with the high modes dying out first.
    f = 228 + 81 * np.exp(-t / .017) + 6 * np.sin(113 * t)
    x = sum(tone(t, f * k * (1 + .00065 * k * k), uniform(0, 6.28))
            * knock(t, .001, .135 / k ** .45) / k ** .47 for k in range(1, 12))
    x *= .53
    x += 1.46 * air(t, 1560, 10800) * knock(t, .0005, .015)
    x += 1.03 * air(t, 360, 1550) * knock(t, .005, .039)
    x += .36 * air(t, 800, 4500) * knock(t - .028, .006, .043)
    return space(np.tanh(.78 * x), .084, .23)


def shard(freq, decay):
    # An irregular fracture with a bending pair of crystal modes.
    u = clock(6 * decay)
    bend = freq * (1 + uniform(-.13, .16) * np.exp(-u / .013))
    fragment = (.7 * tone(u, bend) + .33 * tone(u, bend * uniform(1.32, 1.71)))
    return (fragment * knock(u, .001, decay)
            + .6 * air(u, 3400, 11000) * knock(u, .0004, .003))


def wind():
    # At .79 playback the wake cuts out a quarter second before the 10.
    t = clock(.923)
    passby = smooth(t, .12, .32)
    x = (.76 * air(t, 100, 450) + .47 * air(t, 650, 2750)
         + .22 * air(t, 3900, 8200) + .35 * tone(t, 1160 - 642 * passby + 31 * wander(t, .01)))
    x *= knock(t, .19, .088)
    x += .76 * tone(t, 162 - 102 * passby) * knock(t, .22, .065)
    # The pressure front snaps past, then a second rush of frozen air closes in.
    x += .84 * air(t, 1600, 10100) * knock(t - .236, .0007, .013)
    x += .53 * air(t, 320, 1100) * knock(t - .239, .004, .036)
    x += (.32 * air(t, 160, 510) + .18 * air(t, 2600, 8500)) * knock(t - .37, .4, .061)
    y = np.column_stack((x * (1 - .64 * passby), x * (.36 + .64 * passby)))
    for channel in y.T:
        for _ in range(36):
            start = uniform(.25, .81)
            add(channel, uniform(.06, .22) * shard(uniform(2900, 7200), .018), start)
    return np.tanh(.7 * y)


def suspend():
    # 65 ticks at .64 pitch. Collapse the vortex into silence 5 ticks before impact.
    t = clock(2.2)
    slow = smooth(t, .04, 1.69)
    x = .32 * air(t, 2200, 7150) * (1 - slow) ** 2
    x += air(t, 147, 630) * (.53 + .18 * wander(t, .1))
    x += .65 * air(t, 55, 140) + .45 * tone(t, 117 - 63 * slow)
    x += .29 * air(t, 780, 1120) * (.72 + .32 * wander(t, .064))
    x *= knock(t, .09, .47) + .47 * smooth(t, .65, 1.64)
    y = space(x, .29, .7, True)
    # Rising, narrowing wind bands travel round the listener in accelerating orbits.
    charge = np.clip(t / 1.91, 0, 1) ** 2
    orbit = 2 * np.pi * (.54 * t + 4.3 * charge ** 2)
    for idx, freq in enumerate((345, 1180, 3450)):
        pan = np.sin(orbit + idx * 2.1)
        rush = air(t, freq * .74, freq * 1.25)
        sweep = tone(t, freq * (.62 + 1.6 * charge + .09 * pan + .034 * wander(t, .01)))
        layer = (.68 * rush + .27 * sweep) * charge * (.72 + .28 * np.cos(orbit)) / (1 + idx)
        y += layer[:, None] * np.column_stack((1 + .65 * pan, 1 - .65 * pan))
    for channel in y.T:
        for _ in range(74):
            a = uniform(.2, 1) ** .55
            add(channel, .21 * a * shard(uniform(3200, 7200), uniform(.01, .04)), 1.88 * a)
    rise = .59 + .41 * smooth(t, .71, 1.85)
    return np.tanh(.54 * y) * (rise * smooth(t, 1.907, 1.86))[:, None]


def hit():
    t = clock(.6)
    # Compressed straw, a short cavity thump, then the shaft flexing.
    x = .95 * air(t, 1700, 11200) * knock(t, .0007, .014)
    x += 1.34 * air(t, 290, 1300) * knock(t, .0012, .039)
    x += 1.22 * tone(t, 67 + 123 * np.exp(-t / .014)) * knock(t, .003, .073)
    x += .5 * tone(t, 232 + 24 * np.exp(-t / .043)) * knock(t, .001, .054)
    x += .4 * air(t, 640, 4650) * knock(t - .018, .004, .046)
    v = 311 + 32 * np.sin(t * 137) * np.exp(-t / .17)
    x += (.36 * tone(t, v) + .23 * tone(t, v * 2.32)) * knock(t - .02, .007, .082)
    # Delay the branching ice cracks until the wood contact has read clearly.
    for start, amp in ((.041, .56), (.089, .34), (.124, .28), (.204, .14)):
        x += amp * air(t, 1900, 10800) * knock(t - start, .0005, .006)
        x += amp * tone(t, 880 - 660 * smooth(t, start, start + .036)) * knock(t - start, .001, .014)
    for _ in range(49):
        a = uniform(0, 1)
        add(x, .22 * (1 - a) * shard(uniform(1830, 6900), uniform(.011, .049)), .048 + .31 * a)
    return space(np.tanh(.85 * x), .105, .27)


def center():
    t = clock(2.4)
    # A low shock front opens into inharmonic metal and air scattering outwards.
    x = .89 * tone(t, 44 + 55 * np.exp(-t / .078)) * knock(t, .019, .32)
    x += .26 * air(t, 72, 270) * knock(t, .054, .26)
    x += .21 * air(t, 1080, 7300) * knock(t, .22, .42)
    for f in [423, 681, 1076, 1598, 2370, 3366, 5454]:
        for _ in range(2):
            x += (.111 * (423 / f) ** .3 * tone(t, f + uniform(-6, 6), uniform(0, 6.28))
                  * knock(t, uniform(.025, .19), uniform(.32, .67)))
    # A delayed second front blooms into an expanding field of hot fragments.
    x += .54 * air(t, 142, 820) * knock(t - .178, .01, .143)
    x += .74 * tone(t, 128 - 88 * smooth(t, .18, .36)) * knock(t - .18, .008, .22)
    y = space(np.tanh(.82 * x), .37, .67, True)
    for _ in range(336):
        age = rng.exponential(.48)
        if age >= 2.1:
            continue
        pan = uniform(-1, 1) * min(1, .18 + 2.9 * age)
        grain = shard(uniform(1710, 6610), uniform(.019, .096))
        grain *= uniform(.04, .16) * np.exp(-age / 1.21)
        add(y[:, 0], (1 - pan) * grain, .185 + age)
        add(y[:, 1], (1 + pan) * grain, .185 + age)
    return np.tanh(.82 * y)


def crowd():
    t = clock(2.3)
    voices = np.zeros_like(t)
    # Independent pitch glides, formant-filtered together like a distant crowd.
    for _ in range(112):
        u = clock(uniform(.43, 1.44))
        f = uniform(193, 433) * (1 + .39 * knock(u, uniform(.14, .39), .38)
                               + .028 * wander(u, .041))
        wave = signal.sawtooth(np.cumsum(f) * (2 * np.pi / RATE), .12)
        add(voices, wave * np.maximum(0, np.sin(np.pi * u / u[-1])) ** .74, rng.exponential(.27))
    x = (.8 * band(voices, 445, 850) + .68 * band(voices, 1020, 1590)
         + .21 * band(voices, 2400, 3520))
    x += (.8 * air(t, 180, 740) + .62 * air(t, 910, 3020)) * knock(t, .14, .93)
    y = space(x, .25, .92, True)
    for channel in y.T:
        # A few distant whistles, behind a wall of scattered claps.
        for _ in range(5):
            u = clock(uniform(.22, .63))
            f = uniform(1570, 2340) + uniform(85, 236) * np.sin(u * 8) + 17 * wander(u, .022)
            whistle = tone(u, f) * np.sin(np.pi * u / (u[-1] + .001)) ** 1.8
            add(channel, uniform(.12, .24) * whistle, uniform(.16, 1.41))
        for _ in range(502):
            u = clock(.048)
            slap = air(u, 720, uniform(2410, 7250)) * knock(u, .0009, .009)
            add(channel, uniform(.11, .96) * slap, uniform(.11, 2.28))
        channel += .35 * air(t, 1400, 7500) * knock(t, .31, .96)
    return y * (smooth(t, 0, .07) * smooth(t, 2.28, 1.26))[:, None]


def rush():
    # Reverse the pressure wave into the angle change, then close on the lens.
    t = clock(1.8)
    intake = (air(t, 195, 935) + .33 * air(t, 1950, 6950)
              + .64 * tone(t, 158 + 820 * smooth(t, .02, .25)))
    x = .65 * intake * knock(.254 - t, .019, .083)
    x += .49 * tone(t, 166 - 107 * smooth(t, .21, .42)) * knock(t - .22, .018, .106)
    approach = np.clip((t - .25) / 1.40, 0, 1)
    speed = approach ** 3
    flutter = .78 + .22 * tone(t, 4 + 27 * speed)
    hiss = .35 * air(t, 960, 4350) + .21 * air(t, 4800, 10500)
    whistle = tone(t, 510 + 1310 * speed + 35 * wander(t, .018))
    x += (.26 * whistle + hiss) * flutter * approach ** 1.55
    x += (.71 * air(t, 92, 390) + .65 * tone(t, 71 + 96 * speed)) * speed
    x += .63 * air(t, 310, 1660) * knock(t - 1.53, .126, .043)
    # A wide distant wake narrows into the camera at tick 235.
    y = np.column_stack((x, x))
    for channel in y.T:
        channel += air(t, 370, 2110) * (.22 * approach * (1 - speed)
                                         + .37 * knock(.254 - t, .019, .071))
    crest = .82 + .18 * smooth(t, 1.618, 1.666)
    return np.tanh(.72 * y) * (crest * smooth(t, 1.734, 1.675))[:, None]


def shatter():
    t = clock(3.2)
    # Short brittle contact over the much slower collapse of the camera housing.
    x = 1.35 * air(t, 2800, 12400) * knock(t, .0007, .012)
    x += .93 * air(t, 320, 1650) * knock(t, .002, .036)
    x += 1.15 * tone(t, 47 + 152 * np.exp(-t / .027)) * knock(t, .004, .19)
    x += .58 * air(t, 64, 197) * knock(t - .016, .023, .23)
    for start, amp in ((.011, 1), (.031, .81), (.053, .59), (.092, .46), (.152, .24)):
        x += amp * air(t, 1900, 11300) * knock(t - start, .0006, .011)
        add(x, amp * .43 * shard(uniform(900, 1850), .053), start)
    y = space(np.tanh(.89 * x), .29, .37, True)
    # Fragments fly out from the point of contact. Larger pieces bounce,
    # re-exciting the same resonances with progressively less energy.
    for _ in range(115):
        f = uniform(1250, 6350)
        size = 1250 / f
        delay = .014 + rng.exponential(.105)
        side = uniform(-1, 1)
        amp = uniform(.13, .39) * (.55 + .45 * size)
        fragment = shard(f, .035 + .109 * size)
        u = np.arange(len(fragment)) / RATE
        pan = side * smooth(u + delay, .015, .35)
        add(y[:, 0], amp * fragment * (1 - pan), delay)
        add(y[:, 1], amp * fragment * (1 + pan), delay)
        flight = uniform(.28, 1.35)
        for _ in range(3):
            delay += flight
            if delay > 2.85:
                break
            flight *= uniform(.32, .58)
            amp *= uniform(.34, .69)
            add(y[:, 0], amp * fragment * (1 - side), delay)
            add(y[:, 1], amp * fragment * (1 + side), delay)
    return np.tanh(1.17 * y)


def render(cue):
    # The replay pair can be rendered in isolation without changing its noise.
    if cue in (rush, shatter):
        rng.bit_generator.state = np.random.default_rng(202 if cue is rush else 238).bit_generator.state
    x = cue()
    y = x.reshape(len(x), -1)
    t = np.arange(len(x)) / RATE
    fade_start = 1.734 if cue is rush else t[-1] * .9
    y *= (smooth(t, 0, .0005) * smooth(t, t[-1], fade_start))[:, None]
    assert np.isfinite(y).all() and np.max(np.abs(y)) > 0
    # Leave transient headroom for the lossy encoding of the glass.
    ceiling = {hit: .68, release: .68, rush: .67, shatter: .56}.get(cue, .79)
    y *= ceiling / np.max(np.abs(y))
    path = OUT / (cue.__name__ + ".ogg")
    subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-f", "f32le", "-ar",
                    str(RATE), "-ac", str(y.shape[1]), "-i", "-", "-c:a", "libvorbis",
                    "-q:a", "5", "-bitexact", str(path)], input=y.astype("<f4").tobytes(), check=True)
    raw = subprocess.check_output(["ffmpeg", "-loglevel", "error", "-i", str(path),
                                   "-f", "f32le", "-"])
    decoded = np.frombuffer(raw, "<f4").reshape(-1, y.shape[1])
    # Decoders may include a trailing Vorbis padding block.
    assert abs(len(decoded) - len(x)) <= 1024, (cue.__name__, len(x), len(decoded))
    assert .3 < np.max(np.abs(decoded)) < .98
    if cue is suspend:
        assert np.max(np.abs(decoded[-RATE // 5:])) < .0001
    print(cue.__name__, path.stat().st_size, len(x) / RATE, "s", "peak/rms dB",
          np.round(20 * np.log10([np.max(np.abs(decoded)), np.mean(decoded**2)**.5]), 1))


if __name__ == "__main__":
    OUT.mkdir(exist_ok=True, parents=True)
    for effect in (draw, pulse, release, wind, suspend, hit, center, crowd, rush, shatter):
        render(effect)
