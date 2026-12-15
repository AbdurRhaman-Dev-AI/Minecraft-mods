import io
import json
import os
import struct
import numpy as np
from PIL import Image, ImageDraw

WOLF_GLB = r"C:\Users\rafer\.gemini\antigravity\brain\7495e822-3c92-44e0-b8c2-0dcc0f8ec0a2\.user_uploaded\media_1797336179716_6f7db865.glb"
NECRO_ASSETS = r"e:\gravity mod\Necromancy\src\main\resources\assets\necromancy"
PREVIEW_DIR = r"C:\Users\rafer\.gemini\antigravity\brain\7495e822-3c92-44e0-b8c2-0dcc0f8ec0a2\scratch"


def optimize_scythe_textures_and_mesh():
    print("=== Optimizing Scythe Textures (4096 -> 1024) ===")
    for fname in ("necromancy_scythe_3d.png", "necromancy_scythe_3d_emissive.png"):
        p = os.path.join(NECRO_ASSETS, "textures", "item", fname)
        im = Image.open(p).convert("RGBA")
        if im.size != (1024, 1024):
            im = im.resize((1024, 1024), Image.Resampling.LANCZOS)
            im.save(p, optimize=True)
        print(f"  {fname}: size={im.size}, file_bytes={os.path.getsize(p)}")

    print("=== Simplifying Scythe Mesh (36k -> ~5.2k tris) ===")
    mpath = os.path.join(NECRO_ASSETS, "models", "item", "necromancy_scythe_mesh.bin")
    with open(mpath, "rb") as f:
        magic, vc, tc = struct.unpack(">iii", f.read(12))
        assert magic == -3, f"Expected magic -3, got {magic}"
        verts = np.frombuffer(f.read(vc * 32), dtype=">f4").reshape(vc, 8).astype(np.float64)
        tris = np.frombuffer(f.read(tc * 12), dtype=">i4").reshape(tc, 3).astype(np.int32)

    orig_min_y, orig_max_y = float(verts[:, 1].min()), float(verts[:, 1].max())
    print(f"  Before: verts={vc} tris={tc} height={orig_max_y - orig_min_y:.3f}")

    if tc > 7500:
        best_v, best_t = None, None
        best_diff = 1e9
        for cell in np.linspace(0.012, 0.055, 36):
            dv, dt = decimate_mesh(verts, tris, float(cell))
            if 4500 <= len(dt) <= 6000:
                diff = abs(len(dt) - 5200)
                if diff < best_diff:
                    best_diff = diff
                    best_v, best_t = dv, dt
        if best_v is None:
            # Fallback widening slightly inside [3500, 7200]
            for cell in np.linspace(0.010, 0.070, 50):
                dv, dt = decimate_mesh(verts, tris, float(cell))
                if 3500 <= len(dt) <= 7200:
                    diff = abs(len(dt) - 5200)
                    if diff < best_diff:
                        best_diff = diff
                        best_v, best_t = dv, dt
        assert best_v is not None, "Could not find suitable decimation cell size!"
        # Preserve exact 2.20-block height span cleanly
        cur_min_y, cur_max_y = float(best_v[:, 1].min()), float(best_v[:, 1].max())
        y_scale = (orig_max_y - orig_min_y) / max(cur_max_y - cur_min_y, 1e-6)
        best_v[:, 1] = orig_min_y + (best_v[:, 1] - cur_min_y) * y_scale
        with open(mpath, "wb") as f:
            f.write(struct.pack(">iii", -3, len(best_v), len(best_t)))
            f.write(best_v.astype(">f4").tobytes())
            f.write(best_t.astype(">i4").tobytes())
        print(f"  After:  verts={len(best_v)} tris={len(best_t)} height={best_v[:,1].max() - best_v[:,1].min():.3f} bytes={os.path.getsize(mpath)}")
    else:
        print("  Mesh already <= 7500 tris, skipping.")


def decimate_mesh(verts, tris, cell_size):
    pos = verts[:, :3]
    uv = verts[:, 6:8]
    qpos = np.floor(pos / cell_size).astype(np.int64)
    quv = np.floor(np.clip(uv, 0.0, 1.0) * 64.0).astype(np.int64)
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
    norms = np.linalg.norm(avg[:, 3:6], axis=1, keepdims=True)
    avg[:, 3:6] = avg[:, 3:6] / np.maximum(norms, 1e-6)
    avg = avg[used_verts]
    return avg.astype(np.float32), compact_tris.astype(np.int32)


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
    print("=== Converting Hell Wolf GLB (Magic -4, 9 frames) ===")
    gltf, bin_chunk = load_glb(WOLF_GLB)
    nodes = gltf["nodes"]
    p = gltf["meshes"][0]["primitives"][0]
    raw_pos = read_acc(gltf, bin_chunk, p["attributes"]["POSITION"]).astype(np.float64)
    raw_norm = read_acc(gltf, bin_chunk, p["attributes"]["NORMAL"]).astype(np.float64)
    uv = read_acc(gltf, bin_chunk, p["attributes"]["TEXCOORD_0"]).astype(np.float32)
    tris = read_acc(gltf, bin_chunk, p["indices"]).ravel().reshape(-1, 3).astype(np.int32)
    joints = read_acc(gltf, bin_chunk, p["attributes"]["JOINTS_0"])
    weights = read_acc(gltf, bin_chunk, p["attributes"]["WEIGHTS_0"]).astype(np.float64)

    skin = gltf["skins"][0]
    ibm = read_acc(gltf, bin_chunk, skin["inverseBindMatrices"]).reshape(-1, 4, 4).transpose(0, 2, 1)

    # Frame 0: Standing bind pose (raw_pos: nose +Z, min_y=-0.315, max_y=96.58)
    raw_height = float(raw_pos[:, 1].max() - raw_pos[:, 1].min())
    scale = 1.05 / raw_height
    raw_cx = float((raw_pos[:, 0].min() + raw_pos[:, 0].max()) * 0.5)
    raw_cz = float((raw_pos[:, 2].min() + raw_pos[:, 2].max()) * 0.5)
    raw_min_y = float(raw_pos[:, 1].min())

    f0_pos = np.empty_like(raw_pos)
    f0_pos[:, 0] = (raw_pos[:, 0] - raw_cx) * scale
    f0_pos[:, 1] = (raw_pos[:, 1] - raw_min_y) * scale
    f0_pos[:, 2] = (raw_pos[:, 2] - raw_cz) * scale
    f0_norm = raw_norm / np.maximum(np.linalg.norm(raw_norm, axis=1, keepdims=True), 1e-6)
    frames = [(f0_pos.astype(np.float32), f0_norm.astype(np.float32))]

    # Decode animation samplers once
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
    n_gallop = 8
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
        jn_mats = [np.linalg.inv(M[:3, :3]).T for M in jmats]

        wpos = np.zeros_like(raw_pos)
        wnorm = np.zeros_like(raw_norm)
        for k in range(4):
            w = weights[:, k : k + 1]
            j = joints[:, k]
            for ji in np.unique(j):
                mask = j == ji
                wpos[mask] += w[mask] * (ph[mask] @ jmats[ji].T)[:, :3]
                wnorm[mask] += w[mask] * (raw_norm[mask] @ jn_mats[ji].T)
        wnorm /= np.maximum(np.linalg.norm(wnorm, axis=1, keepdims=True), 1e-6)

        # Anchor horizontally on center of frame and put paws cleanly on ground (Y=0)
        cx = float((wpos[:, 0].min() + wpos[:, 0].max()) * 0.5)
        cz = float((wpos[:, 2].min() + wpos[:, 2].max()) * 0.5)
        min_y = float(wpos[:, 1].min())

        spos = np.empty_like(wpos)
        spos[:, 0] = (wpos[:, 0] - cx) * scale
        spos[:, 1] = (wpos[:, 1] - min_y) * scale
        spos[:, 2] = (wpos[:, 2] - cz) * scale
        frames.append((spos.astype(np.float32), wnorm.astype(np.float32)))

    for fi, (fp, _) in enumerate(frames):
        print(f"  Frame {fi}: min={fp.min(0).round(3)} max={fp.max(0).round(3)}")

    mesh_out = os.path.join(NECRO_ASSETS, "models", "entity", "hell_wolf_mesh.bin")
    os.makedirs(os.path.dirname(mesh_out), exist_ok=True)
    vc = len(raw_pos)
    tc = len(tris)
    fc = len(frames)
    with open(mesh_out, "wb") as f:
        f.write(struct.pack(">iiii", -4, vc, tc, fc))
        f.write(np.clip(uv, 0.0, 1.0).astype(">f4").tobytes())
        f.write(tris.astype(">i4").tobytes())
        for fp, fn in frames:
            frame_data = np.hstack([fp, fn]).astype(">f4")
            f.write(frame_data.tobytes())
    print(f"  Wrote {mesh_out} ({os.path.getsize(mesh_out)} bytes, {vc} verts, {tc} tris, {fc} frames)")

    # Extract & resize textures
    tex_dir = os.path.join(NECRO_ASSETS, "textures", "entity")
    os.makedirs(tex_dir, exist_ok=True)

    bv0 = gltf["bufferViews"][gltf["images"][0]["bufferView"]]
    base_im = Image.open(io.BytesIO(bin_chunk[bv0.get("byteOffset", 0) : bv0.get("byteOffset", 0) + bv0["byteLength"]])).convert("RGBA")
    base_im = base_im.resize((1024, 1024), Image.Resampling.LANCZOS)
    base_im.save(os.path.join(tex_dir, "hell_wolf.png"), optimize=True)

    bv2 = gltf["bufferViews"][gltf["images"][2]["bufferView"]]
    em_im = Image.open(io.BytesIO(bin_chunk[bv2.get("byteOffset", 0) : bv2.get("byteOffset", 0) + bv2["byteLength"]])).convert("RGBA")
    em_im = em_im.resize((512, 512), Image.Resampling.LANCZOS)
    earr = np.asarray(em_im, dtype=np.float32)
    bright = earr[:, :, :3].max(axis=2)
    earr[:, :, :3] = np.clip(earr[:, :, :3] * 1.22, 0.0, 255.0)
    earr[:, :, 3] = np.clip((bright - 24.0) / 70.0, 0.0, 1.0) * 255.0
    em_final = Image.fromarray(earr.astype(np.uint8), "RGBA")
    em_final.save(os.path.join(tex_dir, "hell_wolf_emissive.png"), optimize=True)

    render_wolf_preview(frames[0][0], frames[3][0], tris, uv, base_im, em_final)


def render_wolf_preview(pos0, pos3, tris, uv, base_im, em_im):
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

    canvas = Image.new("RGB", (900, 420), (22, 20, 26))
    draw = ImageDraw.Draw(canvas)
    panels = [
        ("Standing Idle Side (+Z right)", pos0, 2, 1, 0),
        ("Standing Idle Front (+Z cam)", pos0, 0, 1, 2),
        ("Gallop Frame 3 Side (+Z right)", pos3, 2, 1, 0),
    ]
    for pi, (title, pos, ax, ay, depth_ax) in enumerate(panels):
        mn, mx = pos.min(0), pos.max(0)
        ctr = (mn + mx) * 0.5
        span = max((mx - mn).max(), 1e-5)
        ox, oy, sc = pi * 300 + 150, 220, 220.0 / span
        draw.text((pi * 300 + 8, 8), title, fill=(235, 220, 210))
        gy = int(oy - (0.0 - ctr[ay]) * sc)
        draw.line([(pi * 300 + 15, gy), ((pi + 1) * 300 - 15, gy)], fill=(90, 140, 220), width=1)

        p0, p1, p2 = pos[tris[:, 0]], pos[tris[:, 1]], pos[tris[:, 2]]
        t_ctr = (p0 + p1 + p2) / 3.0
        fn = np.cross(p1 - p0, p2 - p0)
        fn /= np.maximum(np.linalg.norm(fn, axis=1, keepdims=True), 1e-6)
        ld = np.array([0.35, 0.55, 0.75], dtype=np.float32); ld /= np.linalg.norm(ld)
        for ti in np.argsort(t_ctr[:, depth_ax]):
            shade = 0.45 + 0.55 * abs(float(np.dot(fn[ti], ld)))
            col = tuple(int(np.clip(c * shade * 255.0, 0, 255)) for c in tri_rgb[ti])
            pts = [(ox + (pos[tris[ti, k], ax] - ctr[ax]) * sc, oy - (pos[tris[ti, k], ay] - ctr[ay]) * sc) for k in range(3)]
            draw.polygon(pts, fill=col)

    os.makedirs(PREVIEW_DIR, exist_ok=True)
    out = os.path.join(PREVIEW_DIR, "hell_wolf_final_preview.png")
    canvas.save(out)
    print(f"  Saved textured preview: {out}")


def generate_black_bone_texture():
    print("=== Generating 16x16 Black Bone Icon ===")
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    # Clean diagonal Minecraft-style withered black bone silhouette with obsidian/charcoal shading + faint purple-ember cracks
    outline = (18, 13, 22, 255)
    dark = (36, 30, 40, 255)
    mid = (58, 50, 62, 255)
    hi = (88, 78, 94, 255)
    crack = (138, 62, 168, 255)

    # Bone pixel grid (16x16): O=outline, D=dark, M=mid, H=highlight, C=purple crack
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
