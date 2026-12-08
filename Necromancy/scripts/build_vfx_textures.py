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
    """Generates 8 crisp 16x16 Minecraft-style pixel-art curling glowing purple smoke sprites (0 -> 7)."""
    PARTICLE_DIR.mkdir(parents=True, exist_ok=True)
    S = 16
    frames: list[Image.Image] = []
    rng = np.random.default_rng(777)

    # Pixel-art puff templates across 8 evolution frames (multi-cluster blocks that expand & split into wisps)
    clusters_by_frame = [
        [(8.0, 9.0, 3.6, 1.0), (6.2, 7.5, 2.5, 0.85), (10.0, 8.0, 2.4, 0.82)],
        [(7.8, 8.2, 4.1, 1.0), (5.5, 6.8, 2.8, 0.85), (10.5, 7.2, 2.6, 0.82), (8.2, 5.4, 2.1, 0.72)],
        [(7.6, 7.6, 4.4, 0.95), (4.8, 6.2, 3.0, 0.82), (10.8, 6.8, 2.9, 0.80), (8.5, 4.4, 2.4, 0.72)],
        [(7.5, 7.2, 4.2, 0.85), (4.2, 5.5, 3.1, 0.78), (11.2, 6.0, 3.0, 0.75), (8.8, 3.8, 2.5, 0.68), (6.5, 10.2, 2.0, 0.55)],
        [(7.5, 6.8, 3.6, 0.72), (3.8, 4.8, 2.9, 0.72), (11.5, 5.2, 2.9, 0.70), (9.0, 3.2, 2.4, 0.65), (5.5, 10.0, 2.1, 0.50)],
        [(7.4, 6.4, 2.9, 0.58), (3.4, 4.3, 2.6, 0.62), (11.8, 4.6, 2.6, 0.60), (9.2, 2.8, 2.2, 0.55), (4.8, 9.8, 1.9, 0.42)],
        [(7.2, 6.0, 2.2, 0.44), (3.1, 3.9, 2.2, 0.48), (12.0, 4.2, 2.2, 0.46), (9.4, 2.5, 1.9, 0.44), (4.3, 9.6, 1.5, 0.30)],
        [(7.0, 5.6, 1.7, 0.30), (3.0, 3.6, 1.8, 0.34), (12.2, 3.8, 1.8, 0.32), (9.6, 2.2, 1.5, 0.30)],
    ]

    yy, xx = np.mgrid[0:S, 0:S].astype(np.float32)

    for f in range(8):
        density = np.zeros((S, S), dtype=np.float32)
        for cx, cy, rad, w in clusters_by_frame[f]:
            # Slightly squarish Chebyshev + Euclidean hybrid distance gives authentic crisp Minecraft pixel clouds
            dx = np.abs(xx - cx)
            dy = np.abs(yy - cy)
            dist = 0.65 * np.sqrt(dx * dx + dy * dy) + 0.35 * np.maximum(dx, dy)
            val = np.clip(1.0 - dist / rad, 0.0, 1.0) * w
            density = np.maximum(density, val)

        # Subtle crisp pixel-level dither variation (quantized, NOT blurry)
        dither = rng.uniform(-0.08, 0.08, (S, S)).astype(np.float32)
        d = np.clip(density + dither * (density > 0.12), 0.0, 1.0)

        # Hard/crisp pixel-art palette bands: outer shadow purple rim -> mid neon violet -> bright magenta-white core
        rgba = np.zeros((S, S, 4), dtype=np.uint8)
        fade_a = max(0.32, 1.0 - 0.10 * f)

        m_rim = d >= 0.18
        m_mid = d >= 0.40
        m_bright = d >= 0.62
        m_core = d >= 0.80

        rgba[m_rim] = [68, 12, 118, int(round(205 * fade_a))]       # Deep shadow purple smoke rim
        rgba[m_mid] = [132, 24, 214, int(round(230 * fade_a))]      # Rich purple smoke body
        rgba[m_bright] = [210, 56, 255, int(round(245 * fade_a))]   # Neon violet inner glow
        rgba[m_core] = [255, 168, 255, int(round(255 * fade_a))]    # Incandescent white-magenta core

        # Clear outer 1px border so particle atlas bleed stays spotless
        rgba[0, :, :] = 0
        rgba[-1, :, :] = 0
        rgba[:, 0, :] = 0
        rgba[:, -1, :] = 0

        img = Image.fromarray(rgba, mode="RGBA")
        img.save(PARTICLE_DIR / f"purple_smoke_{f}.png", optimize=True)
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
