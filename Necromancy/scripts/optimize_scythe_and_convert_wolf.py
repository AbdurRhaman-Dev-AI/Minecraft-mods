import io
import json
import os
import struct
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

WOLF_GLB = r"C:\Users\rafer\.gemini\antigravity\brain\7495e822-3c92-44e0-b8c2-0dcc0f8ec0a2\.user_uploaded\media_1797336179716_6f7db865.glb"
NECRO_ASSETS = r"e:\gravity mod\Necromancy\src\main\resources\assets\necromancy"
PREVIEW_DIR = r"C:\Users\rafer\.gemini\antigravity\brain\7495e822-3c92-44e0-b8c2-0dcc0f8ec0a2\scratch"


def render_mesh_gui_icon(pos, tris, uv, base_im, em_im, rot_deg, out_path, supersample=2):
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

    uv_tri = (uv[tris[:, 0]] + uv[tris[:, 1]] + uv[tris[:, 2]]) / 3.0
    cu = np.clip((uv_tri[:, 0] * (bw - 1)).astype(np.int32), 0, bw - 1)
    cv = np.clip((uv_tri[:, 1] * (bh - 1)).astype(np.int32), 0, bh - 1)
    base_rgb = base_arr[cv, cu, :3]
    base_a = base_arr[cv, cu, 3]

    if em_arr is not None:
        eu = np.clip((uv_tri[:, 0] * (ew - 1)).astype(np.int32), 0, ew - 1)
        ev = np.clip((uv_tri[:, 1] * (eh - 1)).astype(np.int32), 0, eh - 1)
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
    os.makedirs(os.path.dirname(out_path), exist_ok=True)
    icon.save(out_path, optimize=True)
    return icon


def update_scythe_gui_icon():
    print("=== Baking Sharp 128x128 Scythe GUI Icon from Watertight 5384-Tri Mesh & 1024x1024 Textures ===")
    base_p = os.path.join(NECRO_ASSETS, "textures", "item", "necromancy_scythe_3d.png")
    em_p = os.path.join(NECRO_ASSETS, "textures", "item", "necromancy_scythe_3d_emissive.png")
    base_im = Image.open(base_p).convert("RGBA")
    em_im = Image.open(em_p).convert("RGBA")
    print(f"  Scythe textures kept intact: base={base_im.size}, emissive={em_im.size}")

    mpath = os.path.join(NECRO_ASSETS, "models", "item", "necromancy_scythe_mesh.bin")
    with open(mpath, "rb") as f:
        magic, vc, tc = struct.unpack(">iii", f.read(12))
        assert magic == -3, f"Expected magic -3, got {magic}"
        verts = np.frombuffer(f.read(vc * 32), dtype=">f4").reshape(vc, 8).astype(np.float64)
        tris = np.frombuffer(f.read(tc * 12), dtype=">i4").reshape(tc, 3).astype(np.int32)
    print(f"  Scythe watertight mesh kept intact: verts={vc} tris={tc} height={verts[:,1].max() - verts[:,1].min():.3f}")

    gui_path = os.path.join(NECRO_ASSETS, "textures", "item", "necromancy_scythe_gui.png")
    render_mesh_gui_icon(verts[:, :3], tris, verts[:, 6:8], base_im, em_im, (0, -90, -28), gui_path)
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


def scale_and_normalize_normals(norms, inv_sx, inv_sy, inv_sz):
    sn = np.empty_like(norms, dtype=np.float64)
    sn[:, 0] = norms[:, 0] * inv_sx
    sn[:, 1] = norms[:, 1] * inv_sy
    sn[:, 2] = norms[:, 2] * inv_sz
    sn /= np.maximum(np.linalg.norm(sn, axis=1, keepdims=True), 1e-8)
    return sn.astype(np.float32)


def convert_hell_wolf():
    print("=== Converting Hell Wolf GLB (Watertight 4000 tris, UV GL_REPEAT Wrap, 1024px Crisp, Hoglin Size, 13 frames) ===")
    gltf, bin_chunk = load_glb(WOLF_GLB)
    nodes = gltf["nodes"]
    p = gltf["meshes"][0]["primitives"][0]
    raw_pos = read_acc(gltf, bin_chunk, p["attributes"]["POSITION"]).astype(np.float64)
    raw_norm = read_acc(gltf, bin_chunk, p["attributes"]["NORMAL"]).astype(np.float64)
    uv = read_acc(gltf, bin_chunk, p["attributes"]["TEXCOORD_0"]).astype(np.float64)
    tris = read_acc(gltf, bin_chunk, p["indices"]).ravel().reshape(-1, 3).astype(np.int32)
    joints = read_acc(gltf, bin_chunk, p["attributes"]["JOINTS_0"])
    weights = read_acc(gltf, bin_chunk, p["attributes"]["WEIGHTS_0"]).astype(np.float64)

    # CRITICAL FIX: GLB uses GL_REPEAT mirrored negative UVs on the left half (u in [-0.99, 0.0]).
    # Wrap cleanly via mod 1.0 instead of clipping negative UVs to 0.0!
    uv_wrapped = np.mod(uv, 1.0).astype(np.float32)
    print(f"  Full watertight mesh: verts={len(raw_pos)} tris={len(tris)}")
    print(f"  Raw UV min/max={uv.min(0).round(3)}..{uv.max(0).round(3)} -> Wrapped UV min/max={uv_wrapped.min(0).round(3)}..{uv_wrapped.max(0).round(3)}")

    skin = gltf["skins"][0]
    ibm = read_acc(gltf, bin_chunk, skin["inverseBindMatrices"]).reshape(-1, 4, 4).transpose(0, 2, 1)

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
    inv_sx, inv_sy, inv_sz = 1.0 / x_scale, 1.0 / y_scale, 1.0 / z_scale

    # Frame 0 (Standing Idle): torso at (0, 0), paws at Y = 0, artist-authored normals
    f0_torso_cx = float(raw_pos[torso_mask, 0].mean())
    f0_torso_cz = float(raw_pos[torso_mask, 2].mean())
    f0_min_y = float(raw_pos[:, 1].min())
    f0_pos = np.empty_like(raw_pos)
    f0_pos[:, 0] = (raw_pos[:, 0] - f0_torso_cx) * x_scale
    f0_pos[:, 1] = (raw_pos[:, 1] - f0_min_y) * y_scale
    f0_pos[:, 2] = (raw_pos[:, 2] - f0_torso_cz) * z_scale
    f0_norm = scale_and_normalize_normals(raw_norm, inv_sx, inv_sy, inv_sz)
    frames = [(f0_pos.astype(np.float32), f0_norm)]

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
    raw_gallop = []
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
        raw_gallop.append((wpos, wnorm))

    # ONE global anchor across all 12 gallop frames
    global_min_y = min(float(wp[:, 1].min()) for wp, _ in raw_gallop)
    global_cx = float(np.mean([wp[torso_mask, 0].mean() for wp, _ in raw_gallop]))
    global_cz = float(np.mean([wp[torso_mask, 2].mean() for wp, _ in raw_gallop]))
    print(f"  Global gallop anchor: minY={global_min_y:.3f}, torsoCenter=({global_cx:.3f}, {global_cz:.3f})")

    for wpos, wnorm in raw_gallop:
        spos = np.empty_like(wpos)
        spos[:, 0] = (wpos[:, 0] - global_cx) * x_scale
        spos[:, 1] = (wpos[:, 1] - global_min_y) * y_scale
        spos[:, 2] = (wpos[:, 2] - global_cz) * z_scale
        snorm = scale_and_normalize_normals(wnorm, inv_sx, inv_sy, inv_sz)
        frames.append((spos.astype(np.float32), snorm))

    for fi, (fp, _) in enumerate(frames):
        span = (fp.max(0) - fp.min(0)).round(3)
        print(f"  Frame {fi:2d}: min={fp.min(0).round(3)} max={fp.max(0).round(3)} span={span}")

    # Extract & sharpen crisp 1024x1024 base texture and 512x512 emissive texture
    tex_dir = os.path.join(NECRO_ASSETS, "textures", "entity")
    os.makedirs(tex_dir, exist_ok=True)

    bv0 = gltf["bufferViews"][gltf["images"][0]["bufferView"]]
    base_im = Image.open(io.BytesIO(bin_chunk[bv0.get("byteOffset", 0) : bv0.get("byteOffset", 0) + bv0["byteLength"]])).convert("RGBA")
    base_im = base_im.resize((1024, 1024), Image.Resampling.LANCZOS)
    base_im = base_im.filter(ImageFilter.UnsharpMask(radius=1.0, percent=85, threshold=2))
    base_path = os.path.join(tex_dir, "hell_wolf.png")
    base_im.save(base_path, optimize=True)
    print(f"  Saved crisp 1024x1024 base: {base_path} ({os.path.getsize(base_path):,} bytes)")

    bv2 = gltf["bufferViews"][gltf["images"][2]["bufferView"]]
    em_im = Image.open(io.BytesIO(bin_chunk[bv2.get("byteOffset", 0) : bv2.get("byteOffset", 0) + bv2["byteLength"]])).convert("RGBA")
    em_im = em_im.resize((512, 512), Image.Resampling.LANCZOS)
    earr = np.asarray(em_im, dtype=np.float32)
    bright = earr[:, :, :3].max(axis=2)
    earr[:, :, :3] = np.clip(earr[:, :, :3] * 1.24, 0.0, 255.0)
    earr[:, :, 3] = np.clip((bright - 24.0) / 70.0, 0.0, 1.0) * 255.0
    em_final = Image.fromarray(earr.astype(np.uint8), "RGBA")
    em_path = os.path.join(tex_dir, "hell_wolf_emissive.png")
    em_final.save(em_path, optimize=True)
    print(f"  Saved 512x512 emissive: {em_path} ({os.path.getsize(em_path):,} bytes)")

    # Filter emissive triangles using WRAPPED UVs so left AND right sides glow equally!
    ew, eh = em_final.size
    alpha_map = np.asarray(em_final, dtype=np.uint8)[:, :, 3]
    uv0 = uv_wrapped[tris[:, 0]]
    uv1 = uv_wrapped[tris[:, 1]]
    uv2 = uv_wrapped[tris[:, 2]]
    sample_uvs = [uv0, uv1, uv2, (uv0 + uv1 + uv2) / 3.0, (uv0 + uv1) * 0.5, (uv1 + uv2) * 0.5, (uv2 + uv0) * 0.5]
    max_tri_alpha = np.zeros(len(tris), dtype=np.uint8)
    for suv in sample_uvs:
        sx = np.clip((suv[:, 0] * (ew - 1)).astype(np.int32), 0, ew - 1)
        sy = np.clip((suv[:, 1] * (eh - 1)).astype(np.int32), 0, eh - 1)
        max_tri_alpha = np.maximum(max_tri_alpha, alpha_map[sy, sx])
    em_tris = tris[max_tri_alpha > 14]
    if len(em_tris) == 0:
        em_tris = tris[:1]
    left_em = int((uv[em_tris[:, 0], 0] < 0).sum())
    right_em = len(em_tris) - left_em
    print(f"  Emissive triangle filter: {len(em_tris)} / {len(tris)} tris (left={left_em}, right={right_em})")

    mesh_out = os.path.join(NECRO_ASSETS, "models", "entity", "hell_wolf_mesh.bin")
    os.makedirs(os.path.dirname(mesh_out), exist_ok=True)
    vc = len(raw_pos)
    tc = len(tris)
    etc = len(em_tris)
    fc = len(frames)
    with open(mesh_out, "wb") as f:
        f.write(struct.pack(">iiiii", -5, vc, tc, etc, fc))
        f.write(uv_wrapped.astype(">f4").tobytes())
        f.write(tris.astype(">i4").tobytes())
        f.write(em_tris.astype(">i4").tobytes())
        for fp, fn in frames:
            frame_data = np.hstack([fp, fn]).astype(">f4")
            f.write(frame_data.tobytes())
    print(f"  Wrote {mesh_out} ({os.path.getsize(mesh_out):,} bytes, {vc} verts, {tc} tris, {etc} emTris, {fc} frames)")

    render_both_sides_check(frames[0][0], tris, uv_wrapped, base_im, em_final)


def render_both_sides_check(pos0, tris, uv_wrapped, base_im, em_im):
    tex = np.asarray(base_im, dtype=np.float32) / 255.0
    em = np.asarray(em_im, dtype=np.float32) / 255.0
    tw, th = base_im.size
    ew, eh = em_im.size
    t_uv = (uv_wrapped[tris[:, 0]] + uv_wrapped[tris[:, 1]] + uv_wrapped[tris[:, 2]]) / 3.0
    bu = np.clip((t_uv[:, 0] * (tw - 1)).astype(np.int32), 0, tw - 1)
    bv = np.clip((t_uv[:, 1] * (th - 1)).astype(np.int32), 0, th - 1)
    eu = np.clip((t_uv[:, 0] * (ew - 1)).astype(np.int32), 0, ew - 1)
    ev = np.clip((t_uv[:, 1] * (eh - 1)).astype(np.int32), 0, eh - 1)
    tri_rgb = np.clip(tex[bv, bu, :3] * 0.92 + em[ev, eu, :3] * em[ev, eu, 3:4] * 1.15, 0.0, 1.0)

    pw, ph = 340, 320
    canvas = Image.new("RGB", (pw * 4, ph), (28, 30, 38))
    draw = ImageDraw.Draw(canvas)
    ld = np.array([0.25, 0.70, 0.65], dtype=np.float32)
    ld /= np.linalg.norm(ld)

    p0, p1, p2 = pos0[tris[:, 0]], pos0[tris[:, 1]], pos0[tris[:, 2]]
    t_ctr = (p0 + p1 + p2) / 3.0
    fn = np.cross(p1 - p0, p2 - p0)
    fn /= np.maximum(np.linalg.norm(fn, axis=1, keepdims=True), 1e-6)

    # 4 views: Top-Down (X, -Z sorted +Y), Left Side (+Z, +Y sorted -X), Right Side (-Z, +Y sorted +X), Front (+X, +Y sorted +Z)
    views = [
        ("Top-Down (Both Halves)", 0, 2, 1, 1, 1, 1),
        ("Left Side (X < 0 Front)", 2, 1, 0, -1, 1, -1),
        ("Right Side (X > 0 Front)", 2, 1, 0, 1, 1, 1),
        ("Front View (X, Y)", 0, 1, 2, 1, 1, 1),
    ]
    for vi, (title, ax, ay, depth_ax, sx, sy, sdepth) in enumerate(views):
        x0 = vi * pw
        ox, oy = x0 + pw * 0.5, ph * 0.55
        mn, mx = pos0.min(0), pos0.max(0)
        ctr = (mn + mx) * 0.5
        sc = 230.0 / max((mx - mn).max(), 1e-5)
        draw.rectangle([x0, 0, x0 + pw - 1, ph - 1], outline=(55, 60, 72))
        draw.text((x0 + 10, 8), title, fill=(240, 230, 220))
        for ti in np.argsort(t_ctr[:, depth_ax] * sdepth):
            shade = 0.55 + 0.45 * abs(float(np.dot(fn[ti], ld)))
            col = tuple(int(np.clip(c * shade * 255.0, 0, 255)) for c in tri_rgb[ti])
            pts = [
                (ox + sx * (pos0[tris[ti, k], ax] - ctr[ax]) * sc, oy - sy * (pos0[tris[ti, k], ay] - ctr[ay]) * sc)
                for k in range(3)
            ]
            draw.polygon(pts, fill=col)

    os.makedirs(PREVIEW_DIR, exist_ok=True)
    out = os.path.join(PREVIEW_DIR, "hell_wolf_both_sides_check.png")
    canvas.save(out)
    print(f"  Saved both-sides check: {out}")


if __name__ == "__main__":
    update_scythe_gui_icon()
    convert_hell_wolf()
    print("Done!")
