"""Assets of the small void wildlife: butterfly, firefly and beetle (models, textures, glow maps, animations,
particles, spawn egg models, block tags and the spawn rule).

    python boss_mod/scripts/build_wildlife_assets.py
Writes only new files into the mod folder this script stands in. Needs nothing but the standard library.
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
DENSITY = 2  # texels per model unit


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=1) + "\n", encoding="utf-8")


def write_png(path, width, height, pixels):
    def chunk(tag, body):
        return struct.pack(">I", len(body)) + tag + body + struct.pack(">I", zlib.crc32(tag + body) & 0xFFFFFFFF)

    raw = bytearray()
    for y in range(height):
        raw.append(0)
        for x in range(width):
            raw += bytes(pixels.get((x, y), (0, 0, 0, 0)))
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0))
                     + chunk(b"IDAT", zlib.compress(bytes(raw), 9)) + chunk(b"IEND", b""))


def shade(colour, factor):
    return tuple(max(0, min(255, int(c * factor))) for c in colour)


def mix(a, b, t):
    t = max(0.0, min(1.0, t))
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


def noise(i, j, seed=0):
    return random.Random(i * 7349 + j * 9151 + seed * 31).random()


# ---------------------------------------------------------------- materials
# A material answers (face, i, j, w, h) with (colour or None for a hole, glow colour or None).

def plate(base, edge, rim=None, speck=None, seed=1):
    """A hard shell plate: lit upper edge, dark lower edge, fine grain."""
    def paint(face, i, j, w, h):
        colour = shade(base, .86 + .28 * noise(i, j, seed))
        if face == "down":
            colour = shade(colour, .7)
        if w > 2 and h > 2:
            if j == 0 or i == 0:
                colour = rim or shade(base, 1.45)
            elif j == h - 1 or i == w - 1:
                colour = edge
        if speck and noise(i, j, seed + 5) > .93:
            colour = speck
        return colour, None
    return paint


def fuzz(base, tip, seed=2):
    def paint(face, i, j, w, h):
        n = noise(i, j // 2, seed)
        colour = mix(base, tip, n * n)
        if (i + j) % 3 == 0:
            colour = shade(colour, .8)
        return colour, None
    return paint


def banded(a, b, every=3, seed=3):
    def paint(face, i, j, w, h):
        k = j if face in ("north", "south", "east", "west") else j
        colour = b if k % every == 0 else a
        return shade(colour, .88 + .24 * noise(i, j, seed)), None
    return paint


def lamp(core, rim, segments=3, seed=4):
    """Glowing plates: bright middle, dim seams; all of it glows."""
    def paint(face, i, j, w, h):
        dx = abs((i + .5) / w - .5) * 2
        colour = mix(core, rim, dx * dx + noise(i, j, seed) * .25)
        length = i if face in ("east", "west") else j
        if length % max(2, segments) == 0 and face != "north" and face != "south":
            colour = shade(rim, .55)
            return colour, shade(colour, .5)
        return colour, colour
    return paint


def eye(colour):
    def paint(face, i, j, w, h):
        c = colour
        if i == 0 and j == 0:
            c = mix(colour, (255, 255, 255), .7)
        elif noise(i, j, 11) > .7:
            c = shade(colour, .7)
        return c, c
    return paint


def solid_glow(colour):
    def paint(face, i, j, w, h):
        c = shade(colour, .85 + .3 * noise(i, j, 13))
        return c, c
    return paint


def inside(px, pz, poly):
    hit = False
    for k in range(len(poly)):
        (ax, az), (bx, bz) = poly[k], poly[k - 1]
        if (az > pz) != (bz > pz) and px < ax + (pz - az) / (bz - az) * (bx - ax):
            hit = not hit
    return hit


def segment(px, pz, a, b):
    ax, az = a
    bx, bz = b
    dx, dz = bx - ax, bz - az
    t = max(0, min(1, ((px - ax) * dx + (pz - az) * dz) / (dx * dx + dz * dz or 1)))
    return math.hypot(px - ax - t * dx, pz - az - t * dz)


def wing(side, poly, root, veins, style):
    """A flat wing seen from above. poly, root and veins are in (distance from body, depth 0 front .. 1 back)."""
    def paint(face, i, j, w, h):
        # On an upward face the columns run toward +x and the rows toward the front
        a = (i + .5) / w if side > 0 else 1 - (i + .5) / w
        b = 1 - (j + .5) / h
        if not inside(a, b, poly):
            return None, None
        near = min(segment(a, b, poly[k], poly[k - 1]) for k in range(len(poly)))
        vein = min(segment(a, b, root, end) for end in veins)
        return style(a, b, near, vein, i, j)
    return paint


def butterfly_style(a, b, near, vein, i, j):
    n = noise(i, j, 21)
    if near < .045:
        dots = (i * 3 + j * 5) % 11 == 0
        return ((150, 240, 255), (110, 220, 255)) if dots else ((22, 8, 40), None)
    if vein < .022:
        return (44, 14, 74), (60, 20, 110)
    if near < .13:
        c = mix((95, 24, 150), (170, 60, 230), n)
        return c, shade(c, .55)
    spot = math.hypot(a - .66, b - .34)
    spot2 = math.hypot(a - .6, b - .76)
    if spot < .085 or spot2 < .07:
        return (225, 250, 255), (170, 240, 255)
    if spot < .15 or spot2 < .125:
        return (26, 10, 52), None
    c = mix((236, 130, 255), (78, 40, 190), a + n * .18 - .08)
    return c, shade(c, .42 + .2 * (1 - a))


def lace_style(tint, vein_colour):
    """Thin see-through wing: veins with scattered membrane, the gaps left open."""
    def style(a, b, near, vein, i, j):
        if near < .06:
            return vein_colour, None
        if vein < .03:
            return shade(vein_colour, 1.25), None
        # membrane cells between fine cross veins, with a few small windows left open
        if (i + 2 * j) % 7 == 0 or (2 * i - j) % 9 == 0:
            return mix(vein_colour, tint, .45), None
        if (i + 2 * j) % 7 == 3 and (2 * i - j) % 9 == 4:
            return None, None
        return shade(tint, .86 + .2 * noise(i, j, 23) + .08 * (1 - a)), None
    return style


def crystal_style(a, b, near, vein, i, j):
    if near < .07:
        return (20, 74, 62), None
    if vein < .035:
        return (170, 255, 205), (90, 220, 140)
    facet = (int(a * 7 + b * 3) + int(b * 5 - a * 2)) % 3
    if facet == 0 and (i + j) % 2:
        return None, None
    c = [(60, 190, 160), (110, 232, 200), (140, 120, 235)][facet]
    return shade(c, .9 + .2 * noise(i, j, 27)), None


def beetle_shell(side):
    """The wing case: deep blue-black lacquer, a raised seam and glowing green runes."""
    def paint(face, i, j, w, h):
        base = (30, 34, 58)
        colour = shade(base, .85 + .3 * noise(i, j, 31))
        if face == "down":
            return shade(colour, .5), None
        x = (i + .5) / w
        y = (j + .5) / h
        if face == "up":
            out = x if side > 0 else 1 - x  # 0 at the seam
            back = 1 - y
            mark = (abs(out - (.28 + .34 * back)) < .06 and .12 < back < .86) \
                or (abs(back - .5) < .035 and .25 < out < .8) or math.hypot(out - .68, back - .22) < .09
            if mark:
                c = mix((70, 255, 130), (190, 255, 170), noise(i, j, 33))
                return c, c
            if out < .07:
                return (86, 96, 150), None
            if .12 < out < .2 and back < .6:
                colour = (74, 84, 132)
        elif face in ("east", "west"):
            if abs(y - .55) < .14 and i % 5 < 3:
                return (60, 210, 120), (50, 190, 105)
        if i == 0 or j == 0:
            colour = shade(base, 1.7)
        elif i == w - 1 or j == h - 1:
            colour = shade(base, .6)
        return colour, None
    return paint


# ---------------------------------------------------------------- model building

class Model:
    def __init__(self, name, width, height):
        self.name, self.width, self.height = name, width, height
        self.bones = [{"name": "root", "pivot": [0, 0, 0]}]
        self.pixels, self.glow = {}, {}
        self.x = self.y = self.row = 0

    def bone(self, name, parent, pivot, rotation=None):
        bone = {"name": name, "parent": parent, "pivot": list(pivot), "cubes": []}
        if rotation:
            bone["rotation"] = list(rotation)
        self.bones.append(bone)
        return bone

    def place(self, w, h):
        if self.x + w + 1 > self.width:
            self.x, self.y, self.row = 0, self.y + self.row + 1, 0
        at = (self.x, self.y)
        self.x += w + 1
        self.row = max(self.row, h)
        if self.y + h > self.height:
            raise ValueError(self.name + ": texture too small")
        return at

    def cube(self, bone, origin, size, material, rotation=None, pivot=None, faces=None):
        sx, sy, sz = size
        dims = {"north": (sx, sy), "south": (sx, sy), "east": (sz, sy), "west": (sz, sy), "up": (sx, sz), "down": (sx, sz)}
        uv = {}
        for face in faces or dims:
            fw, fh = dims[face]
            w, h = max(1, round(fw * DENSITY)), max(1, round(fh * DENSITY))
            u, v = self.place(w, h)
            for i in range(w):
                for j in range(h):
                    colour, glow = material(face, i, j, w, h)
                    if colour:
                        self.pixels[u + i, v + j] = (*colour, 255)
                    if glow:
                        self.glow[u + i, v + j] = (*glow, 255)
            uv[face] = {"uv": [u, v + h], "uv_size": [w, -h]} if face == "down" else {"uv": [u, v], "uv_size": [w, h]}
        cube = {"origin": [round(v, 3) for v in origin], "size": list(size), "uv": uv}
        if rotation:
            cube["rotation"] = list(rotation)
            cube["pivot"] = list(pivot or [origin[k] + size[k] / 2 for k in range(3)])
        bone["cubes"].append(cube)

    def box(self, bone, centre, size, material, **more):
        self.cube(bone, [centre[k] - size[k] / 2 for k in range(3)], size, material, **more)

    def limb(self, bone, start, end, thick, material):
        """A thin rod from start to end, turned about its start."""
        dx, dy, dz = (end[k] - start[k] for k in range(3))
        length = math.sqrt(dx * dx + dy * dy + dz * dz)
        # The rod is laid along +x and turned about z, then y, allowing for the mirrored x of the loader
        lift = math.degrees(math.atan2(-dy, dx))
        swing = -math.degrees(math.atan2(dz, math.hypot(dx, dy)))
        size = [round(length * 2) / 2, thick, thick]
        self.cube(bone, [start[0], start[1] - thick / 2, start[2] - thick / 2], size, material,
                  rotation=[0, round(swing, 1), round(lift, 1)], pivot=list(start))

    def save(self, animations):
        write(ASSETS / "geo" / "entity" / (self.name + ".geo.json"), {"format_version": "1.12.0", "minecraft:geometry": [{
            "description": {"identifier": "geometry." + self.name, "texture_width": self.width, "texture_height": self.height,
                            "visible_bounds_width": 3, "visible_bounds_height": 2, "visible_bounds_offset": [0, .5, 0]},
            "bones": self.bones}]})
        textures = ASSETS / "textures" / "entity"
        write_png(textures / (self.name + ".png"), self.width, self.height, self.pixels)
        # The glow is drawn by adding light, so what does not glow has to be black
        write_png(textures / (self.name + "_glow.png"), self.width, self.height, self.glow)
        made = {}
        for name, (length, bones) in animations.items():
            made["animation.%s.%s" % (self.name, name)] = {"loop": True, "animation_length": length, "bones": bones}
        write(ASSETS / "animations" / "entity" / (self.name + ".animation.json"),
              {"format_version": "1.8.0", "animations": made})


def wave(rate, amount, base=0, phase=0):
    """A sine swing in molang: rate in turns per second."""
    return "%s + math.sin(query.anim_time * %s + %s) * %s" % (base, round(rate * 360, 2), phase, amount)


def turn(x=0, y=0, z=0):
    return {"rotation": [x, y, z]}


def legs(model, parent, pairs, hip_x, hip_y, zs, knee, foot, thick, material):
    """Jointed legs, two segments and a claw each. Returns their bone names."""
    names = []
    for k, z in enumerate(zs[:pairs]):
        for side, tag in ((1, "l"), (-1, "r")):
            name = "leg_%s%d" % (tag, k)
            bone = model.bone(name, parent, [side * hip_x, hip_y, z])
            spread = (k - (pairs - 1) / 2) * 1.6
            a = [side * hip_x, hip_y, z]
            b = [side * (hip_x + knee[0]), hip_y + knee[1], z + spread]
            c = [side * (hip_x + knee[0] + foot[0]), .3, z + spread * 1.8]
            model.limb(bone, a, b, thick, material)
            model.limb(bone, b, c, thick * .75, material)
            model.box(bone, [c[0] + side * .4, .3, c[2] - .3], [1, .5, 1], material)
            names.append((name, side, k))
    return names


def walking(names, rate, swing):
    return {name: turn(0, wave(rate, swing, 0, 180 * ((k + (side < 0)) % 2)),
                       wave(rate, swing * .5 * side, 0, 180 * ((k + (side < 0)) % 2) + 90))
            for name, side, k in names}


# ---------------------------------------------------------------- butterfly

def butterfly():
    m = Model("void_butterfly", 256, 256)
    dark = plate((52, 30, 84), (22, 10, 40), speck=(150, 90, 220))
    thorax_fur = fuzz((48, 22, 76), (170, 110, 235))
    body = m.bone("body", "root", [0, 5, 0])
    m.box(body, [0, 5, -1], [3, 3, 4], thorax_fur)
    m.box(body, [0, 6.6, -1], [2, .5, 3], thorax_fur)
    abdomen = m.bone("abdomen", "body", [0, 5, 1])
    m.box(abdomen, [0, 4.8, 2.5], [2.5, 2.5, 3], banded((60, 30, 100), (196, 110, 255)))
    m.box(abdomen, [0, 4.6, 5], [2, 2, 2], banded((52, 26, 90), (150, 230, 255), 2))
    m.box(abdomen, [0, 4.5, 6.6], [1, 1, 1.5], solid_glow((150, 235, 255)))
    head = m.bone("head", "body", [0, 5.5, -3])
    m.box(head, [0, 5.5, -4], [3, 2.5, 2], dark)
    for side, tag in ((1, "l"), (-1, "r")):
        m.box(head, [side * 1.5, 6, -4.4], [1, 1.5, 1.5], eye((190, 120, 255)))
        feeler = m.bone("antenna_" + tag, "head", [side * .8, 6.7, -4.5])
        m.limb(feeler, [side * .8, 6.7, -4.5], [side * 2.5, 10, -7], .5, dark)
        m.limb(feeler, [side * 2.5, 10, -7], [side * 4, 11, -9.5], .5, dark)
        m.box(feeler, [side * 4.1, 11.1, -9.9], [1, 1, 1], solid_glow((140, 235, 255)))
    m.limb(head, [0, 4.6, -5], [0, 3, -6.2], .5, dark)
    feet = legs(m, "body", 3, 1.2, 3.8, [-2.2, -.8, .6], (1.4, -.8), (.8, 0), .5, dark)

    span, front, back = 15, -10, 10
    fore = [(0, .42), (.12, .66), (.42, .92), (.8, 1), (1, .93), (.96, .72), (.8, .56), (.62, .45), (.3, .38), (0, .36)]
    fore = [(a, 1 - b) for a, b in fore]  # depth grows toward the back
    hind = [(0, .46), (.28, .5), (.58, .58), (.76, .72), (.72, .86), (.6, .93), (.57, 1), (.48, .93), (.3, .95), (.1, .8), (0, .62)]
    for side, tag in ((1, "l"), (-1, "r")):
        for part, poly, root, veins, y in (
                ("fore", fore, (0, .6), [(.9, .06), (.95, .25), (.8, .4), (.55, .52), (.45, .12)], 6.5),
                ("hind", hind, (0, .52), [(.7, .7), (.6, .9), (.35, .92), (.14, .8), (.55, .6)], 6.3)):
            bone = m.bone("wing_%s_%s" % (part, tag), "body", [side * 1.2, y, -1 if part == "fore" else 0])
            x0 = 1.2 if side > 0 else -1.2 - span
            m.cube(bone, [x0, y, front], [span, 0, back - front], wing(side, poly, root, veins, butterfly_style), faces=["up"])

    def flap(rate, amount, base):
        bones = {}
        for side, tag in ((1, "l"), (-1, "r")):
            bones["wing_fore_" + tag] = turn(0, 0, wave(rate, -side * amount, -side * base))
            bones["wing_hind_" + tag] = turn(0, 0, wave(rate, -side * amount * .85, -side * base * .9, -35))
        return bones

    feelers = {"antenna_l": turn(wave(1, 6), wave(.5, 5), 0), "antenna_r": turn(wave(1, 6, 0, 90), wave(.5, -5), 0)}
    bob = {"body": {"position": [0, wave(1, .8), 0]}, "abdomen": turn(wave(1, 7), 0, 0)}
    idle = (2, {**flap(1, 34, 14), **bob, **feelers})
    fly = (1, {**flap(4, 52, 12), **feelers, "body": {"rotation": [-8, 0, 0], "position": [0, wave(4, .9, 0, 90), 0]},
               "abdomen": turn(wave(4, 9, 6), 0, 0), **{n: turn(35, 0, 0) for n, _, _ in feet}})
    rest = (4, {**flap(.25, 28, 46), **feelers, "abdomen": turn(wave(.5, 5), 0, 0)})
    walk = (1, {**flap(1, 8, 62), **feelers, **walking(feet, 2, 24)})
    m.save({"idle": idle, "fly": fly, "rest": rest, "walk": walk})


# ---------------------------------------------------------------- firefly

def firefly():
    m = Model("void_firefly", 128, 128)
    dark = plate((48, 34, 44), (20, 12, 20), speck=(120, 80, 60))
    red = plate((168, 62, 36), (80, 26, 20), rim=(236, 140, 60))
    body = m.bone("body", "root", [0, 4.5, 0])
    m.box(body, [0, 4.5, -.5], [4, 3, 3], dark)
    m.box(body, [0, 5.6, -2], [4.5, 1.5, 2.5], red)
    m.box(body, [0, 6.5, -2], [2, .5, 1.5], dark)
    abdomen = m.bone("abdomen", "body", [0, 4.5, 1])
    m.box(abdomen, [0, 4.4, 2], [4, 3, 2], dark)
    m.box(abdomen, [0, 4, 4.5], [4.5, 3.5, 3], lamp((255, 224, 120), (255, 128, 24)))
    m.box(abdomen, [0, 3.8, 6.8], [3.5, 2.8, 1.6], lamp((255, 200, 90), (236, 96, 16)))
    m.box(abdomen, [0, 3.7, 8], [2, 1.6, 1], solid_glow((255, 170, 50)))
    m.box(abdomen, [0, 6, 4.4], [3, .5, 2.5], dark)
    head = m.bone("head", "body", [0, 4.5, -3])
    m.box(head, [0, 4.4, -4], [3, 2.5, 2], dark)
    for side, tag in ((1, "l"), (-1, "r")):
        m.box(head, [side * 1.5, 4.8, -4.3], [1.2, 1.5, 1.5], eye((255, 176, 60)))
        feeler = m.bone("antenna_" + tag, "head", [side * .7, 5.6, -4.8])
        m.limb(feeler, [side * .7, 5.6, -4.8], [side * 2, 8, -6.5], .5, dark)
        m.limb(feeler, [side * 2, 8, -6.5], [side * 3.6, 8.2, -8], .5, dark)
    feet = legs(m, "body", 3, 1.6, 3.3, [-2, -.5, 1], (1.3, -.6), (.7, 0), .5, dark)

    case = [(0, .08), (.5, 0), (.92, .22), (1, .6), (.8, 1), (.4, .92), (0, .6)]
    lace = [(0, .06), (.4, 0), (.85, .2), (1, .55), (.82, .86), (.5, 1), (.15, .72), (0, .3)]
    for side, tag in ((1, "l"), (-1, "r")):
        cover = m.bone("case_" + tag, "body", [side * .4, 6.4, -1.5])
        x0 = .2 if side > 0 else -.2 - 3
        m.cube(cover, [x0, 6.3, -1.5], [3, .5, 7], wing(side, case, (0, .2), [(.7, .9), (.5, .9)], lambda a, b, near, vein, i, j:
               (((216, 98, 40), None) if near < .1 or vein < .03 else (shade((62, 40, 52), .85 + .3 * noise(i, j, 41)), None))),
               faces=["up"])
        veil = m.bone("wing_" + tag, "body", [side * .6, 6, -.8])
        x0 = .6 if side > 0 else -.6 - 9
        m.cube(veil, [x0, 6, -2], [9, 0, 6], wing(side, lace, (0, .15), [(.9, .35), (.85, .75), (.55, .92)],
                                                  lace_style((255, 222, 180), (150, 92, 70))), faces=["up"])

    def beat(rate, amount, lift):
        bones = {}
        for side, tag in ((1, "l"), (-1, "r")):
            bones["wing_" + tag] = turn(0, wave(rate, side * 6, side * -8), wave(rate, -side * amount, -side * 16))
            bones["case_" + tag] = turn(12 if lift else 0, side * lift * .5, -side * lift)
        return bones

    feelers = {"antenna_l": turn(wave(1, 7), wave(.5, 6), 0), "antenna_r": turn(wave(1, 7, 0, 80), wave(.5, -6), 0)}
    tail = {"abdomen": turn(wave(1, 6), 0, 0)}
    idle = (2, {**beat(9, 32, 32), **feelers, **tail, "body": {"position": [0, wave(1, .7), 0], "rotation": [-6, 0, 0]}})
    fly = (1, {**beat(14, 40, 38), **feelers, **tail, "body": {"position": [0, wave(2, .6), 0], "rotation": [8, 0, 0]},
               **{n: turn(28, 0, 0) for n, _, _ in feet}})
    folded = {"wing_l": turn(0, -68, -2), "wing_r": turn(0, 68, 2)}
    rest = (4, {**folded, **feelers, "abdomen": turn(wave(.5, 4), 0, 0)})
    walk = (1, {**folded, **feelers, **walking(feet, 2, 22)})
    m.save({"idle": idle, "fly": fly, "rest": rest, "walk": walk})


# ---------------------------------------------------------------- beetle

def beetle():
    m = Model("void_beetle", 256, 256)
    armour = plate((36, 42, 66), (16, 16, 32), speck=(96, 200, 140))
    belly = banded((34, 30, 48), (78, 70, 104))
    horn = plate((92, 176, 160), (30, 76, 78), rim=(196, 255, 228), seed=9)
    body = m.bone("body", "root", [0, 5, 0])
    m.box(body, [0, 5, 2], [9, 4, 11], belly)
    m.box(body, [0, 4.6, 8.2], [7, 3, 1.6], belly)
    m.box(body, [0, 2.8, 1], [6, .6, 8], belly)
    m.box(body, [0, 7.2, 2.5], [8, .5, 9], armour)
    # Pronotum, the collar plate, with side spikes
    m.box(body, [0, 6.4, -4.5], [10, 5, 4], armour)
    m.box(body, [0, 9.2, -4.3], [7, 1, 3], armour)
    m.box(body, [0, 10, -4.2], [3, .8, 2], solid_glow((88, 244, 140)))
    for side in (1, -1):
        m.box(body, [side * 5.4, 6, -5], [1.2, 2, 2.5], armour)
        m.limb(body, [side * 4.6, 8, -6], [side * 6.6, 9.5, -8], 1, horn)
    head = m.bone("head", "body", [0, 5, -6.5])
    m.box(head, [0, 4.8, -8], [6, 3.5, 3], armour)
    m.box(head, [0, 6.7, -8], [3.5, .8, 2.4], armour)
    for side, tag in ((1, "l"), (-1, "r")):
        m.box(head, [side * 3.1, 5.6, -8.6], [1.4, 1.8, 1.8], eye((96, 255, 140)))
        jaw = m.bone("jaw_" + tag, "head", [side * 2, 3.6, -9.3])
        m.limb(jaw, [side * 2, 3.6, -9.3], [side * 2.4, 3.2, -11.5], 1, armour)
        m.limb(jaw, [side * 2.4, 3.2, -11.5], [side * .7, 3, -12.5], .8, horn)
        feeler = m.bone("antenna_" + tag, "head", [side * 2.2, 6.4, -9])
        m.limb(feeler, [side * 2.2, 6.4, -9], [side * 5, 9, -11], .6, armour)
        m.limb(feeler, [side * 5, 9, -11], [side * 7.5, 8.4, -13], .6, armour)
        m.limb(feeler, [side * 7.3, 8.4, -12.9], [side * 9.2, 8.4, -14.3], .5, horn)
        for leaf in range(3):
            m.box(feeler, [side * (7.6 + leaf * .7), 8.4, -13.2 - leaf * .5], [.5, 1.6, 1.4], solid_glow((120, 250, 160)))
    # The great forked horn
    horns = m.bone("horn", "head", [0, 6.5, -9])
    m.limb(horns, [0, 6.5, -9], [0, 9.5, -12], 2, armour)
    m.limb(horns, [0, 9.5, -12], [0, 13, -13], 1.5, horn)
    m.limb(horns, [0, 13, -13], [2.2, 15.2, -12.4], 1, horn)
    m.limb(horns, [0, 13, -13], [-2.2, 15.2, -12.4], 1, horn)
    m.box(horns, [0, 13, -13.8], [1, 1, 1], solid_glow((150, 255, 190)))
    feet = legs(m, "body", 3, 3.8, 4.2, [-3.5, 1, 5.5], (3.6, .8), (2.2, 0), 1.2, armour)

    lace = [(0, .05), (.35, 0), (.8, .14), (1, .5), (.86, .85), (.55, 1), (.2, .8), (0, .4)]
    for side, tag in ((1, "l"), (-1, "r")):
        case = m.bone("case_" + tag, "body", [side * .3, 9, -2.5])
        x0 = .1 if side > 0 else -.1 - 5
        # Three stepped plates make the dome
        m.cube(case, [x0, 6.6, -2.5], [5, 2, 10], beetle_shell(side))
        m.cube(case, [.1 if side > 0 else -4.1, 8.6, -2], [4, 1, 8.5], beetle_shell(side))
        m.cube(case, [.1 if side > 0 else -2.6, 9.6, -1], [2.5, .5, 6], beetle_shell(side))
        m.cube(case, [.1 if side > 0 else -4.1, 5.8, 7.5], [4, 2, 1.5], beetle_shell(side))
        veil = m.bone("wing_" + tag, "body", [side * 1, 7.6, -2])
        x0 = 1 if side > 0 else -1 - 16
        m.cube(veil, [x0, 7.6, -3], [16, 0, 10], wing(side, lace, (0, .12), [(.95, .45), (.85, .8), (.55, .95), (.25, .75)],
                                                      crystal_style), faces=["up"])

    hidden = {"wing_l": {"scale": [0, 0, 0]}, "wing_r": {"scale": [0, 0, 0]}}
    feelers = {"antenna_l": turn(wave(.5, 8), wave(1, 10), 0), "antenna_r": turn(wave(.5, 8, 0, 120), wave(1, -10, 0, 60), 0)}
    jaws = {"jaw_l": turn(0, wave(.5, 7), 0), "jaw_r": turn(0, wave(.5, -7), 0)}
    idle = (4, {**hidden, **feelers, **jaws, "body": {"position": [0, wave(.5, .25), 0]}, "head": turn(0, wave(.25, 8), 0)})
    walk = (1, {**hidden, **feelers, **walking(feet, 2, 24), "body": turn(0, 0, wave(2, 2))})
    fly_bones = {**feelers, "body": {"rotation": [-10, 0, 0], "position": [0, wave(3, .5), 0]}}
    for side, tag in ((1, "l"), (-1, "r")):
        fly_bones["case_" + tag] = turn(14, side * 52, -side * 34)
        fly_bones["wing_" + tag] = turn(0, wave(11, side * 8, side * -6), wave(11, -side * 36, -side * 12))
    for name, side, k in feet:
        fly_bones[name] = turn(25, 0, side * -12)
    fly = (1, fly_bones)
    scrub = {**hidden, **feelers, **jaws, "head": turn(16, wave(1, 6), 0), "horn": turn(8, 0, 0),
             "case_l": turn(0, wave(1, 5, 6), wave(2, -8, -8)), "case_r": turn(0, wave(1, -5, -6), wave(2, 8, 8, 180))}
    for name, side, k in feet:
        if k == 2:
            scrub[name] = turn(wave(2, 14, -22, 90 * side), side * 18, wave(2, side * 12, side * 30))
    clean = (2, scrub)
    hide = (4, {**hidden, "body": {"position": [0, -2, 0]}, "head": turn(22, 0, 0), "antenna_l": turn(45, 40, 0),
                "antenna_r": turn(45, -40, 0), **{n: turn(0, 0, s * -18) for n, s, _ in feet}})
    charge = (.5, {**hidden, **walking(feet, 4, 30), "body": turn(8, 0, 0), "head": turn(18, 0, 0),
                   "jaw_l": turn(0, 18, 0), "jaw_r": turn(0, -18, 0), "antenna_l": turn(35, 25, 0), "antenna_r": turn(35, -25, 0)})
    mine = (1, {**hidden, **feelers, "head": turn(wave(2, 24, 6), 0, 0), "body": turn(wave(2, 4, 2), 0, 0)})
    m.save({"idle": idle, "walk": walk, "fly": fly, "clean": clean, "hide": hide, "charge": charge, "mine": mine})


# ---------------------------------------------------------------- particles, items, tags, spawning

def glow_dot(size, colour, frame, star):
    pixels = {}
    middle = (size - 1) / 2
    reach = size / 2 * (1 - frame * .22)
    for x in range(size):
        for y in range(size):
            dx, dy = abs(x - middle), abs(y - middle)
            d = math.hypot(dx, dy)
            alpha = 0
            if d < reach * .35:
                alpha, c = 255, mix((255, 255, 255), colour, d / (reach * .35 + .01))
            elif d < reach * .7:
                alpha, c = 170, colour
            elif d < reach:
                alpha, c = 60, shade(colour, .8)
            if star and min(dx, dy) < .8 and d < size / 2 - frame:
                alpha, c = max(alpha, 200 - int(d / size * 300)), mix(colour, (255, 255, 255), .4)
            if alpha > 0:
                pixels[x, y] = (*c, alpha)
    return pixels


def particles():
    for name, size, colour, frames, star in (
            ("void_dust", 8, (178, 84, 255), 3, True), ("void_glimmer", 8, (86, 230, 255), 3, True),
            ("firefly_spark", 8, (255, 160, 36), 3, False), ("beetle_mote", 8, (88, 244, 128), 3, False),
            ("amber_flash", 32, (255, 150, 30), 3, True), ("green_flash", 32, (70, 255, 130), 3, True)):
        for frame in range(frames):
            write_png(ASSETS / "textures" / "particle" / ("wildlife_%s_%d.png" % (name, frame)), size, size,
                      glow_dot(size, colour, frame, star))
        write(ASSETS / "particles" / ("wildlife_%s.json" % name),
              {"textures": ["necromancy:wildlife_%s_%d" % (name, f) for f in range(frames)]})


def data():
    for name in ("void_butterfly", "void_firefly", "void_beetle"):
        write(ASSETS / "models" / "item" / (name + "_spawn_egg.json"), {"parent": "minecraft:item/template_spawn_egg"})

    def tag(name, *values):
        write(DATA / "tags" / "block" / (name + ".json"), {"replace": False, "values": list(values)})

    tag("wildlife_flowers", "necromancy:void_bloom")
    tag("wildlife_perches", "necromancy:void_leaves", "minecraft:stripped_warped_stem")
    tag("wildlife_plants", "necromancy:void_bloom", "necromancy:void_leaves")
    tag("wildlife_crystals", "necromancy:void_crystal_block", "#necromancy:wildlife_small_crystals", "minecraft:amethyst_block")
    tag("wildlife_small_crystals", "minecraft:small_amethyst_bud", "minecraft:medium_amethyst_bud",
        "minecraft:large_amethyst_bud", "minecraft:amethyst_cluster")
    tag("wildlife_mushrooms", "minecraft:warped_fungus", "minecraft:crimson_fungus", "minecraft:shroomlight",
        "minecraft:brown_mushroom", "minecraft:red_mushroom")
    write(DATA / "neoforge" / "biome_modifier" / "add_void_wildlife_spawns.json", {
        "type": "neoforge:add_spawns", "biomes": "necromancy:shattered_void", "spawners": [
            {"type": "necromancy:void_butterfly", "weight": 12, "minCount": 2, "maxCount": 4},
            {"type": "necromancy:void_firefly", "weight": 16, "minCount": 3, "maxCount": 6},
            {"type": "necromancy:void_beetle", "weight": 8, "minCount": 1, "maxCount": 2}]})


if __name__ == "__main__":
    butterfly()
    firefly()
    beetle()
    particles()
    data()
    print("wildlife assets written")
