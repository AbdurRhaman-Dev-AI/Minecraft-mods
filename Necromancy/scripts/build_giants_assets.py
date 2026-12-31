"""Build the giant creatures' GeckoLib geometry, animation files, and pixel atlases."""
from pathlib import Path
import json
import math
import random
import struct
import zlib

ROOT = Path(__file__).resolve().parents[1] / "src/main/resources"
ASSETS = ROOT / "assets/necromancy"
DATA = ROOT / "data/necromancy"
RNG = random.Random(82176)
CELL = 128          # one material sheet; faces cut a piece of it at DENSITY texels per unit
DENSITY = 2
WIDTH, HEIGHT = CELL * 4, CELL * 2

def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")

def write_png(path, pixels):
    def chunk(tag, data):
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xffffffff)
    path.parent.mkdir(parents=True, exist_ok=True)
    raw = b"".join(b"\0" + bytes(pixels[y * WIDTH * 4:(y + 1) * WIDTH * 4]) for y in range(HEIGHT))
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", WIDTH, HEIGHT, 8, 6, 0, 0, 0))
                     + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))

def plates(seed):
    """Tileable angular shards: for every texel its shard's tone, the gap to the next shard and the offset in the shard."""
    rng = random.Random(seed)
    points = [((i + rng.uniform(.1, .9)) * 16, (j + rng.uniform(.0, 1.0)) * 21.34, rng.uniform(-1, 1))
              for i in range(8) for j in range(6)]
    field = []
    for y in range(CELL):
        for x in range(CELL):
            near = []
            for px, py, tone in points:
                dx = (x - px + CELL / 2) % CELL - CELL / 2
                dy = (y - py + CELL / 2) % CELL - CELL / 2
                if abs(dx) < 34 and abs(dy) < 44:
                    near.append((abs(dx) * 1.25 + abs(dy) * .75, dx, dy, tone))
            near.sort()
            field.append((near[0][3], near[1][0] - near[0][0], near[0][1], near[0][2], rng.random()))
    return field

def atlas(name, palette):
    pixels = bytearray(WIDTH * HEIGHT * 4)
    glow = bytearray(len(pixels))
    night = bytearray(len(pixels))
    for index, (base, bright) in enumerate(palette):
        field = plates(index * 31 + 5)
        for y in range(CELL):
            for x in range(CELL):
                tone, gap, dx, dy, grain = field[y * CELL + x]
                light = 1 + .14 * tone - .012 * (dx + dy) + (grain - .5) * .10
                if gap < 1.4:            # groove between shards
                    light = 1.35 if bright else .52
                elif gap < 3.4:          # bevel: lit on the upper left, shaded on the lower right
                    light *= 1.34 if dx + dy < 0 else .72
                elif grain > .985:       # glints
                    light = 1.6
                rgb = [max(0, min(255, int(c * light + (18 if light > 1.25 else 0)))) for c in base]
                offset = ((index // 4 * CELL + y) * WIDTH + index % 4 * CELL + x) * 4
                pixels[offset:offset+4] = bytes(rgb + [255])
                # Glow mask pixels leave the solid texture, so they are fully opaque lines and dots only.
                line = bright and (gap < 1.4 or grain > .985)
                if line or (not bright and grain > .993):
                    glow[offset:offset+4] = bytes(rgb + [255])
                if line or (bright and gap < 2.2) or (not bright and grain > .99):
                    night[offset:offset+4] = bytes(rgb + [255])
    path = ASSETS / "textures/entity"
    write_png(path / (name + ".png"), pixels)
    write_png(path / (name + "_night.png"), pixels)
    write_png(path / (name + "_night_glowmask.png"), night)
    write_png(path / (name + "_glowmask.png"), glow)

class Model:
    def __init__(self, name, height, width):
        self.name = name
        self.height = height
        self.width = width
        self.bones = []
        self.motion = {}
        self.bone("root", [0, 0, 0])

    def bone(self, name, pivot, parent="root", motion=None):
        bone = {"name": name, "pivot": pivot, "cubes": []}
        if name != "root":
            bone["parent"] = parent
        self.bones.append(bone)
        if motion:
            self.motion[name] = motion
        return bone

    def cube(self, bone, center, size, material, rotation=None):
        origin = [round(c - s / 2, 3) for c, s in zip(center, size)]
        x, y, z = size
        faces = {}
        for face, (w, h) in (("north", (x, y)), ("south", (x, y)), ("east", (z, y)), ("west", (z, y)),
                             ("up", (x, z)), ("down", (x, z))):
            w, h = (max(4, min(CELL, round(v * DENSITY))) for v in (w, h))
            u = material % 4 * CELL + RNG.randrange(CELL - w + 1)
            v = material // 4 * CELL + RNG.randrange(CELL - h + 1)
            faces[face] = {"uv": [u, v], "uv_size": [w, h]}
        cube = {"origin": origin, "size": size, "uv": faces}
        if rotation:
            cube.update(pivot=center, rotation=rotation)
        bone["cubes"].append(cube)

    def spike(self, bone, start, direction, length, width, material, tip=5):
        # A tapering blade of five segments, each turned to lie along the direction so there are no gaps.
        norm = math.sqrt(sum(v * v for v in direction))
        dx, dy, dz = (v / norm for v in direction)
        turn = [round(-math.degrees(math.asin(dz)), 2), 0, round(math.degrees(math.atan2(dx, dy)), 2)]
        length *= norm
        for i in range(5):
            t = (i + .5) / 5
            c = [round(a + d * length * t, 3) for a, d in zip(start, (dx, dy, dz))]
            w = max(.7, width * (1 - t))
            self.cube(bone, c, [round(w, 2), round(length / 5 * 1.15, 2), round(max(.7, w * .7), 2)],
                      material if i < 3 else tip, turn)

    def curve(self, bone, points, width, material, tip=5):
        """A horn or claw bent through the points, thinner towards the end."""
        for i, (a, b) in enumerate(zip(points, points[1:])):
            d = [q - p for p, q in zip(a, b)]
            length = math.sqrt(sum(v * v for v in d))
            turn = [round(-math.degrees(math.asin(d[2] / length)), 2), 0, round(math.degrees(math.atan2(d[0], d[1])), 2)]
            w = round(max(1, width * (1 - i / len(points))), 2)
            self.cube(bone, [round((p + q) / 2, 3) for p, q in zip(a, b)], [w, round(length + w * .35, 2), w],
                      tip if i == len(points) - 2 else material, turn)

    def write(self):
        desc = {"identifier": "geometry." + self.name, "texture_width": WIDTH, "texture_height": HEIGHT,
                "visible_bounds_width": self.width, "visible_bounds_height": self.height,
                "visible_bounds_offset": [0, self.height / 2, 0]}
        write_json(ASSETS / "geo/entity" / (self.name + ".geo.json"),
                   {"format_version": "1.12.0", "minecraft:geometry": [{"description": desc, "bones": self.bones}]})
        animations = {}
        for label, duration, factor in [("idle", 3, .4), ("move", 1.7, 1), ("attack", 1.2, 2)]:
            tracks = {}
            for i, (bone, (axis, amplitude)) in enumerate(self.motion.items()):
                frames = {}
                lag = .8 if bone.startswith(("tail", "tentacle")) else .31
                for step in range(9):
                    angle = math.sin(step * math.tau / 8 - i * lag) * amplitude * factor
                    if label == "attack":
                        angle *= math.sin(step * math.pi / 8)
                    vector = [0, 0, 0]
                    vector[axis] = round(angle, 2)
                    frames[str(round(step * duration / 8, 3))] = vector
                tracks[bone] = {"rotation": frames}
            animations[f"animation.{self.name}.{label}"] = {
                "loop": label != "attack", "animation_length": duration, "bones": tracks}
        write_json(ASSETS / "animations/entity" / (self.name + ".animation.json"),
                   {"format_version": "1.8.0", "animations": animations})

WATER = [((19, 23, 58), False), ((35, 47, 101), False), ((48, 79, 148), False),
         ((101, 44, 204), True), ((9, 155, 238), True), ((84, 228, 255), True),
         ((169, 236, 255), True), ((8, 10, 29), False)]
def leviathan():
    m = Model("demon_leviathan", 5, 15)
    b = m.bone("torso", [0, 31, 0], motion=(0, 4))
    m.cube(b, [0, 31, 0], [30, 25, 42], 0)
    m.cube(b, [0, 23, -2], [26, 13, 37], 2)
    for z in range(-18, 21, 7):
        for side in (-1, 1):
            m.cube(b, [side * 14, 36, z], [8, 9, 8], 1, [0, 0, side * 22])
            m.cube(b, [side * 17, 29, z], [3, 7, 5], 4)
        spine = m.bone("spine_" + str(z+18), [0, 43, z], "torso", (0, 8))
        m.spike(spine, [0, 43, z], [0, .85, .6], 16, 9, 3 if z % 2 else 4)
    head = m.bone("head", [0, 31, -19], "torso", (1, 7))
    m.cube(head, [0, 36, -31], [27, 18, 28], 1)
    m.cube(head, [0, 38, -47], [23, 9, 12], 0)
    m.cube(head, [0, 32, -39], [23, 4, 24], 7)
    jaw = m.bone("jaw", [0, 29, -21], "head", (0, 18))
    jaw["rotation"] = [17, 0, 0]
    m.cube(jaw, [0, 22, -39], [24, 7, 27], 2)
    for side in (-1, 1):
        m.cube(head, [side*14, 39, -42], [2, 4, 7], 5)
        m.cube(head, [side*14, 42, -41], [3, 2, 12], 7, [-14, 0, 0])
        for k in range(3):
            m.spike(head, [side*12, 35-k*5, -24+k*3], [side*.75, .15-k*.3, .65], 17-k*2, 7, 3 if k == 1 else 4)
        m.spike(jaw, [side*9, 19, -40], [side*.3, -.6, .6], 10, 4, 3)
        m.cube(head, [side*13, 44, -39], [6, 5, 16], 3, [0, side*12, 0])
        horn = m.bone("horn_" + str(side), [side*10, 43, -28], "head", (2, 7))
        m.spike(horn, [side*10, 43, -28], [side*.4, .9, .45], 23, 8, 4)
        m.spike(horn, [side*13, 36, -26], [side*.8, .25, .75], 19, 9, 3)
        m.curve(horn, [[side*11, 45, -30], [side*19, 57, -24], [side*21, 68, -17], [side*17, 77, -9],
                       [side*21, 85, -3]], 5, 4)
        m.curve(horn, [[side*19, 57, -24], [side*28, 63, -22], [side*31, 72, -17]], 3, 3)
        for z in range(-49, -26, 4):
            m.spike(head, [side*9, 32, z], [0, -1, 0], 7, 4, 6)
            m.spike(jaw, [side*9, 25, z], [0, 1, 0], 5, 4, 6)
        for index, z in enumerate((-13, 14)):
            fin = m.bone(f"flipper_{side}_{index}", [side*13, 25, z], "torso", (2, 22))
            for j in range(7):
                m.cube(fin, [side*(17+j*4), 23-j*2, z+j*2], [8, 4, 15-j], 1 if j < 3 else 4,
                       [0, side*18, side*-22])
            for j in range(4):
                m.spike(fin, [side*(22+j*5), 20-j*2, z+5+j*2], [side*.7, -.4, .7], 12, 6, 3 if j == 0 else 4)
            m.curve(fin, [[side*34, 13, z+9], [side*45, 7, z+17], [side*50, 4, z+28], [side*49, 4, z+39]], 6, 4)
    parent = "torso"
    for i in range(7):
        z = 20+i*11
        b = m.bone(f"tail_{i}", [0, 31, z], parent, (1, 4+i*.6))
        w = 25-i*3
        m.cube(b, [0, 31, z+5], [w, max(5,w*.8), 14], 0)
        m.cube(b, [0, 34+w*.35, z+4], [w*.6, 5, 11], 2)
        m.spike(b, [0, 34+w*.35, z+4], [0, .7, .8], 14-i, 6, 4)
        for side in (-1, 1):
            m.cube(b, [side*w*.46, 33, z+5], [3, w*.35+1, 9], 1, [0, 0, side*18])
            m.spike(b, [side*w*.45, 30, z+6], [side*.7, -.25, .65], 12-i, 5, 4 if i % 2 else 3)
        parent = b["name"]
    for side in (-1,1):
        for j in range(4):
            m.spike(b, [side*j*3, 31, 91+j*4], [side*.5, side*.8, .6], 24-j*2, 12-j, 4 if j else 3)
    atlas(m.name, WATER)
    m.write()

def kraken(name, scale=1):
    m = Model(name, 8*scale, 10*scale)
    bell = m.bone("bell", [0, 69, 0], motion=(2, 4))
    # Circular stepped bell with overlapping crystal panels.
    for ring, (y, radius, thickness) in enumerate([(58, 28, 8), (65, 30, 9), (73, 26, 9), (81, 19, 9), (87, 11, 7)]):
        for i in range(16):
            angle = i * math.tau / 16
            m.cube(bell, [round(math.cos(angle)*radius, 2), y, round(math.sin(angle)*radius, 2)],
                   [13, thickness, 13], 4 if ring == 0 else 3 if ring >= 3 else 1,
                   [0, -math.degrees(angle), 0])
    m.cube(bell, [0, 67, 0], [34, 22, 34], 0)
    m.cube(bell, [0, 81, 0], [21, 10, 21], 3)
    m.spike(bell, [0, 88, 0], [0, 1, 0], 22, 11, 3)
    for i in range(8):
        a = (i + .5) * math.tau / 8
        out = [math.cos(a), math.sin(a)]
        m.spike(bell, [round(out[0]*9, 2), 87, round(out[1]*9, 2)], [out[0]*.5, 1, out[1]*.5], 11, 6, 3)
        m.spike(bell, [round(out[0]*23, 2), 75, round(out[1]*23, 2)], [out[0]*.8, .6, out[1]*.8], 9, 5, 4 if i % 2 else 3)
        m.spike(bell, [round(out[0]*30, 2), 56, round(out[1]*30, 2)], [out[0]*.25, -1, out[1]*.25], 9, 5, 4)
    # the face, hanging under the front of the rim
    m.cube(bell, [0, 47, -27], [16, 16, 7], 1)
    m.cube(bell, [0, 56, -29], [20, 4, 7], 3)
    m.cube(bell, [0, 49, -31], [4, 14, 3], 3)
    m.spike(bell, [0, 42, -30], [0, -1, -.15], 15, 6, 3)
    for side in (-1, 1):
        m.cube(bell, [side*5, 50, -31], [5, 3, 2], 6, [0, 0, side*22])
        m.cube(bell, [side*6, 53.5, -31], [8, 2.5, 3], 7, [0, 0, side*22])
        m.curve(bell, [[side*7, 55, -29], [side*13, 62, -35], [side*14, 71, -36]], 4, 3)
        m.curve(bell, [[side*7, 42, -28], [side*11, 33, -31], [side*9, 25, -31]], 4, 3)
    for i in range(12):
        a = i * math.tau / 12
        parent = "bell"
        segments = 8 if i % 2 == 0 else 6
        for j in range(segments):
            def joint(k):
                radius = 15 + k*2.2 + math.sin(k*.8)*4
                return [round(math.cos(a)*radius, 2), round(55 - k*7.4, 2), round(math.sin(a)*radius, 2)]
            x, y, z = joint(j)
            end = joint(j+1)
            b = m.bone(f"tentacle_{i}_{j}", [x, y, z], parent, (0 if i % 3 else 2, 6+j*.6))
            w = max(2.5, 8-j*.75)
            # each piece runs from its joint to the next one, so the arm has no breaks
            m.curve(b, [[x, y, z], end], w, 0 if j % 3 else 3, 0 if j % 3 else 3)
            mid = [(p+q)/2 for p, q in zip((x, y, z), end)]
            m.cube(b, [round(mid[0]+math.cos(a)*w*.45, 2), round(mid[1], 2), round(mid[2]+math.sin(a)*w*.45, 2)],
                   [w*.55, 6, w*.55], 2 if j < 3 else 4)
            if j == segments-1:
                bend = [(0, 0), (6, -8), (13, -11), (18, -8), (21, -1)]
                m.curve(b, [[round(end[0] + math.cos(a)*r, 2), round(end[1] + h, 2), round(end[2] + math.sin(a)*r, 2)]
                            for r, h in bend], 7 if segments == 8 else 5, 4)
            parent = b["name"]
    if scale != 1:
        for b in m.bones:
            b["pivot"] = [round(v*scale, 3) for v in b["pivot"]]
            for c in b["cubes"]:
                for key in ("origin", "size", "pivot"):
                    if key in c:
                        c[key] = [round(v*scale, 3) for v in c[key]]
    atlas(name, WATER)
    m.write()

# Hell Phoenix: its own square atlas of small tiles (every material in three baked shades) and one set per colour.
PX_TILE, PX_COLS = 64, 6
PX_SIZE = PX_TILE * PX_COLS
# feather, feather2, sheen, deep, mid, bright, light, tip, claw, eye, hide, ember (dim flame on the body)
PX_MATS = ("dark", "dark2", "sheen", "deep", "mid", "bright", "light", "tip", "claw", "eye", "hide", "ember")
PX_GLOW = {"deep", "mid", "bright", "light", "tip", "eye", "ember"}
PHOENIX_COLOURS = {
    "": [(14, 26, 30), (22, 40, 44), (30, 70, 62), (4, 90, 34), (0, 156, 30), (20, 212, 6), (104, 240, 0),
         (190, 255, 70), (220, 222, 214), (255, 34, 24), (17, 31, 36), (10, 140, 34)],
    "_red": [(30, 12, 32), (46, 18, 46), (86, 24, 62), (140, 0, 34), (214, 6, 30), (255, 38, 18), (255, 112, 18),
             (255, 190, 74), (240, 208, 168), (255, 236, 120), (36, 14, 36), (172, 6, 34)],
    "_blue": [(16, 12, 56), (26, 20, 92), (44, 36, 140), (14, 24, 178), (6, 72, 250), (0, 150, 255), (30, 214, 255),
              (170, 246, 255), (224, 228, 240), (236, 252, 255), (20, 14, 68), (16, 36, 200)],
}

def v_add(a, b, k=1.0): return [p + q * k for p, q in zip(a, b)]
def v_norm(a):
    n = math.sqrt(sum(p * p for p in a)) or 1.0
    return [p / n for p in a]
def v_dot(a, b): return sum(p * q for p, q in zip(a, b))
def v_cross(a, b): return [a[1]*b[2]-a[2]*b[1], a[2]*b[0]-a[0]*b[2], a[0]*b[1]-a[1]*b[0]]
def v_mix(a, b, t): return [p + (q - p) * t for p, q in zip(a, b)]

def phoenix_atlas(name):
    for suffix, colours in PHOENIX_COLOURS.items():
        base = bytearray(PX_SIZE * PX_SIZE * 4)
        glow = bytearray(len(base))
        night = bytearray(len(base))
        for m, (label, colour) in enumerate(zip(PX_MATS, colours)):
            for shade, factor in enumerate((1.04, .90, .68)):
                rng = random.Random(m * 101 + 7)
                tile = m * 3 + shade
                chunks = [[rng.random() for _ in range(PX_TILE // 4)] for _ in range(PX_TILE // 4)]
                streak = [rng.random() for _ in range(PX_TILE // 2)]
                for y in range(PX_TILE):
                    for x in range(PX_TILE):
                        n = chunks[y // 4][x // 4]
                        light = factor * (1 + (n - .5) * .22 + (streak[x // 2] - .5) * .12)
                        rgb = [c * light for c in colour]
                        if label in ("mid", "bright", "light") and n > .84:     # hotter flecks inside the flame
                            rgb = [c * .45 + h * .55 * factor for c, h in zip(rgb, colours[m + 1])]
                        if label in ("deep", "ember") and n < .16:
                            rgb = [c * .55 + h * .45 for c, h in zip(rgb, colours[1])]
                        edge = label in ("dark", "dark2", "hide") and (y // 2 * 2) % 16 == 0
                        if edge:
                            rgb = [c * .5 + h * .5 for c, h in zip(rgb, colours[2])]
                        rgb = bytes([max(0, min(255, int(c))) for c in rgb] + [255])
                        o = ((tile // PX_COLS * PX_TILE + y) * PX_SIZE + tile % PX_COLS * PX_TILE + x) * 4
                        base[o:o+4] = rgb
                        if label in PX_GLOW:
                            glow[o:o+4] = rgb
                        if label in PX_GLOW or (label == "sheen" and n > .55):
                            night[o:o+4] = rgb
        path = ASSETS / "textures/entity"
        for extra, pixels in (("", base), ("_night", base), ("_glowmask", glow), ("_night_glowmask", night)):
            write_square_png(path / (name + suffix + extra + ".png"), pixels, PX_SIZE)

def write_square_png(path, pixels, size):
    def chunk(tag, data):
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xffffffff)
    raw = b"".join(b"\0" + bytes(pixels[y * size * 4:(y + 1) * size * 4]) for y in range(size))
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", size, size, 8, 6, 0, 0, 0))
                     + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))

class PhoenixModel(Model):
    """Cubes are placed by the direction of their length and the way their flat side faces."""
    rng = random.Random(5150)

    def block(self, bone, center, size, material, along=(0, 1, 0), face=(0, 0, 1)):
        y = v_norm(along)
        z = v_add(face, y, -v_dot(face, y))
        if v_dot(z, z) < 1e-6:
            z = v_add((1, 0, 0), y, -y[0])
        z = v_norm(z)
        x = v_cross(y, z)
        b = [[x[i], y[i], z[i]] for i in range(3)]
        swap = (0, 2, 1)
        r = [[b[swap[i]][swap[j]] for j in range(3)] for i in range(3)]
        rx = math.degrees(math.atan2(-r[1][2], r[1][1]))
        ry = -math.degrees(math.asin(max(-1, min(1, r[1][0]))))
        rz = math.degrees(math.atan2(-r[2][0], r[0][0]))
        size = [round(v, 2) for v in size]
        center = [round(v, 3) for v in center]
        w, h, d = size
        mat = PX_MATS.index(material)
        faces = {}
        for name, (fw, fh), normal in (("north", (w, h), [-v for v in z]), ("south", (w, h), z),
                                       ("east", (d, h), x), ("west", (d, h), [-v for v in x]),
                                       ("up", (w, d), y), ("down", (w, d), [-v for v in y])):
            fw, fh = (max(2, min(PX_TILE, round(v * 2))) for v in (fw, fh))
            shade = 0 if normal[1] > .45 else 2 if normal[1] < -.45 else 1
            tile = mat * 3 + shade
            faces[name] = {"uv": [tile % PX_COLS * PX_TILE + self.rng.randrange(PX_TILE - fw + 1),
                                  tile // PX_COLS * PX_TILE + self.rng.randrange(PX_TILE - fh + 1)],
                           "uv_size": [fw, fh]}
        cube = {"origin": [round(c - s / 2, 3) for c, s in zip(center, size)], "size": size, "uv": faces}
        turn = [round(rx, 2), round(ry, 2), round(rz, 2)]
        if any(turn):
            cube.update(pivot=center, rotation=turn)
        self.find(bone)["cubes"].append(cube)

    def find(self, name):
        return next(b for b in self.bones if b["name"] == name)

    def link(self, bone, a, b, width, depth, material, face=(0, 0, 1), over=1.0):
        d = v_add(b, a, -1)
        length = math.sqrt(v_dot(d, d))
        self.block(bone, v_mix(a, b, .5), [width, length + over, depth], material, d, face)

    def tongue(self, bone, start, heading, curl, length, width, depth, colours, face=(0, 0, 1), steps=4):
        """A flame: a tapering chain of turned blocks that bends towards curl as it cools."""
        point = list(start)
        sway = v_norm(v_cross(face, heading))
        if sway[1] < 0:
            sway = [-v for v in sway]
        profile = (.78, 1.0, .82, .56, .32)
        for i in range(steps):
            f = i / max(1, steps - 1)
            d = v_norm(v_add(v_norm(heading), curl, f * f * 1.5 + f * .2))
            d = v_norm(v_add(d, sway, (-.34, -.1, .3, .62, .72)[round(f * 4)]))
            end = v_add(point, d, length / steps)
            w = max(.9, width * profile[round(f * 4)])
            self.link(bone, point, end, w, max(.8, depth * (1 - .55 * f)), colours[min(len(colours) - 1, i)], face,
                      over=length / steps * .38)
            if i == 1 and width > 4:     # a lick breaking away from the belly
                lick = v_norm(v_add(d, sway, .85))
                base = v_add(point, sway, w * .3)
                mid = v_add(base, lick, length * .2)
                self.link(bone, base, mid, w * .48, depth * .7, colours[min(len(colours) - 1, 2)], face)
                self.link(bone, mid, v_add(mid, v_norm(v_add(lick, curl, .7)), length * .16), w * .24, depth * .5,
                          colours[-1], face)
            point = end
        return point

    def talon(self, bone, points, width):
        for i, (a, b) in enumerate(zip(points, points[1:])):
            self.link(bone, a, b, width - i * .55, width - i * .55, "claw", over=.7)

    def save(self, animations):
        desc = {"identifier": "geometry." + self.name, "texture_width": PX_SIZE, "texture_height": PX_SIZE,
                "visible_bounds_width": self.width, "visible_bounds_height": self.height,
                "visible_bounds_offset": [0, self.height / 2, 0]}
        write_json(ASSETS / "geo/entity" / (self.name + ".geo.json"),
                   {"format_version": "1.12.0", "minecraft:geometry": [{"description": desc, "bones": self.bones}]})
        write_json(ASSETS / "animations/entity" / (self.name + ".animation.json"),
                   {"format_version": "1.8.0", "animations": animations})

PLUMES = 5

def phoenix():
    m = PhoenixModel("hell_phoenix", 8, 14)
    m.bone("body", [0, 27, 0])
    # Slim eagle body, hips low at the back and the chest thrust up and forward.
    spine = [[0, 21, 11], [0, 23, 5], [0, 27, -1], [0, 32, -7], [0, 36, -10]]
    for (a, b), (w, d) in zip(zip(spine, spine[1:]), ((7, 7), (11, 11), (13, 13), (10, 10))):
        m.link("body", a, b, w, d, "hide", over=2.5)
    for side in (-1, 1):
        # flame stripes sweeping from the breast bone up over the flanks
        for k in range(5):
            start = [side * 1.2, 21.5 + k * 3.3, -2.5 - k * 2.6 - (4.5 if k < 2 else 3.5)]
            m.tongue("body", start, [side * .8, .45, .15], [side * .1, .45, .9], 13 - abs(k - 2), 4.2, 2.2,
                     ("bright", "mid", "mid", "deep") if k % 2 else ("light", "bright", "mid", "mid"),
                     face=(0, -.5, -1))
        for k in range(4):
            m.tongue("body", [side * 6, 33 - k * 3.4, -5 + k * 4], [side * .35, .05, 1], [side * .1, .65, 0],
                     13 - k, 4.2, 2.2, ("deep", "mid", "bright", "light"), face=(side, 0, 0))
        for k in range(3):
            m.block("body", [side * 6.3, 30 - k * 2.5, -2 + k * 4], [1.8, 9, 4.5], "dark2" if k % 2 else "dark",
                    (side * .15, -.3, 1), (side, 0, 0))
    for k in range(3):
        m.tongue("body", [0, 34 - k * 3.6, -3 + k * 4.5], [0, .25, 1], [0, .7, 0], 13 - k * 2, 4.5, 2.5,
                 ("deep", "mid", "bright", "light"), face=(1, 0, 0))

    # Neck, head, hooked beak and swept-back crest
    m.bone("neck", [0, 34, -9], "body")
    m.link("neck", [0, 33, -8], [0, 39.5, -13], 8, 8, "hide", over=2)
    m.link("neck", [0, 39, -13], [0, 43.5, -15.5], 6.5, 6.5, "hide", over=2)
    m.bone("head", [0, 43, -15], "neck")
    m.block("head", [0, 45, -18], [10, 9, 10], "hide")
    m.block("head", [0, 48.6, -18.5], [6.4, 2.2, 9], "dark2")
    m.link("head", [0, 46, -21.5], [0, 45.4, -27], 5.8, 5.6, "claw", (0, 1, 0))
    m.link("head", [0, 45.4, -26.4], [0, 43.4, -30.6], 4.2, 3.8, "claw", (0, 1, 0))
    m.link("head", [0, 44, -30.2], [0, 40.8, -31], 2.6, 2.4, "claw", (0, 0, -1), over=.8)
    m.link("head", [0, 41.2, -31], [0, 38.8, -30], 1.3, 1.3, "claw", (0, 0, -1), over=.5)
    m.link("head", [0, 41.6, -21], [0, 40.6, -27.5], 3.8, 2, "claw", (0, 1, 0))
    for side in (-1, 1):
        m.block("head", [side * 5.15, 46, -20.6], [1.2, 3, 4.4], "eye")
        m.link("head", [side * 4.6, 49.4, -24], [side * 5.8, 47.6, -15.5], 2, 2.2, "dark", (side, 0, 0))
        for k, (y, z, length) in enumerate(((49, -19, 21), (46.5, -15, 17), (43, -15, 13), (41, -17, 9))):
            m.tongue("head", [side * (3.6 + k * .55), y, z], [side * (.3 + k * .16), .6 - k * .2, .75],
                     [side * .1, .7 - k * .1, .1], length, 6 - k * .5, 2.4,
                     ("mid", "bright", "bright", "light", "tip"), face=(side, .2, 0), steps=5)
        for k in range(3):
            m.tongue("head", [side * 5, 44.6 - k * 2.1, -19 + k], [side * (.45 - k * .06), -.1 - k * .22, .8], [side * .2, .55, .3],
                     11 - k, 3.4, 1.6, ("mid", "bright", "light", "tip"), face=(side, 0, -.3))
        for k in range(3):
            m.tongue("neck", [side * 3.6, 40 - k * 3, -12 + k * 1.5], [side * .25, -.15, 1], [side * .1, .7, 0],
                     10 - k, 3.4, 2, ("deep", "mid", "bright", "light"), face=(side, 0, 0))
    for k, (z, length) in enumerate(((-21, 17), (-17.5, 23), (-14, 17))):
        m.tongue("head", [0, 48.8, z], [0, .8 - k * .15, .65], [0, .25, .8], length, 6.6, 2.8,
                 ("mid", "bright", "bright", "light", "tip"), face=(1, 0, 0), steps=5)
    for k in range(3):
        m.tongue("neck", [0, 42 - k * 3, -10 + k * 2], [0, .2, 1], [0, .7, 0], 14 - k, 4, 2.2,
                 ("deep", "mid", "bright", "light"), face=(1, 0, 0))

    # Legs: flame-striped thighs, dark shins and large pale talons held forward
    for side in (-1, 1):
        leg = f"leg_{side}"
        m.bone(leg, [side * 5, 22, 4], "body")
        hip, knee, ankle = [side * 5, 23, 5], [side * 7.5, 15, 0], [side * 8, 8, -3]
        m.link(leg, hip, knee, 5.6, 6.4, "hide", over=2)
        for k in range(3):
            m.tongue(leg, [side * (6 + k * .5), 22 - k * 2, 4 - k * 2.6], [side * .25, -.55, .1 + .2 * (2 - k)],
                     [side * .1, .3, .9], 10 - k, 3, 2, ("mid", "bright", "mid", "deep"), face=(side, 0, -.5))
        m.link(leg, knee, ankle, 3.4, 3.4, "dark2")
        m.link(leg, v_mix(knee, ankle, .2), v_mix(knee, ankle, .65), 4.2, 4.2, "sheen", over=0)
        foot = f"foot_{side}"
        m.bone(foot, ankle, leg)
        for spread in (-1, 0, 1):
            x = ankle[0] + spread * 3.1
            knuckle = [x, 6, -8]
            m.link(foot, [ankle[0] + spread, 8, -3], knuckle, 2.6, 2.6, "dark")
            m.talon(foot, [knuckle, [x + spread * .4, 5, -11], [x + spread * .6, 2.6, -12.2],
                           [x + spread * .6, .6, -11.2]], 2.4)
        m.talon(foot, [[ankle[0], 7.5, -2], [ankle[0], 5, 1.5], [ankle[0], 2.4, 2], [ankle[0], 1, .5]], 2.4)

    phoenix_wings(m)
    phoenix_tail(m)
    phoenix_atlas(m.name)
    m.save(phoenix_animations(m.name))

# Leading edge of the right wing: shoulder, elbow, wrist, tip
WING = [[5, 34, -5], [20, 46, -4], [39, 56, 3], [57, 73, 14]]

def wing_point(u):
    i = min(2, int(u * 3))
    return v_mix(WING[i], WING[i + 1], u * 3 - i)

def phoenix_wings(m):
    for side in (-1, 1):
        names = [f"wing_{side}", f"outer_wing_{side}", f"wing_tip_{side}"]
        flip = lambda p: [p[0] * side, p[1], p[2]]
        parent = "body"
        for i, name in enumerate(names):
            m.bone(name, flip(WING[i]), parent)
            parent = name
        for i, name in enumerate(names):
            a, b = WING[i], WING[i + 1]
            m.link(name, flip(a), flip(b), 5.4 - i * 1.1, 5 - i, "hide", flip((0, .3, -1)), over=2.5)
            m.link(name, flip(v_add(a, (0, 2.2, -1))), flip(v_add(b, (0, 2.2, -1))), 2.2, 2.6, "sheen",
                   flip((0, .3, -1)), over=1)
        count = 14
        for k in range(count):
            u = (k + .5) / count
            name = names[min(2, int(u * 3))]
            root = wing_point(u)
            # inner feathers hang down and back, the outer ones fan out and rise
            heading = v_norm(v_mix([.05, -.86, .52], [.78, -.12, .55], u ** 1.15))
            if u > .7:
                heading = v_norm(v_mix(heading, [.86, .34, .3], (u - .7) / .3))
            normal = v_norm([-.3 * u, .5, -.8])
            lift = (k % 2) * .5
            reach = 18 + 13 * math.sin(math.pi * min(1, u * .82 + .06))
            at = lambda dist, push: flip(v_add(v_add(root, heading, dist), normal, push))
            way, face = flip(heading), flip(normal)
            # covert plates, then the long dark flight feather
            m.block(name, at(3.6, 2 + lift), [5.4, 9, 1.5], "sheen" if k % 3 == 0 else "dark2", way, face)
            m.block(name, at(9, 1 + lift), [5.8, 11, 1.3], "dark", way, face)
            m.block(name, at(reach * .5, lift * .6), [6.6, reach, 1.1], "dark2" if k % 2 else "dark", way, face)
            if k % 2 == 0:
                m.block(name, at(11.5, 1.9 + lift), [1.5, 8, .8], "ember", way, face)
            # bright root of the flame under the dark tip, then the curling tongue itself
            curl = flip([.25 * u, .75, .15])
            start = at(reach * .72, -.5 + lift * .4)
            long = 16 + 9 * u + (4 if k % 2 else 0)
            m.tongue(name, start, way, curl, long, 8.4, 1.8, ("deep", "mid", "bright", "light", "tip"), face, steps=5)
            fork = flip(v_add(v_add(root, heading, reach * .92), (1.4, 1.2, 0)))
            m.tongue(name, fork, flip(v_norm(v_add(heading, (.1, .35, 0)))), curl, long * .55, 4, 1.3,
                     ("mid", "bright", "light"), face, steps=3)
            if k % 2 == 1:      # hot core lying on the feather
                m.tongue(name, at(reach * .6, 1), way, curl, long * .6, 3.6, 1, ("bright", "light", "tip"), face, steps=3)
        # flames licking up from the leading edge, taller towards the tip
        for k in range(8):
            u = .22 + .78 * k / 7
            name = names[min(2, int(u * 2.999))]
            root = v_add(wing_point(u), (0, 2.5, 0))
            m.tongue(name, flip(root), flip(v_norm([.6, .55 + .15 * (k % 2), .3])), flip([.5, .25, .4]),
                     8 + 11 * u + (3 if k % 2 else 0), 5.6, 1.8, ("deep", "mid", "bright", "light"),
                     flip((0, .2, -1)))
        for k in range(4):      # the crown of flame at the wing tip
            m.tongue(names[2], flip(v_add(WING[3], (-k * 2.5, -k * 1.6, 0))), flip(v_norm([.8, .6 - k * .12, .2])),
                     flip([0, .8, .3]), 23 - k * 2, 7, 2, ("deep", "mid", "bright", "light", "tip"),
                     flip((0, .4, -1)), steps=5)

def tail_path(i, t):
    """Plume i (0..PLUMES-1) at t in 0..1: an S that dips behind the hips and sweeps up and out."""
    s = i - PLUMES // 2
    reach = 84 - abs(s) * 9
    x = s * (1.5 + 46 * t ** 2) / 1.6 + math.sin(t * math.pi * 2) * (2.5 if s >= 0 else -2.5) * t
    y = 22 - 21 * math.sin(min(1, t * 1.45) * math.pi / 2) + 26 * max(0, t - .45) ** 1.5 * 1.6 \
        + abs(s) * 5 * t - (abs(s) == 1) * 7 * t
    z = 9 + reach * t
    return [x, y, z]

TAIL_BONES = 5

def phoenix_tail(m):
    for i in range(PLUMES):
        s = i - PLUMES // 2
        parent = "body"
        pieces = 3
        for j in range(TAIL_BONES):
            name = f"tail_feather_{i}" + (f"_{j}" if j else "")
            m.bone(name, [round(v, 3) for v in tail_path(i, j / TAIL_BONES)], parent)
            parent = name
            for k in range(pieces):
                n = j * pieces + k
                total = TAIL_BONES * pieces
                a, b = tail_path(i, n / total), tail_path(i, (n + 1) / total)
                t = (n + .5) / total
                d = v_norm(v_add(b, a, -1))
                flat = v_norm([-s * .22, 1, -d[1]])
                width = 3.4 + 4.8 * math.sin(math.pi * min(1, t * .9 + .05)) ** .8
                colour = ("deep", "deep", "mid", "mid", "bright", "light")[min(5, int(t * 6))]
                if t < .22:
                    m.link(name, a, b, width * .8, 2.4, "dark" if n % 2 else "dark2", flat, over=2)
                    m.link(name, v_add(a, (0, -1.6, 0)), v_add(b, (0, -1.6, 0)), width, 1.2, "deep", flat, over=1.5)
                else:
                    m.link(name, a, b, width, 2.2, colour, flat, over=2)
                    m.link(name, v_add(a, (0, .2, 0)), v_add(b, (0, .2, 0)), 1.8, width * .75, colour, flat, over=1.5)
                    core = "light" if t < .65 else "tip"
                    m.link(name, v_add(a, (0, 1.3, 0)), v_add(b, (0, 1.3, 0)), width * .32, .9, core, flat, over=.5)
                side_axis = v_norm(v_cross(flat, d))
                for side in (-1, 1):
                    if (n + (side > 0) + i) % 2:
                        continue
                    start = v_add(a, side_axis, side * width * .36)
                    heading = v_add(v_add(d, side_axis, side * .55), (0, .2, 0))
                    m.tongue(name, start, heading, v_add((0, .55, .5), side_axis, side * .35), 11 + 7 * t,
                             4.8, 1.5, ("mid", "bright", "light", "tip") if t > .45 else ("deep", "mid", "bright", "light"),
                             flat)
            if j == TAIL_BONES - 1:
                end = tail_path(i, 1)
                d = v_norm(v_add(end, tail_path(i, .93), -1))
                for lift, length in ((0, 20), (.55, 13), (-.45, 11)):
                    m.tongue(name, end, v_add(d, (s * .06, lift, 0)), (s * .1, .8 if lift >= 0 else .3, 0), length,
                             7.5 if not lift else 4.6, 1.8, ("bright", "light", "light", "tip", "tip"), (0, 1, 0), steps=5)

def phoenix_animations(name):
    def track(duration, fn, steps=12):
        return {str(round(i * duration / steps, 4)): [round(v, 2) for v in fn(i / steps)] for i in range(steps + 1)}

    def flight(duration, beat, lean, bob, tuck, wave, cycles):
        bones = {}
        wave_of = lambda p, lag: math.sin(math.tau * (p * cycles - lag))
        bones["body"] = {"rotation": track(duration, lambda p: [lean + 2 * wave_of(p, .2), 0, 0]),
                         "position": track(duration, lambda p: [0, -bob * wave_of(p, .05), 0])}
        bones["neck"] = {"rotation": track(duration, lambda p: [-lean * .4 + 3 * wave_of(p, .3), 0, 0])}
        bones["head"] = {"rotation": track(duration, lambda p: [-lean * .5 - 3 * wave_of(p, .4), 0, 0])}
        for side in (-1, 1):
            for bone, amp, lag in (("wing", beat, 0), ("outer_wing", beat * .72, .14), ("wing_tip", beat * .66, .28)):
                bones[f"{bone}_{side}"] = {"rotation": track(duration, lambda p: [
                    0, side * amp * .22 * wave_of(p, lag + .25), -side * amp * wave_of(p, lag)])}
            bones[f"leg_{side}"] = {"rotation": track(duration, lambda p: [tuck + 4 * wave_of(p, .3), 0, 0])}
            bones[f"foot_{side}"] = {"rotation": track(duration, lambda p: [tuck * .5 + 6 * wave_of(p, .45), 0, 0])}
        for i in range(PLUMES):
            s = i - PLUMES // 2
            for j in range(TAIL_BONES):
                bone = f"tail_feather_{i}" + (f"_{j}" if j else "")
                lag = j * .15 + abs(s) * .08
                bones[bone] = {"rotation": track(duration, lambda p: [
                    wave * (.5 + j * .28) * wave_of(p, lag),
                    wave * .7 * math.sin(math.tau * (p * cycles - lag) + s * 1.3), 0])}
        return {"loop": True, "animation_length": duration, "bones": bones}

    idle = flight(3, 17, 0, 1.6, 0, 4.5, 2)
    move = flight(1.6, 34, 10, 2.4, 28, 6, 2)

    # Attack: rear up with wings high, then slam them forward with the talons out
    duration = 1.2
    def key(*frames):
        return {str(t): list(v) for t, v in frames}
    def strike(rest, high, hit):
        return {"rotation": key((0, rest), (.35, high), (.6, hit), (.82, [v * .6 for v in hit]), (1.2, rest))}
    zero = [0, 0, 0]
    bones = {"body": {"rotation": key((0, zero), (.35, [-16, 0, 0]), (.6, [18, 0, 0]), (1.2, zero)),
                      "position": key((0, zero), (.35, [0, 3, 3]), (.6, [0, -2, -6]), (1.2, zero))},
             "neck": strike(zero, [-18, 0, 0], [16, 0, 0]), "head": strike(zero, [-12, 0, 0], [10, 0, 0])}
    for side in (-1, 1):
        bones[f"wing_{side}"] = strike(zero, [0, side * 8, -side * 40], [0, -side * 34, side * 26])
        bones[f"outer_wing_{side}"] = {"rotation": key((0, zero), (.42, [0, 0, -side * 24]), (.68, [0, -side * 22, side * 26]),
                                                       (1.2, zero))}
        bones[f"wing_tip_{side}"] = {"rotation": key((0, zero), (.5, [0, 0, -side * 20]), (.76, [0, -side * 16, side * 30]),
                                                     (1.2, zero))}
        bones[f"leg_{side}"] = strike(zero, [15, 0, 0], [-52, 0, -side * 6])
        bones[f"foot_{side}"] = strike(zero, [10, 0, 0], [-30, 0, 0])
    for i in range(PLUMES):
        s = i - PLUMES // 2
        for j in range(TAIL_BONES):
            bone = f"tail_feather_{i}" + (f"_{j}" if j else "")
            t = j * .05
            bones[bone] = {"rotation": key((0, zero), (round(.38 + t, 2), [9, s * 3, 0]),
                                           (round(.7 + t, 2), [-8, s * 1.5, 0]), (1.2, zero))}
    attack = {"loop": False, "animation_length": duration, "bones": bones}
    return {f"animation.{name}.{k}": v for k, v in (("idle", idle), ("move", move), ("attack", attack))}

leviathan()
kraken("void_jellykraken")
kraken("giant_summoned_jelly", .18)
phoenix()

for name, biome, weight, minimum, maximum in [
    ("demon_leviathan", "crimson_province", 8, 2, 5),
    ("void_jellykraken", "crimson_province", 3, 1, 1),
    ("hell_phoenix", "ancient_temple", 1, 1, 1),
]:
    write_json(DATA / "neoforge/biome_modifier" / ("giants_" + name + ".json"),
               {"type": "neoforge:add_spawns", "biomes": "necromancy:" + biome,
                "spawners": [{"type": "necromancy:" + name, "weight": weight,
                              "minCount": minimum, "maxCount": maximum}]})
    write_json(ASSETS / "models/item" / (name + "_spawn_egg.json"), {"parent": "minecraft:item/template_spawn_egg"})
