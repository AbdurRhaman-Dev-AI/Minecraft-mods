import io
import json
import os
import struct
import numpy as np
from PIL import Image, ImageDraw

DELTA_GLB = r"C:\Users\rafer\.gemini\antigravity\brain\7495e822-3c92-44e0-b8c2-0dcc0f8ec0a2\.user_uploaded\media_1797279328477_706345e8.glb"
EMPIRE_GLB = r"C:\Users\rafer\.gemini\antigravity\brain\7495e822-3c92-44e0-b8c2-0dcc0f8ec0a2\.user_uploaded\media_1797279328758_50f19794.glb"

MOD_ASSETS = r"e:\gravity mod\GodTechAscension\src\main\resources\assets\godtechascension"
MODELS_DIR = os.path.join(MOD_ASSETS, "models", "item")
TEXTURES_DIR = os.path.join(MOD_ASSETS, "textures", "item")
PREVIEW_DIR = r"C:\Users\rafer\.gemini\antigravity\brain\7495e822-3c92-44e0-b8c2-0dcc0f8ec0a2\scratch"

MAGIC_HEADER = -3


def load_glb(path):
    with open(path, "rb") as f:
        data = f.read()
    off = 12
    gltf, bin_chunk = None, b""
    while off < len(data):
        clen, ctype = struct.unpack_from("<II", data, off)
        chunk = data[off + 8 : off + 8 + clen]
        off += 8 + clen
        if ctype == 0x4E4F534A:
            gltf = json.loads(chunk.decode("utf-8"))
        elif ctype == 0x004E4942:
            bin_chunk = chunk
    return gltf, bin_chunk


def read_acc(gltf, bin_chunk, ai):
    acc = gltf["accessors"][ai]
    bv = gltf["bufferViews"][acc["bufferView"]]
    bo = bv.get("byteOffset", 0) + acc.get("byteOffset", 0)
    ctype = acc["componentType"]
    dt = {
        5120: np.int8,
        5121: np.uint8,
        5122: np.int16,
        5123: np.uint16,
        5125: np.uint32,
        5126: np.float32,
    }[ctype]
    ncomp = {"SCALAR": 1, "VEC2": 2, "VEC3": 3, "VEC4": 4, "MAT4": 16}[acc["type"]]
    stride = bv.get("byteStride", np.dtype(dt).itemsize * ncomp)
    raw = bin_chunk[bo : bo + stride * acc["count"]]
    arr = np.ndarray(
        (acc["count"], ncomp), dtype=dt, buffer=raw, strides=(stride, np.dtype(dt).itemsize)
    )
    arr = arr.copy()
    if acc.get("normalized", False) and dt != np.float32:
        info = np.iinfo(dt)
        arr = arr.astype(np.float32) / float(info.max)
    return arr


def load_glb_image(gltf, bin_chunk, img_idx):
    bv = gltf["bufferViews"][gltf["images"][img_idx]["bufferView"]]
    bo = bv.get("byteOffset", 0)
    bl = bv["byteLength"]
    return Image.open(io.BytesIO(bin_chunk[bo : bo + bl]))


def node_mat(n):
    if "matrix" in n:
        return np.array(n["matrix"], dtype=np.float64).reshape(4, 4).T
    M = np.eye(4)
    if "translation" in n:
        T = np.eye(4)
        T[:3, 3] = n["translation"]
        M = M @ T
    if "rotation" in n:
        x, y, z, w = n["rotation"]
        R = np.array(
            [
                [1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w), 0],
                [2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w), 0],
                [2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y), 0],
                [0, 0, 0, 1],
            ],
            dtype=np.float64,
        )
        M = M @ R
    if "scale" in n:
        M = M @ np.diag(list(n["scale"]) + [1.0])
    return M


def compute_world_matrices(gltf, nodes):
    world = {}

    def walk(idx, parent):
        W = parent @ node_mat(nodes[idx])
        world[idx] = W
        for c in nodes[idx].get("children", []):
            walk(c, W)

    for r in gltf["scenes"][0]["nodes"]:
        walk(r, np.eye(4))
    return world


def write_weapon_bin(path, verts, tris):
    assert verts.shape[1] == 8
    assert tris.shape[1] == 3
    assert np.all(np.isfinite(verts)), "Non-finite vertex data!"
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as f:
        f.write(struct.pack(">iii", MAGIC_HEADER, len(verts), len(tris)))
        f.write(verts.astype(">f4").tobytes())
        f.write(tris.astype(">i4").tobytes())


def decimate_mesh(verts, tris, cell_size):
    pos = verts[:, :3]
    uv = verts[:, 6:8]
    qpos = np.floor(pos / cell_size).astype(np.int64)
    quv = np.floor(np.clip(uv, 0.0, 1.0) * 64.0).astype(np.int64)
    keys = np.hstack([qpos, quv])
    # Pack keys cleanly into void bytes view for fast vectorized unique
    keys_c = np.ascontiguousarray(keys)
    view = keys_c.view(np.dtype((np.void, keys_c.dtype.itemsize * keys_c.shape[1])))
    _, unique_idx, inverse = np.unique(view, return_index=True, return_inverse=True)
    inverse = inverse.ravel()
    n_clusters = len(unique_idx)

    # Remap triangles first and filter degenerate/duplicate triangles
    new_tris = inverse[tris]
    valid = (
        (new_tris[:, 0] != new_tris[:, 1])
        & (new_tris[:, 1] != new_tris[:, 2])
        & (new_tris[:, 2] != new_tris[:, 0])
    )
    new_tris = new_tris[valid]
    # Remove exact duplicate sorted-vertex triangles to cut overdraw
    sorted_t = np.sort(new_tris, axis=1)
    sorted_c = np.ascontiguousarray(sorted_t)
    tview = sorted_c.view(np.dtype((np.void, sorted_c.dtype.itemsize * 3)))
    _, t_uniq = np.unique(tview, return_index=True)
    new_tris = new_tris[np.sort(t_uniq)]

    # Re-index only used clusters and average attributes
    used_verts, compact_tris = np.unique(new_tris.ravel(), return_inverse=True)
    compact_tris = compact_tris.reshape(-1, 3)

    sums = np.zeros((n_clusters, 8), dtype=np.float64)
    counts = np.bincount(inverse, minlength=n_clusters).astype(np.float64)
    for col in range(8):
        sums[:, col] = np.bincount(inverse, weights=verts[:, col], minlength=n_clusters)
    avg = sums / np.maximum(counts[:, None], 1.0)
    # Renormalize averaged normals
    norms = np.linalg.norm(avg[:, 3:6], axis=1, keepdims=True)
    avg[:, 3:6] = avg[:, 3:6] / np.maximum(norms, 1e-6)
    avg = avg[used_verts]
    return avg.astype(np.float32), compact_tris.astype(np.int32)


def render_textured_preview(verts, tris, tex_img, emissive_img, out_path, title):
    tex = np.asarray(tex_img.convert("RGBA"), dtype=np.float32) / 255.0
    em = np.asarray(emissive_img.convert("RGBA"), dtype=np.float32) / 255.0
    th, tw = tex.shape[:2]

    pos = verts[:, :3]
    uv = verts[:, 6:8]
    mn, mx = pos.min(0), pos.max(0)
    ctr = (mn + mx) * 0.5
    span = max((mx - mn).max(), 1e-5)

    # Sample centroids of triangles for fast clean painter's algorithm preview (Front X-Y & Side Z-Y)
    p0 = pos[tris[:, 0]]
    p1 = pos[tris[:, 1]]
    p2 = pos[tris[:, 2]]
    tri_ctr = (p0 + p1 + p2) / 3.0
    tri_uv = (uv[tris[:, 0]] + uv[tris[:, 1]] + uv[tris[:, 2]]) / 3.0
    face_n = np.cross(p1 - p0, p2 - p0)
    fn_len = np.linalg.norm(face_n, axis=1, keepdims=True)
    face_n = face_n / np.maximum(fn_len, 1e-6)

    u_px = np.clip((tri_uv[:, 0] * (tw - 1)).astype(np.int32), 0, tw - 1)
    v_px = np.clip((tri_uv[:, 1] * (th - 1)).astype(np.int32), 0, th - 1)
    base_rgb = tex[v_px, u_px, :3]
    em_rgba = em[v_px, u_px]
    col_rgb = np.clip(base_rgb * 0.85 + em_rgba[:, :3] * em_rgba[:, 3:4] * 1.1, 0.0, 1.0)

    canvas = Image.new("RGB", (800, 420), (22, 24, 30))
    draw = ImageDraw.Draw(canvas)

    # 2 views: Front (+Z -> camera, X horizontal, Y vertical), Side (+X -> camera, -Z horizontal, Y vertical)
    views = [
        ("Front (+Z to cam, blade width along X/Z)", 0, 1, 2, 1.0),
        ("Side (+X to cam, -Z forward is LEFT)", 2, 1, 0, 1.0),
    ]
    for vi, (vname, ax, ay, depth_ax, sign_x) in enumerate(views):
        ox = vi * 400 + 200
        oy = 220
        scale = 310.0 / span
        draw.text((vi * 400 + 10, 8), f"{title} - {vname}", fill=(230, 230, 230))
        # Draw origin crosshair (grip Y=0)
        gy = int(oy - (0.0 - ctr[ay]) * scale)
        gx = int(ox + sign_x * (0.0 - ctr[ax]) * scale)
        draw.line([(vi * 400 + 20, gy), ((vi + 1) * 400 - 20, gy)], fill=(80, 140, 220), width=1)
        draw.line([(gx, 35), (gx, 405)], fill=(80, 140, 220), width=1)

        order = np.argsort(tri_ctr[:, depth_ax])
        light_dir = np.array([0.35, 0.55, 0.75], dtype=np.float32)
        light_dir /= np.linalg.norm(light_dir)
        for ti in order:
            shade = 0.45 + 0.55 * abs(float(np.dot(face_n[ti], light_dir)))
            rgb = tuple(int(np.clip(c * shade * 255.0, 0, 255)) for c in col_rgb[ti])
            pts2d = []
            for k in range(3):
                vp = pos[tris[ti, k]]
                sx = ox + sign_x * (vp[ax] - ctr[ax]) * scale
                sy = oy - (vp[ay] - ctr[ay]) * scale
                pts2d.append((sx, sy))
            draw.polygon(pts2d, fill=rgb)

    os.makedirs(os.path.dirname(out_path), exist_ok=True)
    canvas.save(out_path)


def convert_delta_axe():
    print("--- Converting Delta Axe ---")
    gltf, bin_chunk = load_glb(DELTA_GLB)
    nodes = gltf["nodes"]
    world = compute_world_matrices(gltf, nodes)

    all_verts = []
    all_tris = []
    v_offset = 0

    for ni, n in enumerate(nodes):
        if "mesh" not in n:
            continue
        W = world[ni]
        Nmat = np.linalg.inv(W[:3, :3]).T
        p = gltf["meshes"][n["mesh"]]["primitives"][0]
        pos = read_acc(gltf, bin_chunk, p["attributes"]["POSITION"]).astype(np.float64)
        norm = read_acc(gltf, bin_chunk, p["attributes"]["NORMAL"]).astype(np.float64)
        uv = read_acc(gltf, bin_chunk, p["attributes"]["TEXCOORD_0"]).astype(np.float64)
        idx = read_acc(gltf, bin_chunk, p["indices"]).ravel().astype(np.int32)

        ph = np.hstack([pos, np.ones((len(pos), 1))])
        wpos = (ph @ W.T)[:, :3]
        wnorm = norm @ Nmat.T
        wnorm /= np.maximum(np.linalg.norm(wnorm, axis=1, keepdims=True), 1e-6)

        print(
            f"Delta mesh {n['mesh']} raw uv min={uv.min(0).round(3)} max={uv.max(0).round(3)} tris={len(idx)//3}"
        )

        # Transform into Minecraft weapon frame:
        # Rotate +90° around Y: (x, y, z) -> (z, y, -x), det=+1 (blade spans -Z..+Z, thin along X)
        rpos = np.column_stack([wpos[:, 2], wpos[:, 1], -wpos[:, 0]])
        rnorm = np.column_stack([wnorm[:, 2], wnorm[:, 1], -wnorm[:, 0]])

        verts = np.hstack([rpos, rnorm, uv]).astype(np.float32)
        tris = idx.reshape(-1, 3) + v_offset
        all_verts.append(verts)
        all_tris.append(tris)
        v_offset += len(verts)

    verts = np.vstack(all_verts)
    tris = np.vstack(all_tris)

    # Center X/Z at 0 and grip handle Y at 23.0 -> 0.0, uniform scale to 1.50 blocks tall
    raw_min_y = verts[:, 1].min()
    raw_max_y = verts[:, 1].max()
    height = raw_max_y - raw_min_y
    scale = 1.50 / height
    mid_x = (verts[:, 0].min() + verts[:, 0].max()) * 0.5
    mid_z = (verts[:, 2].min() + verts[:, 2].max()) * 0.5
    grip_y = raw_min_y + 23.0  # handle grip position in raw units (0..97.7)

    verts[:, 0] = (verts[:, 0] - mid_x) * scale
    verts[:, 1] = (verts[:, 1] - grip_y) * scale
    verts[:, 2] = (verts[:, 2] - mid_z) * scale

    print(f"Delta pre-decimate: verts={len(verts)} tris={len(tris)} min={verts[:,:3].min(0).round(3)} max={verts[:,:3].max(0).round(3)}")

    # Search clustering cell size so triangles fall cleanly in [10500, 15500]
    best_v, best_t = verts, tris
    best_diff = 1e9
    for cell in np.linspace(0.010, 0.028, 19):
        dv, dt = decimate_mesh(verts, tris, float(cell))
        diff = abs(len(dt) - 13000)
        if 10000 <= len(dt) <= 16500 and diff < best_diff:
            best_diff = diff
            best_v, best_t = dv, dt

    print(f"Delta final: verts={len(best_v)} tris={len(best_t)} min={best_v[:,:3].min(0).round(3)} max={best_v[:,:3].max(0).round(3)}")
    write_weapon_bin(os.path.join(MODELS_DIR, "delta_axe_mesh.bin"), best_v, best_t)

    # Save albedo + generated emissive mask for Delta Axe
    base_img = load_glb_image(gltf, bin_chunk, 0).convert("RGBA")
    os.makedirs(TEXTURES_DIR, exist_ok=True)
    base_img.save(os.path.join(TEXTURES_DIR, "delta_axe_3d.png"))

    arr = np.asarray(base_img, dtype=np.float32)
    r, g, b = arr[:, :, 0], arr[:, :, 1], arr[:, :, 2]
    # Toxic neon green blades/veins OR bright cyan energy conduits
    green_score = np.clip((g - np.maximum(r, b) * 1.15 - 12.0) / 45.0, 0.0, 1.0) * np.clip((g - 95.0) / 70.0, 0.0, 1.0)
    cyan_score = np.clip((np.minimum(g, b) - r * 1.35 - 10.0) / 40.0, 0.0, 1.0) * np.clip((b - 110.0) / 70.0, 0.0, 1.0)
    mask = np.maximum(green_score, cyan_score)
    em_arr = np.zeros_like(arr)
    em_arr[:, :, :3] = np.clip(arr[:, :, :3] * 1.18, 0.0, 255.0)
    em_arr[:, :, 3] = np.clip(mask * 255.0, 0.0, 255.0)
    em_img = Image.fromarray(em_arr.astype(np.uint8), "RGBA")
    em_img.save(os.path.join(TEXTURES_DIR, "delta_axe_3d_emissive.png"))

    render_textured_preview(
        best_v,
        best_t,
        base_img,
        em_img,
        os.path.join(PREVIEW_DIR, "delta_axe_final_preview.png"),
        "Delta Axe",
    )


def build_empire_atlas(gltf, bin_chunk):
    atlas_size = 2048
    tile_size = 640
    step = 680
    margin = 16
    pad = 8
    slots = [(0, 0), (1, 0), (2, 0), (0, 1), (1, 1)]

    atlas = Image.new("RGBA", (atlas_size, atlas_size), (0, 0, 0, 255))
    em_atlas = Image.new("RGBA", (atlas_size, atlas_size), (0, 0, 0, 0))

    def paste_with_pad(dst_img, src_tile, tx, ty):
        # Paste center tile + edge extrusion padding to avoid mipmap bleeding
        dst_img.paste(src_tile, (tx, ty))
        top = src_tile.crop((0, 0, tile_size, 1)).resize((tile_size, pad))
        bot = src_tile.crop((0, tile_size - 1, tile_size, tile_size)).resize((tile_size, pad))
        lft = src_tile.crop((0, 0, 1, tile_size)).resize((pad, tile_size))
        rgt = src_tile.crop((tile_size - 1, 0, tile_size, tile_size)).resize((pad, tile_size))
        dst_img.paste(top, (tx, ty - pad))
        dst_img.paste(bot, (tx, ty + tile_size))
        dst_img.paste(lft, (tx - pad, ty))
        dst_img.paste(rgt, (tx + tile_size, ty))

    # Material 0: vein_pump (img 0, factor 0.5)
    # Material 1: clamp (img 2, factor 0.5)
    # Material 2: material (img 4, factor 0.5)
    # Material 3: c_rift_fire_axe (img 6 base, img 7 emissive)
    # Material 4: healthkit_gel (img 9 LA base, img 10 RGB emissive)
    mat_configs = [
        (0, None, 0.65),
        (2, None, 0.65),
        (4, None, 0.65),
        (6, 7, 1.0),
        (9, 10, 1.0),
    ]

    for mi, (base_i, em_i, factor) in enumerate(mat_configs):
        col, row = slots[mi]
        tx = col * step + margin
        ty = row * step + margin

        im = load_glb_image(gltf, bin_chunk, base_i).convert("RGBA").resize((tile_size, tile_size), Image.Resampling.BILINEAR)
        arr = np.asarray(im, dtype=np.float32)
        if mi == 4:
            # Gel vial base: tint luminance with glowing volcanic magma orange-red
            lum = arr[:, :, 0:1] / 255.0
            em_src = load_glb_image(gltf, bin_chunk, em_i).convert("RGBA").resize((tile_size, tile_size), Image.Resampling.BILINEAR)
            em_rgb = np.asarray(em_src, dtype=np.float32)[:, :, :3]
            arr[:, :, :3] = np.clip(em_rgb * 0.9 + lum * np.array([255.0, 120.0, 30.0]) * 0.35, 0.0, 255.0)
            arr[:, :, 3] = 255.0
        else:
            arr[:, :, :3] = np.clip(arr[:, :, :3] * factor, 0.0, 255.0)
            arr[:, :, 3] = 255.0
        paste_with_pad(atlas, Image.fromarray(arr.astype(np.uint8), "RGBA"), tx, ty)

        if em_i is not None:
            em_im = load_glb_image(gltf, bin_chunk, em_i).convert("RGBA").resize((tile_size, tile_size), Image.Resampling.BILINEAR)
            earr = np.asarray(em_im, dtype=np.float32)
            bright = earr[:, :, :3].max(axis=2)
            # Only glowing bright areas emit; dark housing gets alpha=0
            ealpha = np.clip((bright - 28.0) / 80.0, 0.0, 1.0) * 255.0
            earr[:, :, :3] = np.clip(earr[:, :, :3] * 1.15, 0.0, 255.0)
            earr[:, :, 3] = ealpha
            paste_with_pad(em_atlas, Image.fromarray(earr.astype(np.uint8), "RGBA"), tx, ty)

    return atlas, em_atlas, slots, atlas_size, tile_size, step, margin


def remap_uvs_to_tile(uv, tris, slot, atlas_size, tile_size, step, margin):
    col, row = slot
    tx = col * step + margin
    ty = row * step + margin

    u0 = float(uv[:, 0].min())
    u1 = float(uv[:, 0].max())
    v0 = float(uv[:, 1].min())
    v1 = float(uv[:, 1].max())

    # If all vertices are inside [0, 1] (within tiny eps), clamp; otherwise wrap triangle-preservingly if needed
    out_uv = uv.copy()
    if u0 >= -0.02 and u1 <= 1.02 and v0 >= -0.02 and v1 <= 1.02:
        out_uv = np.clip(out_uv, 0.002, 0.998)
    else:
        # Per-triangle unwrap into [0, 1] using triangle integer floor shift where possible
        out_uv = np.mod(out_uv, 1.0)
        out_uv = np.clip(out_uv, 0.002, 0.998)

    atlas_u = (tx + out_uv[:, 0] * tile_size) / float(atlas_size)
    atlas_v = (ty + out_uv[:, 1] * tile_size) / float(atlas_size)
    return np.column_stack([atlas_u, atlas_v])


def convert_empire_axe():
    print("--- Converting Empire Axe ---")
    gltf, bin_chunk = load_glb(EMPIRE_GLB)
    nodes = gltf["nodes"]

    # Apply animations[0] frame 0 so the volcanic axe head aligns cleanly onto the handle!
    for ch in gltf["animations"][0]["channels"]:
        s = gltf["animations"][0]["samplers"][ch["sampler"]]
        val = read_acc(gltf, bin_chunk, s["output"])[0].tolist()
        nodes[ch["target"]["node"]][ch["target"]["path"]] = val

    world = compute_world_matrices(gltf, nodes)
    atlas, em_atlas, slots, atlas_size, tile_size, step, margin = build_empire_atlas(gltf, bin_chunk)

    skin = gltf["skins"][0]
    ibm = read_acc(gltf, bin_chunk, skin["inverseBindMatrices"]).reshape(-1, 4, 4).transpose(0, 2, 1)
    jmats = [world[j] @ ibm[k] for k, j in enumerate(skin["joints"])]
    jn_mats = [np.linalg.inv(M[:3, :3]).T for M in jmats]

    all_verts = []
    all_tris = []
    v_offset = 0

    for ni, n in enumerate(nodes):
        if "mesh" not in n:
            continue
        p = gltf["meshes"][n["mesh"]]["primitives"][0]
        mat_idx = p["material"]
        pos = read_acc(gltf, bin_chunk, p["attributes"]["POSITION"]).astype(np.float64)
        norm = read_acc(gltf, bin_chunk, p["attributes"]["NORMAL"]).astype(np.float64)
        uv = read_acc(gltf, bin_chunk, p["attributes"]["TEXCOORD_0"]).astype(np.float64)
        idx = read_acc(gltf, bin_chunk, p["indices"]).ravel().astype(np.int32)

        ph = np.hstack([pos, np.ones((len(pos), 1))])
        if "skin" in n:
            joints = read_acc(gltf, bin_chunk, p["attributes"]["JOINTS_0"])
            weights = read_acc(gltf, bin_chunk, p["attributes"]["WEIGHTS_0"]).astype(np.float64)
            wpos = np.zeros_like(pos)
            wnorm = np.zeros_like(norm)
            for k in range(4):
                w = weights[:, k : k + 1]
                j = joints[:, k]
                for ji in np.unique(j):
                    mask = j == ji
                    wpos[mask] += w[mask] * (ph[mask] @ jmats[ji].T)[:, :3]
                    wnorm[mask] += w[mask] * (norm[mask] @ jn_mats[ji].T)
        else:
            W = world[ni]
            Nmat = np.linalg.inv(W[:3, :3]).T
            wpos = (ph @ W.T)[:, :3]
            wnorm = norm @ Nmat.T

        wnorm /= np.maximum(np.linalg.norm(wnorm, axis=1, keepdims=True), 1e-6)
        print(
            f"Empire mesh {n['mesh']} mat {mat_idx} uv min={uv.min(0).round(3)} max={uv.max(0).round(3)} tris={len(idx)//3}"
        )

        # Rotate 180 deg around Y: (x, y, z) -> (-x, y, -z), det=+1 -> volcanic blade faces -Z forward!
        rpos = np.column_stack([-wpos[:, 0], wpos[:, 1], -wpos[:, 2]])
        rnorm = np.column_stack([-wnorm[:, 0], wnorm[:, 1], -wnorm[:, 2]])

        tris = idx.reshape(-1, 3)
        mapped_uv = remap_uvs_to_tile(uv, tris, slots[mat_idx], atlas_size, tile_size, step, margin)

        verts = np.hstack([rpos, rnorm, mapped_uv]).astype(np.float32)
        all_verts.append(verts)
        all_tris.append(tris + v_offset)
        v_offset += len(verts)

    verts = np.vstack(all_verts)
    tris = np.vstack(all_tris)

    # Raw Y spans roughly -1.236 to +1.964 (3.20). Grip near Y=-0.45, handle center X/Z near 0.
    height = verts[:, 1].max() - verts[:, 1].min()
    scale = 1.55 / height
    grip_y = -0.45
    # Center handle shaft X/Z based on tube mesh (verts from mesh 4 or median X/Z of handle region)
    handle_mask = (verts[:, 1] >= -0.9) & (verts[:, 1] <= 0.4)
    center_x = np.median(verts[handle_mask, 0])
    center_z = np.median(verts[handle_mask, 2])

    verts[:, 0] = (verts[:, 0] - center_x) * scale
    verts[:, 1] = (verts[:, 1] - grip_y) * scale
    verts[:, 2] = (verts[:, 2] - center_z) * scale

    print(f"Empire final: verts={len(verts)} tris={len(tris)} min={verts[:,:3].min(0).round(3)} max={verts[:,:3].max(0).round(3)}")
    write_weapon_bin(os.path.join(MODELS_DIR, "empire_axe_mesh.bin"), verts, tris)

    os.makedirs(TEXTURES_DIR, exist_ok=True)
    atlas.save(os.path.join(TEXTURES_DIR, "empire_axe_3d.png"))
    em_atlas.save(os.path.join(TEXTURES_DIR, "empire_axe_3d_emissive.png"))

    render_textured_preview(
        verts,
        tris,
        atlas,
        em_atlas,
        os.path.join(PREVIEW_DIR, "empire_axe_final_preview.png"),
        "Empire Axe",
    )


if __name__ == "__main__":
    convert_delta_axe()
    convert_empire_axe()
    print("Done converting both axes!")
