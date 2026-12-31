"""Copies the Frost Queen's three level models from ../output into the mod's assets. Safe to run again at any time.

    python boss_mod/scripts/import_boss_models.py
"""
import shutil
import struct
import time
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "boss_mod" / "src" / "main" / "resources" / "assets" / "necromancy"
BOSSES = {
    "frost_queen": "frostqueen",
}
TIERS = ["basic", "medium", "hard"]
# Each level has a colour of its own so a player can tell them apart at once. Level 1 keeps the painted blue; the others
# are repainted by brightness: (brightness 0..1, colour) stops, dark cloth first, highlights last.
PALETTES = {
    "medium": [(0.0, (62, 6, 34)), (0.08, (112, 14, 66)), (0.3, (200, 42, 122)), (0.55, (255, 98, 176)),
               (0.8, (255, 180, 218)), (1.0, (255, 242, 248))],  # pink
    "hard": [(0.0, (14, 0, 30)), (0.08, (32, 2, 66)), (0.3, (72, 10, 132)), (0.55, (116, 32, 198)),
             (0.8, (164, 100, 236)), (1.0, (222, 200, 255))],  # deep purple
}


def recolour(path, stops):
    """Repaints an 8-bit RGBA PNG in place through the colour stops; transparency is untouched."""
    data = path.read_bytes()
    at, packed, header = 8, b"", None
    while at < len(data):
        size, kind = struct.unpack(">I4s", data[at:at + 8])
        if kind == b"IHDR":
            header = struct.unpack(">IIBBBBB", data[at + 8:at + 8 + size])
        elif kind == b"IDAT":
            packed += data[at + 8:at + 8 + size]
        at += size + 12
    width, height = header[:2]
    if header[2:4] != (8, 6) or header[6] != 0:
        raise SystemExit(f"{path.name}: expected a plain 8-bit RGBA PNG")
    raw, stride = zlib.decompress(packed), width * 4
    previous, rows, seen = bytearray(stride), bytearray(), {}
    for y in range(height):
        start = y * (stride + 1)
        method, line = raw[start], bytearray(raw[start + 1:start + 1 + stride])
        if method:
            for i in range(stride):
                left = line[i - 4] if i >= 4 else 0
                up = previous[i]
                if method == 1:
                    add = left
                elif method == 2:
                    add = up
                elif method == 3:
                    add = (left + up) // 2
                else:
                    corner = previous[i - 4] if i >= 4 else 0
                    guess = left + up - corner
                    a, b, c = abs(guess - left), abs(guess - up), abs(guess - corner)
                    add = left if a <= b and a <= c else up if b <= c else corner
                line[i] = (line[i] + add) & 255
        previous = line
        painted = bytearray(line)
        for i in range(0, stride, 4):
            if line[i + 3]:
                key = bytes(line[i:i + 3])
                colour = seen.get(key)
                if colour is None:
                    colour = seen[key] = shade((0.3 * key[0] + 0.55 * key[1] + 0.15 * key[2]) / 255, stops)
                painted[i:i + 3] = colour
        rows += b"\0" + painted

    def chunk(kind, body):
        return struct.pack(">I", len(body)) + kind + body + struct.pack(">I", zlib.crc32(kind + body))

    path.write_bytes(data[:8] + chunk(b"IHDR", struct.pack(">IIBBBBB", *header)) + chunk(b"IDAT", zlib.compress(bytes(rows), 9))
                     + chunk(b"IEND", b""))


def shade(light, stops):
    for (low, first), (high, second) in zip(stops, stops[1:]):
        if light <= high:
            share = max(0.0, (light - low) / (high - low))
            return bytes(round(a + (b - a) * share) for a, b in zip(first, second))
    return bytes(stops[-1][1])


def find(group, file_name):
    """The newest file of that name under output/<group>, preview folders left out."""
    found = [f for f in (ROOT / "output" / group).rglob(file_name) if "preview" not in f.parts]
    return max(found, key=lambda f: f.stat().st_mtime) if found else None


def copy(source, folder):
    target = ASSETS / folder / "entity"
    target.mkdir(parents=True, exist_ok=True)
    shutil.copy2(source, target / source.name)
    stamp = time.strftime("%Y-%m-%d %H:%M", time.localtime(source.stat().st_mtime))
    print(f"    {source.relative_to(ROOT).as_posix()}  ({stamp})")


def import_model(group, name, textures):
    """Copies one model (geo, animations, textures). False when there is no geometry for it."""
    geo = find(group, f"{name}.geo.json")
    if geo is None:
        return False
    copy(geo, "geo")
    animation = geo.parent / f"{name}.animation.json"
    if animation.is_file():
        copy(animation, "animations")
    else:
        print(f"    {name}: no animation file")
    for pattern in textures:
        for texture in sorted(geo.parent.glob(pattern)):
            copy(texture, "textures")
    return True


def main():
    for boss, group in BOSSES.items():
        for tier in TIERS:
            name = f"{boss}_{tier}"
            if not import_model(group, name, [f"{name}.png", f"{name}_glowmask.png"]):
                raise SystemExit(f"no {tier} model in output/{group}")
            if tier in PALETTES:
                for texture in (f"{name}.png", f"{name}_glowmask.png"):
                    recolour(ASSETS / "textures" / "entity" / texture, PALETTES[tier])


def creatures():
    """The frost creatures (three forms each) and the village people."""
    groups = {"frost_pales": "frostpales", "frost_wisp": "frostwisp", "frost_golem": "frostgolem", "ice_deer": "icedeer",
              "snow_spirit": "snowspirit", "frost_cacel": "frostcacel"}
    for kind, group in groups.items():
        for tier in TIERS:
            name = f"{kind}_{tier}"
            if not import_model(group, name, [f"{name}.png", f"{name}_glowmask.png"]):
                raise SystemExit(f"no {tier} model in output/{group}")
    for name in ("frost_smith", "frost_herbalist", "frost_elder"):
        if not import_model("frost_villagers", name, [f"{name}.png"]):
            raise SystemExit(f"no model for {name}")


if __name__ == "__main__":
    main()
    creatures()
