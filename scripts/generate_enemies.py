#!/usr/bin/env python3
"""
Armax Articulated & PBR-Textured 3D Enemy GLB Generator
Created for "Armax — Made by promyth 74"

Generates 5 verified, uncompressed, embedded-512x512-PNG glTF 2.0 binary `.glb` files
into app/src/main/assets/models/clean_glb/ with named child nodes for 60 FPS procedural
animation in EnemyAnimator.kt:
  1. enemy_bot_operator.glb  (~1.75m tall tactical soldier holding a rifle, cyan/red/blue visor)
  2. enemy_zombie.glb        (~1.75m tall hunched tattered military zombie, clawing arms)
  3. enemy_boss_zombie.glb   (~2.15m tall heavy brute zombie with glowing weak_core)
  4. enemy_drone.glb         (~0.78m wide brushed gunmetal drone with spinning rotors & eye)
  5. enemy_boss_drone.glb    (~1.38m wide armored boss drone with shield_ring & reactor weak_core)

ZERO external URIs, ZERO extensions (no Draco/meshopt/unlit), uint16 indices, clean UVs,
embedded 512x512 PNG PBR baseColor textures + valid baseColorFactor/emissiveFactor.
"""

from __future__ import annotations

import io
import json
import math
import struct
from pathlib import Path
from typing import Dict, List, Optional, Tuple

import numpy as np
from PIL import Image, ImageDraw
import trimesh

REPO_ROOT = Path(__file__).resolve().parent.parent
OUT_DIR = REPO_ROOT / "app" / "src" / "main" / "assets" / "models" / "clean_glb"


def make_texture_png_bytes(style: str, size: int = 512) -> bytes:
    rng = np.random.default_rng(74 if style == "bot" else 108 if style == "zombie" else 42)
    img = Image.new("RGBA", (size, size), (42, 48, 56, 255))
    draw = ImageDraw.Draw(img)

    if style == "bot":
        # Brushed gunmetal armor + digital camo grid + tactical gold/steel panel lines & rivets
        base = np.full((size, size, 4), [48, 56, 66, 255], dtype=np.uint8)
        # Subtle brushed horizontal grain
        grain = rng.integers(-9, 10, size=(size, 1, 1), dtype=np.int16)
        base[:, :, :3] = np.clip(base[:, :, :3].astype(np.int16) + grain, 0, 255).astype(np.uint8)
        img = Image.fromarray(base, "RGBA")
        draw = ImageDraw.Draw(img)
        # Digital camo patches across lower half
        camo_colors = [(32, 38, 44, 255), (62, 72, 82, 255), (26, 31, 36, 255), (74, 82, 70, 255)]
        for _ in range(260):
            x = int(rng.integers(0, size - 24))
            y = int(rng.integers(0, size - 24))
            w = int(rng.integers(10, 46))
            h = int(rng.integers(8, 28))
            draw.rectangle([x, y, x + w, y + h], fill=camo_colors[int(rng.integers(0, len(camo_colors)))])
        # Armor plate seam grid & rivets
        for g in range(0, size, 64):
            draw.line([(g, 0), (g, size)], fill=(20, 24, 30, 255), width=3)
            draw.line([(0, g), (size, g)], fill=(20, 24, 30, 255), width=3)
            draw.line([(g + 2, 0), (g + 2, size)], fill=(92, 106, 120, 255), width=1)
        for gx in range(16, size, 64):
            for gy in range(16, size, 64):
                draw.ellipse([gx - 3, gy - 3, gx + 3, gy + 3], fill=(120, 134, 148, 255))
        # Accent tactical trim strip near bottom
        draw.rectangle([0, size - 28, size, size - 14], fill=(235, 176, 20, 255))

    elif style == "zombie":
        # Tattered olive-slate uniform + bruised organic patches + toxic vein streaks
        base = np.full((size, size, 4), [68, 86, 66, 255], dtype=np.uint8)
        noise = rng.integers(-18, 19, size=(size, size, 1), dtype=np.int16)
        base[:, :, :3] = np.clip(base[:, :, :3].astype(np.int16) + noise, 0, 255).astype(np.uint8)
        img = Image.fromarray(base, "RGBA")
        draw = ImageDraw.Draw(img)
        bruise_colors = [(58, 42, 62, 255), (42, 54, 42, 255), (96, 36, 46, 255), (84, 108, 78, 255)]
        for _ in range(220):
            x = int(rng.integers(0, size - 20))
            y = int(rng.integers(0, size - 20))
            r = int(rng.integers(8, 36))
            draw.ellipse([x, y, x + r, y + r], fill=bruise_colors[int(rng.integers(0, len(bruise_colors)))])
        # Tattered dark claw slashes & crimson grime
        for _ in range(48):
            x0 = int(rng.integers(0, size))
            y0 = int(rng.integers(0, size))
            x1 = x0 + int(rng.integers(-60, 60))
            y1 = y0 + int(rng.integers(18, 75))
            draw.line([(x0, y0), (x1, y1)], fill=(34, 24, 30, 255), width=int(rng.integers(2, 6)))
        # Toxic glow veins
        for _ in range(18):
            x0 = int(rng.integers(0, size))
            y0 = int(rng.integers(0, size))
            draw.line([(x0, y0), (x0 + int(rng.integers(-40, 40)), y0 + int(rng.integers(10, 45)))], fill=(92, 210, 88, 255), width=2)

    elif style == "drone":
        # Brushed titanium-gunmetal panels + industrial yellow/black hazard diagonal stripes
        base = np.full((size, size, 4), [62, 70, 82, 255], dtype=np.uint8)
        grain = rng.integers(-8, 9, size=(size, 1, 1), dtype=np.int16)
        base[:, :, :3] = np.clip(base[:, :, :3].astype(np.int16) + grain, 0, 255).astype(np.uint8)
        img = Image.fromarray(base, "RGBA")
        draw = ImageDraw.Draw(img)
        for g in range(0, size, 128):
            draw.rectangle([g, 0, g + 122, 122], outline=(24, 28, 34, 255), width=4)
            draw.line([(g + 8, 8), (g + 114, 8)], fill=(132, 148, 166, 255), width=2)
        # Hazard gold stripe band
        hy0, hy1 = size - 96, size - 48
        draw.rectangle([0, hy0, size, hy1], fill=(24, 26, 30, 255))
        for x in range(-size, size * 2, 48):
            draw.polygon([(x, hy1), (x + 24, hy1), (x + 56, hy0), (x + 32, hy0)], fill=(235, 176, 20, 255))
        # Subtle carbon hex weave dots
        for gx in range(12, size, 24):
            for gy in range(160, size - 120, 24):
                draw.ellipse([gx - 2, gy - 2, gx + 2, gy + 2], fill=(42, 48, 56, 255))

    else:
        # Solid clean emissive/armor swatch
        draw.rectangle([0, 0, size, size], fill=(220, 228, 240, 255))

    bio = io.BytesIO()
    img.save(bio, format="PNG", optimize=True)
    return bio.getvalue()


def _box_mesh_uv(cx: float, cy: float, cz: float, sx: float, sy: float, sz: float, pitch_deg: float = 0.0, yaw_deg: float = 0.0) -> Tuple[np.ndarray, np.ndarray, np.ndarray, np.ndarray]:
    box = trimesh.creation.box(extents=[sx, sy, sz])
    tf = np.eye(4, dtype=np.float64)
    if abs(pitch_deg) > 1e-4:
        r = math.radians(pitch_deg)
        c, s = math.cos(r), math.sin(r)
        tf = tf @ np.array([[1, 0, 0, 0], [0, c, -s, 0], [0, s, c, 0], [0, 0, 0, 1]], dtype=np.float64)
    if abs(yaw_deg) > 1e-4:
        r = math.radians(yaw_deg)
        c, s = math.cos(r), math.sin(r)
        tf = np.array([[c, 0, s, 0], [0, 1, 0, 0], [-s, 0, c, 0], [0, 0, 0, 1]], dtype=np.float64) @ tf
    tf[:3, 3] = [cx, cy, cz]
    box.apply_transform(tf)
    tris = box.vertices[box.faces]  # (12, 3, 3)
    fn = np.cross(tris[:, 1] - tris[:, 0], tris[:, 2] - tris[:, 0])
    fn = fn / np.maximum(np.linalg.norm(fn, axis=1, keepdims=True), 1e-8)
    pos = tris.reshape(-1, 3).astype(np.float32)
    nrm = np.repeat(fn, 3, axis=0).astype(np.float32)
    # Clean box planar UVs per triangle from dominant normal axis
    uv = np.zeros((len(pos), 2), dtype=np.float32)
    for fi in range(len(tris)):
        an = np.abs(fn[fi])
        for vi in range(3):
            p = tris[fi, vi]
            if an[0] >= an[1] and an[0] >= an[2]:
                uv[fi * 3 + vi] = [(p[2] - cz) / max(sz, 0.05) + 0.5, (p[1] - cy) / max(sy, 0.05) + 0.5]
            elif an[1] >= an[2]:
                uv[fi * 3 + vi] = [(p[0] - cx) / max(sx, 0.05) + 0.5, (p[2] - cz) / max(sz, 0.05) + 0.5]
            else:
                uv[fi * 3 + vi] = [(p[0] - cx) / max(sx, 0.05) + 0.5, (p[1] - cy) / max(sy, 0.05) + 0.5]
    uv = np.clip(uv, 0.0, 1.0)
    idx = np.arange(len(pos), dtype=np.uint16)
    return pos, nrm, uv, idx


def _cyl_mesh_uv(cx: float, cy: float, cz: float, radius: float, height: float, sections: int = 16, pitch_deg: float = 0.0, roll_deg: float = 0.0) -> Tuple[np.ndarray, np.ndarray, np.ndarray, np.ndarray]:
    cyl = trimesh.creation.cylinder(radius=radius, height=height, sections=sections)
    tf = np.eye(4, dtype=np.float64)
    if abs(pitch_deg) > 1e-4:
        r = math.radians(pitch_deg)
        c, s = math.cos(r), math.sin(r)
        tf = tf @ np.array([[1, 0, 0, 0], [0, c, -s, 0], [0, s, c, 0], [0, 0, 0, 1]], dtype=np.float64)
    if abs(roll_deg) > 1e-4:
        r = math.radians(roll_deg)
        c, s = math.cos(r), math.sin(r)
        tf = tf @ np.array([[c, -s, 0, 0], [s, c, 0, 0], [0, 0, 1, 0], [0, 0, 0, 1]], dtype=np.float64)
    tf[:3, 3] = [cx, cy, cz]
    cyl.apply_transform(tf)
    tris = cyl.vertices[cyl.faces]
    fn = np.cross(tris[:, 1] - tris[:, 0], tris[:, 2] - tris[:, 0])
    fn = fn / np.maximum(np.linalg.norm(fn, axis=1, keepdims=True), 1e-8)
    pos = tris.reshape(-1, 3).astype(np.float32)
    nrm = np.repeat(fn, 3, axis=0).astype(np.float32)
    uv = np.zeros((len(pos), 2), dtype=np.float32)
    for k in range(len(pos)):
        dx = pos[k, 0] - cx
        dz = pos[k, 2] - cz
        uv[k, 0] = (math.atan2(dx, dz) / (2.0 * math.pi)) + 0.5
        uv[k, 1] = np.clip((pos[k, 1] - cy) / max(height, 0.05) + 0.5, 0.0, 1.0)
    idx = np.arange(len(pos), dtype=np.uint16)
    return pos, nrm, uv, idx


def _merge_parts(parts: List[Tuple[np.ndarray, np.ndarray, np.ndarray, np.ndarray]]) -> Tuple[np.ndarray, np.ndarray, np.ndarray, np.ndarray]:
    pos_list, nrm_list, uv_list, idx_list = [], [], [], []
    base = 0
    for p, n, u, i in parts:
        pos_list.append(p)
        nrm_list.append(n)
        uv_list.append(u)
        idx_list.append((i + base).astype(np.uint16))
        base += len(p)
    return (
        np.vstack(pos_list).astype(np.float32),
        np.vstack(nrm_list).astype(np.float32),
        np.vstack(uv_list).astype(np.float32),
        np.concatenate(idx_list).astype(np.uint16),
    )


def _ring_mesh_uv(cx: float, cy: float, cz: float, major_r: float, thickness: float, height: float, segments: int = 20) -> Tuple[np.ndarray, np.ndarray, np.ndarray, np.ndarray]:
    """Hollow polygonal ring for drone rotors & boss energy shield ring."""
    boxes = []
    chord = 2.0 * major_r * math.sin(math.pi / segments) * 1.12
    for s in range(segments):
        ang = (2.0 * math.pi * s) / segments
        px = cx + math.sin(ang) * major_r
        pz = cz + math.cos(ang) * major_r
        boxes.append(_box_mesh_uv(px, cy, pz, chord, height, thickness, yaw_deg=math.degrees(ang)))
    return _merge_parts(boxes)


def write_articulated_textured_glb(
    out_path: Path,
    nodes_spec: List[Dict],
    texture_png: bytes,
) -> Tuple[int, int]:
    """
    Writes an uncompressed glTF 2.0 binary (.glb) with:
      - Embedded 512x512 PNG texture in chunk 1 (zero external URIs!)
      - Named articulated child nodes under root node `root` (with local pivot translations!)
      - Clean POSITION, NORMAL, TEXCOORD_0, uint16 indices
      - Valid pbrMetallicRoughness + emissiveFactor
    Returns (total_triangles, node_count).
    """
    bin_chunks = bytearray()
    buffer_views = []
    accessors = []
    materials = []
    gl_meshes = []
    gl_nodes = []

    def pad4(buf: bytearray) -> None:
        rem = len(buf) % 4
        if rem:
            buf.extend(b"\x00" * (4 - rem))

    # 1. Embed 512x512 PNG texture first
    pad4(bin_chunks)
    img_off = len(bin_chunks)
    bin_chunks.extend(texture_png)
    pad4(bin_chunks)
    bv_img = len(buffer_views)
    buffer_views.append({
        "buffer": 0,
        "byteOffset": img_off,
        "byteLength": len(texture_png),
    })

    textures = [{"source": 0, "sampler": 0}]
    images = [{"bufferView": bv_img, "mimeType": "image/png", "name": f"{out_path.stem}_albedo"}]
    samplers = [{"magFilter": 9729, "minFilter": 9987, "wrapS": 10497, "wrapT": 10497}]

    total_tris = 0
    child_indices = []
    # Reserve node 0 as root
    gl_nodes.append({"name": "root", "children": []})

    for idx, ns in enumerate(nodes_spec):
        pos, nrm, uv, indices = _merge_parts(ns["geom_parts"])
        total_tris += len(indices) // 3

        pad4(bin_chunks)
        p_off = len(bin_chunks)
        p_bytes = pos.tobytes()
        bin_chunks.extend(p_bytes)
        bv_p = len(buffer_views)
        buffer_views.append({"buffer": 0, "byteOffset": p_off, "byteLength": len(p_bytes), "target": 34962})
        acc_p = len(accessors)
        accessors.append({
            "bufferView": bv_p,
            "componentType": 5126,
            "count": int(len(pos)),
            "type": "VEC3",
            "min": [round(float(x), 5) for x in pos.min(axis=0)],
            "max": [round(float(x), 5) for x in pos.max(axis=0)],
        })

        pad4(bin_chunks)
        n_off = len(bin_chunks)
        n_bytes = nrm.tobytes()
        bin_chunks.extend(n_bytes)
        bv_n = len(buffer_views)
        buffer_views.append({"buffer": 0, "byteOffset": n_off, "byteLength": len(n_bytes), "target": 34962})
        acc_n = len(accessors)
        accessors.append({"bufferView": bv_n, "componentType": 5126, "count": int(len(nrm)), "type": "VEC3"})

        pad4(bin_chunks)
        u_off = len(bin_chunks)
        u_bytes = uv.tobytes()
        bin_chunks.extend(u_bytes)
        bv_u = len(buffer_views)
        buffer_views.append({"buffer": 0, "byteOffset": u_off, "byteLength": len(u_bytes), "target": 34962})
        acc_u = len(accessors)
        accessors.append({"bufferView": bv_u, "componentType": 5126, "count": int(len(uv)), "type": "VEC2"})

        pad4(bin_chunks)
        i_off = len(bin_chunks)
        i_bytes = indices.tobytes()
        bin_chunks.extend(i_bytes)
        pad4(bin_chunks)
        bv_i = len(buffer_views)
        buffer_views.append({"buffer": 0, "byteOffset": i_off, "byteLength": len(i_bytes), "target": 34963})
        acc_i = len(accessors)
        accessors.append({
            "bufferView": bv_i,
            "componentType": 5123,
            "count": int(len(indices)),
            "type": "SCALAR",
            "min": [int(indices.min())],
            "max": [int(indices.max())],
        })

        use_tex = ns.get("use_texture", True)
        bc = ns["base_color"]
        pbr = {
            "baseColorFactor": [round(float(bc[0]), 4), round(float(bc[1]), 4), round(float(bc[2]), 4), round(float(ns.get("alpha", 1.0)), 4)],
            "metallicFactor": round(float(ns.get("metallic", 0.45)), 4),
            "roughnessFactor": round(float(ns.get("roughness", 0.48)), 4),
        }
        if use_tex:
            pbr["baseColorTexture"] = {"index": 0}
        mat_obj = {
            "name": f"mat_{ns['name']}",
            "pbrMetallicRoughness": pbr,
            "doubleSided": True,
            "alphaMode": "BLEND" if ns.get("alpha", 1.0) < 0.99 else "OPAQUE",
        }
        em = ns.get("emissive")
        if em and any(c > 0.001 for c in em):
            mat_obj["emissiveFactor"] = [round(float(c), 4) for c in em]
        mat_idx = len(materials)
        materials.append(mat_obj)

        mesh_idx = len(gl_meshes)
        gl_meshes.append({
            "name": f"mesh_{ns['name']}",
            "primitives": [{
                "mode": 4,
                "attributes": {"POSITION": acc_p, "NORMAL": acc_n, "TEXCOORD_0": acc_u},
                "indices": acc_i,
                "material": mat_idx,
            }],
        })

        pivot = ns.get("pivot", [0.0, 0.0, 0.0])
        node_idx = len(gl_nodes)
        gl_nodes.append({
            "name": ns["name"],
            "mesh": mesh_idx,
            "translation": [round(float(pivot[0]), 5), round(float(pivot[1]), 5), round(float(pivot[2]), 5)],
        })
        child_indices.append(node_idx)

    gl_nodes[0]["children"] = child_indices
    pad4(bin_chunks)

    doc = {
        "asset": {"version": "2.0", "generator": "ArmaxArticulatedEnemyGen-1.0"},
        "scene": 0,
        "scenes": [{"nodes": [0]}],
        "nodes": gl_nodes,
        "meshes": gl_meshes,
        "materials": materials,
        "textures": textures,
        "images": images,
        "samplers": samplers,
        "accessors": accessors,
        "bufferViews": buffer_views,
        "buffers": [{"byteLength": len(bin_chunks)}],
    }

    j_bytes = json.dumps(doc, separators=(",", ":")).encode("utf-8")
    j_pad = (4 - (len(j_bytes) % 4)) % 4
    j_chunk = j_bytes + (b" " * j_pad)
    total_len = 12 + 8 + len(j_chunk) + 8 + len(bin_chunks)

    out_path.parent.mkdir(parents=True, exist_ok=True)
    with open(out_path, "wb") as f:
        f.write(struct.pack("<4sII", b"glTF", 2, total_len))
        f.write(struct.pack("<II", len(j_chunk), 0x4E4F534A))
        f.write(j_chunk)
        f.write(struct.pack("<II", len(bin_chunks), 0x004E4942))
        f.write(bin_chunks)
    return total_tris, len(gl_nodes)


def build_all_enemy_glbs() -> List[Dict]:
    bot_tex = make_texture_png_bytes("bot", 512)
    zomb_tex = make_texture_png_bytes("zombie", 512)
    drone_tex = make_texture_png_bytes("drone", 512)
    entries = []

    # 1. Tactical Armored Bot Operator (~1.75m tall, grounded at y=0, facing +Z toward player!)
    bot_nodes = [
        # Torso + armored chest plate + tactical belt + backpack (pivot at waist y=0.92)
        {
            "name": "torso",
            "pivot": [0.0, 0.92, 0.0],
            "base_color": [0.68, 0.72, 0.78],
            "metallic": 0.48,
            "roughness": 0.46,
            "geom_parts": [
                _box_mesh_uv(0.0, 0.16, 0.0, 0.42, 0.48, 0.24),       # Chest undersuit
                _box_mesh_uv(0.0, 0.19, 0.04, 0.40, 0.36, 0.22),      # Front ballistic plate
                _box_mesh_uv(0.0, 0.20, -0.17, 0.30, 0.34, 0.12),     # Tactical pack
                _box_mesh_uv(0.0, -0.04, 0.0, 0.38, 0.12, 0.25),      # Utility belt
                _box_mesh_uv(-0.27, 0.34, 0.0, 0.16, 0.18, 0.24),     # Left shoulder pauldron
                _box_mesh_uv(0.27, 0.34, 0.0, 0.16, 0.18, 0.24),      # Right shoulder pauldron
            ],
        },
        # Glowing team shoulder/chest trim strips (recolored Cyan/Red/Blue at runtime!)
        {
            "name": "team_trim",
            "pivot": [0.0, 1.24, 0.0],
            "use_texture": False,
            "base_color": [0.0, 0.94, 0.88],
            "emissive": [0.0, 0.82, 0.76],
            "metallic": 0.2,
            "roughness": 0.25,
            "geom_parts": [
                _box_mesh_uv(-0.345, 0.02, 0.0, 0.03, 0.07, 0.20),
                _box_mesh_uv(0.345, 0.02, 0.0, 0.03, 0.07, 0.20),
                _box_mesh_uv(0.0, -0.02, 0.155, 0.24, 0.035, 0.02),
            ],
        },
        # Sculpted tactical helmet (pivot at neck y=1.42)
        {
            "name": "head",
            "pivot": [0.0, 1.42, 0.0],
            "base_color": [0.58, 0.62, 0.68],
            "metallic": 0.55,
            "roughness": 0.38,
            "geom_parts": [
                _box_mesh_uv(0.0, 0.05, 0.0, 0.14, 0.10, 0.14),       # Neck collar
                _box_mesh_uv(0.0, 0.18, 0.01, 0.24, 0.25, 0.25),      # Head/jaw armor
                _box_mesh_uv(0.0, 0.26, -0.01, 0.28, 0.16, 0.29),     # Helmet shell dome
                _box_mesh_uv(0.0, 0.33, 0.04, 0.12, 0.05, 0.16),      # NVG mount rail
            ],
        },
        # Glowing helmet visor (flashes crimson-orange during 0.75s Attack Telegraph!)
        {
            "name": "visor",
            "pivot": [0.0, 1.60, 0.135],
            "use_texture": False,
            "base_color": [0.0, 0.96, 0.92],
            "emissive": [0.0, 0.92, 0.88],
            "metallic": 0.15,
            "roughness": 0.12,
            "geom_parts": [
                _box_mesh_uv(0.0, 0.0, 0.0, 0.22, 0.075, 0.045),
            ],
        },
        # Left support arm (pivot at left shoulder)
        {
            "name": "arm_l",
            "pivot": [-0.28, 1.26, 0.0],
            "base_color": [0.62, 0.66, 0.72],
            "metallic": 0.38,
            "roughness": 0.52,
            "geom_parts": [
                _box_mesh_uv(0.0, -0.14, 0.08, 0.12, 0.28, 0.12, pitch_deg=-32),
                _box_mesh_uv(0.08, -0.18, 0.28, 0.10, 0.10, 0.30, yaw_deg=18),
            ],
        },
        # Right firing arm + rifle held aimed straight toward player (+Z)!
        {
            "name": "arm_r",
            "pivot": [0.28, 1.26, 0.0],
            "base_color": [0.62, 0.66, 0.72],
            "metallic": 0.38,
            "roughness": 0.52,
            "geom_parts": [
                _box_mesh_uv(0.0, -0.14, 0.08, 0.12, 0.28, 0.12, pitch_deg=-38),
                _box_mesh_uv(-0.06, -0.18, 0.28, 0.10, 0.10, 0.30, yaw_deg=-12),
            ],
        },
        {
            "name": "weapon_rifle",
            "pivot": [0.16, 1.08, 0.36],
            "use_texture": False,
            "base_color": [0.14, 0.16, 0.20],
            "metallic": 0.85,
            "roughness": 0.28,
            "geom_parts": [
                _box_mesh_uv(0.0, 0.0, -0.04, 0.06, 0.10, 0.42),      # Receiver
                _box_mesh_uv(0.0, 0.02, 0.26, 0.028, 0.028, 0.30),    # Barrel pointing +Z
                _box_mesh_uv(0.0, -0.11, 0.04, 0.036, 0.16, 0.08, pitch_deg=10), # Mag
                _box_mesh_uv(0.0, 0.075, -0.02, 0.04, 0.045, 0.12),   # Optic
            ],
        },
        # Articulated legs + combat boots (pivots at hip y=0.84 -> feet touch y=0.0!)
        {
            "name": "leg_l",
            "pivot": [-0.12, 0.84, 0.0],
            "base_color": [0.56, 0.60, 0.66],
            "metallic": 0.30,
            "roughness": 0.58,
            "geom_parts": [
                _box_mesh_uv(0.0, -0.22, 0.0, 0.15, 0.42, 0.16),      # Thigh + knee pad
                _box_mesh_uv(0.0, -0.56, -0.01, 0.13, 0.36, 0.14),    # Shin
                _box_mesh_uv(0.0, -0.78, 0.04, 0.14, 0.12, 0.24),     # Combat boot grounded y=0
            ],
        },
        {
            "name": "leg_r",
            "pivot": [0.12, 0.84, 0.0],
            "base_color": [0.56, 0.60, 0.66],
            "metallic": 0.30,
            "roughness": 0.58,
            "geom_parts": [
                _box_mesh_uv(0.0, -0.22, 0.0, 0.15, 0.42, 0.16),
                _box_mesh_uv(0.0, -0.56, -0.01, 0.13, 0.36, 0.14),
                _box_mesh_uv(0.0, -0.78, 0.04, 0.14, 0.12, 0.24),
            ],
        },
    ]
    p_bot = OUT_DIR / "enemy_bot_operator.glb"
    tris, ncnt = write_articulated_textured_glb(p_bot, bot_nodes, bot_tex)
    entries.append(("enemy_bot_operator.glb", "armax_enemies", tris, ncnt))

    # 2. Articulated Military Zombie (~1.75m tall, grounded y=0, outstretched clawing arms)
    zombie_nodes = [
        {
            "name": "torso",
            "pivot": [0.0, 0.90, 0.0],
            "base_color": [0.76, 0.82, 0.72],
            "metallic": 0.10,
            "roughness": 0.82,
            "geom_parts": [
                _box_mesh_uv(0.0, 0.18, 0.03, 0.42, 0.46, 0.24, pitch_deg=12), # Hunched torso
                _box_mesh_uv(0.0, 0.22, 0.06, 0.36, 0.30, 0.22, pitch_deg=12), # Torn tactical vest
                _box_mesh_uv(0.0, -0.04, 0.0, 0.34, 0.14, 0.22),               # Waist
            ],
        },
        {
            "name": "head",
            "pivot": [0.0, 1.38, 0.10],
            "base_color": [0.70, 0.84, 0.66],
            "metallic": 0.08,
            "roughness": 0.76,
            "geom_parts": [
                _box_mesh_uv(0.0, 0.15, 0.03, 0.25, 0.27, 0.26, pitch_deg=14), # Skull
                _box_mesh_uv(0.0, 0.04, 0.09, 0.17, 0.09, 0.13, pitch_deg=20), # Open jaw
                _box_mesh_uv(0.0, 0.24, 0.01, 0.27, 0.11, 0.27, pitch_deg=10), # Cracked helmet rim
            ],
        },
        {
            "name": "visor",
            "pivot": [0.0, 1.56, 0.25],
            "use_texture": False,
            "base_color": [0.48, 1.0, 0.18],
            "emissive": [0.45, 0.96, 0.15],
            "metallic": 0.05,
            "roughness": 0.15,
            "geom_parts": [
                _box_mesh_uv(-0.065, 0.0, 0.0, 0.055, 0.04, 0.03),
                _box_mesh_uv(0.065, 0.0, 0.0, 0.055, 0.04, 0.03),
            ],
        },
        {
            "name": "arm_l",
            "pivot": [-0.27, 1.24, 0.08],
            "base_color": [0.70, 0.84, 0.66],
            "metallic": 0.06,
            "roughness": 0.80,
            "geom_parts": [
                _box_mesh_uv(0.0, -0.02, 0.26, 0.11, 0.12, 0.56, pitch_deg=-8),
                _box_mesh_uv(0.0, -0.05, 0.56, 0.09, 0.09, 0.12), # Claw hand
            ],
        },
        {
            "name": "arm_r",
            "pivot": [0.27, 1.20, 0.08],
            "base_color": [0.70, 0.84, 0.66],
            "metallic": 0.06,
            "roughness": 0.80,
            "geom_parts": [
                _box_mesh_uv(0.0, 0.02, 0.28, 0.11, 0.12, 0.58, pitch_deg=-14),
                _box_mesh_uv(0.0, 0.04, 0.58, 0.09, 0.09, 0.12),
            ],
        },
        {
            "name": "leg_l",
            "pivot": [-0.11, 0.84, 0.0],
            "base_color": [0.64, 0.68, 0.64],
            "metallic": 0.08,
            "roughness": 0.88,
            "geom_parts": [
                _box_mesh_uv(0.0, -0.36, 0.0, 0.14, 0.72, 0.15),
                _box_mesh_uv(0.0, -0.78, 0.03, 0.14, 0.12, 0.23),
            ],
        },
        {
            "name": "leg_r",
            "pivot": [0.11, 0.84, 0.0],
            "base_color": [0.64, 0.68, 0.64],
            "metallic": 0.08,
            "roughness": 0.88,
            "geom_parts": [
                _box_mesh_uv(0.0, -0.36, 0.0, 0.14, 0.72, 0.15),
                _box_mesh_uv(0.0, -0.78, 0.03, 0.14, 0.12, 0.23),
            ],
        },
    ]
    p_zomb = OUT_DIR / "enemy_zombie.glb"
    tris, ncnt = write_articulated_textured_glb(p_zomb, zombie_nodes, zomb_tex)
    entries.append(("enemy_zombie.glb", "armax_enemies", tris, ncnt))

    # 3. Boss Zombie Brute (~2.15m tall, armored mutated shoulders + exposed glowing weak_core!)
    bz_nodes = [
        {
            "name": "torso",
            "pivot": [0.0, 1.08, 0.0],
            "base_color": [0.68, 0.56, 0.68],
            "metallic": 0.20,
            "roughness": 0.72,
            "geom_parts": [
                _box_mesh_uv(0.0, 0.24, 0.04, 0.64, 0.62, 0.34, pitch_deg=10),
                _box_mesh_uv(-0.38, 0.44, 0.02, 0.26, 0.26, 0.30),
                _box_mesh_uv(0.38, 0.44, 0.02, 0.26, 0.26, 0.30),
                _box_mesh_uv(0.0, -0.06, 0.0, 0.46, 0.18, 0.28),
            ],
        },
        {
            "name": "weak_core",
            "pivot": [0.0, 1.32, 0.23],
            "use_texture": False,
            "base_color": [1.0, 0.18, 0.26],
            "emissive": [1.0, 0.16, 0.24],
            "metallic": 0.1,
            "roughness": 0.12,
            "geom_parts": [
                _cyl_mesh_uv(0.0, 0.0, 0.0, 0.12, 0.08, 12, pitch_deg=90),
            ],
        },
        {
            "name": "head",
            "pivot": [0.0, 1.66, 0.12],
            "base_color": [0.72, 0.62, 0.64],
            "metallic": 0.18,
            "roughness": 0.68,
            "geom_parts": [
                _box_mesh_uv(0.0, 0.18, 0.02, 0.34, 0.34, 0.32, pitch_deg=12),
                _box_mesh_uv(0.0, 0.04, 0.12, 0.22, 0.12, 0.16, pitch_deg=20),
            ],
        },
        {
            "name": "visor",
            "pivot": [0.0, 1.88, 0.29],
            "use_texture": False,
            "base_color": [1.0, 0.20, 0.12],
            "emissive": [1.0, 0.22, 0.12],
            "metallic": 0.05,
            "roughness": 0.12,
            "geom_parts": [
                _box_mesh_uv(-0.085, 0.0, 0.0, 0.075, 0.05, 0.035),
                _box_mesh_uv(0.085, 0.0, 0.0, 0.075, 0.05, 0.035),
            ],
        },
        {
            "name": "arm_l",
            "pivot": [-0.42, 1.48, 0.06],
            "base_color": [0.70, 0.56, 0.64],
            "metallic": 0.14,
            "roughness": 0.72,
            "geom_parts": [
                _box_mesh_uv(0.0, -0.02, 0.30, 0.18, 0.19, 0.68, pitch_deg=-10),
                _box_mesh_uv(0.0, -0.06, 0.66, 0.16, 0.16, 0.18),
            ],
        },
        {
            "name": "arm_r",
            "pivot": [0.42, 1.44, 0.06],
            "base_color": [0.70, 0.56, 0.64],
            "metallic": 0.14,
            "roughness": 0.72,
            "geom_parts": [
                _box_mesh_uv(0.0, 0.02, 0.32, 0.18, 0.19, 0.70, pitch_deg=-16),
                _box_mesh_uv(0.0, 0.05, 0.68, 0.16, 0.16, 0.18),
            ],
        },
        {
            "name": "leg_l",
            "pivot": [-0.16, 1.00, 0.0],
            "base_color": [0.54, 0.48, 0.56],
            "metallic": 0.12,
            "roughness": 0.80,
            "geom_parts": [
                _box_mesh_uv(0.0, -0.44, 0.0, 0.21, 0.86, 0.22),
                _box_mesh_uv(0.0, -0.92, 0.04, 0.22, 0.16, 0.30),
            ],
        },
        {
            "name": "leg_r",
            "pivot": [0.16, 1.00, 0.0],
            "base_color": [0.54, 0.48, 0.56],
            "metallic": 0.12,
            "roughness": 0.80,
            "geom_parts": [
                _box_mesh_uv(0.0, -0.44, 0.0, 0.21, 0.86, 0.22),
                _box_mesh_uv(0.0, -0.92, 0.04, 0.22, 0.16, 0.30),
            ],
        },
    ]
    p_bz = OUT_DIR / "enemy_boss_zombie.glb"
    tris, ncnt = write_articulated_textured_glb(p_bz, bz_nodes, zomb_tex)
    entries.append(("enemy_boss_zombie.glb", "armax_enemies", tris, ncnt))

    # 4. Multi-part Armored Sci-Fi Combat Drone (~0.78m wide, spinning rotor_l/rotor_r, glowing red eye)
    drone_nodes = [
        {
            "name": "torso",
            "pivot": [0.0, 0.0, 0.0],
            "base_color": [0.76, 0.80, 0.86],
            "metallic": 0.78,
            "roughness": 0.30,
            "geom_parts": [
                _box_mesh_uv(0.0, 0.0, 0.0, 0.36, 0.16, 0.38),       # Armored hull
                _box_mesh_uv(0.0, 0.10, -0.02, 0.26, 0.06, 0.28),    # Top dome plate
                _box_mesh_uv(-0.28, 0.02, 0.0, 0.28, 0.045, 0.12, yaw_deg=14),  # Pylon L
                _box_mesh_uv(0.28, 0.02, 0.0, 0.28, 0.045, 0.12, yaw_deg=-14),  # Pylon R
                _box_mesh_uv(0.0, -0.11, 0.04, 0.18, 0.08, 0.20),    # Under-slung turret pod
                _cyl_mesh_uv(-0.055, -0.12, 0.18, 0.018, 0.18, 8, pitch_deg=90),
                _cyl_mesh_uv(0.055, -0.12, 0.18, 0.018, 0.18, 8, pitch_deg=90),
            ],
        },
        {
            "name": "visor",
            "pivot": [0.0, 0.01, 0.205],
            "use_texture": False,
            "base_color": [1.0, 0.18, 0.18],
            "emissive": [1.0, 0.18, 0.16],
            "metallic": 0.12,
            "roughness": 0.12,
            "geom_parts": [
                _cyl_mesh_uv(0.0, 0.0, 0.0, 0.068, 0.05, 14, pitch_deg=90),
            ],
        },
        {
            "name": "rotor_l",
            "pivot": [-0.39, 0.06, 0.0],
            "use_texture": False,
            "base_color": [0.0, 0.90, 0.84],
            "emissive": [0.0, 0.72, 0.68],
            "metallic": 0.4,
            "roughness": 0.25,
            "geom_parts": [
                _ring_mesh_uv(0.0, 0.0, 0.0, 0.12, 0.025, 0.032, 14),
                _box_mesh_uv(0.0, 0.0, 0.0, 0.21, 0.014, 0.032),
                _box_mesh_uv(0.0, 0.0, 0.0, 0.032, 0.014, 0.21),
            ],
        },
        {
            "name": "rotor_r",
            "pivot": [0.39, 0.06, 0.0],
            "use_texture": False,
            "base_color": [0.0, 0.90, 0.84],
            "emissive": [0.0, 0.72, 0.68],
            "metallic": 0.4,
            "roughness": 0.25,
            "geom_parts": [
                _ring_mesh_uv(0.0, 0.0, 0.0, 0.12, 0.025, 0.032, 14),
                _box_mesh_uv(0.0, 0.0, 0.0, 0.21, 0.014, 0.032),
                _box_mesh_uv(0.0, 0.0, 0.0, 0.032, 0.014, 0.21),
            ],
        },
    ]
    p_dr = OUT_DIR / "enemy_drone.glb"
    tris, ncnt = write_articulated_textured_glb(p_dr, drone_nodes, drone_tex)
    entries.append(("enemy_drone.glb", "armax_enemies", tris, ncnt))

    # 5. Armored Boss Drone (~1.38m wide, spinning rotors, reactor weak_core, translucent cyan shield_ring!)
    bd_nodes = [
        {
            "name": "torso",
            "pivot": [0.0, 0.0, 0.0],
            "base_color": [0.72, 0.74, 0.80],
            "metallic": 0.84,
            "roughness": 0.26,
            "geom_parts": [
                _box_mesh_uv(0.0, 0.0, 0.0, 0.56, 0.26, 0.52),
                _box_mesh_uv(0.0, 0.16, 0.0, 0.40, 0.10, 0.36),
                _box_mesh_uv(-0.46, 0.04, 0.0, 0.34, 0.16, 0.38),
                _box_mesh_uv(0.46, 0.04, 0.0, 0.34, 0.16, 0.38),
                _box_mesh_uv(-0.22, 0.22, 0.0, 0.08, 0.16, 0.28),
                _box_mesh_uv(0.22, 0.22, 0.0, 0.08, 0.16, 0.28),
                _cyl_mesh_uv(-0.14, -0.16, 0.26, 0.03, 0.26, 8, pitch_deg=90),
                _cyl_mesh_uv(0.14, -0.16, 0.26, 0.03, 0.26, 8, pitch_deg=90),
            ],
        },
        {
            "name": "weak_core",
            "pivot": [0.0, 0.0, 0.29],
            "use_texture": False,
            "base_color": [1.0, 0.22, 0.12],
            "emissive": [1.0, 0.26, 0.10],
            "metallic": 0.1,
            "roughness": 0.1,
            "geom_parts": [
                _cyl_mesh_uv(0.0, 0.0, 0.0, 0.12, 0.08, 16, pitch_deg=90),
            ],
        },
        {
            "name": "visor",
            "pivot": [0.0, 0.14, 0.25],
            "use_texture": False,
            "base_color": [0.98, 0.72, 0.10],
            "emissive": [0.92, 0.62, 0.06],
            "metallic": 0.4,
            "roughness": 0.18,
            "geom_parts": [
                _box_mesh_uv(0.0, 0.0, 0.0, 0.44, 0.05, 0.05),
            ],
        },
        {
            "name": "rotor_l",
            "pivot": [-0.58, 0.16, 0.0],
            "use_texture": False,
            "base_color": [1.0, 0.56, 0.10],
            "emissive": [0.9, 0.45, 0.05],
            "metallic": 0.5,
            "roughness": 0.25,
            "geom_parts": [
                _ring_mesh_uv(0.0, 0.0, 0.0, 0.16, 0.03, 0.04, 16),
                _box_mesh_uv(0.0, 0.0, 0.0, 0.29, 0.018, 0.04),
                _box_mesh_uv(0.0, 0.0, 0.0, 0.04, 0.018, 0.29),
            ],
        },
        {
            "name": "rotor_r",
            "pivot": [0.58, 0.16, 0.0],
            "use_texture": False,
            "base_color": [1.0, 0.56, 0.10],
            "emissive": [0.9, 0.45, 0.05],
            "metallic": 0.5,
            "roughness": 0.25,
            "geom_parts": [
                _ring_mesh_uv(0.0, 0.0, 0.0, 0.16, 0.03, 0.04, 16),
                _box_mesh_uv(0.0, 0.0, 0.0, 0.29, 0.018, 0.04),
                _box_mesh_uv(0.0, 0.0, 0.0, 0.04, 0.018, 0.29),
            ],
        },
        {
            "name": "shield_ring",
            "pivot": [0.0, 0.0, 0.0],
            "use_texture": False,
            "base_color": [0.0, 0.90, 1.0],
            "emissive": [0.0, 0.72, 0.92],
            "alpha": 0.42,
            "metallic": 0.1,
            "roughness": 0.1,
            "geom_parts": [
                _ring_mesh_uv(0.0, 0.0, 0.0, 0.80, 0.035, 0.06, 24),
            ],
        },
    ]
    p_bd = OUT_DIR / "enemy_boss_drone.glb"
    tris, ncnt = write_articulated_textured_glb(p_bd, bd_nodes, drone_tex)
    entries.append(("enemy_boss_drone.glb", "armax_enemies", tris, ncnt))

    # Refresh verified_models.json cleanly
    manifest_path = REPO_ROOT / "app" / "src" / "main" / "assets" / "data" / "verified_models.json"
    manifest = json.loads(manifest_path.read_text(encoding="utf-8")) if manifest_path.is_file() else {"version": 1, "models": [], "packs": {}}
    existing_by_name = {m["id"]: m for m in manifest.get("models", [])}

    print("=== ARMAX ARTICULATED TEXTURED ENEMY GLB EXPORT ===")
    for fname, pack, tris, ncnt in entries:
        out_p = OUT_DIR / fname
        raw = out_p.read_bytes()
        magic, ver, length = struct.unpack("<4sII", raw[:12])
        assert magic == b"glTF" and ver == 2 and length == len(raw), f"Bad GLB header: {fname}"
        c0_len, c0_type = struct.unpack("<II", raw[12:20])
        doc = json.loads(raw[20:20 + c0_len].decode("utf-8"))
        assert not doc.get("extensionsUsed") and not doc.get("extensionsRequired"), f"Forbidden extensions in {fname}"
        assert all("uri" not in b for b in doc.get("buffers", [])), f"External buffer URI in {fname}"
        assert all("uri" not in im for im in doc.get("images", [])), f"External image URI in {fname}"
        existing_by_name[out_p.stem] = {
            "id": out_p.stem,
            "assetPath": f"models/clean_glb/{fname}",
            "pack": pack,
            "source": "scripts/generate_enemies.py",
            "bytes": len(raw),
            "triangles": tris,
            "materials": len(doc["materials"]),
            "nodes": ncnt,
            "textured512": True,
            "verified": True,
        }
        print(f"  [OK] {fname:26s} | {len(raw):7d} B | {tris:4d} tris | {ncnt:2d} nodes | 512x512 PNG embedded")

    models_list = sorted(existing_by_name.values(), key=lambda x: x["id"])
    packs: Dict[str, int] = {}
    for m in models_list:
        packs[m["pack"]] = packs.get(m["pack"], 0) + 1
    manifest["totalModels"] = len(models_list)
    manifest["totalBytes"] = sum(m["bytes"] for m in models_list)
    manifest["packs"] = packs
    manifest["models"] = models_list
    manifest_path.write_text(json.dumps(manifest, indent=2), encoding="utf-8")
    print(f"  TOTAL VERIFIED GLBs: {len(models_list)} ({manifest['totalBytes'] / (1024*1024):.2f} MB)")
    return entries


if __name__ == "__main__":
    build_all_enemy_glbs()
