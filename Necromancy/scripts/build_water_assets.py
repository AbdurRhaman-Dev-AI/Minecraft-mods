"""Models, textures, animations and data for the Abyssal Fish and the Abyssal Lanternfish.

    python boss_mod/scripts/build_water_assets.py
Writes only new files inside the mod folder this script stands in.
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
DENSITY = 2  # texture pixels per model unit
ATLAS = 512


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=1) + "\n", encoding="utf-8")


def write_png(path, width, height, pixels):
    def chunk(tag, body):
        return struct.pack(">I", len(body)) + tag + body + struct.pack(">I", zlib.crc32(tag + body) & 0xffffffff)

    raw = b"".join(b"\0" + b"".join(bytes(pixels.get((x, y), (0, 0, 0, 0))) for x in range(width)) for y in range(height))
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0))
                     + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))


# ---------------------------------------------------------------- painting

ALWAYS, NIGHT, DARK = 1, 2, 0


def mix(a, b, t):
    t = max(0.0, min(1.0, t))
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


def shade(c, k):
    return tuple(max(0, min(255, int(v * k))) for v in c)


def inside(poly, x, y):
    hit = False
    for i in range(len(poly)):
        x1, y1 = poly[i]
        x2, y2 = poly[i - 1]
        if (y1 > y) != (y2 > y) and x < (x2 - x1) * (y - y1) / (y2 - y1) + x1:
            hit = not hit
    return hit


def segment_distance(px, py, ax, ay, bx, by):
    dx, dy = bx - ax, by - ay
    t = max(0, min(1, ((px - ax) * dx + (py - ay) * dy) / (dx * dx + dy * dy or 1)))
    return math.hypot(px - ax - dx * t, py - ay - dy * t)


CREST = [(0, 1), (.08, .6), (.34, .3), (1, 0), (.62, .34), (.98, .34), (.6, .55), (.92, .66), (.55, .7), (.72, 1), (.4, .86)]
TAIL = [(0, .36), (.3, .22), (.55, .04), (1, 0), (.68, .22), (.96, .3), (.55, .42), (.72, .5), (.55, .58), (.96, .72),
        (.68, .78), (1, 1), (.55, .96), (.3, .76), (0, .64)]
FINS = {
    # name: (outline, rib root, rib tips, colour at root, colour at tips)
    "crest_blue": (CREST, (.15, .95), [(1, 0), (.98, .34), (.92, .66), (.72, 1)], (30, 46, 150), (70, 215, 255)),
    "crest_violet": (CREST, (.15, .95), [(1, 0), (.98, .34), (.92, .66), (.72, 1)], (44, 24, 120), (226, 80, 255)),
    "drop_blue": ([(u, 1 - v) for u, v in CREST], (.15, .05), [(1, 1), (.98, .66), (.92, .34), (.72, 0)], (30, 46, 150), (70, 215, 255)),
    "drop_violet": ([(u, 1 - v) for u, v in CREST], (.15, .05), [(1, 1), (.98, .66), (.92, .34), (.72, 0)], (44, 24, 120), (226, 80, 255)),
    "tail_blue": (TAIL, (.02, .5), [(1, 0), (.96, .3), (.72, .5), (.96, .72), (1, 1)], (48, 30, 140), (80, 220, 255)),
}


def paint(material, w, h, rng):
    """One face: {(x, y): (rgb, glow)}. Pixels left out are see-through."""
    out = {}
    if material in FINS:
        poly, root, tips, inner, outer = FINS[material]
        solid = {(x, y) for x in range(w) for y in range(h) if inside(poly, (x + .5) / w, (y + .5) / h)}
        for x, y in solid:
            edge = any((x + i, y + j) not in solid for i, j in ((1, 0), (-1, 0), (0, 1), (0, -1)))
            far = math.hypot((x + .5) / w - root[0], (y + .5) / h - root[1])
            colour = shade(mix(inner, outer, far * .95), rng.uniform(.9, 1.08))
            rib = min(segment_distance(x + .5, y + .5, root[0] * w, root[1] * h, tx * w, ty * h) for tx, ty in tips)
            glow = NIGHT
            if edge:
                colour, glow = mix(outer, (235, 245, 255), .35), ALWAYS
            elif rib < 1.1:
                colour, glow = mix(colour, (190, 230, 255), .5), ALWAYS
            elif (x + 2 * y) % 9 == 0:
                colour = shade(colour, .72)
            elif far > .8:
                glow = ALWAYS
            out[x, y] = (colour, glow)
        return out
    for x in range(w):
        for y in range(h):
            u, v = (x + .5) / w, (y + .5) / h
            rim_light = x == 0 or y == 0
            rim_dark = x == w - 1 or y == h - 1
            glow = DARK
            if material in ("hide", "rune", "belly"):
                base = (26, 20, 58) if material != "belly" else (42, 28, 86)
                colour = shade(base, rng.uniform(.82, 1.14))
                # overlapping scale plates
                row = y // 6
                sx = (x + (row % 2) * 4) % 8
                if y % 6 == 5 or (sx == 0 and y % 6 > 1):
                    colour = shade(colour, .55)
                elif y % 6 == 0:
                    colour = mix(colour, (76, 66, 160), .55)
                if rim_light:
                    colour = mix(colour, (92, 80, 190), .6)
                if rim_dark:
                    colour = shade(colour, .5)
                if rng.random() < .012:
                    colour, glow = (90, 190, 255), ALWAYS
                if material == "rune":
                    ring = max(abs(x - (w - 1) / 2), abs(y - (h - 1) / 2))
                    size = min(w, h) / 2 - 1
                    if size - 2 < ring <= size:
                        colour, glow = mix((196, 46, 255), (255, 150, 255), rng.random() * .5), ALWAYS
                    elif ring <= size - 4:
                        colour, glow = (70, 130, 255) if ring > size - 6 else (190, 240, 255), ALWAYS
            elif material in ("crystal", "violet"):
                low, high = ((30, 70, 200), (110, 235, 255)) if material == "crystal" else ((76, 26, 160), (232, 96, 255))
                colour = mix(high, low, (u + v) / 2 + rng.uniform(-.08, .08))
                glow = NIGHT
                if (x + y) % 7 == 0:
                    colour, glow = mix(colour, (230, 245, 255), .45), ALWAYS
                if rim_light:
                    colour, glow = mix(high, (255, 255, 255), .45), ALWAYS
                if rim_dark:
                    colour = shade(colour, .7)
            elif material in ("tooth", "tooth_down"):
                t = v if material == "tooth" else 1 - v
                colour = mix((168, 96, 220), (250, 246, 255), t * 1.5)
                if x == w - 1 and w > 2:
                    colour = shade(colour, .74)
                glow = ALWAYS if t > .55 else NIGHT
            elif material == "mouth":
                colour = shade(mix((60, 12, 90), (150, 30, 170), v), rng.uniform(.85, 1.15))
                if y % 4 == 0:
                    colour = shade(colour, .65)
                if rng.random() < .04:
                    colour, glow = (120, 170, 255), ALWAYS
            elif material == "eye":
                d = math.hypot(u - .5, v - .5)
                colour = mix((255, 240, 150), (255, 100, 20), d * 2)
                if abs(u - .5) < .13 and .2 < v < .8:
                    colour = (60, 8, 20)
                glow = ALWAYS
            elif material == "lantern":
                d = math.hypot(u - .5, v - .5)
                colour = mix((255, 250, 214), (255, 150, 70), d * 1.7 + rng.uniform(-.06, .06))
                if x in (0, w - 1) or y in (0, h - 1):
                    colour = (206, 82, 190)
                elif x == w // 2 or y == h // 2:
                    colour = (255, 190, 110)
                glow = ALWAYS
            elif material == "frame":
                colour = shade((84, 34, 128), rng.uniform(.85, 1.15))
                if rim_light:
                    colour, glow = (214, 112, 255), ALWAYS
                if rim_dark:
                    colour = shade(colour, .55)
            else:
                raise ValueError(material)
            out[x, y] = (colour, glow)
    return out


# ---------------------------------------------------------------- model

class Model:
    def __init__(self, name):
        self.name = name
        self.bones = []
        self.cache = {}
        self.pixels = {}
        self.x = self.y = self.row = 0
        self.rng = random.Random(name)

    def bone(self, name, parent=None, pivot=(0, 0, 0), rotation=None):
        bone = {"name": name, "pivot": list(pivot), "cubes": []}
        if parent:
            bone["parent"] = parent
        if rotation:
            bone["rotation"] = list(rotation)
        self.bones.append(bone)
        return bone

    def face(self, material, w, h, variant):
        w, h = max(1, round(w * DENSITY)), max(1, round(h * DENSITY))
        key = (material, w, h, variant)
        if key not in self.cache:
            if self.x + w > ATLAS:
                self.x, self.y, self.row = 0, self.y + self.row + 1, 0
            for (px, py), value in paint(material, w, h, self.rng).items():
                self.pixels[self.x + px, self.y + py] = value
            self.cache[key] = (self.x, self.y, w, h)
            self.x += w + 1
            self.row = max(self.row, h)
        return self.cache[key]

    def cube(self, bone, origin, size, material, rotation=None, pivot=None, mirror=True):
        """Adds a box; with mirror, also its twin on the other side when it is off the middle."""
        sx, sy, sz = size
        uv = {}
        variant = len(bone["cubes"]) % 3
        for side, w, h in (("north", sx, sy), ("south", sx, sy), ("east", sz, sy), ("west", sz, sy), ("up", sx, sz), ("down", sx, sz)):
            if w == 0 or h == 0:
                continue
            u, v, pw, ph = self.face(material, w, h, variant)
            # west reads front to back; east is flipped so that both sides show the same way round
            uv[side] = {"uv": [u + pw, v], "uv_size": [-pw, ph]} if side == "east" else {"uv": [u, v], "uv_size": [pw, ph]}
        cube = {"origin": [round(c, 3) for c in origin], "size": list(size), "uv": uv}
        if rotation:
            cube["rotation"] = list(rotation)
            cube["pivot"] = list(pivot)
        bone["cubes"].append(cube)

    def pair(self, bone, origin, size, material, rotation=None, pivot=None):
        """The same box on both sides; the origin given is the one on the +x side."""
        self.cube(bone, origin, size, material, rotation, pivot)
        x, y, z = origin
        self.cube(bone, (-x - size[0], y, z), size, material,
                  [rotation[0], -rotation[1], -rotation[2]] if rotation else None,
                  [-pivot[0], pivot[1], pivot[2]] if pivot else None)

    def fin(self, name, parent, root, length, height, material, rotation=None, x=0):
        """A thin crystal fin. root is (y, z) where it is attached at the front."""
        y, z = root
        bone = self.bone(name, parent, (x, y, z), rotation)
        down = material.startswith("drop")
        bottom = y - height / 2 if material.startswith("tail") else y - height if down else y
        self.cube(bone, (x, bottom, z), (0, height, length), material)
        return bone

    def save(self, bounds):
        height = 64
        while height < self.y + self.row:
            height *= 2
        write(ASSETS / "geo" / "entity" / f"{self.name}.geo.json", {"format_version": "1.12.0", "minecraft:geometry": [{
            "description": {"identifier": f"geometry.{self.name}", "texture_width": ATLAS, "texture_height": height,
                            "visible_bounds_width": bounds, "visible_bounds_height": bounds, "visible_bounds_offset": [0, 1, 0]},
            "bones": self.bones}]})
        textures = ASSETS / "textures" / "entity"
        base = {p: (*c, 255) for p, (c, _) in self.pixels.items()}
        write_png(textures / f"{self.name}.png", ATLAS, height, base)
        write_png(textures / f"{self.name}_glowmask.png", ATLAS, height,
                  {p: (*c, 255) for p, (c, g) in self.pixels.items() if g == ALWAYS})
        if self.name.endswith("lanternfish"):
            write_png(textures / f"{self.name}_night.png", ATLAS, height, base)
            write_png(textures / f"{self.name}_night_glowmask.png", ATLAS, height,
                      {p: (*shade(c, 1.15), 255) for p, (c, g) in self.pixels.items() if g != DARK})


def teeth(model, bone, y, zs, half, lengths, up):
    """A row of fangs down both sides of a jaw."""
    for i, z in enumerate(zs):
        n = lengths[i % len(lengths)]
        big = 1.5 if n > 3 else 1
        first = n * .6
        model.pair(bone, (half - big, y if up else y - first, z), (big, first, big), "tooth_down" if up else "tooth")
        model.pair(bone, (half - big + .25, y + first if up else y - n, z + .25), (big - .5, n - first, big - .5),
                   "tooth_down" if up else "tooth")


def lanternfish():
    m = Model("abyssal_lanternfish")
    m.bone("root", None, (0, 18, 0))
    body = m.bone("body", "root", (0, 18, -8))
    m.cube(body, (-7, 9, -20), (14, 17, 16), "hide")
    m.cube(body, (-5, 26, -18), (10, 2, 13), "hide")
    m.cube(body, (-5, 7, -17), (10, 2, 12), "belly")
    m.pair(body, (7, 17, -17), (1, 7, 7), "rune")
    m.pair(body, (7, 11, -9), (1, 4, 4), "rune")
    m.pair(body, (7, 24, -19), (2, 3, 9), "hide")

    head = m.bone("head", "body", (0, 20, -20))
    m.cube(head, (-8, 19, -32), (16, 9, 12), "hide")
    m.cube(head, (-6.5, 18, -38), (13, 7, 6), "hide")
    m.cube(head, (-5, 18, -44), (10, 5, 6), "hide")
    m.cube(head, (-3, 18, -47), (6, 3, 3), "violet")
    m.cube(head, (-4.5, 17.5, -43), (9, .5, 22), "mouth")
    m.cube(head, (-2, 28, -32), (4, 2, 10), "violet")
    # brows, eyes and cheek plates
    m.pair(head, (5, 27, -35), (4, 2, 9), "hide", [0, 0, -12], [7, 27, -31])
    m.pair(head, (8, 23, -33), (.6, 3.5, 5), "eye")
    m.pair(head, (8, 19, -28), (1.5, 4, 7), "rune")
    m.pair(head, (6.5, 25, -38), (1, 2, 4), "crystal")
    m.pair(head, (7.5, 28, -28), (1.5, 6, 2), "violet", [-38, 0, 14], [8, 28, -27])
    m.pair(head, (8, 26, -23), (1.5, 8, 2), "crystal", [-52, 0, 24], [9, 26, -22])
    teeth(m, head, 18, [-43.5, -40.5, -37.5, -34.5, -31.5, -28.5, -25.5], 5, [6, 3, 4.5, 3, 4, 2.5, 3], False)
    for x, n in ((-2.5, 3), (-.5, 2), (1.5, 3)):
        m.cube(head, (x, 18 - n, -44), (1, n, 1), "tooth")
    m.fin("crest", "head", (27, -29), 18, 13, "crest_violet")
    for side, s in (("left", 1), ("right", -1)):
        m.fin(f"gill_{side}", "head", (22, -23), 15, 11, "crest_blue", [0, 24 * s, 30 * s], 8.6 * s)

    jaw = m.bone("jaw", "head", (0, 17, -21), (20, 0, 0))
    m.cube(jaw, (-6.5, 11, -32), (13, 4, 12), "hide")
    m.cube(jaw, (-5, 11.5, -43), (10, 3, 11), "hide")
    m.cube(jaw, (-4, 15, -42), (8, .5, 20), "mouth")
    m.cube(jaw, (-3, 12, -46), (6, 2, 3), "violet")
    m.pair(jaw, (5.5, 10, -34), (1.5, 2, 13), "crystal")
    m.cube(jaw, (-1.5, 9.5, -49), (3, 2, 14), "crystal", [3, 0, 0], [0, 11, -40])
    teeth(m, jaw, 15, [-42.5, -39, -36, -33, -30, -27, -24], 5, [6.5, 3, 4, 2.5, 4, 2, 2.5], True)
    for x, n in ((-2.5, 3), (1.5, 3), (-.5, 2)):
        m.cube(jaw, (x, 14.5, -43), (1, n, 1), "tooth_down")
    for side, s in (("left", 1), ("right", -1)):
        m.fin(f"whisker_{side}", "jaw", (12, -30), 14, 9, "drop_violet", [0, 14 * s, -22 * s], 6 * s)

    # the lantern on its stalk: points are (y, z)
    path = [(28, -28), (37, -31), (42, -39), (41, -48), (37, -52)]
    parent = "head"
    for i in range(len(path) - 1):
        (y0, z0), (y1, z1) = path[i], path[i + 1]
        length = math.hypot(y1 - y0, z1 - z0)
        angle = -math.degrees(math.atan2(y1 - y0, z0 - z1)) if z0 > z1 else 0
        lure = m.bone(f"lure{i + 1}", parent, (0, y0, z0))
        thick = 2.2 - i * .25
        m.cube(lure, (-thick / 2, y0 - thick / 2, z0 - length), (thick, thick, round(length + .6, 2)), "hide",
               [round(angle, 1), 0, 0], [0, y0, z0])
        m.cube(lure, (-thick / 2 - .3, y1 - thick / 2 - .3, z1 - 1), (thick + .6, thick + .6, 2), "frame")
        parent = f"lure{i + 1}"
    lamp = m.bone("lantern", parent, (0, 37, -52))
    m.cube(lamp, (-.5, 34, -52.5), (1, 3, 1), "frame")
    m.cube(lamp, (-3, 33, -55), (6, 1.5, 6), "frame")
    m.cube(lamp, (-4, 25, -56), (8, 8, 8), "lantern")
    m.cube(lamp, (-3, 23.5, -55), (6, 1.5, 6), "frame")
    for x in (-4.6, 3.6):
        for z in (-56.6, -48.4):
            m.cube(lamp, (x, 24.5, z), (1, 9, 1), "frame")

    # tail chain: (name, parent, z, length, half width, bottom, top, droop)
    chain = [("tail1", "body", -4, 13, 6, 11, 25, 0), ("tail2", "tail1", 9, 12, 4.5, 12.5, 23, -4),
             ("tail3", "tail2", 21, 12, 3.2, 14, 21, -9), ("tail4", "tail3", 33, 11, 2.2, 15, 19.5, -12),
             ("tail5", "tail4", 44, 8, 1.3, 16, 18.5, -12)]
    for i, (name, parent, z, length, half, low, high, droop) in enumerate(chain):
        bone = m.bone(name, parent, (0, (low + high) / 2, z), (droop, 0, 0) if droop else None)
        m.cube(bone, (-half, low, z - .5), (half * 2, high - low, length + .5), "hide")
        m.cube(bone, (-half * .6, low - 1.2, z + 1), (round(half * 1.2, 2), 1.2, length - 2), "belly")
        m.cube(bone, (-half * .5, high, z + 1.5), (half, 1.5, length - 4), "violet")
        size = min(5, high - low - 3)
        if size >= 3:
            m.pair(bone, (half, low + 2, z + 3), (.8, size, size), "rune")
        m.pair(bone, (half - .2, high - 2, z + 2), (.8, 1.5, length - 4), "crystal")
    m.fin("dorsal1", "body", (27, -12), 24, 18, "crest_blue")
    m.fin("dorsal2", "tail1", (24, 0), 26, 20, "crest_violet")
    m.fin("dorsal3", "tail2", (22, 13), 17, 12, "crest_blue")
    m.fin("dorsal4", "tail3", (20, 26), 13, 9, "crest_violet")
    m.fin("anal1", "tail2", (13, 12), 18, 13, "drop_blue")
    m.fin("anal2", "tail3", (14, 25), 14, 10, "drop_violet")
    m.fin("fluke", "tail5", (17, 48), 22, 30, "tail_blue")
    for side, s in (("left", 1), ("right", -1)):
        m.fin(f"pectoral_{side}", "body", (14, -16), 22, 17, "drop_violet", [0, 22 * s, -48 * s], 7 * s)
        m.fin(f"pelvic_{side}", "tail1", (13, -1), 18, 13, "drop_blue", [0, 16 * s, -38 * s], 5.5 * s)
        m.fin(f"flank_{side}", "tail2", (19, 12), 16, 10, "crest_blue", [0, 30 * s, 55 * s], 4.5 * s)
        m.fin(f"keel_{side}", "tail4", (17, 36), 12, 8, "drop_violet", [0, 20 * s, -55 * s], 2 * s)
    # hanging barbels with a crystal drop at the end
    for i, (parent, z, x, y, n) in enumerate((("body", -14, 5, 8, 11), ("body", -7, 4, 8, 15), ("tail1", 3, 3.5, 11, 13),
                                              ("tail2", 16, 2.5, 13, 9))):
        for side, s in (("left", 1), ("right", -1)):
            barb = m.bone(f"barb{i + 1}_{side}", parent, (x * s, y + 2, z), (20, 0, -12 * s))
            m.cube(barb, (x * s - .5, y - n, z - .5), (1, n + 2, 1), "violet")
            m.cube(barb, (x * s - 1.2, y - n - 4, z - 1.2), (2.4, 4, 2.4), "crystal")
            m.cube(barb, (x * s - .6, y - n - 6, z - .6), (1.2, 2, 1.2), "crystal")
    m.save(9)


def small_fish():
    m = Model("abyssal_fish")
    m.bone("root", None, (0, 6, 0))
    body = m.bone("body", "root", (0, 6, 0))
    m.cube(body, (-2.5, 2.5, -5), (5, 7.5, 8), "hide")
    m.cube(body, (-1.5, 1.5, -4), (3, 1, 6), "belly")
    m.pair(body, (2.5, 6, -4), (.4, 1, 7), "crystal")
    m.pair(body, (2.5, 3.5, -2), (.4, 2, 2), "rune")
    head = m.bone("head", "body", (0, 6, -5))
    m.cube(head, (-3, 5, -10), (6, 5.5, 5), "hide")
    m.cube(head, (-2, 5, -12), (4, 3.5, 2), "hide")
    m.cube(head, (-1.5, 4.8, -11.5), (3, .2, 6), "mouth")
    m.pair(head, (3, 7.5, -9), (.4, 2, 2), "eye")
    m.pair(head, (2, 10, -9), (1.2, .8, 4), "violet")
    teeth(m, head, 5, [-11.5, -9.8, -8.1, -6.4], 2, [2, 1.2], False)
    jaw = m.bone("jaw", "head", (0, 4.5, -5.5), (14, 0, 0))
    m.cube(jaw, (-2.5, 2, -11.5), (5, 2, 6), "hide")
    m.cube(jaw, (-1.5, 4, -11), (3, .2, 5), "mouth")
    m.cube(jaw, (-1, 1.3, -12.5), (2, 1, 3), "crystal")
    teeth(m, jaw, 4, [-11.5, -9.6, -7.7], 2, [2.2, 1.2], True)
    chain = [("tail1", "body", 3, 4, 2, 3.5, 9), ("tail2", "tail1", 7, 4, 1.2, 4.5, 8), ("tail3", "tail2", 11, 3, .6, 5, 7.5)]
    for name, parent, z, length, half, low, high in chain:
        bone = m.bone(name, parent, (0, 6, z))
        m.cube(bone, (-half, low, z - .3), (half * 2, high - low, length + .3), "hide")
        m.pair(bone, (half - .1, 6, z + .5), (.4, .8, length - 1), "crystal")
    m.fin("fluke", "tail3", (6.2, 13), 9, 11, "tail_blue")
    m.fin("dorsal", "body", (9.3, -3), 10, 7, "crest_violet")
    m.fin("dorsal2", "tail1", (8.1, 4), 6, 4, "crest_blue")
    m.fin("anal", "tail1", (4.4, 3), 7, 4.5, "drop_violet")
    m.fin("brow", "head", (10, -8), 7, 4.5, "crest_blue")
    for side, s in (("left", 1), ("right", -1)):
        m.fin(f"pectoral_{side}", "body", (4.5, -4), 8, 6, "drop_blue", [0, 26 * s, -55 * s], 2.6 * s)
    m.save(3)


# ---------------------------------------------------------------- animations

def frames(length, fn, steps=12):
    return {str(round(length * i / steps, 3)): {"vector": [round(v, 2) for v in fn(i / steps)]} for i in range(steps + 1)}


def keys(*pairs):
    return {str(t): {"vector": list(v)} for t, v in pairs}


def wave(amp, phase=0.0, axis=1, speed=1):
    def fn(t):
        out = [0, 0, 0]
        out[axis] = amp * math.sin((t * speed - phase) * 2 * math.pi)
        return out
    return fn


def loop(length, bones):
    return {"loop": True, "animation_length": length, "bones": bones}


def once(length, bones):
    return {"animation_length": length, "bones": bones}


def swimming(length, tails, fins, sway, lure):
    bones = {"body": {"rotation": frames(length, wave(sway * .4, 0))},
             "head": {"rotation": frames(length, wave(sway * .5, .5))},
             "jaw": {"rotation": frames(length, wave(3, 0, 0))}}
    for i, name in enumerate(tails):
        bones[name] = {"rotation": frames(length, wave(sway * (1 + i * .35), .15 * (i + 1)))}
    for i, name in enumerate(fins):
        side = -1 if name.endswith("right") else 1
        bones[name] = {"rotation": frames(length, wave(sway * 1.6 * side, .1 * (i % 4), 2 if "_" in name else 1))}
    for i, name in enumerate(lure):
        bones[name] = {"rotation": frames(length, wave(2.5, .12 * i, 0))}
    if lure:
        bones["lantern"] = {"rotation": frames(length, wave(7, .5, 0)),
                            "scale": frames(length, lambda t: [1 + .07 * math.sin(t * 2 * math.pi)] * 3)}
    return loop(length, bones)


def animations(name, data):
    write(ASSETS / "animations" / "entity" / f"{name}.animation.json",
          {"format_version": "1.8.0", "animations": {f"animation.{name}.{k}": v for k, v in data.items()}})


def bite_animation(extra=None):
    bones = {"jaw": {"rotation": keys((0, (0, 0, 0)), (.2, (28, 0, 0)), (.35, (-20, 0, 0)), (.45, (-18, 0, 0)), (.65, (0, 0, 0)))},
             "head": {"rotation": keys((0, (0, 0, 0)), (.2, (-14, 0, 0)), (.35, (6, 0, 0)), (.65, (0, 0, 0))),
                      "position": keys((0, (0, 0, 0)), (.2, (0, 0, 1.5)), (.35, (0, 0, -3)), (.65, (0, 0, 0)))}}
    bones.update(extra or {})
    return once(.65, bones)


def flare(names, amount, length):
    out = {}
    for name in names:
        side = -1 if name.endswith("right") else 1
        out[name] = {"rotation": keys((0, (0, 0, 0)), (.3, (0, 0, amount * side)), (round(length - .3, 2), (0, 0, amount * side)),
                                      (length, (0, 0, 0))),
                     "scale": keys((0, (1, 1, 1)), (.3, (1, 1.35, 1.2)), (length, (1, 1, 1)))}
    return out


def fish_animations():
    tails = ["tail1", "tail2", "tail3", "fluke"]
    fins = ["pectoral_left", "pectoral_right", "dorsal", "anal"]
    animations("abyssal_fish", {
        "idle": swimming(2.0, tails, fins, 6, []),
        "swim": swimming(.8, tails, fins, 13, []),
        "attack": bite_animation(),
        "burst": once(1.0, dict(flare(["pectoral_left", "pectoral_right", "dorsal"], 25, 1.0), body={
            "scale": keys((0, (1, 1, 1)), (.25, (.85, .85, .9)), (.4, (1.3, 1.3, 1.1)), (1.0, (1, 1, 1)))}))})
    tails = ["tail1", "tail2", "tail3", "tail4", "tail5", "fluke"]
    fins = ["pectoral_left", "pectoral_right", "pelvic_left", "pelvic_right", "flank_left", "flank_right", "keel_left",
            "keel_right", "gill_left", "gill_right", "whisker_left", "whisker_right", "dorsal1", "dorsal2", "dorsal3", "anal1", "anal2"]
    lure = ["lure1", "lure2", "lure3", "lure4"]
    animations("abyssal_lanternfish", {
        "idle": swimming(3.6, tails, fins, 4, lure),
        "swim": swimming(1.8, tails, fins, 9, lure),
        "attack": bite_animation({"lure1": {"rotation": keys((0, (0, 0, 0)), (.2, (-18, 0, 0)), (.65, (0, 0, 0)))}}),
        "gape": once(2.0, {"jaw": {"rotation": keys((0, (0, 0, 0)), (.6, (24, 0, 0)), (1.4, (24, 0, 0)), (2.0, (0, 0, 0)))},
                           "head": {"rotation": keys((0, (0, 0, 0)), (.6, (-10, 0, 0)), (1.4, (-10, 0, 0)), (2.0, (0, 0, 0)))}}),
        "burst": once(1.4, dict(flare(["pectoral_left", "pectoral_right", "gill_left", "gill_right", "flank_left", "flank_right"], 30, 1.4),
                                jaw={"rotation": keys((0, (0, 0, 0)), (.4, (30, 0, 0)), (1.1, (30, 0, 0)), (1.4, (0, 0, 0)))},
                                lantern={"scale": keys((0, (1, 1, 1)), (.4, (1.7, 1.7, 1.7)), (1.4, (1, 1, 1)))},
                                tail1={"rotation": keys((0, (0, 0, 0)), (.35, (0, 25, 0)), (.7, (0, -30, 0)), (1.4, (0, 0, 0)))},
                                tail3={"rotation": keys((0, (0, 0, 0)), (.45, (0, 35, 0)), (.85, (0, -40, 0)), (1.4, (0, 0, 0)))}))})


def data_files():
    write(DATA / "neoforge" / "biome_modifier" / "water_spawns.json", {
        "type": "neoforge:add_spawns", "biomes": "necromancy:frost_pastel", "spawners": [
            # one per spawn: the first fish brings the rest of its group with it
            {"type": "necromancy:abyssal_fish", "weight": 10, "minCount": 1, "maxCount": 1},
            {"type": "necromancy:abyssal_lanternfish", "weight": 4, "minCount": 1, "maxCount": 1}]})
    for name, drops in (("abyssal_fish", [("minecraft:cod", 0, 2), ("minecraft:prismarine_shard", 0, 1)]),
                        ("abyssal_lanternfish", [("minecraft:prismarine_crystals", 2, 5), ("minecraft:glowstone_dust", 1, 4),
                                                 ("minecraft:cod", 2, 4)])):
        write(DATA / "loot_table" / "entities" / f"{name}.json", {"type": "minecraft:entity", "pools": [
            {"rolls": 1, "entries": [{"type": "minecraft:item", "name": item, "functions": [
                {"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": low, "max": high}}]}]}
            for item, low, high in drops]})
        write(ASSETS / "models" / "item" / f"{name}_spawn_egg.json", {"parent": "minecraft:item/template_spawn_egg"})
    write(ASSETS / "blockstates" / "abyss_glow.json", {"variants": {"": {"model": "necromancy:block/abyss_glow"}}})
    write(ASSETS / "models" / "block" / "abyss_glow.json", {"textures": {"particle": "minecraft:block/water_still"}})


lanternfish()
small_fish()
fish_animations()
data_files()
