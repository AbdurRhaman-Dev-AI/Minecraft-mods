"""Model, textures, animations and item art of the Demon Wolf, plus its recipes and spawn entry.

    python boss_mod/scripts/build_wolf_assets.py
Writes only new files into the mod folder this script stands in. No third party packages needed.
"""
import json
import math
import random
import struct
import zlib
from pathlib import Path

MOD = Path(__file__).resolve().parents[1]
RES = MOD / "src" / "main" / "resources"
ASSETS = RES / "assets" / "necromancy"
DATA = RES / "data" / "necromancy"
DENSITY = 2
ATLAS_W = 512


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, separators=(",", ":")) + "\n", encoding="utf-8")


def write_png(path, width, height, pixels):
    path.parent.mkdir(parents=True, exist_ok=True)

    def chunk(kind, body):
        return struct.pack(">I", len(body)) + kind + body + struct.pack(">I", zlib.crc32(kind + body) & 0xFFFFFFFF)

    raw = b"".join(b"\0" + bytes(v for p in pixels[y * width:(y + 1) * width] for v in p) for y in range(height))
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0))
                     + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))


# ------------------------------------------------------------------ model

BONES = []
BY_NAME = {}


def bone(name, parent, pivot, rotation=None):
    entry = {"name": name, "pivot": list(pivot), "cubes": []}
    if parent:
        entry["parent"] = parent
    if rotation:
        entry["rotation"] = list(rotation)
    BONES.append(entry)
    BY_NAME[name] = entry
    return name


def cube(owner, material, x, y, z, w, h, d, rot=None, pivot=None):
    entry = {"origin": [x, y, z], "size": [w, h, d], "material": material}
    if rot:
        entry["rotation"] = list(rot)
        entry["pivot"] = list(pivot) if pivot else [x + w / 2, y + h / 2, z + d / 2]
    BY_NAME[owner]["cubes"].append(entry)


def centred(owner, material, cx, cy, cz, w, h, d, rot=None, pivot=None):
    cube(owner, material, cx - w / 2, cy - h / 2, cz - d / 2, w, h, d, rot, pivot)


def spike(owner, material, base, width, length, rot, tip=None):
    """A tapering point rising from base, then turned about it."""
    x, y, z = base
    at = 0
    for share, thick in ((.45, 1.0), (.33, .65), (.22, .35)):
        size = max(.6, width * thick)
        part = tip if tip and share == .22 else material
        cube(owner, part, x - size / 2, y + at, z - size / 2, size, length * share, size, rot, base)
        at += length * share


FLAMES = []


def flame(parent, base, width, height, rot=(0, 0, 0)):
    """Two crossed sheets of fire, on a bone of their own so that they can flicker."""
    name = bone(f"flame_{len(FLAMES)}", parent, base, rot)
    FLAMES.append(name)
    x, y, z = base
    cube(name, "flame", x - width / 2, y - 1, z, width, height, 0)
    cube(name, "flame", x, y - 1, z - width / 2, 0, height, width)


def build():
    bone("root", None, (0, 0, 0))
    bone("body", "root", (0, 18, 9))
    cube("body", "fur", -6.5, 14, 4, 13, 13, 11)
    cube("body", "fur2", -5.5, 15, -3, 11, 10, 8)
    cube("body", "fur", -8, 14, -13, 16, 15, 11)
    for i, z in enumerate((-10, -5, 0, 5, 10)):
        top = 29 if z < -2 else 25 if z < 4 else 27
        spike("body", "red", (0, top - 1, z), 3.2, 7 - i * .4, (-48, 0, 0))
        for s in (-1, 1):
            spike("body", "fur2", (s * 4, top - 2, z + 2), 3, 7, (-55, 0, s * 25))
        flame("body", (0, top, z + 2), 9, 12 - i, (-55, 0, 0))
    for s in (-1, 1):
        for z in (-11, -6, 6, 11):
            spike("body", "fur2", (s * 6.5, 15, z), 2.6, 5, (-140, 0, s * 12))
        # Shoulder and hip plates, layered
        centred("body", "red", s * 8.8, 24, -8, 2, 8, 9, (0, 0, s * 14))
        centred("body", "red", s * 9.8, 26.5, -7, 1.4, 4, 11, (18, 0, s * 20))
        centred("body", "gem", s * 10.4, 22, -9, 1.2, 3.4, 3.4, (45, 0, 0))
        spike("body", "red", (s * 8.5, 27, -6), 3, 10, (-62, 0, s * 34))
        centred("body", "red", s * 7.2, 23, 9.5, 1.8, 7, 8, (0, 0, s * 10))
        centred("body", "gem", s * 8.3, 22, 10, 1, 3, 3, (45, 0, 0))
        spike("body", "red", (s * 6.5, 25, 10), 2.8, 9, (-70, 0, s * 30))
        flame("body", (s * 8, 27, -5), 6, 10, (-65, 0, s * 30))
        # Chains slung along the flank
        for n, (y, z, tilt) in enumerate(((22.5, -10, 24), (20.5, -5.6, 8), (20.5, -1, -8), (22.5, 3.4, -24))):
            centred("body", "chain", s * (8.6 if z < -2 else 6.4), y, z, .8, 1.6, 5.4, (tilt, 0, 0))
        centred("body", "chain", s * 8.6, 18, -8, .8, 1.4, 6, (-30, 0, 0))
        side = bone(f"banner_{'l' if s < 0 else 'r'}", "body", (s * 8.8, 22, -2))
        cube(side, "banner", s * 8.8 - .4, 11, -4.5, .8, 11, 5)
        cube(side, "banner", s * 8.8 - .4, 9, -3.2, .8, 2, 2.4)
        centred(side, "gem", s * 9.3, 22.5, -2, 1.2, 3, 3, (45, 0, 0))

    front = bone("banner_front", "body", (0, 21, -15))
    cube(front, "banner", -3, 9, -17, 6, 12, .8)
    cube(front, "banner", -1.6, 7, -17, 3.2, 2, .8)
    centred(front, "gem", 0, 21.5, -17.2, 3.4, 3.4, 1.2, (0, 0, 45))
    for s in (-1, 1):
        centred("body", "chain", s * 5.5, 22.5, -14.2, 7, 1.4, .8, (0, 0, s * 22))

    bone("armor_body", "body", (0, 18, 9))
    cube("armor_body", "armor", -8.6, 28.6, -12.5, 17.2, 1.8, 11)
    cube("armor_body", "armor", -7.2, 26.6, 4, 14.4, 1.8, 10)
    cube("armor_body", "armor", -6.2, 24.6, -2, 12.4, 1.4, 7)
    cube("armor_body", "armor", -8.6, 13.4, -14, 17.2, 7, 2)
    for s in (-1, 1):
        cube("armor_body", "armor", s * 8.3 - .7, 16, -12, 1.4, 12, 9)
        cube("armor_body", "armor", s * 6.9 - .7, 16, 5, 1.4, 10, 9)
        centred("armor_body", "gem", s * 9.4, 24, -5, .8, 3, 3, (45, 0, 0))
    for z in (-9, -4, 8):
        spike("armor_body", "armor", (0, 29.5, z), 2.6, 5, (-35, 0, 0))

    bone("neck", "body", (0, 24, -11))
    cube("neck", "fur", -5.5, 20, -17, 11, 12, 8)
    # The ruff: rings of jagged locks fanning back from the head
    for ring, (z, length, lean) in enumerate(((-15, 9, -48), (-12, 11, -62))):
        for k in range(12):
            angle = k * 30 + ring * 15
            if 150 < angle < 210:
                continue
            a = math.radians(angle)
            base = (math.sin(a) * 5, 26 + math.cos(a) * 5.5, z)
            spike("neck", "red" if (k + ring) % 4 == 0 else "fur2", base, 3.6, length, (lean * max(.35, math.cos(a)), 0, angle if angle <= 180 else angle - 360))
    for s in (-1, 1):
        flame("neck", (s * 5, 30, -13), 7, 13, (-50, 0, s * 35))
    flame("neck", (0, 32, -13), 9, 15, (-45, 0, 0))

    bone("collar", "neck", (0, 24, -16))
    cube("collar", "collar", -6, 31.6, -17.6, 12, 1.2, 2.2)
    cube("collar", "collar", -6, 19.2, -17.6, 12, 1.2, 2.2)
    for s in (-1, 1):
        cube("collar", "collar", s * 5.9 - .6, 20.4, -17.6, 1.2, 11.2, 2.2)
    centred("collar", "collar", 0, 18, -17.2, 3, 3, 1.6, (0, 0, 45))

    bone("head", "neck", (0, 28, -16))
    cube("head", "fur", -6, 25, -23, 12, 11, 8)
    cube("head", "fur2", -3, 27, -30, 6, 4.4, 7)
    cube("head", "red", -1.6, 31.4, -29, 3.2, 1.2, 6)
    cube("head", "nose", -2, 29.4, -31, 4, 2.2, 1.4)
    cube("head", "mouth", -2.6, 26.4, -29.4, 5.2, .7, 7)
    cube("head", "red", -1.4, 33, -24, 2.8, 5, 1.6)
    spike("head", "red", (0, 36, -21), 3, 7, (-30, 0, 0))
    for s in (-1, 1):
        cube("head", "eye", s * 3.5 - 1.9, 30.4, -23.6, 3.8, 2.2, .8, (0, 0, s * 18))
        cube("head", "eye", s * 6.1 - .2, 30.6, -22.6, .4, 1.6, 3, (s * 0, 0, 0))
        centred("head", "red", s * 3.6, 33.9, -23.2, 5, 1.6, 1.6, (0, 0, s * 24))
        centred("head", "red", s * 6.2, 29, -21, 1.2, 3, 7, (0, s * 12, s * -8))
        cube("head", "fang", s * 2.2 - .5, 23.8, -29.2, 1, 2.8, 1)
        cube("head", "fang", s * 2.4 - .4, 25, -26.4, .8, 1.6, .8)
        cube("head", "fang", s * .9 - .35, 25.4, -29.4, .7, 1.2, .7)
        for n, (y, z, out) in enumerate(((33, -20, 62), (29, -19, 92), (26, -20, 122))):
            spike("head", "red" if n == 1 else "fur2", (s * 5.6, y, z), 3.4, 8, (-42, 0, s * out))
        flame("head", (s * 6, 32, -17), 5, 9, (-70, 0, s * 45))

        ear = bone(f"ear_{'l' if s < 0 else 'r'}", "head", (s * 4, 35, -19), (-16, 0, s * 20))
        cube(ear, "red", s * 4 - 2, 34, -20.5, 4, 5, 2.6)
        cube(ear, "fur2", s * 4 - 1.2, 35, -20.8, 2.4, 3.6, .4)
        cube(ear, "red", s * 4.6 - 1.5, 39, -20.2, 3, 5, 2)
        cube(ear, "red", s * 5.2 - 1, 44, -19.9, 2, 4, 1.4)
        cube(ear, "red", s * 5.8 - .5, 48, -19.7, 1, 3, 1)
        spike(ear, "red", (s * 6, 40, -19.2), 2.2, 6, (0, 0, s * 42))
        flame(ear, (s * 5, 43, -18.6), 6, 13, (-18, 0, s * 8))
        horn = bone(f"horn_{'l' if s < 0 else 'r'}", "head", (s * 2.5, 36, -17), (-52, 0, s * 12))
        spike(horn, "red", (s * 2.5, 35, -17), 3, 12, None)
        flame(horn, (s * 2.5, 43, -16.5), 4.5, 9)

    bone("jaw", "head", (0, 26, -22), (16, 0, 0))
    cube("jaw", "mouth", -2.6, 24.6, -28.4, 5.2, .6, 6.4)
    cube("jaw", "jawtrim", -2.6, 22.8, -28.6, 5.2, 1.8, 6.8)
    cube("jaw", "fur", -3.2, 22.6, -23.5, 6.4, 2.8, 4)
    for s in (-1, 1):
        cube("jaw", "fang", s * 1.9 - .4, 25.2, -28.2, .8, 2.2, .8)
        cube("jaw", "fang", s * 2.1 - .3, 25.2, -25.4, .6, 1.2, .6)
        spike("jaw", "fur2", (s * 2, 23, -21), 2.4, 5, (-145, 0, s * 20))

    bone("armor_head", "head", (0, 28, -16))
    cube("armor_head", "armor", -5, 35.8, -23.6, 10, 1.4, 8)
    cube("armor_head", "armor", -2.2, 32.8, -24.4, 4.4, 3.2, 1.2)
    centred("armor_head", "gem", 0, 34.6, -24.8, 2, 2, .8, (0, 0, 45))
    for s in (-1, 1):
        cube("armor_head", "armor", s * 6.2 - .6, 30, -22, 1.2, 6, 7)

    for s, side in ((-1, "l"), (1, "r")):
        leg("f" + side, s, s * 7, -9, False)
        leg("b" + side, s, s * 6.2, 10, True)
    tails()


def leg(tag, s, x, z, rear):
    top = bone(f"leg_{tag}", "root", (x, 20, z))
    low_z = z + (2 if rear else 0)
    if rear:
        cube(top, "fur", x - 3, 11, z - 4, 6, 11, 8, (-14, 0, 0))
        spike(top, "fur2", (x, 17, z + 4), 3, 7, (115, 0, 0))
        centred(top, "red", x + s * 3.2, 16, z, 1.4, 6, 4, (-25, 0, 0))
        centred(top, "gem", x + s * 4, 17, z, .8, 2.4, 2.4, (45, 0, 0))
    else:
        cube(top, "fur", x - 2.75, 10, z - 3, 5.5, 12, 6)
        centred(top, "red", x + s * 3, 17, z - .5, 1.4, 7, 5, (18, 0, 0))
        spike(top, "red", (x + s * 2.4, 17, z + 2), 2.4, 7, (-130, 0, s * 18))
        spike(top, "fur2", (x, 16, z + 2.4), 3, 6, (-135, 0, 0))
    low = bone(f"low_{tag}", top, (x, 11.5, low_z))
    cube(low, "fur2", x - 2.25, 2.5, low_z - 2.25, 4.5, 9.5, 4.5)
    centred(low, "red", x, 7, low_z - 2.8, 3.4, 8, 1.4, (-6, 0, 0))
    centred(low, "red", x + s * 2.6, 8, low_z, 1, 5, 3)
    centred(low, "gem", x, 9, low_z - 3.6, 1.8, 1.8, .6, (0, 0, 45))
    spike(low, "red", (x, 9.5, low_z + 1.5), 2.2, 6, (-125, 0, 0))
    flame(low, (x, 8, low_z + 2.5), 5, 8, (-75, 0, 0))
    paw = bone(f"paw_{tag}", low, (x, 3, low_z))
    cube(paw, "fur", x - 3, 0, low_z - 4, 6, 3, 6.5)
    cube(paw, "red", x - 3.4, 2.4, low_z - 3, 6.8, 1.6, 5.4)
    for toe in (-2.1, 0, 2.1):
        cube(paw, "claw", x + toe - .8, 0, low_z - 6.6, 1.6, 2.2, 2.8)
        cube(paw, "claw", x + toe - .4, 0, low_z - 7.8, .8, 1.2, 1.4)
    guard = bone(f"armor_leg_{tag}", low, (x, 11.5, low_z))
    cube(guard, "armor", x - 2.9, 4, low_z - 3.4, 5.8, 6.5, 2)
    cube(guard, "armor", x + s * 2.9 - .5, 4, low_z - 2, 1, 6, 4)


def tails():
    # name, pivot x, spread, lift, length
    for i, (x, spread, lift, size) in enumerate(((-4, -36, 22, .85), (-2, -19, 42, 1.0), (0, 0, 56, 1.12), (2, 19, 42, 1.0), (4, 36, 22, .85))):
        first = bone(f"tail{i}_1", "body", (x, 23, 13), (lift, spread, 0))
        cube(first, "fur", x - 2.5, 20.5, 12, 5, 5, 11 * size)
        z2 = 13 + 10 * size
        second = bone(f"tail{i}_2", first, (x, 23, z2), (13, 0, 0))
        cube(second, "fur2", x - 4, 19, z2 - 1, 8, 8, 11 * size)
        cube(second, "red", x - 1.2, 26.4, z2, 2.4, 1.4, 9 * size)
        for s in (-1, 1):
            cube(second, "red", x + s * 4 - .5, 21, z2 + 1, 1, 3, 7 * size)
            spike(second, "fur2", (x + s * 3, 23, z2 + 4), 3, 8 * size, (-65, 0, s * 75))
            flame(second, (x + s * 3.5, 23, z2 + 5), 7, 10 * size, (-70, 0, s * 70))
        flame(second, (x, 26, z2 + 4), 9, 12 * size, (-48, 0, 0))
        z3 = z2 + 9 * size
        third = bone(f"tail{i}_3", second, (x, 23, z3), (16, 0, 0))
        cube(third, "fur", x - 3, 20, z3, 6, 6, 8 * size)
        cube(third, "red", x - 1, 25.4, z3 + 1, 2, 1.2, 6 * size)
        end = z3 + 6 * size
        flame(third, (x, 23, end), 13 * size, 17 * size, (-90, 0, 0))
        flame(third, (x, 24, end - 1), 9 * size, 14 * size, (-55, 0, 0))


# ------------------------------------------------------------------ texture

def mix(a, b, t):
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3))


def paint(material, face, w, h, rng):
    """The pixels of one face, and which of them shine."""
    shade = {"up": 1.18, "north": 1.0, "east": .9, "west": .9, "south": .82, "down": .66}[face]
    pixels = [(0, 0, 0, 0)] * (w * h)
    glow = set()

    def put(x, y, colour, lit=False, flat=False):
        k = 1 if lit or flat else shade
        pixels[y * w + x] = tuple(max(0, min(255, round(c * k))) for c in colour) + (255,)
        if lit:
            glow.add(y * w + x)

    if material == "flame":
        height, x = [], 0
        while x < w:
            tongue = rng.randint(2, 4)
            peak = rng.uniform(.5, 1.0) * (1 - .45 * abs((x + tongue / 2) / w - .5) * 2)
            for n in range(tongue):
                height.append(peak * (1 - .22 * abs(n - (tongue - 1) / 2)))
            x += tongue
        for x in range(w):
            lean = rng.random()
            for y in range(h):
                up = 1 - (y + .5) / h
                sway = int(round(math.sin(up * 7 + lean * .6) * up * 1.8))
                top = height[max(0, min(w - 1, x + sway))]
                edge = abs((x + .5) / w - .5) * 2
                if up > top or (up < .12 and edge > .45 + up * 4) or (up > .35 and rng.random() < up * .09):
                    continue
                heat = up / max(top, .01) * .75 + edge * .45
                colour = (255, 190, 255) if heat < .3 else (232, 92, 255) if heat < .52 else (176, 36, 240) if heat < .8 else (110, 16, 190)
                put(x, y, colour, True)
        return pixels, glow

    base = {"fur": (30, 20, 42), "fur2": (20, 13, 30), "red": (188, 14, 46), "banner": (176, 12, 38), "chain": (120, 112, 136),
            "eye": (222, 150, 255), "fang": (232, 228, 240), "claw": (136, 40, 214), "mouth": (92, 14, 112), "nose": (44, 24, 60),
            "jawtrim": (96, 48, 140), "collar": (226, 226, 226), "armor": (52, 42, 70), "gem": (236, 24, 72)}[material]
    streak = [rng.uniform(-1, 1) for _ in range(w)]
    for y in range(h):
        for x in range(w):
            noise = rng.uniform(-1, 1)
            edge = x in (0, w - 1) or y in (0, h - 1)
            lit = flat = False
            if material in ("fur", "fur2"):
                lock = streak[x] + math.sin((y + streak[x] * 5) * .9)
                colour = tuple(c * (1 + lock * .22 + noise * .12) for c in base)
                if lock > 1.35 and rng.random() < .55:
                    colour = (78, 40, 112)
                if (y + x * 3 + int(streak[x] * 4)) % 9 == 0:
                    colour = tuple(c * .55 for c in base)
            elif material == "red":
                colour = tuple(c * (1 - .38 * y / h + noise * .08) for c in base)
                if (x + y * 2) % 11 < 2:
                    colour = mix(colour, (255, 56, 104), .4)
                if edge and w > 2 and h > 2:
                    colour = (255, 62, 118) if y == 0 or x == 0 else (102, 4, 34)
                    lit = y == 0
                if w > 6 and h > 6 and abs(x - w // 2) + abs(y - h // 2) in (2, 3) and x % 2 == 0:
                    colour, lit = (255, 80, 150), True
            elif material == "banner":
                colour = tuple(c * (1 - .25 * y / h + noise * .07) for c in base)
                if x in (0, w - 1) or y in (0, h - 1):
                    colour = (70, 4, 26)
                elif x in (1, w - 2) or y == 1:
                    colour = (255, 58, 100)
                if w >= 7 and h >= 14:
                    cx, cy = (w - 1) // 2, h // 2
                    dx, dy = x - cx, y - cy
                    if (dx == 0 and -6 <= dy <= 6) or (dy in (-3, 2) and -3 <= dx <= 3) or (dy in (-2, -1) and abs(dx) == 3) or (dy == 5 and abs(dx) <= 2):
                        colour, lit = (255, 168, 214), True
            elif material == "chain":
                link = (x // 3 + y // 3) % 2
                colour = tuple(c * (1.25 if (x % 3, y % 3) == (0, 0) else 1 if link else .5) for c in base)
                flat = True
            elif material == "eye":
                colour = (255, 226, 255) if abs(x + .5 - w / 2) < w / 5 else (214, 84, 255)
                lit = True
            elif material == "fang":
                colour = mix((255, 252, 255), (164, 150, 188), y / max(1, h - 1))
            elif material == "claw":
                colour = mix((92, 20, 160), (218, 110, 255), x / max(1, w - 1) if face in ("east", "west") else y / max(1, h - 1))
                lit = y >= h // 2
            elif material == "mouth":
                colour = tuple(c * (1 + noise * .25) for c in base)
                lit = rng.random() < .08
            elif material == "jawtrim":
                colour = tuple(c * (1 + noise * .15) for c in base)
                if y == 0:
                    colour, lit = (190, 96, 255), True
            elif material == "collar":
                colour = tuple(c * (1 + noise * .07) for c in base)
                if edge:
                    colour = (150, 150, 150)
                elif (x + y) % 5 == 0:
                    colour = (255, 255, 255)
            elif material == "armor":
                colour = tuple(c * (1.15 - .4 * y / h + noise * .08) for c in base)
                if edge and w > 2 and h > 2:
                    colour = (178, 118, 232) if y == 0 or x == 0 else (20, 14, 32)
                elif (x % 7, y % 7) == (3, 3):
                    colour = (208, 196, 232)
                elif w > 8 and h > 6 and y == h // 2:
                    colour, lit = (190, 60, 255), x % 3 != 0
            elif material == "gem":
                half = (x < w / 2) + 2 * (y < h / 2)
                colour = [(130, 0, 44), (188, 10, 58), (240, 30, 80), (255, 140, 170)][half]
                lit = True
            else:
                colour = tuple(c * (1 + noise * .2) for c in base)
            put(x, y, colour, lit, flat)
    return pixels, glow


def texture():
    rng = random.Random(7)
    faces = []
    for entry in BONES:
        for box in entry["cubes"]:
            material = box.pop("material")
            w, h, d = box["size"]
            box["uv"] = {}
            for name, (fw, fh) in {"north": (w, h), "south": (w, h), "east": (d, h), "west": (d, h), "up": (w, d), "down": (w, d)}.items():
                if fw <= 0 or fh <= 0:
                    continue
                size = (max(1, round(fw * DENSITY)), max(1, round(fh * DENSITY)))
                faces.append((size, material, name, box))
    faces.sort(key=lambda f: (-f[0][1], -f[0][0]))
    x = y = row = 0
    placed = []
    for (w, h), material, name, box in faces:
        if x + w > ATLAS_W:
            x, y, row = 0, y + row + 1, 0
        placed.append((x, y, w, h, material, name, box))
        x, row = x + w + 1, max(row, h)
    height = 1
    while height < y + row:
        height *= 2
    base = [(0, 0, 0, 0)] * (ATLAS_W * height)
    glow = list(base)
    for x, y, w, h, material, name, box in placed:
        pixels, lit = paint(material, name, w, h, rng)
        for py in range(h):
            for px in range(w):
                at = (y + py) * ATLAS_W + x + px
                base[at] = pixels[py * w + px]
                if py * w + px in lit:
                    glow[at] = pixels[py * w + px]
        box["uv"][name] = {"uv": [x, y], "uv_size": [w, h]}
    folder = ASSETS / "textures" / "entity"
    write_png(folder / "demon_wolf.png", ATLAS_W, height, base)
    write_png(folder / "demon_wolf_glowmask.png", ATLAS_W, height, glow)
    write_json(ASSETS / "geo" / "entity" / "demon_wolf.geo.json", {"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {"identifier": "geometry.demon_wolf", "texture_width": ATLAS_W, "texture_height": height,
                        "visible_bounds_width": 10, "visible_bounds_height": 6, "visible_bounds_offset": [0, 2, 0]},
        "bones": BONES}]})
    return height


# ------------------------------------------------------------------ animations

LEGS = ("fl", "fr", "bl", "br")


def track(length, fn, steps=12):
    return {str(round(length * i / steps, 3)): [round(v, 2) for v in fn(i / steps)] for i in range(steps + 1)}


def keys(*pairs):
    return {str(t): list(v) for t, v in pairs}


def wave(t, shift=0.0):
    return math.sin(2 * math.pi * (t + shift))


def tail_sway(bones, length, side, lift, speed=1):
    for i in range(5):
        for part in (1, 2, 3):
            bones[f"tail{i}_{part}"] = {"rotation": track(length, lambda t, i=i, part=part: (
                lift * wave(t * speed, i * .17 + part * .2), side * wave(t * speed, i * .21 - part * .15), 0))}


def gait(length, offsets, swing, bend, bob):
    bones = {}
    for leg_name, offset in zip(LEGS, offsets):
        bones[f"leg_{leg_name}"] = {"rotation": track(length, lambda t, o=offset: (swing * wave(t, o), 0, 0))}
        bones[f"low_{leg_name}"] = {"rotation": track(length, lambda t, o=offset: (bend * max(0, wave(t, o + .25)), 0, 0))}
        bones[f"paw_{leg_name}"] = {"rotation": track(length, lambda t, o=offset: (-.5 * swing * wave(t, o + .1), 0, 0))}
    bones["root"] = {"position": track(length, lambda t: (0, bob * abs(wave(t)), 0))}
    return bones


def animations():
    anims = {}

    def add(name, length, bones, loop=True):
        entry = {"animation_length": length, "bones": bones}
        if loop:
            entry["loop"] = True
        anims["animation.demon_wolf." + name] = entry

    idle = {"body": {"position": track(3, lambda t: (0, .35 * wave(t), 0))},
            "neck": {"rotation": track(3, lambda t: (2.5 * wave(t, .1), 0, 0))},
            "head": {"rotation": track(3, lambda t: (2 * wave(t, .3), 0, 0))},
            "jaw": {"rotation": track(3, lambda t: (4 * wave(t, .2), 0, 0))},
            "ear_l": {"rotation": keys((0, (0, 0, 0)), (2.2, (0, 0, 0)), (2.35, (-14, 0, -6)), (2.5, (0, 0, 0)), (3, (0, 0, 0)))},
            "ear_r": {"rotation": keys((0, (0, 0, 0)), (.8, (0, 0, 0)), (.95, (-14, 0, 6)), (1.1, (0, 0, 0)), (3, (0, 0, 0)))},
            "banner_front": {"rotation": track(3, lambda t: (4 * wave(t, .4), 0, 0))}}
    tail_sway(idle, 3, 6, 3)
    add("idle", 3, idle)

    walk = gait(1.2, (0, .5, .75, .25), 24, 30, .6)
    walk["head"] = {"rotation": track(1.2, lambda t: (3 * wave(t * 2), 0, 0))}
    walk["body"] = {"rotation": track(1.2, lambda t: (0, 2 * wave(t), 1.5 * wave(t, .25)))}
    for name in ("banner_l", "banner_r", "banner_front"):
        walk[name] = {"rotation": track(1.2, lambda t: (10 * wave(t * 2), 0, 0))}
    tail_sway(walk, 1.2, 9, 5)
    add("walk", 1.2, walk)

    run = gait(.6, (0, .1, .5, .6), 46, 55, 2.2)
    run["body"] = {"rotation": track(.6, lambda t: (7 * wave(t, .25), 0, 0))}
    run["neck"] = {"rotation": track(.6, lambda t: (14 - 6 * wave(t, .25), 0, 0))}
    run["head"] = {"rotation": track(.6, lambda t: (-8, 0, 0))}
    run["jaw"] = {"rotation": track(.6, lambda t: (8 + 6 * wave(t), 0, 0))}
    for name in ("ear_l", "ear_r"):
        run[name] = {"rotation": track(.6, lambda t: (-22, 0, 0))}
    for name in ("banner_l", "banner_r", "banner_front"):
        run[name] = {"rotation": track(.6, lambda t: (28 + 12 * wave(t * 2), 0, 0))}
    tail_sway(run, .6, 4, 10)
    for i in range(5):
        run[f"tail{i}_1"] = {"rotation": track(.6, lambda t, i=i: (-20 + 9 * wave(t, i * .15), 4 * wave(t, i * .2), 0))}
    add("run", .6, run)

    # Haunches on the ground, front legs straight
    sit = {"body": {"rotation": keys((0, (-24, 0, 0))), "position": keys((0, (0, -8, 0)))},
           "neck": {"rotation": keys((0, (16, 0, 0)))},
           "head": {"rotation": track(3, lambda t: (8 + 2 * wave(t), 0, 0))},
           "banner_front": {"rotation": keys((0, (22, 0, 0)))}}
    for side in ("bl", "br"):
        sit[f"leg_{side}"] = {"rotation": keys((0, (-62, 0, 0))), "position": keys((0, (0, -9, 0)))}
        sit[f"low_{side}"] = {"rotation": keys((0, (128, 0, 0)))}
        sit[f"paw_{side}"] = {"rotation": keys((0, (-66, 0, 0)))}
    tail_sway(sit, 3, 5, 2)
    for i in range(5):
        sit[f"tail{i}_1"] = {"rotation": track(3, lambda t, i=i: (-8 + 2 * wave(t, i * .2), 5 * wave(t, i * .21), 0))}
    add("sit", 3, sit)

    add("flicker", .8, {name: {
        "scale": track(.8, lambda t, k=k: (1 + .1 * wave(t * 2, k * .31), 1 + .22 * wave(t, k * .27) + .08 * wave(t * 3, k * .13), 1 + .1 * wave(t * 2, k * .47)), 8),
        "rotation": track(.8, lambda t, k=k: (5 * wave(t, k * .19), 0, 4 * wave(t * 2, k * .23)), 8)} for k, name in enumerate(FLAMES)})

    add("attack", .6, {
        "neck": {"rotation": keys((0, (0, 0, 0)), (.2, (-20, 0, 0)), (.35, (22, 0, 0)), (.6, (0, 0, 0)))},
        "head": {"rotation": keys((0, (0, 0, 0)), (.2, (-14, 0, 0)), (.35, (12, 0, 0)), (.6, (0, 0, 0))),
                 "position": keys((0, (0, 0, 0)), (.35, (0, 0, -5)), (.6, (0, 0, 0)))},
        "jaw": {"rotation": keys((0, (0, 0, 0)), (.22, (32, 0, 0)), (.36, (-14, 0, 0)), (.6, (0, 0, 0)))}}, False)

    add("claw", .7, {
        "body": {"rotation": keys((0, (0, 0, 0)), (.25, (-12, 0, 0)), (.4, (6, 0, 0)), (.7, (0, 0, 0)))},
        "leg_fr": {"rotation": keys((0, (0, 0, 0)), (.25, (-85, 0, 12)), (.42, (8, 0, -10)), (.7, (0, 0, 0)))},
        "low_fr": {"rotation": keys((0, (0, 0, 0)), (.25, (45, 0, 0)), (.42, (-10, 0, 0)), (.7, (0, 0, 0)))},
        "paw_fr": {"rotation": keys((0, (0, 0, 0)), (.25, (35, 0, 0)), (.42, (-25, 0, 0)), (.7, (0, 0, 0)))},
        "jaw": {"rotation": keys((0, (0, 0, 0)), (.3, (18, 0, 0)), (.7, (0, 0, 0)))}}, False)

    dash = {"body": {"position": keys((0, (0, 0, 0)), (.15, (0, -4, 0)), (.6, (0, -3, 0)), (.8, (0, 0, 0)))},
            "neck": {"rotation": keys((0, (0, 0, 0)), (.15, (24, 0, 0)), (.6, (20, 0, 0)), (.8, (0, 0, 0)))},
            "jaw": {"rotation": keys((0, (0, 0, 0)), (.15, (26, 0, 0)), (.6, (26, 0, 0)), (.8, (0, 0, 0)))}}
    for name, angle in (("fl", -55), ("fr", -55), ("bl", 48), ("br", 48)):
        dash[f"leg_{name}"] = {"rotation": keys((0, (0, 0, 0)), (.15, (angle, 0, 0)), (.6, (angle, 0, 0)), (.8, (0, 0, 0)))}
    add("dash", .8, dash, False)

    add("howl", 2.0, {
        "neck": {"rotation": keys((0, (0, 0, 0)), (.5, (-34, 0, 0)), (1.6, (-34, 0, 0)), (2.0, (0, 0, 0)))},
        "head": {"rotation": keys((0, (0, 0, 0)), (.5, (-32, 0, 0)), (1.6, (-32, 0, 0)), (2.0, (0, 0, 0)))},
        "jaw": {"rotation": keys((0, (0, 0, 0)), (.5, (22, 0, 0)), (.9, (16, 0, 0)), (1.3, (24, 0, 0)), (1.6, (20, 0, 0)), (2.0, (0, 0, 0)))},
        "ear_l": {"rotation": keys((0, (0, 0, 0)), (.5, (-20, 0, 0)), (1.6, (-20, 0, 0)), (2.0, (0, 0, 0)))},
        "ear_r": {"rotation": keys((0, (0, 0, 0)), (.5, (-20, 0, 0)), (1.6, (-20, 0, 0)), (2.0, (0, 0, 0)))}}, False)

    def held(value, length):
        return keys((0, (0, 0, 0)), (.8, value), (length - .8, value), (length, (0, 0, 0)))

    stretch = {"body": {"rotation": held((15, 0, 0), 2.6), "position": held((0, -4, 0), 2.6)},
               "neck": {"rotation": held((-24, 0, 0), 2.6)}, "jaw": {"rotation": held((28, 0, 0), 2.6)}}
    for name in ("fl", "fr"):
        stretch[f"leg_{name}"] = {"rotation": held((-48, 0, 0), 2.6), "position": held((0, -5, 0), 2.6)}
        stretch[f"paw_{name}"] = {"rotation": held((48, 0, 0), 2.6)}
    add("stretch", 2.6, stretch, False)

    lie = {"root": {"position": held((0, -11, 0), 6)}, "neck": {"rotation": held((8, 0, 0), 6)}}
    for name in LEGS:
        forward = -82 if name[0] == "f" else -74
        lie[f"leg_{name}"] = {"rotation": held((forward, 0, 0), 6), "position": held((0, -5, 0), 6)}
        lie[f"low_{name}"] = {"rotation": held((0 if name[0] == "f" else 150, 0, 0), 6)}
        lie[f"paw_{name}"] = {"rotation": held((-forward if name[0] == "f" else -76, 0, 0), 6)}
    add("lie", 6, lie, False)

    add("death", 1.0, {
        "root": {"rotation": keys((0, (0, 0, 0)), (.35, (0, 0, -20)), (.8, (0, 0, 90)), (1.0, (0, 0, 88))),
                 "position": keys((0, (0, 0, 0)), (.8, (0, 7, 0)), (1.0, (0, 6, 0)))},
        "neck": {"rotation": keys((0, (0, 0, 0)), (1.0, (18, 0, 0)))},
        "jaw": {"rotation": keys((0, (0, 0, 0)), (1.0, (16, 0, 0)))}}, False)
    anims["animation.demon_wolf.death"]["loop"] = "hold_on_last_frame"
    write_json(ASSETS / "animations" / "entity" / "demon_wolf.animation.json", {"format_version": "1.8.0", "animations": anims})


# ------------------------------------------------------------------ items and data

def icon(name, rows, colours):
    pixels = [colours.get(c, (0, 0, 0, 0)) for row in rows for c in row.ljust(16, ".")]
    write_png(ASSETS / "textures" / "item" / f"{name}.png", 16, 16, pixels)
    write_json(ASSETS / "models" / "item" / f"{name}.json", {"parent": "minecraft:item/generated",
                                                          "textures": {"layer0": f"necromancy:item/{name}"}})


def items():
    icon("demon_bone", [
        "................", "..........oo....", ".........oWLo...", ".........oLLLoo.", "..........oLLWLo",
        ".........oLrDoo.", "........oLRDo...", ".......oLLDo....", "......oLrDo.....", ".....oLRDo......",
        "..ooLLLDo.......", ".oWLLrDo........", ".oLLLLo.........", "..ooLLLo........", "....oDDo........",
        ".....oo........."],
        {"o": (24, 8, 34, 255), "W": (244, 232, 255, 255), "L": (190, 160, 214, 255), "D": (118, 82, 154, 255),
         "R": (255, 70, 110, 255), "r": (196, 40, 232, 255)})
    icon("demon_wolf_armor", [
        "................", "................", ".oo.............", "oHAo....oooooo..", "oAAAo.ooHHHHHAo.",
        "oAGAAoHHAAAAAAAo", "oAAAAAAAVVVVVAAo", ".oAAAAAAAAAAAADo", "..ooAAAGAAGAADDo", "....oDAAAAAADDo.",
        "....oVDoooooVDo.", "....oAAo...oAAo.", "....oDDo...oDDo.", "....oooo...oooo.", "................",
        "................"],
        {"o": (14, 8, 24, 255), "H": (150, 112, 196, 255), "A": (78, 62, 108, 255), "D": (44, 34, 66, 255),
         "V": (200, 64, 255, 255), "G": (240, 30, 80, 255)})
    write_json(ASSETS / "models" / "item" / "demon_wolf_spawn_egg.json", {"parent": "minecraft:item/template_spawn_egg"})

    def item(name):
        return {"item": name}

    write_json(DATA / "recipe" / "demon_bone.json", {"type": "minecraft:crafting_shapeless", "category": "misc",
               "ingredients": [item("minecraft:bone"), item("necromancy:demon_essence"), item("necromancy:demon_essence")],
               "result": {"id": "necromancy:demon_bone", "count": 1}})
    write_json(DATA / "recipe" / "demon_wolf_armor.json", {"type": "minecraft:crafting_shaped", "category": "equipment",
               "pattern": ["B B", "ECE", "E E"],
               "key": {"B": item("necromancy:demon_bone"), "E": item("necromancy:demon_essence"), "C": item("necromancy:demon_core")},
               "result": {"id": "necromancy:demon_wolf_armor", "count": 1}})
    write_json(DATA / "neoforge" / "biome_modifier" / "add_demon_wolf_spawns.json", {
        "type": "neoforge:add_spawns", "biomes": "necromancy:crimson_province",
        "spawners": [{"type": "necromancy:demon_wolf", "weight": 10, "minCount": 2, "maxCount": 4}]})


if __name__ == "__main__":
    build()
    tall = texture()
    animations()
    items()
    print(f"demon wolf: {len(BONES)} bones, {sum(len(b['cubes']) for b in BONES)} cubes, atlas {ATLAS_W}x{tall}")
