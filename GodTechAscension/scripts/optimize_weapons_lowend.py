import os
import struct
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

GT_MODELS = r"e:\gravity mod\GodTechAscension\src\main\resources\assets\godtechascension\models\item"
GT_TEX = r"e:\gravity mod\GodTechAscension\src\main\resources\assets\godtechascension\textures\item"
PREVIEW_DIR = r"C:\Users\rafer\.gemini\antigravity\brain\7495e822-3c92-44e0-b8c2-0dcc0f8ec0a2\scratch"


def load_mesh(bin_path):
    with open(bin_path, "rb") as f:
        magic, vc, tc = struct.unpack(">iii", f.read(12))
        assert magic == -3, f"Expected magic -3 in {bin_path}, got {magic}"
        verts = np.frombuffer(f.read(vc * 32), dtype=">f4").reshape(vc, 8).astype(np.float64)
        tris = np.frombuffer(f.read(tc * 12), dtype=">i4").reshape(tc, 3).astype(np.int32)
    return verts, tris


def render_gui_icon(pos, tris, uv, base_im, em_im, rot_xyz_deg, out_path, supersample=2):
    size = 128 * supersample
    base_arr = np.asarray(base_im.convert("RGBA"), dtype=np.float32) / 255.0
    bw, bh = base_im.size
    if em_im is not None:
        em_arr = np.asarray(em_im.convert("RGBA"), dtype=np.float32) / 255.0
        ew, eh = em_im.size
    else:
        em_arr = None

    rx, ry, rz = [np.deg2rad(a) for a in rot_xyz_deg]
    cx, sx = np.cos(rx), np.sin(rx)
    cy, sy = np.cos(ry), np.sin(ry)
    cz, sz = np.cos(rz), np.sin(rz)
    Rx = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]], dtype=np.float64)
    Ry = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]], dtype=np.float64)
    Rz = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]], dtype=np.float64)
    R = Rx @ Ry @ Rz

    rp = (pos - (pos.min(0) + pos.max(0)) * 0.5) @ R.T
    mn, mx = rp.min(0), rp.max(0)
    span = max(float(mx[0] - mn[0]), float(mx[1] - mn[1]), 1e-5)
    ctr = (mn + mx) * 0.5
    sc = (size * 0.86) / span
    ox = size * 0.5
    oy = size * 0.5

    p0 = rp[tris[:, 0]]
    p1 = rp[tris[:, 1]]
    p2 = rp[tris[:, 2]]
    fn = np.cross(p1 - p0, p2 - p0)
    fn /= np.maximum(np.linalg.norm(fn, axis=1, keepdims=True), 1e-8)
    t_ctr = (p0 + p1 + p2) / 3.0
    ld = np.array([0.35, 0.55, 0.78], dtype=np.float64)
    ld /= np.linalg.norm(ld)

    t_uv = (uv[tris[:, 0]] + uv[tris[:, 1]] + uv[tris[:, 2]]) / 3.0
    cu = np.clip((t_uv[:, 0] * (bw - 1)).astype(np.int32), 0, bw - 1)
    cv = np.clip((t_uv[:, 1] * (bh - 1)).astype(np.int32), 0, bh - 1)
    base_rgb = base_arr[cv, cu, :3]
    base_a = base_arr[cv, cu, 3]

    if em_arr is not None:
        eu = np.clip((t_uv[:, 0] * (ew - 1)).astype(np.int32), 0, ew - 1)
        ev = np.clip((t_uv[:, 1] * (eh - 1)).astype(np.int32), 0, eh - 1)
        em_rgb = em_arr[ev, eu, :3]
        em_a = em_arr[ev, eu, 3]
    else:
        em_rgb = np.zeros_like(base_rgb)
        em_a = np.zeros(len(tris), dtype=np.float32)

    canvas = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    draw = ImageDraw.Draw(canvas)
    for ti in np.argsort(t_ctr[:, 2]):
        if base_a[ti] < 0.15 and em_a[ti] < 0.15:
            continue
        shade = 0.52 + 0.48 * abs(float(np.dot(fn[ti], ld)))
        rgb = np.clip(base_rgb[ti] * shade + em_rgb[ti] * em_a[ti] * 1.15, 0.0, 1.0)
        col = (int(rgb[0] * 255), int(rgb[1] * 255), int(rgb[2] * 255), 255)
        pts = [
            (ox + (rp[tris[ti, k], 0] - ctr[0]) * sc, oy - (rp[tris[ti, k], 1] - ctr[1]) * sc)
            for k in range(3)
        ]
        draw.polygon(pts, fill=col)

    icon = canvas.resize((128, 128), Image.Resampling.LANCZOS)
    icon.save(out_path, optimize=True)
    return icon


def main():
    print("=== 1. Resizing Empire Axe Textures (2048 -> Crisp 1024x1024), Keeping Delta Axe at 1024x1024 ===")
    for fn in ("empire_axe_3d.png", "empire_axe_3d_emissive.png"):
        p = os.path.join(GT_TEX, fn)
        im = Image.open(p).convert("RGBA")
        if im.size != (1024, 1024):
            im = im.resize((1024, 1024), Image.Resampling.LANCZOS)
            im = im.filter(ImageFilter.UnsharpMask(radius=1.0, percent=70, threshold=2))
            im.save(p, optimize=True)
        print(f"  {fn}: {im.size}, {os.path.getsize(p):,} bytes")

    for fn in ("delta_axe_3d.png", "delta_axe_3d_emissive.png"):
        p = os.path.join(GT_TEX, fn)
        im = Image.open(p)
        print(f"  {fn} (untouched): {im.size}, {os.path.getsize(p):,} bytes")

    print("\n=== 2. Rendering Sharp Baked 128x128 GUI Icons from Watertight Meshes (NO Decimation!) ===")
    specs = [
        ("delta_axe_mesh.bin", "delta_axe_gui.png", "delta_axe_3d.png", "delta_axe_3d_emissive.png", (8, 72, -38)),
        ("empire_axe_mesh.bin", "empire_axe_gui.png", "empire_axe_3d.png", "empire_axe_3d_emissive.png", (8, 72, -38)),
        ("plasma_railgun_mesh.bin", "plasma_railgun_gui.png", "plasma_railgun_3d.png", "plasma_railgun_3d_emissive.png", (16, 128, 0)),
        ("god_sword_mesh.bin", "god_sword_gui.png", "god_sword_3d.png", None, (0, 28, -42)),
        ("god_pickaxe_mesh.bin", "god_pickaxe_gui.png", "god_pickaxe_3d.png", None, (10, 65, -35)),
    ]

    icons = []
    for mesh_fn, gui_fn, base_fn, em_fn, rot_deg in specs:
        mpath = os.path.join(GT_MODELS, mesh_fn)
        verts, tris = load_mesh(mpath)
        base_im = Image.open(os.path.join(GT_TEX, base_fn)).convert("RGBA")
        em_im = Image.open(os.path.join(GT_TEX, em_fn)).convert("RGBA") if em_fn else None

        gui_path = os.path.join(GT_TEX, gui_fn)
        icon = render_gui_icon(verts[:, :3], tris, verts[:, 6:8], base_im, em_im, rot_deg, gui_path)
        icons.append((gui_fn.replace("_gui.png", ""), icon))
        print(f"  {gui_fn}: 128x128 ({os.path.getsize(gui_path):,} bytes) from watertight {len(tris)} tris")

    sheet = Image.new("RGBA", (128 * len(icons), 156), (32, 34, 42, 255))
    draw = ImageDraw.Draw(sheet)
    for i, (label, ic) in enumerate(icons):
        sheet.paste(ic, (i * 128, 24), ic)
        draw.text((i * 128 + 8, 4), label, fill=(235, 235, 240, 255))
    os.makedirs(PREVIEW_DIR, exist_ok=True)
    sheet_path = os.path.join(PREVIEW_DIR, "godtech_gui_icons_preview.png")
    sheet.save(sheet_path)
    print(f"\nSaved GUI icon preview sheet: {sheet_path}")


if __name__ == "__main__":
    main()
