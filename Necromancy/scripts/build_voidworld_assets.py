import json
import math
import random
import struct
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "src/main/resources"
SKY = RES / "assets/necromancy/textures/voidworld"
SKY.mkdir(parents=True, exist_ok=True)

def png(path, width, height, pixels):
    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data) & 0xffffffff)
    rows = b"".join(b"\0" + bytes(pixels[y * width * 4:(y + 1) * width * 4]) for y in range(height))
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0))
                     + chunk(b"IDAT", zlib.compress(rows, 9)) + chunk(b"IEND", b""))

def direction(face, x, z):
    return [(x,-1,z),(x,-z,-1),(x,z,1),(x,1,-z),(1,x,z),(-1,-x,z)][face]

for face in range(6):
    rng = random.Random(175 + face)
    size = 256
    pixels = []
    for j in range(size):
        for i in range(size):
            x,y,z = direction(face, 2*i/(size-1)-1, 2*j/(size-1)-1)
            length = math.sqrt(x*x+y*y+z*z)
            x,y,z = x/length,y/length,z/length
            band = math.exp(-10*(y-.28*math.sin(4*x+3*z))**2)
            cloud = (math.sin(x*13+math.sin(z*11))*math.cos(z*17+y*9)+1)/2
            filaments = (math.sin(x*31+y*21+2*math.sin(z*15))+1)/2
            glow = band * cloud * (.55+.45*filaments)
            shade = max(0,-y)
            r,g,b = int(8+37*glow+7*shade),int(5+10*glow),int(19+55*glow+12*shade)
            if rng.random() < .004 and y > -.65:
                light = rng.randrange(95,230)
                r,g,b = light, int(light*.85), min(255,light+22)
            pixels.extend((r,g,b,255))
    png(SKY / f"sky_{face}.png", size, size, pixels)

for eclipse in (False, True):
    pixels = []
    for y in range(128):
        for x in range(128):
            dx,dy = (x-63.5)/45,(y-63.5)/45
            r = math.hypot(dx,dy)
            if r > 1.35:
                rgba = (0,0,0,0)
            elif r > 1:
                rgba = (148,64,215,int(100*(1.35-r)/.35))
            else:
                crater = sum(max(0,1-math.hypot(dx-a,dy-b)/c) for a,b,c in [(-.42,-.1,.29),(.25,.38,.2),(.32,-.43,.23)])
                grain = (math.sin(x*1.8+y*2.7)+math.sin(x*.25-y*.32))*4
                light = max(0, math.sqrt(max(0,1-r*r))*.7-dx*.25-dy*.2)
                rgba = (int(93+85*light-32*crater+grain),int(38+52*light-15*crater),int(140+90*light-35*crater),255)
                if eclipse and math.hypot(dx+.08,dy-.04)<.94:
                    rgba = (13,7,26,255)
            pixels.extend(rgba)
    png(SKY / ("eclipse.png" if eclipse else "moon.png"),128,128,pixels)

def write_json(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, indent=2)+"\n", encoding="utf-8")

worldgen = RES / "data/necromancy/worldgen"
write_json(worldgen / "configured_feature/voidworld_landscape.json", {"type":"necromancy:voidworld_landscape","config":{}})
write_json(worldgen / "placed_feature/voidworld_landscape.json", {"feature":"necromancy:voidworld_landscape","placement":[
    {"type":"minecraft:rarity_filter","chance":3},{"type":"minecraft:in_square"},
    {"type":"minecraft:heightmap","heightmap":"OCEAN_FLOOR_WG"},{"type":"minecraft:biome"}]})
