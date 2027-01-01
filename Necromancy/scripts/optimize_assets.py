#!/usr/bin/env python3
"""
Optimizes Broken Seal (boss_mod) PNG textures for low-RAM / integrated GPU PCs:
  - Downscales custom-mesh textures (hell_wolf, hell_wolf_emissive, necromancy_scythe_3d*) to 512x512.
  - Downscales oversized GeckoLib entity textures (>256px) in matched base + _glowmask pairs
    so every base/glowmask pair has IDENTICAL (W, H) dimensions (fixing crystal_shardling_void).
  - Never resizes PNGs that have a sibling .mcmeta animation file.
  - Losslessly recompresses all PNGs (optimize=True, compress_level=9).
"""

from pathlib import Path
from PIL import Image

TEX_DIR = Path(r"d:\minecraft-model\minecraft-model\boss_mod\src\main\resources\assets\necromancy\textures")

CUSTOM_MESH_TARGETS = {
    "entity/hell_wolf.png": (512, 512),
    "entity/hell_wolf_emissive.png": (512, 512),
    "item/necromancy_scythe_3d.png": (512, 512),
    "item/necromancy_scythe_3d_emissive.png": (512, 512),
}

def main() -> None:
    mcmeta_pngs = {p.with_suffix("") for p in TEX_DIR.rglob("*.png.mcmeta")}

    def rgba_total() -> int:
        tot = 0
        for p in TEX_DIR.rglob("*.png"):
            with Image.open(p) as im:
                tot += im.size[0] * im.size[1] * 4
        return tot

    def disk_total() -> int:
        return sum(p.stat().st_size for p in TEX_DIR.rglob("*.png"))

    before_rgba = rgba_total()
    before_disk = disk_total()

    resized = []

    # 1. Custom mesh textures (normalized UVs in HellWolfRenderer & ScytheItemRenderer)
    for rel, target in CUSTOM_MESH_TARGETS.items():
        p = TEX_DIR / rel
        if p.exists():
            with Image.open(p) as im:
                if im.size != target:
                    old = im.size
                    out = im.convert("RGBA").resize(target, Image.Resampling.LANCZOS)
                    out.save(p, format="PNG", optimize=True, compress_level=9)
                    resized.append((rel, old, target))

    # 2. Entity base + glowmask pairs and standalone entity textures > 256px
    entity_dir = TEX_DIR / "entity"
    handled = set(CUSTOM_MESH_TARGETS.keys())
    for p in sorted(entity_dir.glob("*.png")):
        rel = f"entity/{p.name}"
        if rel in handled or p in mcmeta_pngs or p.name.endswith("_glowmask.png"):
            continue
        gm = p.with_name(p.stem + "_glowmask.png")
        with Image.open(p) as im:
            bw, bh = im.size
        target = (bw, bh)
        if max(bw, bh) > 256:
            scale = 256.0 / max(bw, bh)
            tw = max(1, round(bw * scale))
            th = max(1, round(bh * scale))
            target = (tw, th)
            with Image.open(p) as im:
                out = im.convert("RGBA").resize(target, Image.Resampling.BOX)
                out.save(p, format="PNG", optimize=True, compress_level=9)
            resized.append((rel, (bw, bh), target))
        handled.add(rel)

        if gm.exists() and gm not in mcmeta_pngs:
            gm_rel = f"entity/{gm.name}"
            with Image.open(gm) as gim:
                gw, gh = gim.size
            if (gw, gh) != target:
                with Image.open(gm) as gim:
                    out = gim.convert("RGBA").resize(target, Image.Resampling.BOX)
                    out.save(gm, format="PNG", optimize=True, compress_level=9)
                resized.append((gm_rel, (gw, gh), target))
            handled.add(gm_rel)

    # 3. Also check any non-entity >256px textures not in CUSTOM_MESH_TARGETS or mcmeta
    for p in sorted(TEX_DIR.rglob("*.png")):
        rel = p.relative_to(TEX_DIR).as_posix()
        if rel in handled or p in mcmeta_pngs:
            continue
        with Image.open(p) as im:
            w, h = im.size
        if max(w, h) > 256:
            scale = 256.0 / max(w, h)
            target = (max(1, round(w * scale)), max(1, round(h * scale)))
            with Image.open(p) as im:
                out = im.convert("RGBA").resize(target, Image.Resampling.LANCZOS)
                out.save(p, format="PNG", optimize=True, compress_level=9)
            resized.append((rel, (w, h), target))

    # 4. Losslessly optimize all remaining PNGs
    recomp = 0
    for p in sorted(TEX_DIR.rglob("*.png")):
        old_sz = p.stat().st_size
        with Image.open(p) as im:
            data = im.copy()
            mode = im.mode
        tmp = p.with_suffix(".tmp.png")
        data.save(tmp, format="PNG", optimize=True, compress_level=9)
        if tmp.stat().st_size < old_sz:
            tmp.replace(p)
            recomp += 1
        else:
            tmp.unlink()

    # 5. Strict post-check: 100% of glowmasks must match base dimensions
    mismatches = []
    for gm in sorted(TEX_DIR.rglob("*_glowmask.png")):
        base = gm.with_name(gm.name.replace("_glowmask.png", ".png"))
        if base.exists():
            with Image.open(base) as bi, Image.open(gm) as gi:
                if bi.size != gi.size:
                    mismatches.append((base.name, bi.size, gi.size))
    if mismatches:
        raise AssertionError(f"Glowmask size mismatches remain: {mismatches}")

    after_rgba = rgba_total()
    after_disk = disk_total()
    print(f"Resized {len(resized)} textures:")
    for rel, old, new in resized:
        print(f"  {rel}: {old[0]}x{old[1]} -> {new[0]}x{new[1]}")
    print(f"Losslessly shrank {recomp} additional PNGs.")
    print(f"Uncompressed RGBA: {before_rgba/1024/1024:.2f} MB -> {after_rgba/1024/1024:.2f} MB (with mipmaps: {before_rgba*1.33/1024/1024:.2f} -> {after_rgba*1.33/1024/1024:.2f} MB)")
    print(f"Disk PNG total:    {before_disk/1024/1024:.2f} MB -> {after_disk/1024/1024:.2f} MB")
    print("OK: 0 glowmask dimension mismatches.")


if __name__ == "__main__":
    main()
