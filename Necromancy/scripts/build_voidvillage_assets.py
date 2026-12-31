"""Textures, models, loot, tags and people of the void village.

    python boss_mod/scripts/build_voidvillage_assets.py

Writes only its own files (everything is named vv_*), apart from new tag files, which are merged with what is there.
The villagers are grown from the four void village people: the same body, their own colours and gear.
"""
import colorsys
import json
import random
import struct
import zlib
from pathlib import Path

MOD = Path(__file__).resolve().parents[1]
MAIN = MOD / "src" / "main" / "resources"
ASSETS, DATA = MAIN / "assets" / "necromancy", MAIN / "data"


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=1) + "\n", encoding="utf-8")


def write_png(path, pixels):
    """pixels: rows of (r, g, b, a)."""
    path.parent.mkdir(parents=True, exist_ok=True)
    raw = b"".join(b"\0" + bytes(c for p in row for c in p) for row in pixels)

    def chunk(kind, body):
        return struct.pack(">I", len(body)) + kind + body + struct.pack(">I", zlib.crc32(kind + body))

    head = struct.pack(">IIBBBBB", len(pixels[0]), len(pixels), 8, 6, 0, 0, 0)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", head) + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))


def read_png(path):
    """An 8 bit RGBA png as rows of tuples."""
    data = path.read_bytes()
    width, height, depth, colour = struct.unpack(">IIBB", data[16:26])
    assert depth == 8 and colour == 6, path
    at, packed = 8, b""
    while at < len(data):
        size = struct.unpack(">I", data[at:at + 4])[0]
        if data[at + 4:at + 8] == b"IDAT":
            packed += data[at + 8:at + 8 + size]
        at += size + 12
    raw, stride, rows, last = zlib.decompress(packed), width * 4, [], bytes(width * 4)
    for y in range(height):
        kind = raw[y * (stride + 1)]
        line = bytearray(raw[y * (stride + 1) + 1:(y + 1) * (stride + 1)])
        for i in range(stride):
            left, up, corner = line[i - 4] if i >= 4 else 0, last[i], last[i - 4] if i >= 4 else 0
            if kind == 1:
                line[i] = (line[i] + left) & 255
            elif kind == 2:
                line[i] = (line[i] + up) & 255
            elif kind == 3:
                line[i] = (line[i] + (left + up) // 2) & 255
            elif kind == 4:
                guess = left + up - corner
                best = min((abs(guess - left), 0, left), (abs(guess - up), 1, up), (abs(guess - corner), 2, corner))[2]
                line[i] = (line[i] + best) & 255
        last = line
        rows.append([tuple(line[x:x + 4]) for x in range(0, stride, 4)])
    return rows


# ---------------------------------------------------------------- block textures

def shade(colour, amount, alpha=255):
    return tuple(max(0, min(255, int(c + amount))) for c in colour) + (alpha,)


def image(function, size=16):
    return [[function(x, y) for x in range(size)] for y in range(size)]


def grain(seed):
    rng = random.Random(seed)
    table = [[rng.randint(-9, 9) for _ in range(32)] for _ in range(32)]
    return lambda x, y: table[y % 32][x % 32]


def bricks(seed, base, mortar, rows=4, wide=8, glow=None):
    n, height = grain(seed), 16 // rows
    rng = random.Random(seed + "t")
    tones = {(r, c): rng.randint(-12, 12) for r in range(rows) for c in range(4)}

    def at(x, y):
        row = y // height
        shifted = (x + (wide // 2 if row % 2 else 0)) % 16
        bx, by = shifted % wide, y % height
        if by == height - 1 or bx == wide - 1:
            return shade(mortar, n(x, y) // 2)
        light = 16 if by == 0 or bx == 0 else -12 if by == height - 2 or bx == wide - 2 else 0
        return shade(base, tones[(row, shifted // wide)] + light + n(x, y))

    pixels = image(at)
    if glow:
        for x, y in glow:
            pixels[y][x] = shade((190, 120, 255), n(x, y) * 3)
    return pixels


def cobble(seed, base):
    rng, n = random.Random(seed), grain(seed)
    stones = [(rng.randrange(16), rng.randrange(16), rng.randint(-22, 22)) for _ in range(11)]

    def at(x, y):
        near = sorted((min(abs(x - a), 16 - abs(x - a)) ** 2 + min(abs(y - b), 16 - abs(y - b)) ** 2, t, a, b) for a, b, t in stones)
        if near[1][0] ** .5 - near[0][0] ** .5 < .9:
            return shade(base, -38 + n(x, y))
        _, tone, a, b = near[0]
        return shade(base, tone + n(x, y) + ((a - x) + (b - y)) * 3)

    return image(at)


def planks(seed, base):
    n = grain(seed)
    rng = random.Random(seed + "p")
    joints = [rng.randrange(16) for _ in range(4)]

    def at(x, y):
        board = y // 4
        if y % 4 == 3 or x == joints[board]:
            return shade(base, -34 + n(x, y) // 2)
        streak = 9 if (x // 3 + y * 5 + board) % 7 == 0 else -8 if (x // 4 + y * 3) % 5 == 0 else 0
        return shade(base, streak + (12 if y % 4 == 0 else 0) + n(x, y) // 2 + (board % 2) * 6)

    return image(at)


def tiles(seed, base):
    n = grain(seed)

    def at(x, y):
        row = y // 4
        bx, by = (x + (4 if row % 2 else 0)) % 8, y % 4
        if by == 3 and bx in (0, 7) or bx == 7:
            return shade(base, -48)
        curve = {0: 24, 1: 8, 2: -6, 3: -30}[by]
        return shade(base, curve + n(x, y) + (6 if bx in (2, 3) else 0))

    return image(at)


def crystal(seed, base):
    rng, n = random.Random(seed), grain(seed)
    facets = [(rng.randrange(16), rng.randrange(16), rng.choice((-55, -25, 0, 30, 60))) for _ in range(9)]

    def at(x, y):
        near = sorted((abs(x - a) + abs(y - b), t) for a, b, t in facets)
        edge = 55 if near[1][0] - near[0][0] == 0 else 0
        return shade(base, near[0][1] + edge + n(x, y))

    pixels = image(at)
    for _ in range(5):
        pixels[rng.randrange(16)][rng.randrange(16)] = (255, 255, 255, 255)
    return pixels


def beam(seed, base, end):
    n = grain(seed)
    if end:
        def at(x, y):
            ring = max(abs(x - 7.5), abs(y - 7.5))
            if ring > 6:
                return shade(base, -18 + n(x, y))
            return shade(base, (30 if int(ring) % 2 else 6) + n(x, y))
    else:
        def at(x, y):
            if x in (0, 15):
                return shade(base, -28)
            if x in (7, 8) and (y // 4) % 2 == 0 and y % 4 in (1, 2):
                return shade((120, 220, 255), n(x, y) * 3)
            return shade(base, (14 if x % 4 == 1 else -14 if x % 4 == 3 else 0) + n(x, y // 3))
    return image(at)


def glass(seed):
    n = grain(seed)

    def at(x, y):
        if x in (0, 15) or y in (0, 15):
            return shade((60, 44, 92), n(x, y))
        if x in (7, 8) or y == 7:
            return shade((86, 62, 128), n(x, y))
        if (x + y) in (8, 9, 22):
            return shade((214, 190, 255), n(x, y), 190)
        return shade((150, 104, 220), n(x, y) + (8 - y) * 3, 115)

    return image(at)


def carved(seed):
    pixels = bricks(seed, (52, 40, 70), (26, 20, 36), rows=1, wide=16)
    rune = ["................", "................", "...##########...", "...#........#...", "...#...##...#...", "...#..#..#..#...",
            "...#.#.##.#.#...", "...#.#.##.#.#...", "...#..#..#..#...", "...#...##...#...", "...#...##...#...", "...#..####..#...",
            "...#........#...", "...##########...", "................", "................"]
    for y, row in enumerate(rune):
        for x, mark in enumerate(row):
            if mark == "#":
                pixels[y][x] = shade((176, 110, 240), (8 - y) * 5)
    return pixels


def lantern(flame):
    """The sheet of the vanilla lantern model: body sides at 0..6 x 2..9, caps at 0..6 x 9..15, chain at 11..14."""
    clear = (0, 0, 0, 0)
    pixels = image(lambda x, y: clear)
    iron = (46, 38, 62)

    def box(x1, y1, x2, y2, function):
        for y in range(y1, y2):
            for x in range(x1, x2):
                pixels[y][x] = function(x, y)

    box(1, 0, 5, 2, lambda x, y: shade(iron, 26 - y * 14))
    box(0, 2, 6, 9, lambda x, y: shade(iron, 8) if x in (0, 5) or y in (2, 8) else
        shade(flame, 70 - (abs(x - 2.5) * 30 + abs(y - 5.5) * 22)))
    box(0, 9, 6, 15, lambda x, y: shade(iron, 20 if x in (0, 5) or y in (9, 14) else -4))
    for y in range(16):
        if y % 4 != 3:
            pixels[y][11] = pixels[y][13] = shade(iron, 30)
    return pixels


def door(top):
    base = (84, 52, 112)
    pixels = planks("door" + str(top), base)
    pixels = [list(row) for row in zip(*pixels)]
    for y in range(16):
        for x in range(16):
            if x in (0, 15) or (y == 0 and top) or (y == 15 and not top):
                pixels[y][x] = shade(base, -40)
            elif y in (3, 12):
                pixels[y][x] = shade((52, 44, 66), 14 if x % 4 == 2 else 0)
    if top:
        for y in range(5, 11):
            for x in range(4, 12):
                d = abs(x - 7.5) + abs(y - 7.5)
                if d <= 4:
                    pixels[y][x] = shade((120, 230, 255), 60 - d * 30) if d < 3 else shade(base, -46)
    else:
        for x, y in ((12, 2), (13, 2), (12, 3), (13, 3)):
            pixels[y][x] = shade((232, 190, 90), 20 if (x, y) == (12, 2) else -20)
    return pixels


# ---------------------------------------------------------------- blocks

GLOWS = {"cyan": (60, 210, 232), "pink": (240, 100, 190), "white": (222, 228, 250), "amber": (244, 158, 48)}
TRIMS = {"cyan": (44, 138, 158), "pink": (178, 74, 140), "white": (176, 176, 204), "amber": (184, 112, 40)}
names, pickaxe, axe, stairs_list, slabs_list = {}, [], [], [], []


def tex(name, pixels):
    write_png(ASSETS / "textures" / "block" / f"{name}.png", pixels)


def model(name, parent, textures, render=None):
    data = {"parent": parent, "textures": textures}
    if render:
        data["render_type"] = render
    write(ASSETS / "models" / "block" / f"{name}.json", data)


def state(name, data):
    write(ASSETS / "blockstates" / f"{name}.json", data)


def item(name, parent=None, flat=None):
    data = {"parent": "minecraft:item/generated", "textures": {"layer0": flat}} if flat else {"parent": parent or f"necromancy:block/{name}"}
    write(ASSETS / "models" / "item" / f"{name}.json", data)


def drop(name, extra=None):
    entry = {"type": "minecraft:item", "name": f"necromancy:{name}"}
    pool = {"rolls": 1, "entries": [entry], "conditions": [{"condition": "minecraft:survives_explosion"}]}
    if extra:
        entry["functions"] = extra
    write(DATA / "necromancy" / "loot_table" / "blocks" / f"{name}.json", {"type": "minecraft:block", "pools": [pool]})


def named(name, title, tool="pickaxe"):
    names[f"block.necromancy.{name}"] = title
    (axe if tool == "axe" else pickaxe).append(f"necromancy:{name}")


def cube(name, title, pixels, render=None, tool="pickaxe"):
    tex(name, pixels)
    model(name, "minecraft:block/cube_all", {"all": f"necromancy:block/{name}"}, render)
    state(name, {"variants": {"": {"model": f"necromancy:block/{name}"}}})
    item(name)
    drop(name)
    named(name, title, tool)


def turned(model_name, y, x=0):
    data = {"model": f"necromancy:block/{model_name}"}
    if x:
        data["x"] = x
    if y % 360:
        data["y"] = y % 360
    if x or y % 360:
        data["uvlock"] = True
    return data


def stairs(name, full, title, tool):
    textures = {k: f"necromancy:block/{full}" for k in ("bottom", "top", "side")}
    for suffix, parent in (("", "stairs"), ("_inner", "inner_stairs"), ("_outer", "outer_stairs")):
        model(name + suffix, f"minecraft:block/{parent}", textures)
    variants = {}
    for facing, angle in {"east": 0, "south": 90, "west": 180, "north": 270}.items():
        for half in ("bottom", "top"):
            for shape in ("straight", "inner_left", "inner_right", "outer_left", "outer_right"):
                piece = name + ("" if shape == "straight" else "_" + shape.split("_")[0])
                offset = 0
                if half == "bottom" and shape.endswith("left"):
                    offset = -90
                if half == "top" and shape.endswith("right"):
                    offset = 90
                variants[f"facing={facing},half={half},shape={shape}"] = turned(piece, angle + offset, 180 if half == "top" else 0)
    state(name, {"variants": variants})
    item(name)
    drop(name)
    named(name, title, tool)
    stairs_list.append(f"necromancy:{name}")


def slab(name, full, title, tool):
    textures = {k: f"necromancy:block/{full}" for k in ("bottom", "top", "side")}
    model(name, "minecraft:block/slab", textures)
    model(name + "_top", "minecraft:block/slab_top", textures)
    state(name, {"variants": {"type=bottom": {"model": f"necromancy:block/{name}"}, "type=top": {"model": f"necromancy:block/{name}_top"},
                              "type=double": {"model": f"necromancy:block/{full}"}}})
    item(name)
    drop(name, [{"function": "minecraft:set_count", "count": 2, "add": False, "conditions": [
        {"condition": "minecraft:block_state_property", "block": f"necromancy:{name}", "properties": {"type": "double"}}]}])
    named(name, title, tool)
    slabs_list.append(f"necromancy:{name}")


def family(name, title, pixels, tool="pickaxe"):
    cube(name, title, pixels, tool=tool)
    base = name[:-1] if name.endswith("s") else name
    single = title[:-1] if title.endswith("s") else title
    stairs(base + "_stairs", name, single + " Stairs", tool)
    slab(base + "_slab", name, single + " Slab", tool)


def post_block(name, full, title, kind, tool):
    """A fence or a wall made of the texture of a full block."""
    where = f"necromancy:block/{full}"
    sides = (("north", 0), ("east", 90), ("south", 180), ("west", 270))
    if kind == "fence":
        model(name + "_post", "minecraft:block/fence_post", {"texture": where})
        model(name + "_side", "minecraft:block/fence_side", {"texture": where})
        model(name + "_inventory", "minecraft:block/fence_inventory", {"texture": where})
        parts = [{"apply": {"model": f"necromancy:block/{name}_post"}}]
        parts += [{"when": {s: "true"}, "apply": turned(name + "_side", y)} for s, y in sides]
    else:
        model(name + "_post", "minecraft:block/template_wall_post", {"wall": where})
        model(name + "_side", "minecraft:block/template_wall_side", {"wall": where})
        model(name + "_side_tall", "minecraft:block/template_wall_side_tall", {"wall": where})
        model(name + "_inventory", "minecraft:block/wall_inventory", {"wall": where})
        parts = [{"when": {"up": "true"}, "apply": {"model": f"necromancy:block/{name}_post"}}]
        for s, y in sides:
            parts.append({"when": {s: "low"}, "apply": turned(name + "_side", y)})
            parts.append({"when": {s: "tall"}, "apply": turned(name + "_side_tall", y)})
    state(name, {"multipart": parts})
    item(name, f"necromancy:block/{name}_inventory")
    drop(name)
    named(name, title, tool)


def doors():
    for half, part in ((False, "bottom"), (True, "top")):
        tex(f"vv_door_{part}", door(half))
    textures = {"bottom": "necromancy:block/vv_door_bottom", "top": "necromancy:block/vv_door_top"}
    for part in ("bottom", "top"):
        for hinge in ("left", "right"):
            for opened in ("", "_open"):
                model(f"vv_door_{part}_{hinge}{opened}", f"minecraft:block/door_{part}_{hinge}{opened}", textures, "minecraft:cutout")
    variants = {}
    for facing, angle in {"east": 0, "south": 90, "west": 180, "north": 270}.items():
        for half, part in (("lower", "bottom"), ("upper", "top")):
            for hinge in ("left", "right"):
                for opened in (False, True):
                    y = (angle + ((90 if hinge == "left" else 270) if opened else 0)) % 360
                    data = {"model": f"necromancy:block/vv_door_{part}_{hinge}{'_open' if opened else ''}"}
                    if y:
                        data["y"] = y
                    variants[f"facing={facing},half={half},hinge={hinge},open={str(opened).lower()}"] = data
    state("vv_door", {"variants": variants})
    icon = [[(0, 0, 0, 0)] * 16 for _ in range(16)]
    top, bottom = door(True), door(False)
    for y in range(16):
        for x in range(4, 12):
            icon[y][x] = (top if y < 8 else bottom)[(y % 8) * 2][(x - 4) * 2]
    write_png(ASSETS / "textures" / "item" / "vv_door.png", icon)
    item("vv_door", flat="necromancy:item/vv_door")
    write(DATA / "necromancy" / "loot_table" / "blocks" / "vv_door.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [
        {"type": "minecraft:item", "name": "necromancy:vv_door"}], "conditions": [{"condition": "minecraft:block_state_property",
        "block": "necromancy:vv_door", "properties": {"half": "lower"}}]}]})
    named("vv_door", "Void Door", "axe")


def panes():
    edge = image(lambda x, y: shade((66, 48, 100), grain("edge")(x, y)))
    tex("vv_glass_pane_top", edge)
    pane, top = "necromancy:block/vv_glass", "necromancy:block/vv_glass_pane_top"
    for suffix, textures in (("post", {"pane": pane, "edge": top}), ("side", {"pane": pane, "edge": top}),
                             ("side_alt", {"pane": pane, "edge": top}), ("noside", {"pane": pane}), ("noside_alt", {"pane": pane})):
        model(f"vv_glass_pane_{suffix}", f"minecraft:block/template_glass_pane_{suffix}", textures, "minecraft:translucent")
    at = lambda suffix, y=0: {"model": f"necromancy:block/vv_glass_pane_{suffix}", **({"y": y} if y else {})}
    parts = [{"apply": at("post")}]
    for side, on, y in (("north", "side", 0), ("east", "side", 90), ("south", "side_alt", 0), ("west", "side_alt", 90)):
        parts.append({"when": {side: "true"}, "apply": at(on, y)})
    for side, off, y in (("north", "noside", 0), ("east", "noside_alt", 0), ("south", "noside_alt", 90), ("west", "noside", 270)):
        parts.append({"when": {side: "false"}, "apply": at(off, y)})
    state("vv_glass_pane", {"multipart": parts})
    item("vv_glass_pane", flat=pane)
    drop("vv_glass_pane")
    named("vv_glass_pane", "Void Glass Pane")


def blocks():
    family("vv_stone_bricks", "Void Stone Bricks", bricks("stone", (92, 76, 118), (42, 34, 58)))
    family("vv_dark_bricks", "Dark Void Bricks", bricks("dark", (48, 38, 66), (20, 16, 30), glow=[(3, 5), (12, 13)]))
    family("vv_cobblestone", "Void Cobblestone", cobble("cobble", (82, 72, 102)))
    family("vv_planks", "Void Planks", planks("planks", (108, 70, 134)), "axe")
    family("vv_roof_tiles", "Void Roof Tiles", tiles("roof", (110, 52, 156)))
    for colour, rgb in TRIMS.items():
        family(f"vv_trim_{colour}", f"{colour.title()} Roof Trim", tiles("trim" + colour, rgb))
    cube("vv_cracked_bricks", "Cracked Void Bricks", cracked())
    cube("vv_carved_bricks", "Carved Void Bricks", carved("carved"))
    tex("vv_beam", beam("beam", (62, 44, 82), False))
    tex("vv_beam_top", beam("beam", (78, 54, 100), True))
    model("vv_beam", "minecraft:block/cube_column", {"side": "necromancy:block/vv_beam", "end": "necromancy:block/vv_beam_top"})
    model("vv_beam_horizontal", "minecraft:block/cube_column_horizontal",
          {"side": "necromancy:block/vv_beam", "end": "necromancy:block/vv_beam_top"})
    state("vv_beam", {"variants": {"axis=y": {"model": "necromancy:block/vv_beam"},
                                   "axis=z": {"model": "necromancy:block/vv_beam_horizontal", "x": 90},
                                   "axis=x": {"model": "necromancy:block/vv_beam_horizontal", "x": 90, "y": 90}}})
    item("vv_beam")
    drop("vv_beam")
    named("vv_beam", "Void Beam", "axe")
    post_block("vv_stone_wall", "vv_stone_bricks", "Void Stone Wall", "wall", "pickaxe")
    post_block("vv_fence", "vv_planks", "Void Fence", "fence", "axe")
    doors()
    cube("vv_glass", "Void Glass", glass("glass"), "minecraft:translucent")
    panes()
    for colour, rgb in GLOWS.items():
        cube(f"vv_crystal_{colour}", f"{colour.title()} Void Crystal", crystal("crystal" + colour, rgb))
    for colour, rgb in {"warm": (250, 176, 70), **{k: v for k, v in GLOWS.items() if k != "amber"}, "purple": (168, 90, 240)}.items():
        name = f"vv_lantern_{colour}"
        tex(name, lantern(rgb))
        model(name, "minecraft:block/template_lantern", {"lantern": f"necromancy:block/{name}"}, "minecraft:cutout")
        model(name + "_hanging", "minecraft:block/template_hanging_lantern", {"lantern": f"necromancy:block/{name}"}, "minecraft:cutout")
        state(name, {"variants": {"hanging=false": {"model": f"necromancy:block/{name}"},
                                  "hanging=true": {"model": f"necromancy:block/{name}_hanging"}}})
        icon = [[(0, 0, 0, 0)] * 16 for _ in range(16)]
        sheet = lantern(rgb)
        for y in range(7):
            for x in range(6):
                for dy in range(2):
                    for dx in range(2):
                        icon[2 + y * 2 + dy][2 + x * 2 + dx] = sheet[2 + y][x]
        write_png(ASSETS / "textures" / "item" / f"{name}.png", icon)
        item(name, flat=f"necromancy:item/{name}")
        drop(name)
        named(name, ("Warm" if colour == "warm" else colour.title()) + " Void Lantern")


def cracked():
    pixels = bricks("stone", (92, 76, 118), (42, 34, 58))
    rng = random.Random("crack")
    for start in ((3, 0), (12, 6), (5, 9)):
        x, y = start
        for _ in range(8):
            pixels[y % 16][x % 16] = (30, 22, 44, 255)
            x += rng.choice((-1, 0, 1))
            y += 1
    return pixels


def tags():
    def append(path, values):
        kept = json.loads(path.read_text(encoding="utf-8"))["values"] if path.exists() else []
        write(path, {"replace": False, "values": kept + [v for v in values if v not in kept]})

    tag = DATA / "minecraft" / "tags" / "block"
    # Flowers, petals and saplings need ground they count as soil
    append(tag / "dirt.json", ["necromancy:void_turf"])
    append(tag / "walls.json", ["necromancy:vv_stone_wall"])
    append(tag / "fences.json", ["necromancy:vv_fence"])
    append(tag / "wooden_fences.json", ["necromancy:vv_fence"])
    append(tag / "stairs.json", stairs_list)
    append(tag / "slabs.json", slabs_list)
    append(tag / "wooden_doors.json", ["necromancy:vv_door"])


# ---------------------------------------------------------------- chests

def loot(name, rolls, entries, rare=None):
    def entry(item_id, low, high, weight=1, functions=()):
        data = {"type": "minecraft:item", "name": item_id, "weight": weight}
        steps = list(functions)
        if high > 1:
            steps.insert(0, {"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": low, "max": high}})
        if steps:
            data["functions"] = steps
        return data

    pools = [{"rolls": {"type": "minecraft:uniform", "min": rolls[0], "max": rolls[1]}, "entries": [entry(*e) for e in entries]}]
    if rare:
        chance, choices = rare
        pools.append({"rolls": 1, "conditions": [{"condition": "minecraft:random_chance", "chance": chance}],
                      "entries": [entry(*e) for e in choices]})
    write(DATA / "necromancy" / "loot_table" / "chests" / f"{name}.json", {"type": "minecraft:chest", "pools": pools})


def note(title, *pages):
    return ("minecraft:written_book", 1, 1, 3, [{"function": "minecraft:set_components", "components": {
        "minecraft:written_book_content": {"title": {"raw": title}, "author": "A villager",
                                           "pages": [{"raw": json.dumps(p)} for p in pages]}}}])


def chests():
    enchant = lambda low, high: [{"function": "minecraft:enchant_with_levels", "levels": {"type": "minecraft:uniform", "min": low, "max": high},
                                  "options": "#minecraft:on_random_loot"}]
    loot("vv_house", (3, 5), [("minecraft:bread", 1, 4, 8), ("necromancy:vv_planks", 2, 8, 5), ("minecraft:torch", 2, 8, 5),
                              ("minecraft:apple", 1, 3, 4), ("minecraft:stone_axe", 1, 1, 2), ("minecraft:stone_pickaxe", 1, 1, 2),
                              ("necromancy:void_bloom", 1, 3, 3)])
    loot("vv_farm", (2, 4), [("minecraft:wheat_seeds", 2, 8, 6), ("minecraft:carrot", 1, 5, 5), ("minecraft:potato", 1, 5, 5),
                             ("minecraft:beetroot_seeds", 1, 6, 4), ("minecraft:bone_meal", 2, 6, 3)])
    loot("vv_market", (3, 6), [("minecraft:wheat_seeds", 2, 8, 5), ("minecraft:carrot", 2, 6, 4), ("necromancy:vv_lantern_warm", 1, 3, 4),
                               ("necromancy:void_crystal", 1, 2, 2), ("necromancy:vv_crystal_cyan", 1, 3, 3), ("minecraft:emerald", 1, 3, 3),
                               ("minecraft:paper", 2, 6, 3)])
    loot("vv_blacksmith", (3, 5), [("minecraft:iron_ingot", 1, 4, 8), ("minecraft:iron_nugget", 3, 9, 5), ("minecraft:coal", 2, 7, 6),
                                   ("minecraft:iron_pickaxe", 1, 1, 2), ("minecraft:iron_boots", 1, 1, 2), ("minecraft:flint", 1, 4, 3)],
         (.15, [("minecraft:diamond", 1, 2, 2), ("necromancy:void_crystal", 1, 2, 3), ("minecraft:anvil", 1, 1, 1)]))
    loot("vv_library", (3, 5), [("minecraft:paper", 2, 8, 8), ("minecraft:book", 1, 3, 6), ("minecraft:map", 1, 2, 4),
                                ("minecraft:feather", 1, 3, 2),
                                note("Of Four Lights", "Cyan for the dawn we never see, pink for the homes, white for the shrines, "
                                     "amber for the road.", "Plant all four and the dark keeps its distance.")],
         (.25, [("minecraft:book", 1, 1, 1, enchant(5, 14))]))
    loot("vv_windmill", (3, 5), [("minecraft:wheat", 3, 10, 8), ("minecraft:bread", 1, 5, 6), ("minecraft:hay_block", 1, 3, 3),
                                 ("minecraft:wheat_seeds", 2, 8, 4), ("minecraft:bone_meal", 2, 6, 3), ("minecraft:sugar", 2, 5, 2)])
    loot("vv_storage", (4, 7), [("necromancy:vv_planks", 4, 16, 6), ("necromancy:vv_stone_bricks", 4, 16, 6), ("minecraft:coal", 1, 6, 4),
                                ("minecraft:string", 1, 5, 3), ("minecraft:torch", 3, 10, 4), ("minecraft:bread", 1, 4, 4),
                                ("minecraft:leather", 1, 3, 2)])
    loot("vv_basement", (2, 4), [("minecraft:emerald", 2, 6, 6), ("minecraft:gold_ingot", 1, 4, 4), ("necromancy:void_crystal", 1, 3, 3),
                                 ("minecraft:ender_pearl", 1, 2, 3),
                                 note("Village Records", "We raised the hall the year the islands drifted together.",
                                      "What we could not carry, we laid under the floor.")],
         (.12, [("minecraft:diamond", 1, 3, 2), ("minecraft:golden_apple", 1, 1, 1)]))
    loot("vv_shrine", (1, 3), [("minecraft:amethyst_shard", 2, 6, 5), ("necromancy:void_bloom", 1, 4, 4),
                               ("minecraft:experience_bottle", 1, 4, 3), ("minecraft:candle", 1, 3, 3)],
         (.07, [("minecraft:totem_of_undying", 1, 1, 1), ("minecraft:echo_shard", 1, 2, 2), ("minecraft:heart_of_the_sea", 1, 1, 1)]))


# ---------------------------------------------------------------- people

ENT = ("geo", "animations", "textures")


def recolour(pixel, turn, saturation, light):
    r, g, b, a = pixel
    if not a:
        return pixel
    h, l, s = colorsys.rgb_to_hls(r / 255, g / 255, b / 255)
    # Faces and hands keep their own colour
    if .03 < h < .12 and .25 < s < .75 and l > .35:
        return pixel
    r, g, b = colorsys.hls_to_rgb((h + turn) % 1, max(0, min(1, l * light)), max(0, min(1, s * saturation)))
    return int(r * 255), int(g * 255), int(b * 255), a


class Sheet:
    """Adds boxes to a model, painting each on fresh rows under its texture."""

    def __init__(self, pixels, glow, width):
        self.pixels, self.glow, self.width = pixels, glow, width
        self.x, self.y, self.row = 0, len(pixels), 0

    def cube(self, origin, size, colour, style="cloth", glowing=False):
        w, h, d = size
        across, down = 2 * (w + d), d + h
        if self.x + across > self.width:
            self.x, self.y, self.row = 0, self.y + self.row, 0
        while len(self.pixels) < self.y + down:
            self.pixels.append([(0, 0, 0, 0)] * self.width)
            self.glow.append([(0, 0, 0, 0)] * self.width)
        n = grain(f"{origin}{size}{colour}")
        faces = [(d, 0, w, d, 18), (d + w, 0, w, d, -30), (0, d, d, h, -12), (d, d, w, h, 4), (d + w, d, d, h, -12),
                 (2 * d + w, d, w, h, -20)]
        for fx, fy, fw, fh, tone in faces:
            for j in range(fh):
                for i in range(fw):
                    t = tone + n(i + fx, j + fy)
                    if i in (0, fw - 1) or j in (0, fh - 1):
                        t -= 22
                    if style == "straw" and (i + j * 2) % 3 == 0:
                        t += 24
                    if style == "metal" and (i - j) % 7 == 1:
                        t += 48
                    if style == "metal" and j == fh // 2 and i % 2 == 0:
                        t += 30
                    if style == "cloth" and j == fh - 2:
                        t += 34
                    if style == "crystal":
                        t += 40 if (i + j) % 3 == 0 else 0
                    p = shade(colour, t)
                    self.pixels[self.y + fy + j][self.x + fx + i] = p
                    if glowing:
                        self.glow[self.y + fy + j][self.x + fx + i] = p
        made = {"origin": list(origin), "size": list(size), "uv": [self.x, self.y]}
        self.x += across
        self.row = max(self.row, down)
        return made

    def height(self):
        height = 16
        while height < len(self.pixels):
            height += 16
        for sheet in (self.pixels, self.glow):
            while len(sheet) < height:
                sheet.append([(0, 0, 0, 0)] * self.width)
        return height


STRAW, IRON, STEEL, LEATHER = (206, 172, 84), (70, 68, 86), (150, 156, 184), (116, 76, 48)


def gear(kind, add):
    if kind == "vv_farmer":
        add("head", (-6, 30.5, -6), (12, 1, 12), STRAW, "straw")
        add("head", (-4, 31.5, -4), (8, 3, 8), STRAW, "straw")
        add("body", (-4, 14, -3.5), (8, 8, 1), (84, 110, 58))
        add("item_right", (-6.25, 4, -0.5), (1, 12, 1), LEATHER, "straw")
        add("item_right", (-6.25, 15, -4.5), (1, 1, 4), STEEL, "metal")
    elif kind == "vv_blacksmith":
        add("body", (-4, 12, -3.6), (8, 10, 1), LEATHER)
        add("body", (-4.5, 13, -3), (9, 2, 6), IRON, "metal")
        add("head", (-4.5, 29, -4.5), (9, 2, 9), (130, 60, 40))
        add("item_right", (-6.25, 6, -0.5), (1, 8, 1), LEATHER, "straw")
        add("item_right", (-7.25, 4, -2), (3, 3, 4), IRON, "metal")
    elif kind == "vv_merchant":
        add("body", (-4, 14, 2.5), (8, 9, 4), LEATHER)
        add("body", (-3, 23, 3), (6, 2, 3), (170, 60, 150))
        add("body", (-2, 17, 6.5), (4, 4, 1), (232, 190, 80), "metal")
        add("head", (-4.5, 30, -4.5), (9, 4, 9), (150, 50, 160))
        add("head", (-1, 31, -5.2), (2, 2, 1), (90, 230, 255), "crystal", True)
        add("body", (2, 12, -3.8), (3, 3, 1), (232, 190, 80), "metal")
    elif kind == "vv_librarian":
        add("head", (-4.5, 27, -4.7), (9, 1, 1), (232, 190, 80), "metal")
        add("head", (-4.5, 31, -4.5), (9, 2, 9), (70, 30, 60))
        add("item_left", (3.5, 9, -3), (5, 6, 2), (110, 34, 48))
        add("item_left", (4, 9.5, -3.4), (4, 5, 1), (228, 216, 180), "straw")
        add("body", (-1.5, 14, -3.4), (3, 9, 1), (232, 190, 80))
    elif kind == "vv_miller":
        add("head", (-4.5, 30.5, -4.5), (9, 3, 9), (222, 214, 196))
        add("head", (-3.5, 30.5, -6.5), (7, 1, 2), (222, 214, 196))
        add("body", (-4, 13, 2.5), (8, 8, 4), (182, 156, 112), "straw")
        add("body", (-2, 21, 3), (4, 2, 3), (182, 156, 112), "straw")
        add("body", (-4, 13, -3.4), (8, 7, 1), (232, 228, 216))
    elif kind == "vv_villager":
        add("body", (-4.5, 21.5, -3.3), (9, 3, 6), (96, 120, 190))
        add("body", (1, 16, -3.8), (3, 6, 1), (96, 120, 190))
        add("head", (-4.5, 30.5, -4.5), (9, 2, 9), (54, 44, 96))
    elif kind == "vv_guard":
        add("head", (-4.5, 29, -4.5), (9, 4, 9), STEEL, "metal")
        add("head", (-4.5, 24, -3.5), (1, 5, 8), STEEL, "metal")
        add("head", (3.5, 24, -3.5), (1, 5, 8), STEEL, "metal")
        add("head", (-1, 33, -4), (2, 3, 8), (90, 230, 255), "crystal", True)
        add("body", (-4.5, 16, -3.2), (9, 8, 1), STEEL, "metal")
        add("body", (-1.5, 18, -3.9), (3, 3, 1), (90, 230, 255), "crystal", True)
        add("arm_right", (-8.5, 21, -3), (5, 3, 6), STEEL, "metal")
        add("arm_left", (3.5, 21, -3), (5, 3, 6), STEEL, "metal")
        add("item_right", (-6.25, 9, -1), (1, 3, 2), LEATHER, "straw")
        add("item_right", (-7.25, 12, -1.5), (3, 1, 3), IRON, "metal")
        add("item_right", (-6.25, 13, -1), (1, 12, 2), (150, 220, 250), "metal", True)
        add("forearm_left", (8, 9, -4), (1, 11, 8), (58, 62, 100), "metal")
        add("forearm_left", (9, 12, -1.5), (1, 4, 3), (90, 230, 255), "crystal", True)


FOLK = {  # body, hue turn, saturation, light
    "vv_farmer": ("void_gardener", -.17, 1.0, 1.1), "vv_blacksmith": ("void_quarrier", .08, .6, .85),
    "vv_merchant": ("void_alchemist", .10, 1.15, 1.05), "vv_librarian": ("void_navigator", .33, .9, .95),
    "vv_miller": ("void_quarrier", -.02, .45, 1.45), "vv_villager": ("void_alchemist", -.22, .85, 1.1),
    "vv_guard": ("void_navigator", -.06, .7, .8)}


def people():
    for kind, (body, turn, saturation, light) in FOLK.items():
        entity = ASSETS / "textures" / "entity"
        geo = json.loads((ASSETS / "geo" / "entity" / f"{body}.geo.json").read_text(encoding="utf-8"))
        part = geo["minecraft:geometry"][0]
        pixels = [[recolour(p, turn, saturation, light) for p in row] for row in read_png(entity / f"{body}.png")]
        glow = [[recolour(p, turn, 1, 1) for p in row] for row in read_png(entity / f"{body}_glowmask.png")]
        sheet = Sheet(pixels, glow, part["description"]["texture_width"])
        bones = {b["name"]: b for b in part["bones"]}
        gear(kind, lambda bone, *cube: bones[bone].setdefault("cubes", []).append(sheet.cube(*cube)))
        part["description"]["identifier"] = f"geometry.{kind}"
        part["description"]["texture_height"] = sheet.height()
        part["description"]["visible_bounds_height"] = 3.5
        write(ASSETS / "geo" / "entity" / f"{kind}.geo.json", geo)
        write_png(entity / f"{kind}.png", sheet.pixels)
        write_png(entity / f"{kind}_glowmask.png", sheet.glow)
        moves = (ASSETS / "animations" / "entity" / f"{body}.animation.json").read_text(encoding="utf-8")
        write(ASSETS / "animations" / "entity" / f"{kind}.animation.json", json.loads(moves.replace(f"animation.{body}.", f"animation.{kind}.")))


def golem():
    sheet = Sheet([], [], 128)
    stone, dark, gem, moss = (96, 82, 126), (54, 44, 76), (190, 110, 255), (60, 190, 200)
    bones = [{"name": "root", "pivot": [0, 0, 0]}]

    def bone(name, parent, pivot, *cubes):
        bones.append({"name": name, "parent": parent, "pivot": list(pivot), "cubes": [sheet.cube(*c) for c in cubes]})

    bone("body", "root", (0, 16, 0), ((-9, 22, -6), (18, 13, 12), stone, "metal"), ((-6, 15, -4), (12, 7, 8), dark, "metal"),
         ((-3, 25, -7), (6, 6, 1), gem, "crystal", True), ((-10, 33, -5), (4, 6, 4), gem, "crystal", True),
         ((6, 33, -3), (4, 8, 4), gem, "crystal", True), ((-2, 30, 6), (4, 7, 3), moss, "crystal", True),
         ((-9.5, 34, -6.5), (19, 2, 13), dark, "cloth"))
    bone("head", "body", (0, 35, -3), ((-5, 35, -8), (10, 9, 9), stone, "metal"), ((-4, 39, -8.5), (3, 2, 1), moss, "crystal", True),
         ((1, 39, -8.5), (3, 2, 1), moss, "crystal", True), ((-5.5, 42, -8.5), (11, 2, 10), dark, "metal"),
         ((-1, 44, -5), (2, 4, 2), gem, "crystal", True))
    for side, s in (("right", -1), ("left", 1)):
        x = -15 if s < 0 else 9
        bone(f"arm_{side}", "body", (s * 11, 32, 0), ((x, 26, -4), (6, 9, 8), stone, "metal"),
             ((x + (0 if s < 0 else 1), 16, -3), (5, 10, 6), dark, "metal"), ((x - (1 if s < 0 else -1), 6, -4), (7, 10, 8), stone, "metal"),
             ((x + 1, 34, -2), (3, 5, 3), gem, "crystal", True))
        bone(f"leg_{side}", "root", (s * 5, 15, 0), ((-9 if s < 0 else 2, 4, -3.5), (7, 11, 7), dark, "metal"),
             ((-9.5 if s < 0 else 1.5, 0, -5), (8, 4, 9), stone, "metal"))
    height = sheet.height()
    write(ASSETS / "geo" / "entity" / "vv_golem.geo.json", {"format_version": "1.12.0", "minecraft:geometry": [{"description": {
        "identifier": "geometry.vv_golem", "texture_width": 128, "texture_height": height, "visible_bounds_width": 4,
        "visible_bounds_height": 4, "visible_bounds_offset": [0, 1.5, 0]}, "bones": bones}]})
    write_png(ASSETS / "textures" / "entity" / "vv_golem.png", sheet.pixels)
    write_png(ASSETS / "textures" / "entity" / "vv_golem_glowmask.png", sheet.glow)

    def keys(*frames):
        return {str(t): {"vector": list(v), "easing": "easeInOutSine"} for t, v in frames}

    def swing(a, length):
        return {"rotation": keys((0.0, (a, 0, 0)), (length / 2, (-a, 0, 0)), (length, (a, 0, 0)))}

    write(ASSETS / "animations" / "entity" / "vv_golem.animation.json", {"format_version": "1.8.0", "animations": {
        "animation.vv_golem.idle": {"loop": True, "animation_length": 4, "bones": {
            "body": {"position": keys((0.0, (0, 0, 0)), (2.0, (0, -.6, 0)), (4.0, (0, 0, 0)))},
            "head": {"rotation": keys((0.0, (0, -8, 0)), (2.0, (0, 8, 0)), (4.0, (0, -8, 0)))}}},
        "animation.vv_golem.walk": {"loop": True, "animation_length": 1.6, "bones": {
            "leg_right": swing(-24, 1.6), "leg_left": swing(24, 1.6), "arm_right": swing(16, 1.6), "arm_left": swing(-16, 1.6),
            "body": {"rotation": keys((0.0, (4, 3, 0)), (.8, (4, -3, 0)), (1.6, (4, 3, 0)))}}},
        "animation.vv_golem.attack": {"animation_length": 1, "bones": {
            "arm_right": {"rotation": keys((0.0, (0, 0, 0)), (.3, (-130, 0, 10)), (.55, (-20, 0, 0)), (1.0, (0, 0, 0)))},
            "arm_left": {"rotation": keys((0.0, (0, 0, 0)), (.3, (-130, 0, -10)), (.55, (-20, 0, 0)), (1.0, (0, 0, 0)))},
            "body": {"rotation": keys((0.0, (0, 0, 0)), (.3, (-12, 0, 0)), (.55, (18, 0, 0)), (1.0, (0, 0, 0)))}}}}})


TITLES = {"vv_farmer": "Void Farmer", "vv_blacksmith": "Void Blacksmith", "vv_merchant": "Void Merchant",
          "vv_librarian": "Void Librarian", "vv_miller": "Void Miller", "vv_villager": "Void Villager", "vv_guard": "Void Guard",
          "vv_golem": "Void Golem"}
LINES = {
    "vv_farmer": ["The crystal lamps do the work of a sun here.", "Carrots like the dark more than you would think.",
                  "Mind the edges on your way past the fields.", "Bread for emeralds. A fair trade out here."],
    "vv_blacksmith": ["Iron is scarce between the islands. I waste none.", "Keep your blade sharp; the rifts are not empty.",
                      "My forge has not gone cold in a year.", "Bring me coal and we will both be glad."],
    "vv_merchant": ["Crystals, lanterns, timber. Look as long as you like.", "Void crystal fetches a good price with me.",
                    "The caravans stopped. The trade did not.", "A lantern is cheap. Being lost in the dark is not."],
    "vv_librarian": ["Every island drifts. I write down where.", "Four trees, four colours, one old promise.",
                     "The shrines are older than our records.", "Read by the purple lamps; they are kind to the eyes."],
    "vv_miller": ["The void has its own wind, if you know where to set the sails.", "Flour in my hair, as always.",
                  "Grain keeps well in the cold.", "Hear the sails? That is tomorrow's bread."],
    "vv_villager": ["Stay a while. The guards keep watch.", "The great crystal hums when danger is near.",
                    "Follow the lamps and you will not fall.", "We sleep when the clock says so. The sky never changes."]}


def lang():
    entries = dict(names)
    for kind, title in TITLES.items():
        entries[f"entity.necromancy.{kind}"] = title
        entries[f"item.necromancy.{kind}_spawn_egg"] = f"{title} Spawn Egg"
    for kind, lines in LINES.items():
        for i, line in enumerate(lines):
            entries[f"dialogue.necromancy.{kind}.{i}"] = f"{TITLES[kind]}: {line}"
    for i, line in enumerate(("Village Notice", "Lamps lit always", "Mind the edges", "Guests welcome")):
        entries[f"sign.necromancy.vv_notice.{i}"] = line
    return entries


def merge_note():
    def listed(values):
        return ", ".join(f'"{v}"' for v in values)

    lang_lines = json.dumps(lang(), indent=2)[1:-1].strip("\n")
    text = f"""# Void village: changes to existing files

## src/main/java/com/abdur/necromancy/NecromancyMod.java
In the constructor, after `com.abdur.necromancy.registry.ModVoid.register(modEventBus);`:

    com.abdur.necromancy.voidvillage.VoidVillage.register(modEventBus);

Nothing else is needed: the creative tab, renderers, attributes and world placement hook themselves up.
No biome, dimension or worldgen JSON changes (villages are placed by code in necromancy:void_realm).

## src/main/resources/data/minecraft/tags/block/mineable/pickaxe.json (add to "values")
{listed(pickaxe)}

## src/main/resources/data/minecraft/tags/block/mineable/axe.json (add to "values")
{listed(axe)}

## Tag files written by scripts/build_voidvillage_assets.py
data/minecraft/tags/block/dirt, walls, fences, wooden_fences, stairs, slabs, wooden_doors. The script appends to what is
there; if another change creates one of these files afterwards, run the script again.

## Trees
The village's trees are drawn by one method, `Landscape.tree(Canvas, BlockPos, Theme.Glow, Random)` in
voidvillage/Landscape.java. Replace its body to use the four grove trees (CYAN, PINK, WHITE, AMBER). `base` is the
first block above the ground; it must keep within two blocks of the trunk, and write through `canvas.set`.

## src/main/resources/assets/necromancy/lang/en_us.json (add)
```json
{lang_lines}
```
"""
    (MOD / "merge").mkdir(exist_ok=True)
    (MOD / "merge" / "voidvillage.md").write_text(text, encoding="utf-8")


if __name__ == "__main__":
    blocks()
    tags()
    chests()
    people()
    golem()
    for kind in TITLES:
        write(ASSETS / "models" / "item" / f"{kind}_spawn_egg.json", {"parent": "minecraft:item/template_spawn_egg"})
    merge_note()
    print("done", len(pickaxe), len(axe))
