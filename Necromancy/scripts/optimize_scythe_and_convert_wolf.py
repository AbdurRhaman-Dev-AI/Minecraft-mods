import io
import json
import os
import struct
import numpy as np
from PIL import Image, ImageDraw

WOLF_GLB = r"C:\Users\rafer\.gemini\antigravity\brain\7495e822-3c92-44e0-b8c2-0dcc0f8ec0a2\.user_uploaded\media_1797336179716_6f7db865.glb"
NECRO_ASSETS = r"e:\gravity mod\Necromancy\src\main\resources\assets\necromancy"
PREVIEW_DIR = r"C:\Users\rafer\.gemini\antigravity\brain\7495e822-3c92-44e0-b8c2-0dcc0f8ec0a2\scratch"


def compute_smooth_vertex_normals(pos, tris):
    vnorm = np.zeros_like(pos, dtype=np.float64)
    p0 = pos[tris[:, 0]]
    p1 = pos[tris[:, 1]]
    p2 = pos[tris[:, 2]]
    fn = np.cross(p1 - p0, p2 - p0)
    for k in range(3):
        for ax in range(3):
            vnorm[:, ax] += np.bincount(tris[:, k], weights=fn[:, ax], minlength=len(pos))
    lens = np.linalg.norm(vnorm, axis=1, keepdims=True)
    vnorm = vnorm / np.maximum(lens, 1e-8)
    return vnorm.astype(np.float32)


def decimate_mesh(verts, tris, cell_size, uv_bins=48.0):
    pos = verts[:, :3]
    uv = verts[:, 6:8]
    qpos = np.floor(pos / cell_size).astype(np.int64)
    quv = np.floor(np.clip(uv, 0.0, 1.0) * uv_bins).astype(np.int64)
    keys = np.ascontiguousarray(np.hstack([qpos, quv]))
    view = keys.view(np.dtype((np.void, keys.dtype.itemsize * keys.shape[1])))
    _, unique_idx, inverse = np.unique(view, return_index=True, return_inverse=True)
    inverse = inverse.ravel()
    n_clusters = len(unique_idx)

    new_tris = inverse[tris]
    valid = (
        (new_tris[:, 0] != new_tris[:, 1])
        & (new_tris[:, 1] != new_tris[:, 2])
        & (new_tris[:, 2] != new_tris[:, 0])
    )
    new_tris = new_tris[valid]
    sorted_c = np.ascontiguousarray(np.sort(new_tris, axis=1))
    tview = sorted_c.view(np.dtype((np.void, sorted_c.dtype.itemsize * 3)))
    _, t_uniq = np.unique(tview, return_index=True)
    new_tris = new_tris[np.sort(t_uniq)]

    used_verts, compact_tris = np.unique(new_tris.ravel(), return_inverse=True)
    compact_tris = compact_tris.reshape(-1, 3)

    sums = np.zeros((n_clusters, 8), dtype=np.float64)
    counts = np.bincount(inverse, minlength=n_clusters).astype(np.float64)
    for col in range(8):
        sums[:, col] = np.bincount(inverse, weights=verts[:, col], minlength=n_clusters)
    avg = sums / np.maximum(counts[:, None], 1.0)
    avg = avg[used_verts]
    avg[:, 3:6] = compute_smooth_vertex_normals(avg[:, :3], compact_tris)
    return avg.astype(np.float32), compact_tris.astype(np.int32)


def decimate_skinned_mesh(raw_pos, raw_norm, uv, joints, weights, tris, cell_size, uv_bins=48.0):
    qpos = np.floor(raw_pos / cell_size).astype(np.int64)
    quv = np.floor(np.clip(uv, 0.0, 1.0) * uv_bins).astype(np.int64)
    keys = np.ascontiguousarray(np.hstack([qpos, quv]))
    view = keys.view(np.dtype((np.void, keys.dtype.itemsize * keys.shape[1])))
    _, unique_idx, inverse = np.unique(view, return_index=True, return_inverse=True)
    inverse = inverse.ravel()
    n_clusters = len(unique_idx)

    new_tris = inverse[tris]
    valid = (
        (new_tris[:, 0] != new_tris[:, 1])
        & (new_tris[:, 1] != new_tris[:, 2])
        & (new_tris[:, 2] != new_tris[:, 0])
    )
    new_tris = new_tris[valid]
    sorted_c = np.ascontiguousarray(np.sort(new_tris, axis=1))
    tview = sorted_c.view(np.dtype((np.void, sorted_c.dtype.itemsize * 3)))
    _, t_uniq = np.unique(tview, return_index=True)
    new_tris = new_tris[np.sort(t_uniq)]

    used_verts, compact_tris = np.unique(new_tris.ravel(), return_inverse=True)
    compact_tris = compact_tris.reshape(-1, 3)

    # Average positions, normals, UVs cleanly across cluster members,
    # while taking skinning JOINTS_0/WEIGHTS_0 from each cluster's representative vertex!
    counts = np.bincount(inverse, minlength=n_clusters).astype(np.float64)
    avg_pos = np.zeros((n_clusters, 3), dtype=np.float64)
    avg_uv = np.zeros((n_clusters, 2), dtype=np.float64)
    for col in range(3):
        avg_pos[:, col] = np.bincount(inverse, weights=raw_pos[:, col], minlength=n_clusters) / np.maximum(counts, 1.0)
    for col in range(2):
        avg_uv[:, col] = np.bincount(inverse, weights=uv[:, col], minlength=n_clusters) / np.maximum(counts, 1.0)

    rep_idx = unique_idx[used_verts]
    out_pos = avg_pos[used_verts]
    out_uv = avg_uv[used_verts].astype(np.float32)
    out_joints = joints[rep_idx].copy()
    out_weights = weights[rep_idx].copy()
    w_sum = np.maximum(out_weights.sum(axis=1, keepdims=True), 1e-6)
    out_weights /= w_sum
    out_norm = compute_smooth_vertex_normals(out_pos, compact_tris).astype(np.float64)
    return out_pos, out_norm, out_uv, out_joints, out_weights, compact_tris.astype(np.int32)


def render_mesh_gui_icon(pos, tris, uv, base_im, em_im, rot_deg, out_path, supersample=2, bg_alpha=0):
    size = 128 * supersample
    base_arr = np.asarray(base_im.convert("RGBA"), dtype=np.float32) / 255.0
    bw, bh = base_im.size
    if em_im is not None:
        em_arr = np.asarray(em_im.convert("RGBA"), dtype=np.float32) / 255.0
        ew, eh = em_im.size
    else:
        em_arr = None

    rx, ry, rz = [np.deg2rad(a) for a in rot_deg]
    cx, sx = np.cos(rx), np.sin(rx)
    cy, sy = np.cos(ry), np.sin(ry)
    cz, sz = np.cos(rz), np.sin(rz)
    Rx = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]], dtype=np.float64)
    Ry = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]], dtype=np.float64)
    Rz = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]], dtype=np.float64)
    R = Rz @ Ry @ Rx

    rp = (pos - (pos.min(0) + pos.max(0)) * 0.5) @ R.T
    mn, mx = rp.min(0), rp.max(0)
    span = max(float(mx[0] - mn[0]), float(mx[1] - mn[1]), 1e-5)
    ctr = (mn + mx) * 0.5
    sc = (size * 0.84) / span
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

    # Sample base & emissive colors across 3 vertices + centroid for rich crisp shading
    uvs = [uv[tris[:, 0]], uv[tris[:, 1]], uv[tris[:, 2]], (uv[tris[:, 0]] + uv[tris[:, 1]] + uv[tris[:, 2]]) / 3.0]
    bu = np.clip((np.mean([u[:, 0] for u in uvs], axis=0) * (bw - 1)).astype(np.int32), 0, bw - 1)
    bv = np.clip((np.mean([u[:, 1] for u in uvs], axis=0) * (bh - 1)).astype(np.int32), 0, bh - 1)
    # Use centroid UV for sharp face color
    cu = np.clip((uvs[3][:, 0] * (bw - 1)).astype(np.int32), 0, bw - 1)
    cv = np.clip((uvs[3][:, 1] * (bh - 1)).astype(np.int32), 0, bh - 1)
    base_rgb = base_arr[cv, cu, :3]
    base_a = base_arr[cv, cu, 3]

    if em_arr is not None:
        eu = np.clip((uvs[3][:, 0] * (ew - 1)).astype(np.int32), 0, ew - 1)
        ev = np.clip((uvs[3][:, 1] * (eh - 1)).astype(np.int32), 0, eh - 1)
        em_rgb = em_arr[ev, eu, :3]
        em_a = em_arr[ev, eu, 3]
    else:
        em_rgb = np.zeros_like(base_rgb)
        em_a = np.zeros(len(tris), dtype=np.float32)

    canvas = Image.new("RGBA", (size, size), (0, 0, 0, bg_alpha))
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
    os.makedirs(os.path.dirname(out_path), exist_ok=True)
    icon.save(out_path, optimize=True)
    return icon


def optimize_scythe_textures_and_mesh():
    print("=== Optimizing Scythe Textures (1024 -> 512) & Mesh (5384 -> ~1600 tris) ===")
    base_im = None
    em_im = None
    for fname in ("necromancy_scythe_3d.png", "necromancy_scythe_3d_emissive.png"):
        p = os.path.join(NECRO_ASSETS, "textures", "item", fname)
        im = Image.open(p).convert("RGBA")
        if im.size != (512, 512):
            im = im.resize((512, 512), Image.Resampling.LANCZOS)
            im.save(p, optimize=True)
        if fname == "necromancy_scythe_3d.png":
            base_im = im
        else:
            em_im = im
        print(f"  {fname}: size={im.size}, file_bytes={os.path.getsize(p)}")

    mpath = os.path.join(NECRO_ASSETS, "models", "item", "necromancy_scythe_mesh.bin")
    with open(mpath, "rb") as f:
        magic, vc, tc = struct.unpack(">iii", f.read(12))
        assert magic == -3, f"Expected magic -3, got {magic}"
        verts = np.frombuffer(f.read(vc * 32), dtype=">f4").reshape(vc, 8).astype(np.float64)
        tris = np.frombuffer(f.read(tc * 12), dtype=">i4").reshape(tc, 3).astype(np.int32)

    orig_min_y, orig_max_y = float(verts[:, 1].min()), float(verts[:, 1].max())
    print(f"  Before: verts={vc} tris={tc} height={orig_max_y - orig_min_y:.3f}")

    if tc > 2100:
        best_v, best_t = None, None
        best_diff = 1e9
        for cell in np.linspace(0.025, 0.14, 70):
            dv, dt = decimate_mesh(verts, tris, float(cell), uv_bins=32.0)
            if 1400 <= len(dt) <= 1950:
                diff = abs(len(dt) - 1650)
                if diff < best_diff:
                    best_diff = diff
                    best_v, best_t = dv, dt
        assert best_v is not None, "Could not decimate Scythe mesh into [1400, 1950]"
        cur_min_y, cur_max_y = float(best_v[:, 1].min()), float(best_v[:, 1].max())
        y_scale = (orig_max_y - orig_min_y) / max(cur_max_y - cur_min_y, 1e-6)
        best_v[:, 1] = orig_min_y + (best_v[:, 1] - cur_min_y) * y_scale
        with open(mpath, "wb") as f:
            f.write(struct.pack(">iii", -3, len(best_v), len(best_t)))
            f.write(best_v.astype(">f4").tobytes())
            f.write(best_t.astype(">i4").tobytes())
        print(f"  After:  verts={len(best_v)} tris={len(best_t)} height={best_v[:,1].max() - best_v[:,1].min():.3f} bytes={os.path.getsize(mpath)}")
    else:
        best_v, best_t = verts.astype(np.float32), tris
        print(f"  Scythe mesh already optimized: tris={tc}")

    gui_path = os.path.join(NECRO_ASSETS, "textures", "item", "necromancy_scythe_gui.png")
    render_mesh_gui_icon(best_v[:, :3], best_t, best_v[:, 6:8], base_im, em_im, (0, -90, -28), gui_path)
    print(f"  Saved 128x128 baked GUI icon: {gui_path} ({os.path.getsize(gui_path)} bytes)")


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
    dt = {5120: np.int8, 5121: np.uint8, 5122: np.int16, 5123: np.uint16, 5125: np.uint32, 5126: np.float32}[acc["componentType"]]
    ncomp = {"SCALAR": 1, "VEC2": 2, "VEC3": 3, "VEC4": 4, "MAT4": 16}[acc["type"]]
    stride = bv.get("byteStride", np.dtype(dt).itemsize * ncomp)
    raw = bin_chunk[bo : bo + stride * acc["count"]]
    arr = np.ndarray((acc["count"], ncomp), dtype=dt, buffer=raw, strides=(stride, np.dtype(dt).itemsize)).copy()
    if acc.get("normalized", False) and dt != np.float32:
        arr = arr.astype(np.float32) / float(np.iinfo(dt).max)
    return arr


def quat_slerp(q0, q1, t):
    q0 = q0 / max(np.linalg.norm(q0), 1e-8)
    q1 = q1 / max(np.linalg.norm(q1), 1e-8)
    dot = float(np.dot(q0, q1))
    if dot < 0.0:
        q1 = -q1
        dot = -dot
    if dot > 0.9995:
        res = q0 + t * (q1 - q0)
        return res / max(np.linalg.norm(res), 1e-8)
    theta0 = np.arccos(np.clip(dot, -1.0, 1.0))
    theta = theta0 * t
    sin_theta = np.sin(theta)
    sin_theta0 = np.sin(theta0)
    s0 = np.cos(theta) - dot * sin_theta / sin_theta0
    s1 = sin_theta / sin_theta0
    return s0 * q0 + s1 * q1


def sample_channel(times, vals, t, path):
    if len(times) == 1 or t <= times[0]:
        return vals[0].copy()
    if t >= times[-1]:
        return vals[-1].copy()
    idx = int(np.searchsorted(times, t, side="right")) - 1
    idx = max(0, min(idx, len(times) - 2))
    dt = times[idx + 1] - times[idx]
    alpha = float((t - times[idx]) / dt) if dt > 1e-8 else 0.0
    if path == "rotation":
        return quat_slerp(vals[idx], vals[idx + 1], alpha)
    return vals[idx] * (1.0 - alpha) + vals[idx + 1] * alpha


def node_trs_mat(t_vec, r_quat, s_vec):
    T = np.eye(4)
    T[:3, 3] = t_vec
    x, y, z, w = r_quat
    R = np.array([
        [1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w), 0],
        [2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w), 0],
        [2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y), 0],
        [0, 0, 0, 1],
    ], dtype=np.float64)
    S = np.diag(list(s_vec) + [1.0])
    return T @ R @ S


def base_node_mat(n):
    if "matrix" in n:
        return np.array(n["matrix"], dtype=np.float64).reshape(4, 4).T
    return node_trs_mat(
        np.array(n.get("translation", [0.0, 0.0, 0.0]), dtype=np.float64),
        np.array(n.get("rotation", [0.0, 0.0, 0.0, 1.0]), dtype=np.float64),
        np.array(n.get("scale", [1.0, 1.0, 1.0]), dtype=np.float64),
    )


def convert_hell_wolf():
    print("=== Converting Hell Wolf GLB (Hoglin Size, Magic -5, 13 frames, Decimated ~1550 tris) ===")
    gltf, bin_chunk = load_glb(WOLF_GLB)
    nodes = gltf["nodes"]
    p = gltf["meshes"][0]["primitives"][0]
    raw_pos_full = read_acc(gltf, bin_chunk, p["attributes"]["POSITION"]).astype(np.float64)
    raw_norm_full = read_acc(gltf, bin_chunk, p["attributes"]["NORMAL"]).astype(np.float64)
    uv_full = read_acc(gltf, bin_chunk, p["attributes"]["TEXCOORD_0"]).astype(np.float32)
    tris_full = read_acc(gltf, bin_chunk, p["indices"]).ravel().reshape(-1, 3).astype(np.int32)
    joints_full = read_acc(gltf, bin_chunk, p["attributes"]["JOINTS_0"])
    weights_full = read_acc(gltf, bin_chunk, p["attributes"]["WEIGHTS_0"]).astype(np.float64)

    skin = gltf["skins"][0]
    ibm = read_acc(gltf, bin_chunk, skin["inverseBindMatrices"]).reshape(-1, 4, 4).transpose(0, 2, 1)

    # Pre-skinning decimation down to ~1,550 triangles while preserving JOINTS_0/WEIGHTS_0
    best_dec = None
    best_diff = 1e9
    raw_span = float(raw_pos_full.max() - raw_pos_full.min())
    for cell in np.linspace(raw_span * 0.008, raw_span * 0.12, 80):
        cand = decimate_skinned_mesh(raw_pos_full, raw_norm_full, uv_full, joints_full, weights_full, tris_full, float(cell), uv_bins=24.0)
        tc_c = len(cand[5])
        if 1350 <= tc_c <= 1850:
            diff = abs(tc_c - 1550)
            if diff < best_diff:
                best_diff = diff
                best_dec = cand
    assert best_dec is not None, "Could not decimate Hell Wolf into [1350, 1850] tris"
    raw_pos, raw_norm, uv, joints, weights, tris = best_dec
    print(f"  Decimated Hell Wolf: verts={len(raw_pos)} tris={len(tris)} (from {len(tris_full)})")

    # Find torso joints (Pelvis, Spine, Spine1) for stable torso-centered anchoring
    torso_joint_ids = set()
    for ji, ni in enumerate(skin["joints"]):
        nm = nodes[ni].get("name", "")
        if "Pelvis" in nm or "Spine" in nm:
            torso_joint_ids.add(ji)
    dom_joint = joints[np.arange(len(joints)), np.argmax(weights, axis=1)]
    torso_mask = np.isin(dom_joint, list(torso_joint_ids))
    if not torso_mask.any():
        torso_mask = np.ones(len(raw_pos), dtype=bool)
    print(f"  Torso anchor joints={sorted(torso_joint_ids)}, masked verts={int(torso_mask.sum())}")

    # Hoglin-sized proportions: ~1.45 blocks tall standing, ~3.1 blocks long, broad shoulders
    raw_height = float(raw_pos[:, 1].max() - raw_pos[:, 1].min())
    y_scale = 1.45 / raw_height
    x_scale = y_scale * 1.15
    z_scale = y_scale * 1.10

    # Frame 0 (Standing Idle): center torso horizontally at (0, 0), ground paws at Y = 0
    f0_torso_cx = float(raw_pos[torso_mask, 0].mean())
    f0_torso_cz = float(raw_pos[torso_mask, 2].mean())
    f0_min_y = float(raw_pos[:, 1].min())
    f0_pos = np.empty_like(raw_pos)
    f0_pos[:, 0] = (raw_pos[:, 0] - f0_torso_cx) * x_scale
    f0_pos[:, 1] = (raw_pos[:, 1] - f0_min_y) * y_scale
    f0_pos[:, 2] = (raw_pos[:, 2] - f0_torso_cz) * z_scale
    f0_norm = compute_smooth_vertex_normals(f0_pos, tris)
    frames = [(f0_pos.astype(np.float32), f0_norm.astype(np.float32))]

    # Decode Take 001 animation channels cleanly into 12 gallop frames
    anim = gltf["animations"][0]
    node_anim = {}
    max_t = 0.0
    for ch in anim["channels"]:
        s = anim["samplers"][ch["sampler"]]
        ts = read_acc(gltf, bin_chunk, s["input"]).ravel().astype(np.float64)
        vs = read_acc(gltf, bin_chunk, s["output"]).astype(np.float64)
        max_t = max(max_t, float(ts[-1]))
        ni = ch["target"]["node"]
        node_anim.setdefault(ni, {})[ch["target"]["path"]] = (ts, vs)

    ph = np.hstack([raw_pos, np.ones((len(raw_pos), 1))])
    n_gallop = 12
    raw_gallop_wpos = []
    for fi in range(n_gallop):
        t = (fi / float(n_gallop)) * max_t
        local_mats = []
        for ni, n in enumerate(nodes):
            if ni in node_anim:
                chans = node_anim[ni]
                tv = sample_channel(*chans["translation"], t, "translation") if "translation" in chans else np.array(n.get("translation", [0, 0, 0]), dtype=np.float64)
                rv = sample_channel(*chans["rotation"], t, "rotation") if "rotation" in chans else np.array(n.get("rotation", [0, 0, 0, 1]), dtype=np.float64)
                sv = sample_channel(*chans["scale"], t, "scale") if "scale" in chans else np.array(n.get("scale", [1, 1, 1]), dtype=np.float64)
                local_mats.append(node_trs_mat(tv, rv, sv))
            else:
                local_mats.append(base_node_mat(n))

        world = {}
        def walk(idx, parent):
            W = parent @ local_mats[idx]
            world[idx] = W
            for c in nodes[idx].get("children", []):
                walk(c, W)
        for r in gltf["scenes"][0]["nodes"]:
            walk(r, np.eye(4))

        jmats = [world[j] @ ibm[k] for k, j in enumerate(skin["joints"])]
        wpos = np.zeros_like(raw_pos)
        for k in range(4):
            w = weights[:, k : k + 1]
            j = joints[:, k]
            for ji in np.unique(j):
                mask = j == ji
                wpos[mask] += w[mask] * (ph[mask] @ jmats[ji].T)[:, :3]
        raw_gallop_wpos.append(wpos)

    # ONE global anchor across all 12 gallop frames (zero ground-slam, zero horizontal jitter)
    global_min_y = min(float(wp[:, 1].min()) for wp in raw_gallop_wpos)
    global_cx = float(np.mean([wp[torso_mask, 0].mean() for wp in raw_gallop_wpos]))
    global_cz = float(np.mean([wp[torso_mask, 2].mean() for wp in raw_gallop_wpos]))
    print(f"  Global gallop anchor: minY={global_min_y:.3f}, torsoCenter=({global_cx:.3f}, {global_cz:.3f})")

    for wpos in raw_gallop_wpos:
        spos = np.empty_like(wpos)
        spos[:, 0] = (wpos[:, 0] - global_cx) * x_scale
        spos[:, 1] = (wpos[:, 1] - global_min_y) * y_scale
        spos[:, 2] = (wpos[:, 2] - global_cz) * z_scale
        snorm = compute_smooth_vertex_normals(spos, tris)
        frames.append((spos.astype(np.float32), snorm.astype(np.float32)))

    for fi, (fp, _) in enumerate(frames):
        span = (fp.max(0) - fp.min(0)).round(3)
        print(f"  Frame {fi:2d}: min={fp.min(0).round(3)} max={fp.max(0).round(3)} span={span}")

    # Extract & downscale textures (512x512 base, 256x256 emissive)
    tex_dir = os.path.join(NECRO_ASSETS, "textures", "entity")
    os.makedirs(tex_dir, exist_ok=True)

    bv0 = gltf["bufferViews"][gltf["images"][0]["bufferView"]]
    base_im = Image.open(io.BytesIO(bin_chunk[bv0.get("byteOffset", 0) : bv0.get("byteOffset", 0) + bv0["byteLength"]])).convert("RGBA")
    base_im = base_im.resize((512, 512), Image.Resampling.LANCZOS)
    base_im.save(os.path.join(tex_dir, "hell_wolf.png"), optimize=True)

    bv2 = gltf["bufferViews"][gltf["images"][2]["bufferView"]]
    em_im = Image.open(io.BytesIO(bin_chunk[bv2.get("byteOffset", 0) : bv2.get("byteOffset", 0) + bv2["byteLength"]])).convert("RGBA")
    em_im = em_im.resize((256, 256), Image.Resampling.LANCZOS)
    earr = np.asarray(em_im, dtype=np.float32)
    bright = earr[:, :, :3].max(axis=2)
    earr[:, :, :3] = np.clip(earr[:, :, :3] * 1.24, 0.0, 255.0)
    earr[:, :, 3] = np.clip((bright - 24.0) / 70.0, 0.0, 1.0) * 255.0
    em_final = Image.fromarray(earr.astype(np.uint8), "RGBA")
    em_final.save(os.path.join(tex_dir, "hell_wolf_emissive.png"), optimize=True)

    # Precompute emissive-only triangle index subset (alpha > 14 at corners/edges/centroid)
    ew, eh = em_final.size
    alpha_map = np.asarray(em_final, dtype=np.uint8)[:, :, 3]
    uv0 = uv[tris[:, 0]]
    uv1 = uv[tris[:, 1]]
    uv2 = uv[tris[:, 2]]
    sample_uvs = [uv0, uv1, uv2, (uv0 + uv1 + uv2) / 3.0, (uv0 + uv1) * 0.5, (uv1 + uv2) * 0.5, (uv2 + uv0) * 0.5]
    max_tri_alpha = np.zeros(len(tris), dtype=np.uint8)
    for suv in sample_uvs:
        sx = np.clip((suv[:, 0] * (ew - 1)).astype(np.int32), 0, ew - 1)
        sy = np.clip((suv[:, 1] * (eh - 1)).astype(np.int32), 0, eh - 1)
        max_tri_alpha = np.maximum(max_tri_alpha, alpha_map[sy, sx])
    em_tris = tris[max_tri_alpha > 14]
    if len(em_tris) == 0:
        em_tris = tris[:1]
    print(f"  Emissive triangle filter: {len(em_tris)} / {len(tris)} tris")

    # Write Magic -5 animated mesh
    mesh_out = os.path.join(NECRO_ASSETS, "models", "entity", "hell_wolf_mesh.bin")
    os.makedirs(os.path.dirname(mesh_out), exist_ok=True)
    vc = len(raw_pos)
    tc = len(tris)
    etc = len(em_tris)
    fc = len(frames)
    with open(mesh_out, "wb") as f:
        f.write(struct.pack(">iiiii", -5, vc, tc, etc, fc))
        f.write(np.clip(uv, 0.0, 1.0).astype(">f4").tobytes())
        f.write(tris.astype(">i4").tobytes())
        f.write(em_tris.astype(">i4").tobytes())
        for fp, fn in frames:
            frame_data = np.hstack([fp, fn]).astype(">f4")
            f.write(frame_data.tobytes())
    print(f"  Wrote {mesh_out} ({os.path.getsize(mesh_out)} bytes, {vc} verts, {tc} tris, {etc} emTris, {fc} frames)")

    render_wolf_gait_contact_sheet(frames, tris, uv, base_im, em_final)


def render_wolf_gait_contact_sheet(frames, tris, uv, base_im, em_im):
    tex = np.asarray(base_im, dtype=np.float32) / 255.0
    em = np.asarray(em_im, dtype=np.float32) / 255.0
    tw, th = base_im.size
    ew, eh = em_im.size
    t_uv = (uv[tris[:, 0]] + uv[tris[:, 1]] + uv[tris[:, 2]]) / 3.0
    bu = np.clip((t_uv[:, 0] * (tw - 1)).astype(np.int32), 0, tw - 1)
    bv = np.clip((t_uv[:, 1] * (th - 1)).astype(np.int32), 0, th - 1)
    eu = np.clip((t_uv[:, 0] * (ew - 1)).astype(np.int32), 0, ew - 1)
    ev = np.clip((t_uv[:, 1] * (eh - 1)).astype(np.int32), 0, eh - 1)
    tri_rgb = np.clip(tex[bv, bu, :3] * 0.9 + em[ev, eu, :3] * em[ev, eu, 3:4] * 1.15, 0.0, 1.0)

    pw, ph = 360, 260
    cols, rows = 3, 2
    canvas = Image.new("RGB", (pw * cols, ph * rows), (20, 18, 24))
    draw = ImageDraw.Draw(canvas)
    chosen = [
        (0, "Frame 0: Standing Idle (1.45 tall, 3.1 long)"),
        (1, "Gallop 1: Gather"),
        (3, "Gallop 3: Mid-Air Leap"),
        (5, "Gallop 5: Front Touchdown"),
        (7, "Gallop 7: Full Extend"),
        (10, "Gallop 10: Push-Off"),
    ]
    # Use consistent world scale across ALL panels!
    world_span = 3.8
    sc = 290.0 / world_span
    ld = np.array([0.35, 0.55, 0.75], dtype=np.float32)
    ld /= np.linalg.norm(ld)

    for pi, (fi, title) in enumerate(chosen):
        pos = frames[fi][0]
        cx_i, cy_i = pi % cols, pi // cols
        x0, y0 = cx_i * pw, cy_i * ph
        ox = x0 + pw * 0.5
        gy = y0 + ph - 45  # Y = 0 ground line
        draw.rectangle([x0, y0, x0 + pw - 1, y0 + ph - 1], outline=(48, 44, 58))
        draw.text((x0 + 10, y0 + 8), title, fill=(240, 225, 210))
        # Blue Y=0 ground line & Gold Y=1.45 Hoglin height reference line
        draw.line([(x0 + 14, gy), (x0 + pw - 14, gy)], fill=(80, 150, 235), width=2)
        hy = int(gy - 1.45 * sc)
        draw.line([(x0 + 14, hy), (x0 + pw - 14, hy)], fill=(235, 175, 65), width=1)

        p0, p1, p2 = pos[tris[:, 0]], pos[tris[:, 1]], pos[tris[:, 2]]
        t_ctr = (p0 + p1 + p2) / 3.0
        fn = np.cross(p1 - p0, p2 - p0)
        fn /= np.maximum(np.linalg.norm(fn, axis=1, keepdims=True), 1e-6)
        for ti in np.argsort(t_ctr[:, 0]):  # Side view looking along X: Z right, Y up
            shade = 0.45 + 0.55 * abs(float(np.dot(fn[ti], ld)))
            col = tuple(int(np.clip(c * shade * 255.0, 0, 255)) for c in tri_rgb[ti])
            pts = [(ox + pos[tris[ti, k], 2] * sc, gy - pos[tris[ti, k], 1] * sc) for k in range(3)]
            draw.polygon(pts, fill=col)

    os.makedirs(PREVIEW_DIR, exist_ok=True)
    out = os.path.join(PREVIEW_DIR, "hell_wolf_gait_check.png")
    canvas.save(out)
    print(f"  Saved gait check contact sheet: {out}")


def generate_black_bone_texture():
    print("=== Generating 16x16 Black Bone Icon ===")
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    outline = (18, 13, 22, 255)
    dark = (36, 30, 40, 255)
    mid = (58, 50, 62, 255)
    hi = (88, 78, 94, 255)
    crack = (138, 62, 168, 255)
    grid = [
        "................",
        "...........OO...",
        "..........OMHO..",
        ".........OMHMO..",
        "........OMMDOO..",
        ".......OMHMOHO..",
        "......OMMDOMMO..",
        ".....OMCMDOOO...",
        "....OMHMO.......",
        "...OMMDO........",
        "..OOMCO.........",
        ".OMHMO..........",
        ".OHMMDO.........",
        ".OOMMDO.........",
        "...OOO..........",
        "................",
    ]
    pal = {".": (0, 0, 0, 0), "O": outline, "D": dark, "M": mid, "H": hi, "C": crack}
    for y, row in enumerate(grid):
        for x, ch in enumerate(row):
            px[x, y] = pal[ch]
    out = os.path.join(NECRO_ASSETS, "textures", "item", "black_bone.png")
    os.makedirs(os.path.dirname(out), exist_ok=True)
    img.save(out)
    print(f"  Saved {out}")


if __name__ == "__main__":
    optimize_scythe_textures_and_mesh()
    convert_hell_wolf()
    generate_black_bone_texture()
    print("Done!")
