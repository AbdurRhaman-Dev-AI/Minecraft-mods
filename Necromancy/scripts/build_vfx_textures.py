"""
Generates crisp Minecraft particle spritesheets (8 curling glowing purple smoke frames,
4 glowing violet star sparks), a tileable pure-purple energy swirl texture, and an
additive-ready purple crescent slash texture.
"""

from __future__ import annotations

from pathlib import Path
import numpy as np
from PIL import Image
from scipy import ndimage

PARTICLE_DIR = Path(r"e:/gravity mod/Necromancy/src/main/resources/assets/necromancy/textures/particle")
MISC_DIR = Path(r"e:/gravity mod/Necromancy/src/main/resources/assets/necromancy/textures/misc")
PREVIEW_PATH = Path(
    r"C:/Users/rafer/.gemini/antigravity/brain/7495e822-3c92-44e0-b8c2-0dcc0f8ec0a2/scratch/vfx_sprites_preview.png"
)


def build_smoke_frames() -> list[Image.Image]:
    """Generates 8 32x32 RGBA billowing curling purple smoke sprites (evolving 0 -> 7)."""
    PARTICLE_DIR.mkdir(parents=True, exist_ok=True)
    S = 32
    y, x = np.mgrid[0:S, 0:S].astype(np.float32)
    nx = (x - (S - 1) * 0.5) / ((S - 1) * 0.45)
    ny = (y - (S - 1) * 0.5) / ((S - 1) * 0.45)

    frames: list[Image.Image] = []
    rng = np.random.default_rng(2026)

    for f in range(8):
        t = f / 7.0
        # Rising curling center shift
        cx = 0.08 * np.sin(t * 2.2 * np.pi)
        cy = 0.14 - t * 0.28

        # Swirling turbulent lobes (non-circular curling smoke wisps!)
        ang = t * 1.45 + np.arctan2(ny - cy, nx - cx) * 2.0
        curl_x = nx + 0.14 * np.sin(ny * 3.8 + t * 3.2)
        curl_y = ny + 0.12 * np.cos(nx * 3.5 - t * 2.8)

        scale = 0.58 + 0.48 * (t ** 0.7)
        d_main = np.sqrt(((curl_x - cx) / scale) ** 2 + ((curl_y - cy) / scale) ** 2)

        # Secondary curling tendrils that split as smoke dissipates
        spread = 0.22 + 0.36 * t
        l1 = np.exp(-(((nx - (cx - spread)) / (0.42 + 0.22 * t)) ** 2 + ((ny - (cy + 0.18 * spread)) / (0.44 + 0.22 * t)) ** 2))
        l2 = np.exp(-(((nx - (cx + spread * 0.9)) / (0.40 + 0.20 * t)) ** 2 + ((ny - (cy - 0.28 * spread)) / (0.42 + 0.22 * t)) ** 2))
        l3 = np.exp(-(((nx - cx * 0.5) / (0.46 + 0.25 * t)) ** 2 + ((ny - (cy - 0.38 * spread)) / (0.38 + 0.20 * t)) ** 2))

        noise = rng.normal(0.0, 1.0, (S, S)).astype(np.float32)
        noise = ndimage.gaussian_filter(noise, sigma=1.6)
        noise = (noise - noise.min()) / max(noise.max() - noise.min(), 1e-5)

        density = np.exp(-(d_main ** 2) * 1.45) * 0.75 + 0.42 * l1 + 0.42 * l2 + 0.35 * l3
        density *= (0.72 + 0.50 * noise)
        # Cut thin wispy holes as frames 5..7 dissipate cleanly while keeping bold early glow
        cut = 0.14 + 0.30 * (t ** 1.45)
        edge_vignette = np.clip(1.0 - (np.sqrt(nx ** 2 + ny ** 2) / 1.05) ** 4.0, 0.0, 1.0)
        alpha = np.clip((density - cut) / 0.52, 0.0, 1.0) * edge_vignette * (1.0 - 0.38 * (t ** 1.8))

        # Vivid glowing neon-violet/magenta inner core surrounded by rich deep purple smoke curls
        glow = np.clip((density - (cut + 0.08)) / 0.55, 0.0, 1.0) * (1.0 - 0.28 * t)
        hot = np.clip((density - (cut + 0.28)) / 0.45, 0.0, 1.0) * (1.0 - 0.38 * t)

        r = np.clip(82 + (216 - 82) * glow + (255 - 216) * hot, 0, 255)
        g = np.clip(14 + (64 - 14) * (glow ** 1.2) + (210 - 64) * (hot ** 1.15), 0, 255)
        b = np.clip(138 + (255 - 138) * (glow ** 0.65), 0, 255)
        a = np.clip(alpha * 255.0, 0, 255)

        img = Image.fromarray(np.dstack([r, g, b, a]).astype(np.uint8), mode="RGBA")
        out_path = PARTICLE_DIR / f"purple_smoke_{f}.png"
        img.save(out_path, optimize=True)
        frames.append(img)

    return frames


def build_spark_frames() -> list[Image.Image]:
    """Generates 4 16x16 RGBA glowing violet/white 4-point star sparks."""
    PARTICLE_DIR.mkdir(parents=True, exist_ok=True)
    S = 16
    y, x = np.mgrid[0:S, 0:S].astype(np.float32)
    nx = (x - (S - 1) * 0.5) / ((S - 1) * 0.46)
    ny = (y - (S - 1) * 0.5) / ((S - 1) * 0.46)

    frames: list[Image.Image] = []
    for f in range(4):
        t = f / 3.0
        s = 1.0 - 0.48 * t
        ax = np.abs(nx) / s
        ay = np.abs(ny) / s
        star = np.exp(-((ax ** 0.65) + (ay ** 0.65)) * 2.2)
        core = np.exp(-((nx / s) ** 2 + (ny / s) ** 2) * 5.0)
        alpha = np.clip(np.maximum(star, core) * (1.0 - 0.30 * t), 0.0, 1.0)

        r = np.clip(200 + 55 * core, 0, 255)
        g = np.clip(80 + 175 * (core ** 1.1), 0, 255)
        b = np.clip(255 * np.ones_like(core), 0, 255)
        a = np.clip(alpha * 255.0, 0, 255)

        img = Image.fromarray(np.dstack([r, g, b, a]).astype(np.uint8), mode="RGBA")
        img.save(PARTICLE_DIR / f"purple_spark_{f}.png", optimize=True)
        frames.append(img)

    return frames


def build_pure_purple_swirl() -> Path:
    """Generates a seamless 128x128 pure-purple glowing energy vein texture for energySwirl."""
    MISC_DIR.mkdir(parents=True, exist_ok=True)
    S = 128
    u = np.linspace(0.0, 2.0 * np.pi, S, endpoint=False, dtype=np.float32)[None, :]
    v = np.linspace(0.0, 2.0 * np.pi, S, endpoint=False, dtype=np.float32)[:, None]

    # Periodic diagonal plasma bands (100% tileable in U and V)
    wave1 = np.sin(2.0 * u + 3.0 * v + 0.8 * np.sin(u - 2.0 * v))
    wave2 = np.cos(3.0 * u - 2.0 * v + 0.7 * np.cos(2.0 * u + v))
    veins = 1.0 - np.abs(0.55 * wave1 + 0.45 * wave2)
    veins = np.clip((veins - 0.58) / 0.42, 0.0, 1.0) ** 1.5

    # Pure violet-magenta on black background (energySwirl uses additive blending)
    r = np.clip(veins * 235.0, 0, 255)
    g = np.clip((veins ** 2.2) * 115.0, 0, 255)
    b = np.clip(veins * 255.0, 0, 255)
    a = np.clip(veins * 230.0, 0, 255)

    out = MISC_DIR / "purple_energy_swirl.png"
    Image.fromarray(np.dstack([r, g, b, a]).astype(np.uint8), mode="RGBA").save(out, optimize=True)
    return out


def build_additive_slash_tex() -> Path:
    """Updates 256x128 purple_slash_glow.png with premultiplied black outer background for RenderType.eyes."""
    MISC_DIR.mkdir(parents=True, exist_ok=True)
    W, H = 256, 128
    u = np.linspace(0.0, 1.0, W, dtype=np.float32)[None, :]
    v = np.linspace(0.0, 1.0, H, dtype=np.float32)[:, None]

    u_taper = np.maximum(np.sin(np.pi * u), 0.0) ** 0.75
    edge_v = 0.24 + 0.04 * (1.0 - np.maximum(np.sin(np.pi * u), 0.0))
    dv_front = np.clip((edge_v - v) / 0.16, 0.0, 1.0)
    dv_tail = np.clip((v - edge_v) / (0.64 * u_taper + 0.05), 0.0, 1.0)
    radial = np.where(v < edge_v, np.exp(-(dv_front * 3.1) ** 2), np.exp(-(dv_tail * 2.2) ** 1.6))

    streaks = 0.84 + 0.16 * np.sin(u * 30.0 + v * 11.0)
    alpha = np.clip(u_taper * radial * streaks, 0.0, 1.0)
    core = np.clip(np.exp(-((v - edge_v) / 0.08) ** 2) * u_taper, 0.0, 1.0)

    r_raw = 95.0 + (222.0 - 95.0) * radial + (255.0 - 222.0) * core
    g_raw = 10.0 + (52.0 - 10.0) * (radial ** 1.5) + (235.0 - 52.0) * (core ** 1.2)
    b_raw = 165.0 + (255.0 - 165.0) * (radial ** 0.7)

    # Premultiply against black so additive RenderType.eyes has zero rectangular outer box glow
    r = np.clip(r_raw * alpha, 0, 255)
    g = np.clip(g_raw * alpha, 0, 255)
    b = np.clip(b_raw * alpha, 0, 255)
    a = np.clip(alpha * 255.0, 0, 255)

    out = MISC_DIR / "purple_slash_glow.png"
    Image.fromarray(np.dstack([r, g, b, a]).astype(np.uint8), mode="RGBA").save(out, optimize=True)
    return out


def save_preview(smoke: list[Image.Image], sparks: list[Image.Image], swirl_path: Path, slash_path: Path) -> None:
    sheet = Image.new("RGB", (64 * 8, 64 * 3), (14, 10, 22))
    for i, fr in enumerate(smoke):
        big = fr.resize((64, 64), Image.Resampling.NEAREST)
        sheet.paste(big, (i * 64, 0), big)
    for i, sp in enumerate(sparks):
        big = sp.resize((64, 64), Image.Resampling.NEAREST)
        sheet.paste(big, (i * 64, 64), big)
    swirl = Image.open(swirl_path).convert("RGBA").resize((128, 64), Image.Resampling.BILINEAR)
    slash = Image.open(slash_path).convert("RGBA").resize((256, 64), Image.Resampling.BILINEAR)
    sheet.paste(swirl, (0, 128), swirl)
    sheet.paste(slash, (192, 128), slash)
    PREVIEW_PATH.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(PREVIEW_PATH)


def main() -> None:
    smoke = build_smoke_frames()
    sparks = build_spark_frames()
    swirl_path = build_pure_purple_swirl()
    slash_path = build_additive_slash_tex()
    save_preview(smoke, sparks, swirl_path, slash_path)
    print("Generated 8 smoke frames, 4 spark frames, swirl:", swirl_path.name, "slash:", slash_path.name)


if __name__ == "__main__":
    main()
