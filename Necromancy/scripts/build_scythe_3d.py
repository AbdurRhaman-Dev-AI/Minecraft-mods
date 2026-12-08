"""
Generates true 4K (4096x4096) Albedo + Emissive RGBA textures and a watertight,
subpixel-contoured sculpted 3D triangle mesh (magic=-3 binary + .obj + preview)
from the uploaded Necromancy Scythe artwork.
"""

from __future__ import annotations

import os
import struct
from pathlib import Path
from typing import Dict, List, Tuple

import numpy as np
from PIL import Image, ImageDraw, ImageFilter
from scipy import ndimage

SRC_IMAGE = Path(
    r"C:/Users/rafer/.gemini/antigravity/brain/7495e822-3c92-44e0-b8c2-0dcc0f8ec0a2/.user_uploaded/media_1796717123168_34bcfd61.jpg"
)
OUT_TEX_DIR = Path(r"e:/gravity mod/Necromancy/src/main/resources/assets/necromancy/textures/item")
OUT_MODEL_DIR = Path(r"e:/gravity mod/Necromancy/src/main/resources/assets/necromancy/models/item")
OUT_OBJ = Path(r"e:/gravity mod/Necromancy/models_source/necromancy_scythe.obj")
OUT_PREVIEW = Path(
    r"C:/Users/rafer/.gemini/antigravity/brain/7495e822-3c92-44e0-b8c2-0dcc0f8ec0a2/scratch/scythe_3d_preview.png"
)

TEX_SIZE = 4096
MAGIC_HEADER = -3


def load_square_artwork(path: Path) -> Tuple[Image.Image, Tuple[int, int, int, int], int]:
    """Loads source artwork centered inside a square canvas with clean margins."""
    src = Image.open(path).convert("RGB")
    w, h = src.size
    side = max(w, h) + 24  # small uniform padding so tips stay well inside UVs
    sq = Image.new("RGB", (side, side), (0, 0, 0))
    ox = (side - w) // 2
    oy = (side - h) // 2
    sq.paste(src, (ox, oy))
    return sq, (ox, oy, ox + w, oy + h), side


def build_clean_silhouette(rgb_sq: np.ndarray) -> np.ndarray:
    """Extracts crisp binary foreground mask keeping internal braid/ring loops hollow."""
    mx = rgb_sq.max(axis=2).astype(np.float32)
    # Suppress single-pixel JPEG noise while keeping thin spikes and purple aura
    smoothed = ndimage.gaussian_filter(mx, sigma=0.55)
    mask = smoothed >= 11.5

    # Remove tiny disconnected speckle islands (< 35 px) outside the scythe
    labeled, count = ndimage.label(mask)
    if count > 1:
        sizes = np.bincount(labeled.ravel())
        sizes[0] = 0
        keep = sizes >= 35
        mask = keep[labeled]

    # Slightly bridge 1px gaps inside dark armor ribs, then fill only microscopic pinholes (<14 px)
    # so genuine handle loops and hub ring cutouts remain open holes.
    mask = ndimage.binary_closing(mask, structure=np.ones((3, 3), dtype=bool))
    inv_labeled, inv_count = ndimage.label(~mask)
    if inv_count > 1:
        hole_sizes = np.bincount(inv_labeled.ravel())
        hole_sizes[0] = 0
        tiny_holes = (hole_sizes > 0) & (hole_sizes < 14)
        mask = mask | tiny_holes[inv_labeled]

    return mask


def dilate_rgb_bleed(rgba: np.ndarray, pixels: int = 12) -> np.ndarray:
    """Extends edge RGB colors outward into nearby transparent pixels to prevent dark fringes."""
    out = rgba.copy()
    alpha = out[:, :, 3]
    valid = alpha > 16
    if not np.any(valid):
        return out

    _, nearest_idx = ndimage.distance_transform_edt(~valid, return_indices=True)
    dist_outside = ndimage.distance_transform_edt(~valid)
    halo = (~valid) & (dist_outside <= pixels)

    ry = nearest_idx[0][halo]
    rx = nearest_idx[1][halo]
    out[halo, 0] = out[ry, rx, 0]
    out[halo, 1] = out[ry, rx, 1]
    out[halo, 2] = out[ry, rx, 2]

    beyond = (~valid) & (~halo)
    out[beyond, :3] = 0
    return out


def generate_4k_textures(sq_img: Image.Image, base_mask: np.ndarray) -> Tuple[Path, Path]:
    """Creates 4096x4096 Albedo and Emissive RGBA textures from the centered square image."""
    OUT_TEX_DIR.mkdir(parents=True, exist_ok=True)

    # 1. Upscale to true 4K with Lanczos + subtle clarity sharpening
    albedo_4k_img = sq_img.resize((TEX_SIZE, TEX_SIZE), Image.Resampling.LANCZOS)
    albedo_4k_img = albedo_4k_img.filter(ImageFilter.UnsharpMask(radius=1.8, percent=52, threshold=2))
    rgb_4k = np.array(albedo_4k_img, dtype=np.uint8)

    # Upscale smoothed SDF of base mask to 4K for razor-smooth subpixel AA silhouette
    sdf_base = ndimage.distance_transform_edt(base_mask) - ndimage.distance_transform_edt(~base_mask)
    sdf_base = ndimage.gaussian_filter(sdf_base, sigma=0.45)
    sdf_4k_img = Image.fromarray(np.clip(sdf_base * 18.0 + 128.0, 0, 255).astype(np.uint8), mode="L")
    sdf_4k = (np.array(sdf_4k_img.resize((TEX_SIZE, TEX_SIZE), Image.Resampling.BILINEAR), dtype=np.float32) - 128.0) / 18.0

    # Combine smoothed SDF silhouette with pixel luminance guard so no stray dark box corners leak
    mx_4k = rgb_4k.max(axis=2).astype(np.float32)
    alpha_sdf = np.clip((sdf_4k + 0.45) / 0.90, 0.0, 1.0)
    alpha_lum = np.clip((mx_4k - 4.0) / 10.0, 0.0, 1.0)
    alpha_f = alpha_sdf * np.maximum(alpha_lum, (sdf_4k > 0.6).astype(np.float32))
    alpha_u8 = np.clip(alpha_f * 255.0 + 0.5, 0, 255).astype(np.uint8)

    albedo_rgba = np.dstack([rgb_4k, alpha_u8])
    albedo_rgba = dilate_rgb_bleed(albedo_rgba, pixels=14)

    albedo_path = OUT_TEX_DIR / "necromancy_scythe_3d.png"
    Image.fromarray(albedo_rgba, mode="RGBA").save(albedo_path, optimize=True)

    # 2. Build 4K Emissive Glow texture (blade cutting edge, energy voids, hub halo ring, runes)
    r = rgb_4k[:, :, 0].astype(np.float32)
    g = rgb_4k[:, :, 1].astype(np.float32)
    b = rgb_4k[:, :, 2].astype(np.float32)

    mx_norm = np.maximum(r, np.maximum(g, b)) / 255.0
    purple_sat = np.clip((0.55 * r + 0.65 * b - 1.08 * g) / 255.0, 0.0, 1.0)
    glow_strength = np.maximum(
        np.clip((mx_norm - 0.50) * 2.15, 0.0, 1.0),
        np.clip((purple_sat - 0.14) * 2.10, 0.0, 1.0),
    )
    glow_strength *= alpha_f

    # Boost luminous saturation while preserving hot white core on edge
    em_rgb = rgb_4k.astype(np.float32)
    boost = np.where(mx_norm[:, :, None] > 0.78, 1.12, 1.28)
    em_rgb = np.clip(em_rgb * boost, 0, 255).astype(np.uint8)
    em_alpha = np.clip(glow_strength * 255.0 + 0.5, 0, 255).astype(np.uint8)
    em_alpha[em_alpha < 8] = 0

    emissive_rgba = np.dstack([em_rgb, em_alpha])
    emissive_rgba = dilate_rgb_bleed(emissive_rgba, pixels=8)

    emissive_path = OUT_TEX_DIR / "necromancy_scythe_3d_emissive.png"
    Image.fromarray(emissive_rgba, mode="RGBA").save(emissive_path, optimize=True)
    return albedo_path, emissive_path


def compute_sculpted_heightfield(rgb_crop: np.ndarray, mask_crop: np.ndarray, sdf_crop: np.ndarray) -> Tuple[np.ndarray, float, float]:
    """
    Computes a physically sculpted 3D half-thickness heightfield H(y, x) in meters/blocks:
      - Tapered forged razor bevel along the inner crescent edge
      - Thick dorsal blade spine + recessed glowing energy voids (proud dark armor ribs)
      - Chunky beveled spiked halo hub with recessed glowing core ring
      - Cylindrical rounded braided staff tapering to a faceted pommel spike
    """
    gh, gw = mask_crop.shape
    sdf_pos = np.maximum(sdf_crop, 0.0)

    # Find staff grip X at ny = 0.60 (slightly lower on straight shaft so blade sits higher)
    grip_row = int(round(gh * 0.60))
    row_slice = mask_crop[grip_row - 6 : grip_row + 7, :]
    _, grip_cols = np.where(row_slice)
    grip_x = float(np.median(grip_cols)) if len(grip_cols) > 0 else gw * 0.56
    grip_y = float(grip_row)

    yy, xx = np.mgrid[0:gh, 0:gw].astype(np.float32)
    ny = yy / float(max(gh - 1, 1))
    nx = xx / float(max(gw - 1, 1))

    # Local cross-section radius estimate for natural tubular rounding
    local_max_r = ndimage.maximum_filter(sdf_pos, size=15)
    local_max_r = ndimage.gaussian_filter(local_max_r, sigma=3.0)
    norm_r = np.clip(sdf_pos / np.maximum(local_max_r, 1.2), 0.0, 1.0)
    dome_profile = np.sqrt(np.clip(1.0 - (1.0 - norm_r) ** 2, 0.0, 1.0))

    # Color features for forging relief (bright glowing pockets vs dark obsidian ribs)
    r = rgb_crop[:, :, 0].astype(np.float32) / 255.0
    g = rgb_crop[:, :, 1].astype(np.float32) / 255.0
    b = rgb_crop[:, :, 2].astype(np.float32) / 255.0
    luma = 0.299 * r + 0.587 * g + 0.114 * b
    glow_val = np.clip((np.maximum(r, b) - 0.52) * 2.0, 0.0, 1.0)

    # Spatial zones matching the artwork layout:
    # Blade head occupies top ~42% across left/center; spiked hub sits around nx ~ 0.72..0.98, ny ~ 0.08..0.38
    hub_dist = np.sqrt(((nx - 0.78) / 0.19) ** 2 + ((ny - 0.21) / 0.13) ** 2)
    hub_weight = np.clip(1.0 - hub_dist, 0.0, 1.0)
    blade_weight = np.clip((0.40 - ny) / 0.08, 0.0, 1.0) * (1.0 - hub_weight)
    staff_weight = 1.0 - np.clip(blade_weight + hub_weight, 0.0, 1.0)

    # 1. Forged crescent blade thickness: thick upper dorsal spine, razor-sharp lower cutting bevel
    # Measure signed vertical distance from the bright cutting edge (bottom of crescent)
    edge_glow = (glow_val > 0.58) & (ny < 0.42) & (nx < 0.74) & mask_crop
    if np.any(edge_glow):
        dist_from_cutting_edge = ndimage.distance_transform_edt(~edge_glow)
        # Blade bevel widens smoothly away from razor edge, capped by distance from outer spine boundary
        bevel_ramp = np.clip(dist_from_cutting_edge / 14.0, 0.08, 1.0)
    else:
        bevel_ramp = np.ones_like(sdf_pos)

    blade_thickness = (0.010 + 0.036 * dome_profile * bevel_ramp)
    # Recess bright glowing blade pockets slightly so dark obsidian ribs stand proud in 3D relief
    armor_relief = (1.0 - glow_val) * 0.011 - glow_val * 0.007
    blade_h = blade_thickness + armor_relief

    # 2. Spiked halo hub: thickest sculpted core + pyramidal spike bevels + recessed glowing halo groove
    hub_h = 0.012 + 0.044 * dome_profile + (1.0 - glow_val) * 0.008 - glow_val * 0.007

    # 3. Twisted braided staff & pommel spike: round cylindrical segments + sharp faceted bottom crystal
    pommel_taper = np.where(ny > 0.91, np.clip((1.0 - ny) / 0.09, 0.25, 1.0), 1.0)
    staff_h = (0.009 + 0.026 * dome_profile * pommel_taper) + (1.0 - glow_val) * 0.005

    h = blade_weight * blade_h + hub_weight * hub_h + staff_weight * staff_h

    # Ensure even razor edges & needle tips keep a minimum non-zero bevel wall so 3D silhouette is watertight
    edge_floor = 0.0022 + 0.006 * np.clip(sdf_pos / 2.2, 0.0, 1.0)
    h = np.maximum(h, edge_floor)
    h = ndimage.gaussian_filter(h, sigma=0.7)
    h = np.where(sdf_crop > -1.0, np.maximum(h, 0.0020), 0.0)

    return h, grip_x, grip_y


def build_watertight_mesh(
    sdf: np.ndarray,
    heightfield: np.ndarray,
    uv_x0: float,
    uv_y0: float,
    uv_dx: float,
    uv_dy: float,
    grip_x: float,
    grip_y: float,
    world_scale: float,
) -> Tuple[np.ndarray, np.ndarray, np.ndarray, np.ndarray]:
    """
    Builds a crisp, watertight 3D mesh via subpixel-interpolated Marching-Squares
    clipping of the signed-distance field, with mirrored back surface and stitched perimeter walls.
    Returns (pos_xyz[N,3], norm_xyz[N,3], uv[N,2], tri_indices[T,3]).
    """
    gh, gw = sdf.shape

    def make_uv_and_yz(gx: float, gy: float) -> Tuple[float, float, float, float]:
        # World mapping matching GodWeaponItemRenderer:
        # +Y = Up (top of scythe at +Y), -Z = Forward (blade sweeps toward -Z), X = Thickness
        wy = (grip_y - gy) * world_scale
        wz = (gx - grip_x) * world_scale
        u = uv_x0 + gx * uv_dx
        v = uv_y0 + gy * uv_dy
        return wy, wz, u, v

    def sample_h(gx: float, gy: float) -> float:
        x0 = int(np.clip(np.floor(gx), 0, gw - 2))
        y0 = int(np.clip(np.floor(gy), 0, gh - 2))
        fx = float(np.clip(gx - x0, 0.0, 1.0))
        fy = float(np.clip(gy - y0, 0.0, 1.0))
        h00 = float(heightfield[y0, x0])
        h10 = float(heightfield[y0, x0 + 1])
        h01 = float(heightfield[y0 + 1, x0])
        h11 = float(heightfield[y0 + 1, x0 + 1])
        return (h00 * (1 - fx) + h10 * fx) * (1 - fy) + (h01 * (1 - fx) + h11 * fx) * fy

    # Vertex deduplication keyed by edge or grid node key: (kind, a, b)
    # kind 0: grid vertex (y, x); kind 1: horizontal edge crossing (y, x); kind 2: vertical edge crossing (y, x)
    base_nodes: Dict[Tuple[int, int, int], int] = {}
    node_y: List[float] = []
    node_z: List[float] = []
    node_u: List[float] = []
    node_v: List[float] = []
    node_h: List[float] = []

    def get_grid_node(gy: int, gx: int) -> int:
        key = (0, gy, gx)
        idx = base_nodes.get(key)
        if idx is not None:
            return idx
        wy, wz, u, v = make_uv_and_yz(float(gx), float(gy))
        h = float(heightfield[gy, gx])
        idx = len(node_y)
        node_y.append(wy)
        node_z.append(wz)
        node_u.append(u)
        node_v.append(v)
        node_h.append(h)
        base_nodes[key] = idx
        return idx

    def get_edge_node(y0: int, x0: int, y1: int, x1: int) -> int:
        if (y0, x0) > (y1, x1):
            y0, x0, y1, x1 = y1, x1, y0, x0
        kind = 1 if y0 == y1 else 2
        key = (kind, y0, x0)
        idx = base_nodes.get(key)
        if idx is not None:
            return idx
        s0 = float(sdf[y0, x0])
        s1 = float(sdf[y1, x1])
        denom = s0 - s1
        t = 0.5 if abs(denom) < 1e-6 else float(np.clip(s0 / denom, 0.05, 0.95))
        gx = x0 + t * (x1 - x0)
        gy = y0 + t * (y1 - y0)
        wy, wz, u, v = make_uv_and_yz(gx, gy)
        h = sample_h(gx, gy)
        idx = len(node_y)
        node_y.append(wy)
        node_z.append(wz)
        node_u.append(u)
        node_v.append(v)
        node_h.append(h)
        base_nodes[key] = idx
        return idx

    surface_tris: List[Tuple[int, int, int]] = []
    boundary_edges: List[Tuple[int, int]] = []

    # Clip every grid cell (y, x)..(y+1, x+1) against sdf >= 0 via Sutherland-Hodgman polygon clip
    for y in range(gh - 1):
        for x in range(gw - 1):
            # Corners CCW in grid space: (y,x), (y+1,x), (y+1,x+1), (y,x+1)
            corners = [(y, x), (y + 1, x), (y + 1, x + 1), (y, x + 1)]
            vals = [float(sdf[cy, cx]) for cy, cx in corners]
            inside = [v >= 0.0 for v in vals]
            n_in = sum(inside)
            if n_in == 0:
                continue

            poly: List[int] = []
            poly_is_boundary: List[bool] = []
            for k in range(4):
                c0 = corners[k]
                c1 = corners[(k + 1) % 4]
                in0 = inside[k]
                in1 = inside[(k + 1) % 4]
                if in0:
                    poly.append(get_grid_node(c0[0], c0[1]))
                    poly_is_boundary.append(False)
                if in0 != in1:
                    poly.append(get_edge_node(c0[0], c0[1], c1[0], c1[1]))
                    poly_is_boundary.append(True)

            if len(poly) < 3:
                continue

            # Fan-triangulate the convex clipped polygon (choose shortest diagonal for 4-quads)
            if len(poly) == 4:
                d02 = (node_y[poly[0]] - node_y[poly[2]]) ** 2 + (node_z[poly[0]] - node_z[poly[2]]) ** 2
                d13 = (node_y[poly[1]] - node_y[poly[3]]) ** 2 + (node_z[poly[1]] - node_z[poly[3]]) ** 2
                if d02 <= d13:
                    surface_tris.append((poly[0], poly[1], poly[2]))
                    surface_tris.append((poly[0], poly[2], poly[3]))
                else:
                    surface_tris.append((poly[1], poly[2], poly[3]))
                    surface_tris.append((poly[1], poly[3], poly[0]))
            else:
                v0 = poly[0]
                for k in range(1, len(poly) - 1):
                    surface_tris.append((v0, poly[k], poly[k + 1]))

            # Record boundary edge segments connecting two sdf=0 edge crossings inside this cell
            # For saddle/non-saddle cells with n_in < 4, pairs of boundary crossings define the outer rim.
            b_nodes = [poly[k] for k in range(len(poly)) if poly_is_boundary[k]]
            if len(b_nodes) == 2:
                # Preserve orientation along perimeter so rim outward normal points outside
                i_a = poly.index(b_nodes[0])
                nxt = (i_a + 1) % len(poly)
                if poly[nxt] == b_nodes[1]:
                    boundary_edges.append((b_nodes[0], b_nodes[1]))
                else:
                    boundary_edges.append((b_nodes[1], b_nodes[0]))
            elif len(b_nodes) == 4:
                for k in range(len(poly)):
                    n_nxt = (k + 1) % len(poly)
                    if poly_is_boundary[k] and poly_is_boundary[n_nxt]:
                        boundary_edges.append((poly[k], poly[n_nxt]))

    n_base = len(node_y)
    # Build two separate vertex shells (front +X and back -X) plus separate rim vertices for crisp edge normals!
    pos_list: List[Tuple[float, float, float]] = []
    uv_list: List[Tuple[float, float]] = []
    tris: List[Tuple[int, int, int]] = []

    # 0 .. n_base-1 : Front (+X)
    for i in range(n_base):
        pos_list.append((node_h[i], node_y[i], node_z[i]))
        uv_list.append((node_u[i], node_v[i]))
    # n_base .. 2*n_base-1 : Back (-X)
    for i in range(n_base):
        pos_list.append((-node_h[i], node_y[i], node_z[i]))
        uv_list.append((node_u[i], node_v[i]))

    # Front triangles (+X facing)
    for a, b, c in surface_tris:
        # Ensure front face normal points toward +X
        ay, az = node_y[a], node_z[a]
        by, bz = node_y[b], node_z[b]
        cy, cz = node_y[c], node_z[c]
        cross_x = (by - ay) * (cz - az) - (bz - az) * (cy - ay)
        if cross_x >= 0.0:
            tris.append((a, b, c))
            tris.append((n_base + a, n_base + c, n_base + b))
        else:
            tris.append((a, c, b))
            tris.append((n_base + a, n_base + b, n_base + c))

    # Stitched rim wall between Front and Back on every boundary edge (a -> b)
    for a, b in boundary_edges:
        fa = len(pos_list)
        pos_list.append((node_h[a], node_y[a], node_z[a]))
        uv_list.append((node_u[a], node_v[a]))
        fb = len(pos_list)
        pos_list.append((node_h[b], node_y[b], node_z[b]))
        uv_list.append((node_u[b], node_v[b]))
        ba = len(pos_list)
        pos_list.append((-node_h[a], node_y[a], node_z[a]))
        uv_list.append((node_u[a], node_v[a]))
        bb = len(pos_list)
        pos_list.append((-node_h[b], node_y[b], node_z[b]))
        uv_list.append((node_u[b], node_v[b]))

        tris.append((fa, ba, fb))
        tris.append((fb, ba, bb))

    pos_arr = np.array(pos_list, dtype=np.float32)
    uv_arr = np.array(uv_list, dtype=np.float32)
    tri_arr = np.array(tris, dtype=np.int32)

    # Smooth area-weighted vertex normals
    v0 = pos_arr[tri_arr[:, 0]]
    v1 = pos_arr[tri_arr[:, 1]]
    v2 = pos_arr[tri_arr[:, 2]]
    face_normals = np.cross(v1 - v0, v2 - v0)

    norm_acc = np.zeros_like(pos_arr, dtype=np.float64)
    np.add.at(norm_acc, tri_arr[:, 0], face_normals)
    np.add.at(norm_acc, tri_arr[:, 1], face_normals)
    np.add.at(norm_acc, tri_arr[:, 2], face_normals)
    lens = np.linalg.norm(norm_acc, axis=1, keepdims=True)
    lens = np.where(lens < 1e-8, 1.0, lens)
    norm_arr = (norm_acc / lens).astype(np.float32)

    return pos_arr, norm_arr, uv_arr, tri_arr


def write_binary_mesh(path: Path, pos: np.ndarray, norm: np.ndarray, uv: np.ndarray, tris: np.ndarray) -> None:
    OUT_MODEL_DIR.mkdir(parents=True, exist_ok=True)
    vc = len(pos)
    tc = len(tris)
    with open(path, "wb") as f:
        f.write(struct.pack(">iii", MAGIC_HEADER, vc, tc))
        interleaved = np.hstack([pos, norm, uv]).astype(">f4")
        f.write(interleaved.tobytes())
        f.write(tris.astype(">i4").tobytes())


def write_obj(path: Path, pos: np.ndarray, norm: np.ndarray, uv: np.ndarray, tris: np.ndarray) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        f.write("# Necromancy Scythe 3D sculpted mesh\n")
        for x, y, z in pos:
            f.write(f"v {x:.5f} {y:.5f} {z:.5f}\n")
        for u, v in uv:
            f.write(f"vt {u:.5f} {1.0 - v:.5f}\n")
        for nx, ny, nz in norm:
            f.write(f"vn {nx:.5f} {ny:.5f} {nz:.5f}\n")
        for a, b, c in tris:
            a1, b1, c1 = a + 1, b + 1, c + 1
            f.write(f"f {a1}/{a1}/{a1} {b1}/{b1}/{b1} {c1}/{c1}/{c1}\n")


def render_preview(
    pos: np.ndarray,
    norm: np.ndarray,
    uv: np.ndarray,
    tris: np.ndarray,
    albedo_path: Path,
    emissive_path: Path,
) -> None:
    """Renders a 4-view software-shaded preview (Front, 3/4 Relief, Edge Profile, Dark Emissive)."""
    albedo = np.array(Image.open(albedo_path).convert("RGBA").resize((1024, 1024), Image.Resampling.BILINEAR), dtype=np.float32) / 255.0
    emissive = np.array(Image.open(emissive_path).convert("RGBA").resize((1024, 1024), Image.Resampling.BILINEAR), dtype=np.float32) / 255.0

    def raster_view(yaw_deg: float, pitch_deg: float, dark_mode: bool, title: str, bg=(18, 18, 24)) -> Image.Image:
        W, H = 480, 620
        yr = np.radians(yaw_deg)
        pr = np.radians(pitch_deg)
        cy, sy = np.cos(yr), np.sin(yr)
        cp, sp = np.cos(pr), np.sin(pr)
        rot_y = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]], dtype=np.float32)
        rot_x = np.array([[1, 0, 0], [0, cp, -sp], [0, sp, cp]], dtype=np.float32)
        R = rot_x @ rot_y

        p_rot = (pos @ R.T)
        n_rot = (norm @ R.T)

        min_y, max_y = pos[:, 1].min(), pos[:, 1].max()
        mid_y = 0.5 * (min_y + max_y)
        mid_z = 0.5 * (pos[:, 2].min() + pos[:, 2].max())
        p_c = pos - np.array([0.0, mid_y, mid_z], dtype=np.float32)
        p_rot = p_c @ R.T

        scale = 240.0
        sx = (p_rot[:, 0] * scale + W * 0.5)
        sy_img = (-p_rot[:, 1] * scale + H * 0.52)
        sz = p_rot[:, 2]

        # Painter's algorithm sorted back-to-front by triangle centroid Z
        tri_z = sz[tris].mean(axis=1)
        order = np.argsort(tri_z)

        canvas = np.full((H, W, 3), bg, dtype=np.uint8)
        img = Image.fromarray(canvas, mode="RGB")
        draw = ImageDraw.Draw(img)

        light_dir = np.array([0.45, 0.55, 0.70], dtype=np.float32)
        light_dir /= np.linalg.norm(light_dir)

        u_idx = np.clip((uv[:, 0] * 1023).astype(np.int32), 0, 1023)
        v_idx = np.clip((uv[:, 1] * 1023).astype(np.int32), 0, 1023)
        tex_v = albedo[v_idx, u_idx]
        em_v = emissive[v_idx, u_idx]

        # Backface cull in rotated view (cam looks down -Z, front faces have normal Z > 0)
        v0 = p_rot[tris[:, 0]]
        v1 = p_rot[tris[:, 1]]
        v2 = p_rot[tris[:, 2]]
        fn = np.cross(v1 - v0, v2 - v0)
        visible = fn[:, 2] > 0

        for t_i in order:
            if not visible[t_i]:
                continue
            i0, i1, i2 = tris[t_i]
            pts = [(float(sx[i0]), float(sy_img[i0])), (float(sx[i1]), float(sy_img[i1])), (float(sx[i2]), float(sy_img[i2]))]
            col = (tex_v[i0, :3] + tex_v[i1, :3] + tex_v[i2, :3]) / 3.0
            em_c = (em_v[i0] + em_v[i1] + em_v[i2]) / 3.0
            n_avg = (n_rot[i0] + n_rot[i1] + n_rot[i2])
            n_len = float(np.linalg.norm(n_avg))
            if n_len > 1e-5:
                n_avg /= n_len
            ndotl = max(0.0, float(np.dot(n_avg, light_dir)))
            if dark_mode:
                shaded = col * (0.14 + 0.10 * ndotl) + em_c[:3] * (em_c[3] * 1.15)
            else:
                shaded = col * (0.58 + 0.52 * ndotl) + em_c[:3] * (em_c[3] * 0.25)
            rgb_u8 = tuple(int(np.clip(c * 255.0, 0, 255)) for c in shaded)
            draw.polygon(pts, fill=rgb_u8)

        draw.text((14, 12), title, fill=(230, 210, 255))
        return img

    p1 = raster_view(-90.0, 0.0, False, "1. Side Face (3D Mesh)")
    p2 = raster_view(-55.0, 14.0, False, "2. 3/4 Angled 3D Relief")
    p3 = raster_view(0.0, 0.0, False, "3. Spine & Edge Profile (0 deg)")
    p4 = raster_view(-72.0, 8.0, True, "4. Dark Mode Emissive Glow", bg=(6, 4, 12))

    sheet = Image.new("RGB", (480 * 4, 620), (12, 12, 16))
    sheet.paste(p1, (0, 0))
    sheet.paste(p2, (480, 0))
    sheet.paste(p3, (960, 0))
    sheet.paste(p4, (1440, 0))
    OUT_PREVIEW.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(OUT_PREVIEW)


def main() -> None:
    sq_img, (ox, oy, x1, y1), side = load_square_artwork(SRC_IMAGE)
    rgb_sq = np.array(sq_img, dtype=np.uint8)
    mask_sq = build_clean_silhouette(rgb_sq)

    albedo_path, emissive_path = generate_4k_textures(sq_img, mask_sq)

    # Crop tight bounding box around scythe for sampling grid (160 x ~240 -> ~34k crisp tris)
    ys, xs = np.where(mask_sq)
    pad = 4
    bx0 = max(0, int(xs.min()) - pad)
    by0 = max(0, int(ys.min()) - pad)
    bx1 = min(side, int(xs.max()) + pad + 1)
    by1 = min(side, int(ys.max()) + pad + 1)

    rgb_crop_full = rgb_sq[by0:by1, bx0:bx1]
    mask_crop_full = mask_sq[by0:by1, bx0:bx1]

    gw = 160
    gh = int(round(gw * (by1 - by0) / float(bx1 - bx0)))

    # Resample RGB and smooth SDF onto (gh, gw) grid cleanly
    sdf_sq = ndimage.distance_transform_edt(mask_sq) - ndimage.distance_transform_edt(~mask_sq)
    sdf_sq = ndimage.gaussian_filter(sdf_sq, sigma=0.55)
    sdf_crop_full = sdf_sq[by0:by1, bx0:bx1]

    y_samples = np.linspace(0, rgb_crop_full.shape[0] - 1, gh)
    x_samples = np.linspace(0, rgb_crop_full.shape[1] - 1, gw)
    yi = np.round(y_samples).astype(np.int32)
    xi = np.round(x_samples).astype(np.int32)

    rgb_grid = rgb_crop_full[np.ix_(yi, xi)]
    mask_grid = mask_crop_full[np.ix_(yi, xi)]

    scale_factor = float(gw - 1) / float(max(bx1 - bx0 - 1, 1))
    sdf_grid = ndimage.map_coordinates(sdf_crop_full, np.meshgrid(y_samples, x_samples, indexing="ij"), order=1) * scale_factor

    heightfield, grip_x, grip_y = compute_sculpted_heightfield(rgb_grid, mask_grid, sdf_grid)

    # Initial world scale, then normalize exact total height to 2.20 blocks
    world_scale = 2.20 / float(max(gh - 1, 1))
    uv_x0 = bx0 / float(side)
    uv_y0 = by0 / float(side)
    uv_dx = (bx1 - bx0 - 1) / float(side * max(gw - 1, 1))
    uv_dy = (by1 - by0 - 1) / float(side * max(gh - 1, 1))

    pos, norm, uv, tris = build_watertight_mesh(
        sdf_grid, heightfield, uv_x0, uv_y0, uv_dx, uv_dy, grip_x, grip_y, world_scale
    )
    current_height = float(pos[:, 1].max() - pos[:, 1].min())
    if current_height > 1e-5:
        pos *= np.float32(2.20 / current_height)

    bin_path = OUT_MODEL_DIR / "necromancy_scythe_mesh.bin"
    write_binary_mesh(bin_path, pos, norm, uv, tris)
    write_obj(OUT_OBJ, pos, norm, uv, tris)
    render_preview(pos, norm, uv, tris, albedo_path, emissive_path)

    print(f"Albedo 4K:   {albedo_path} ({os.path.getsize(albedo_path):,} bytes)")
    print(f"Emissive 4K: {emissive_path} ({os.path.getsize(emissive_path):,} bytes)")
    print(f"Binary Mesh: {bin_path} ({os.path.getsize(bin_path):,} bytes)")
    print(f"Vertices:    {len(pos):,}  Triangles: {len(tris):,}")
    print(
        f"Bounds X: [{pos[:,0].min():.4f}, {pos[:,0].max():.4f}] "
        f"Y: [{pos[:,1].min():.4f}, {pos[:,1].max():.4f}] "
        f"Z: [{pos[:,2].min():.4f}, {pos[:,2].max():.4f}]"
    )
    print(f"Preview:     {OUT_PREVIEW}")


if __name__ == "__main__":
    main()
