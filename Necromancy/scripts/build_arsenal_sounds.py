"""blender -b --python scripts/build_arsenal_sounds.py -> synthesizes every weapon, armor and ability sound from scratch and saves mono OGG files."""
import os
import aud
import numpy as np
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "necromancy", "sounds")
SR = 44100
rng = np.random.default_rng(13)
os.makedirs(OUT, exist_ok=True)


def T(d): return np.arange(int(SR * d)) / SR
def noise(d): return rng.uniform(-1, 1, int(SR * d))


def band(x, lo, hi, soft=.35):
    """Smooth band-pass in the frequency domain."""
    f = np.fft.rfftfreq(len(x), 1 / SR) + 1e-6
    g = 1 / (1 + (lo / f) ** (2 / soft)) / (1 + (f / hi) ** (2 / soft))
    return np.fft.irfft(np.fft.rfft(x) * g, len(x))


def norm(x): return x / (np.abs(x).max() + 1e-9)
def env(d, attack, decay): t = T(d); return np.minimum(1, t / attack) * np.exp(-np.maximum(0, t - attack) / decay)
def bell(d, mid, width): return np.exp(-((T(d) - mid) / width) ** 2)
def sweep(d, a, b, curve=1.0): t = T(d) / d; return np.sin(2 * np.pi * np.cumsum(a + (b - a) * t ** curve) / SR)
def tone(d, f, vib=0, rate=5): t = T(d); return np.sin(2 * np.pi * f * t + vib * np.sin(2 * np.pi * rate * t))


def mix(d, *parts):
    """parts: (start seconds, volume, signal)"""
    out = np.zeros(int(SR * d))
    for at, vol, s in parts:
        i = int(at * SR); k = min(len(s), len(out) - i)
        if k > 0: out[i:i + k] += vol * s[:k]
    return out


def room(x, d=.5, amount=.25):
    """A short dark reverb, like a crypt."""
    ir = noise(d) * np.exp(-T(d) / (d / 4)); ir = band(ir, 150, 3200); n = len(x) + len(ir)
    wet = np.fft.irfft(np.fft.rfft(x, n) * np.fft.rfft(ir, n), n)
    return norm(np.pad(norm(x), (0, len(ir))) + amount * norm(wet))


def knock(f, d=.14, wood=.02):
    """One bone hitting another: a few short inharmonic tones and a click."""
    s = sum(a * tone(d, f * r) * env(d, .0006, wood * k) for r, a, k in ((1, 1, 1.4), (2.76, .6, .8), (5.4, .35, .5), (8.9, .2, .3)))
    return norm(s + .5 * band(noise(d), 1500, 9000) * env(d, .0004, .004))


def rattle(d, count, lo=700, hi=1900):
    return mix(d, *[(rng.uniform(0, max(.01, d - .15)), rng.uniform(.3, 1), knock(rng.uniform(lo, hi), .1, .012)) for _ in range(count)])


def whoosh(d, lo, hi, mid=.45): return norm(band(noise(d), lo, hi) * bell(d, d * mid, d * .2))
def boom(d, f): return norm(sweep(d, f * 2.2, f, .4) * env(d, .003, d / 4))


def ghost(d, freqs, breath=.35):
    """Breathy voice: detuned notes with vibrato plus airy noise."""
    s = sum(tone(d, f * k, 2.5, rng.uniform(4, 6)) for f in freqs for k in (1, 1.007, 2.003)) / (3 * len(freqs))
    return norm(s + breath * band(noise(d), 600, 2600))


def save(name, x, vol=.85, fade=.02):
    x = norm(x - x.mean()) * vol; k = int(fade * SR)
    x[-k:] *= np.linspace(1, 0, k); x[:60] *= np.linspace(0, 1, 60)
    aud.Sound.buffer(x.astype(np.float32).reshape(-1, 1), SR).write(f"{OUT}/{name}.ogg", SR, 1, aud.FORMAT_S16, aud.CONTAINER_OGG, aud.CODEC_VORBIS, 112000)


for i in range(3):
    save(f"swing_light{i + 1}", mix(.34, (0, 1, whoosh(.3, 500 + 120 * i, 4200)), (.02, .18, sweep(.28, 900 + 90 * i, 420) * bell(.28, .13, .06))), .6)
    save(f"hit{i + 1}", room(mix(.3, (0, 1, boom(.22, 95 + 9 * i)), (0, .9, knock(620 + 130 * i, .2, .03)), (.03, .5, knock(1150 - 90 * i, .12)), (.07, .3, knock(1600 + 70 * i, .1)), (0, .5, band(noise(.12), 300, 2500) * env(.12, .001, .025))), .25, .15))
for i in range(2):
    save(f"swing_heavy{i + 1}", mix(.55, (0, 1, whoosh(.5, 120, 1300 + 200 * i)), (0, .5, sweep(.5, 170, 75) * bell(.5, .24, .1))), .75)

save("grave_grip", room(mix(.9, (0, .8, boom(.4, 60)), (0, .7, band(noise(.6), 90, 700) * bell(.6, .2, .13)), (.08, .8, rattle(.4, 9, 500, 1300)), (.42, 1, knock(520, .25, .05)), (.45, .8, knock(790, .2, .04))), .5, .25))
save("soul_drain", room(mix(1.1, (0, .9, norm(sweep(.9, 260, 980, 2) * bell(.9, .5, .24))), (0, .8, ghost(1.0, (220, 330)) * bell(1.0, .5, .27)), (.6, .35, norm(tone(.4, 1320) * env(.4, .01, .1)))), .7, .4), .75)
save("bone_burst", room(mix(.8, (0, 1, boom(.5, 52)), (0, .9, band(noise(.35), 200, 5000) * env(.35, .001, .07)), (.02, .9, rattle(.45, 16, 500, 2200)), (.0, .8, knock(430, .25, .05))), .5, .25))
bub = [(rng.uniform(0, .8), rng.uniform(.3, .8), sweep(.09, f, f * 1.9) * env(.09, .01, .03)) for f in rng.uniform(140, 420, 16)]
save("rot_curse", room(mix(1.1, (0, .8, norm(band(noise(1.0), 80, 520)) * bell(1.0, .4, .26)), (0, .5, ghost(1.0, (98, 116.5, 139)) * bell(1.0, .45, .28)), *bub), .5, .25), .8)
save("grave_call", room(mix(1.3, (0, .9, norm(band(noise(.9), 60, 420)) * bell(.9, .35, .2)), (.1, .6, boom(.6, 48)), (.35, .9, rattle(.6, 13, 600, 1700)), (.45, .5, ghost(.8, (110, 164.8), .6) * bell(.8, .35, .2))), .6, .3))
t = T(1.1)
scream = sum(np.sin(2 * np.pi * np.cumsum(f * (1 + .45 * np.exp(-((t - .28) / .2) ** 2)) + 14 * np.sin(2 * np.pi * 9 * t)) / SR) / k for k, f in enumerate((430, 645, 861, 1290), 1))
save("terror", room(mix(1.1, (0, 1, norm(scream) * bell(1.1, .4, .24)), (0, .8, whoosh(1.1, 900, 5200, .38))), .9, .5), .75)
save("soul_collect", room(mix(.6, (0, .8, norm(tone(.4, 784) * env(.4, .01, .09))), (.07, .8, norm(tone(.4, 1175) * env(.4, .01, .1))), (0, .3, ghost(.5, (392,)) * bell(.5, .2, .1))), .5, .35), .55)
creak = lambda d, a, b, n: mix(d, *[((i / n) ** .85 * (d - .05), .5 + .5 * i / n, knock(a + (b - a) * i / n, .05, .008)) for i in range(n)])
save("bow_draw", mix(.95, (0, .9, creak(.9, 300, 760, 34)), (0, .35, norm(sweep(.9, 120, 260) * bell(.9, .6, .25)))), .5)
pluck = lambda f, d: norm(sum(tone(d, f * k) * env(d, .001, .09 / k) / k for k in range(1, 7)))
save("bow_shoot", room(mix(.5, (0, 1, pluck(196, .35)), (0, .7, whoosh(.3, 700, 6000, .3)), (0, .5, knock(850, .1))), .3, .15), .75)
save("crossbow_load", mix(1.0, (0, .7, creak(.75, 240, 520, 22)), (.76, 1, knock(480, .2, .03)), (.8, .7, knock(1300, .1))), .6)
save("crossbow_shoot", room(mix(.5, (0, 1, pluck(130, .3)), (0, .9, boom(.25, 80)), (0, .8, knock(560, .15, .03)), (.01, .6, whoosh(.3, 500, 7000, .25))), .3, .15), .85)
save("soul_arrow", room(mix(.8, (0, .9, ghost(.7, (523, 784), .5) * bell(.7, .25, .14)), (0, .4, whoosh(.6, 1200, 6000, .3))), .6, .45), .5)
save("shield_block", room(mix(.5, (0, 1, boom(.3, 85)), (0, 1, knock(410, .3, .06)), (0, .6, knock(1010, .2, .04)), (.05, .3, rattle(.2, 4))), .3, .2))
save("armor_equip", room(mix(.6, (0, .9, rattle(.5, 11, 600, 1500)), (.12, .6, knock(360, .2, .04)), (0, .25, whoosh(.4, 300, 2200))), .3, .15), .65)
save("armor_dodge", room(mix(.7, (0, 1, whoosh(.45, 500, 5000, .3)), (.05, .45, ghost(.5, (440, 660), .8) * bell(.5, .2, .1))), .5, .35), .6)
save("wing_flap", mix(.5, (0, 1, whoosh(.42, 90, 900, .4)), (.05, .25, rattle(.25, 4, 900, 1700))), .6)
save("tool_luck", room(mix(.8, *[(.07 * i, .7, norm((tone(.5, f) + .4 * tone(.5, f * 2.76)) * env(.5, .002, .12))) for i, f in enumerate((659, 880, 1319))]), .5, .3), .5)
save("rod_cast", mix(.5, (0, 1, whoosh(.32, 900, 7000, .4)), (.14, .35, rattle(.3, 8, 1500, 2600))), .5)
save("crate_open", room(mix(1.0, (0, .8, creak(.6, 190, 420, 20)), (0, .5, norm(band(noise(.8), 70, 500)) * bell(.8, .35, .18)), (.62, 1, knock(260, .3, .06)), (.3, .4, ghost(.6, (147, 220), .8) * bell(.6, .3, .12))), .6, .3), .7)
save("crate_close", room(mix(.6, (0, .5, creak(.22, 420, 230, 8)), (.24, 1, boom(.3, 70)), (.24, .9, knock(300, .25, .05)), (.29, .4, rattle(.2, 4))), .4, .25), .75)
# ---- Inferno and Knight sets ----
def crackle(d, count): return mix(d, *[(rng.uniform(0, d - .03), rng.uniform(.2, 1), band(noise(.02), 1800, 9000) * env(.02, .0005, .004)) for _ in range(count)])
def chime(f, d=.6, ring=.16): return norm(sum(a * tone(d, f * k) * env(d, .002, ring / r) for k, a, r in ((1, 1, 1), (2.76, .4, 1.6), (5.4, .2, 2.4))))


for i in range(2):
    save(f"swing_fire{i + 1}", mix(.45, (0, 1, whoosh(.4, 180 + 60 * i, 1500)), (.02, .5, whoosh(.36, 900, 5200, .5)), (.08, .35, crackle(.3, 14))), .6)
save("hellfire", room(mix(1.2, (0, 1, boom(.5, 55)), (0, 1, norm(band(noise(1.1), 90, 900)) * bell(1.1, .3, .28)), (0, .5, norm(band(noise(1.1), 900, 5000)) * bell(1.1, .22, .2)), (.1, .6, crackle(1.0, 60))), .5, .2))
save("void_pull", room(mix(1.1, (0, .9, norm(sweep(.8, 420, 48, .6) * bell(.8, .45, .28))), (0, .7, norm(band(noise(.8), 150, 1800)) * np.linspace(0, 1, int(SR * .8)) ** 2), (.76, 1, boom(.3, 44)), (0, .3, ghost(.9, (92, 138)) * bell(.9, .5, .25))), .7, .35), .8)
save("blood_rage", room(mix(1.0, (0, 1, boom(.25, 58)), (.17, .7, boom(.22, 50)), (.5, 1, boom(.25, 60)), (.66, .7, boom(.22, 52)), (0, .5, norm(sum(np.sign(tone(.9, f, 3, 7)) for f in (73, 110, 147))) * bell(.9, .45, .26) * .6)), .4, .2), .85)
save("deep_freeze", room(mix(.9, (0, .8, crackle(.35, 45)), (0, .6, norm(band(noise(.5), 2500, 9000)) * env(.5, .004, .1)), *[(rng.uniform(0, .3), rng.uniform(.3, .7), chime(f, .4, .07)) for f in rng.uniform(1900, 4200, 9)], (0, .5, knock(900, .2, .03))), .5, .3), .7)
save("venom_cloud", room(mix(1.1, (0, .9, norm(band(noise(1.0), 1800, 7500)) * bell(1.0, .3, .24)), *[(rng.uniform(.05, .8), rng.uniform(.3, .8), sweep(.08, f, f * 2.1) * env(.08, .01, .025)) for f in rng.uniform(220, 640, 18)]), .4, .2), .65)
save("royal_smite", room(mix(1.2, (0, 1, norm(band(noise(.2), 700, 9000)) * env(.2, .0005, .03)), (.01, 1, boom(.7, 42)), (.05, .6, norm(band(noise(.9), 60, 420)) * env(.9, .02, .22)), (.02, .55, chime(587, .9, .22)), (.02, .45, chime(880, .9, .2))), .7, .3))
save("blessing", room(mix(1.3, *[(.09 * i, .6, chime(f, .8, .2)) for i, f in enumerate((523, 659, 784, 1047))], (0, .5, ghost(1.1, (262, 392, 523), .15) * bell(1.1, .5, .28))), .8, .45), .55)
spin = norm(band(noise(.45), 1400, 7000)) * (.5 + .5 * np.sin(2 * np.pi * 26 * T(.45))) * bell(.45, .16, .12)
save("star_throw", mix(.5, (0, 1, spin), (0, .4, chime(1480, .4, .08))), .55)
print("SOUNDS", len(os.listdir(OUT)), sum(os.path.getsize(f"{OUT}/{f}") for f in os.listdir(OUT)) // 1024, "KB")
