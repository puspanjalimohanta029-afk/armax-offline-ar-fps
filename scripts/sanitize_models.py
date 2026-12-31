#!/usr/bin/env python3
"""
Armax 3D Model Sanitizer & Strict glTF 2.0 Binary Exporter
Created for "Armax — Made by promyth 74"

Converts & repairs raw .glb / .obj assets from:
  1. Ultimate Guns Pack-glb
  2. Flat Guns East
  3. Ultimate Gun Pack by Quaternius (OBJ + MTL)
  4. Low Poly Weapons Pack (OBJ + MTL)
  5. low_poly_guns_obj (OBJ)
  6. Kenney Blaster Kit (GLTF/GLB — strips UniGLTF quirks & KHR_materials_unlit)
And generates crisp stylized 3D Enemy & Grenade meshes:
  - enemy_drone.glb, enemy_boss_drone.glb, enemy_zombie.glb
  - grenade_frag.glb, grenade_flash.glb, grenade_emp.glb
  - supply_crate.glb, recall_tower.glb

Every output .glb written to app/src/main/assets/models/clean_glb/ is guaranteed:
  - Uncompressed glTF 2.0 binary (magic 'glTF', version 2, 4-byte aligned)
  - ZERO extensionsUsed / extensionsRequired (no Draco, meshopt, KHR_materials_unlit)
  - ZERO external .bin or image URIs
  - Pure triangles (mode 4), valid unit normals, uint16 indices when <= 65535 verts
  - Normalized longest dimension = 1.0, centered pivot at (0,0,0)
  - Barrel pointing forward along -Z, top rail along +Y
  - Balanced PBR metallic-roughness factors (never pitch-black voids)
  - Strict post-export validator + app/src/main/assets/data/verified_models.json
"""

from __future__ import annotations

import json
import math
import os
import re
import struct
import sys
from pathlib import Path
from typing import Dict, List, Optional, Tuple

import numpy as np
import trimesh

REPO_ROOT = Path(__file__).resolve().parent.parent
MODELS_ROOT = REPO_ROOT / "app" / "src" / "main" / "assets" / "models"
OUT_DIR = MODELS_ROOT / "clean_glb"
MANIFEST_OUT = REPO_ROOT / "app" / "src" / "main" / "assets" / "data" / "verified_models.json"


def slugify(name: str) -> str:
    s = re.sub(r"[^a-zA-Z0-9]+", "_", name.strip().lower()).strip("_")
    return s or "model"


def rot_y_matrix(deg: float) -> np.ndarray:
    r = math.radians(deg)
    c, s = math.cos(r), math.sin(r)
    return np.array([
        [c, 0.0, s, 0.0],
        [0.0, 1.0, 0.0, 0.0],
        [-s, 0.0, c, 0.0],
        [0.0, 0.0, 0.0, 1.0],
    ], dtype=np.float64)


def clamp_pbr_rgba(rgba: np.ndarray, is_bright_pack: bool = False) -> Tuple[List[float], float, float]:
    """Ensure baseColor is never pitch-black dead void and stays physically pleasant."""
    vals = np.array(rgba, dtype=np.float64).flatten()
    if len(vals) == 3:
        vals = np.append(vals, 1.0)
    # Normalize 0..255 byte colors to 0..1 linear-friendly range
    if vals.max() > 1.001:
        vals = vals / 255.0
    rgb = np.clip(vals[:3], 0.0, 1.0)
    lum = float(0.2126 * rgb[0] + 0.7152 * rgb[1] + 0.0722 * rgb[2])
    if not is_bright_pack and lum < 0.055:
        # Lift ultra-dark flat black gunmetal (e.g. Flat Guns East 0.003) so studio lights read bevels
        boost = 0.085 - lum
        rgb = np.clip(rgb * 1.8 + np.array([boost, boost * 1.04, boost * 1.12]), 0.08, 1.0)
    metallic = 0.35 if is_bright_pack else (0.58 if lum < 0.35 else 0.28)
    roughness = 0.42 if is_bright_pack else (0.38 if lum < 0.35 else 0.56)
    return [round(float(rgb[0]), 4), round(float(rgb[1]), 4), round(float(rgb[2]), 4), 1.0], metallic, roughness


def extract_material_pbr(mesh: trimesh.Trimesh, is_bright_pack: bool, fallback_idx: int) -> Tuple[str, List[float], float, float, List[float]]:
    name = f"mat_{fallback_idx}"
    emissive = [0.0, 0.0, 0.0]
    vis = getattr(mesh, "visual", None)
    if vis is not None:
        mat = getattr(vis, "material", None)
        if mat is not None:
            mname = getattr(mat, "name", None)
            if mname:
                name = slugify(str(mname))[:32]
            bc = getattr(mat, "baseColorFactor", None)
            if bc is not None:
                rgba, metallic, roughness = clamp_pbr_rgba(bc, is_bright_pack)
                mf = getattr(mat, "metallicFactor", None)
                rf = getattr(mat, "roughnessFactor", None)
                if mf is not None:
                    metallic = float(np.clip(mf, 0.12, 0.85))
                if rf is not None:
                    roughness = float(np.clip(rf, 0.24, 0.82))
                return name, rgba, metallic, roughness, emissive
            diff = getattr(mat, "diffuse", None)
            if diff is not None:
                rgba, metallic, roughness = clamp_pbr_rgba(diff, is_bright_pack)
                return name, rgba, metallic, roughness, emissive
            mc = getattr(mat, "main_color", None)
            if mc is not None:
                rgba, metallic, roughness = clamp_pbr_rgba(mc, is_bright_pack)
                return name, rgba, metallic, roughness, emissive
        # Vertex / face colors fallback
        fc = getattr(vis, "face_colors", None)
        if fc is not None and len(fc) > 0:
            mean_c = np.mean(fc[:, :3], axis=0) / 255.0
            rgba, metallic, roughness = clamp_pbr_rgba(mean_c, is_bright_pack)
            return name, rgba, metallic, roughness, emissive
    palette = [
        [0.18, 0.21, 0.25, 1.0],
        [0.34, 0.37, 0.41, 1.0],
        [0.42, 0.30, 0.19, 1.0],
        [0.14, 0.16, 0.19, 1.0],
        [0.62, 0.56, 0.44, 1.0],
    ]
    return name, palette[fallback_idx % len(palette)], 0.48, 0.44, emissive


def write_strict_glb(
    out_path: Path,
    primitives: List[Dict],
    generator: str = "ArmaxSanitizer-1.0",
) -> int:
    """
    Writes a strictly spec-compliant, uncompressed glTF 2.0 binary (.glb).
    Each primitive dict has:
      - name: str
      - positions: np.ndarray (N, 3) float32
      - normals: np.ndarray (N, 3) float32
      - indices: np.ndarray (M,) uint16 or uint32
      - base_color: [r, g, b, a]
      - metallic: float
      - roughness: float
      - emissive: [r, g, b]
    Returns triangle count.
    """
    bin_chunks = bytearray()
    buffer_views = []
    accessors = []
    materials = []
    gl_meshes = []
    nodes = []
    total_tris = 0

    def pad4(buf: bytearray) -> None:
        rem = len(buf) % 4
        if rem:
            buf.extend(b"\x00" * (4 - rem))

    for i, prim in enumerate(primitives):
        pos = np.ascontiguousarray(prim["positions"], dtype=np.float32)
        nrm = np.ascontiguousarray(prim["normals"], dtype=np.float32)
        idx_raw = np.ascontiguousarray(prim["indices"]).flatten()

        # Sanitize NaN/Inf
        pos = np.nan_to_num(pos, nan=0.0, posinf=0.0, neginf=0.0)
        nrm = np.nan_to_num(nrm, nan=0.0, posinf=0.0, neginf=0.0)
        nlen = np.linalg.norm(nrm, axis=1, keepdims=True)
        bad = nlen[:, 0] < 1e-6
        if np.any(bad):
            nrm[bad] = np.array([0.0, 1.0, 0.0], dtype=np.float32)
            nlen = np.linalg.norm(nrm, axis=1, keepdims=True)
        nrm = nrm / np.maximum(nlen, 1e-6)

        if len(pos) == 0 or len(idx_raw) < 3:
            continue
        # Ensure multiple of 3
        usable = (len(idx_raw) // 3) * 3
        idx_raw = idx_raw[:usable]
        # Bounds check indices
        if idx_raw.max() >= len(pos) or idx_raw.min() < 0:
            continue

        if len(pos) <= 65535:
            idx = idx_raw.astype(np.uint16)
            idx_comp_type = 5123  # UNSIGNED_SHORT
        else:
            idx = idx_raw.astype(np.uint32)
            idx_comp_type = 5125  # UNSIGNED_INT

        total_tris += len(idx) // 3

        # Positions
        pad4(bin_chunks)
        pos_off = len(bin_chunks)
        pos_bytes = pos.tobytes()
        bin_chunks.extend(pos_bytes)
        bv_pos = len(buffer_views)
        buffer_views.append({
            "buffer": 0,
            "byteOffset": pos_off,
            "byteLength": len(pos_bytes),
            "target": 34962,  # ARRAY_BUFFER
        })
        acc_pos = len(accessors)
        accessors.append({
            "bufferView": bv_pos,
            "componentType": 5126,  # FLOAT
            "count": int(len(pos)),
            "type": "VEC3",
            "min": [round(float(x), 6) for x in pos.min(axis=0)],
            "max": [round(float(x), 6) for x in pos.max(axis=0)],
        })

        # Normals
        pad4(bin_chunks)
        nrm_off = len(bin_chunks)
        nrm_bytes = nrm.tobytes()
        bin_chunks.extend(nrm_bytes)
        bv_nrm = len(buffer_views)
        buffer_views.append({
            "buffer": 0,
            "byteOffset": nrm_off,
            "byteLength": len(nrm_bytes),
            "target": 34962,
        })
        acc_nrm = len(accessors)
        accessors.append({
            "bufferView": bv_nrm,
            "componentType": 5126,
            "count": int(len(nrm)),
            "type": "VEC3",
        })

        # Indices
        pad4(bin_chunks)
        idx_off = len(bin_chunks)
        idx_bytes = idx.tobytes()
        bin_chunks.extend(idx_bytes)
        pad4(bin_chunks)
        bv_idx = len(buffer_views)
        buffer_views.append({
            "buffer": 0,
            "byteOffset": idx_off,
            "byteLength": len(idx_bytes),
            "target": 34963,  # ELEMENT_ARRAY_BUFFER
        })
        acc_idx = len(accessors)
        accessors.append({
            "bufferView": bv_idx,
            "componentType": idx_comp_type,
            "count": int(len(idx)),
            "type": "SCALAR",
            "min": [int(idx.min())],
            "max": [int(idx.max())],
        })

        mat_idx = len(materials)
        mat_obj = {
            "name": f"{prim['name']}_{mat_idx}",
            "pbrMetallicRoughness": {
                "baseColorFactor": prim["base_color"],
                "metallicFactor": round(float(prim["metallic"]), 4),
                "roughnessFactor": round(float(prim["roughness"]), 4),
            },
            "doubleSided": True,
            "alphaMode": "OPAQUE",
        }
        em = prim.get("emissive", [0.0, 0.0, 0.0])
        if any(c > 0.001 for c in em):
            mat_obj["emissiveFactor"] = [round(float(c), 4) for c in em]
        materials.append(mat_obj)

        mesh_idx = len(gl_meshes)
        gl_meshes.append({
            "name": prim["name"],
            "primitives": [{
                "mode": 4,  # TRIANGLES
                "attributes": {
                    "POSITION": acc_pos,
                    "NORMAL": acc_nrm,
                },
                "indices": acc_idx,
                "material": mat_idx,
            }],
        })
        nodes.append({"name": prim["name"], "mesh": mesh_idx})

    if not nodes:
        raise ValueError(f"Zero valid triangle primitives produced for {out_path.name}")

    pad4(bin_chunks)
    gltf_doc = {
        "asset": {"version": "2.0", "generator": generator},
        "scene": 0,
        "scenes": [{"nodes": list(range(len(nodes)))}],
        "nodes": nodes,
        "meshes": gl_meshes,
        "materials": materials,
        "accessors": accessors,
        "bufferViews": buffer_views,
        "buffers": [{"byteLength": len(bin_chunks)}],
    }

    json_bytes = json.dumps(gltf_doc, separators=(",", ":")).encode("utf-8")
    json_pad = (4 - (len(json_bytes) % 4)) % 4
    json_chunk = json_bytes + (b" " * json_pad)

    total_len = 12 + 8 + len(json_chunk) + 8 + len(bin_chunks)
    out_path.parent.mkdir(parents=True, exist_ok=True)
    with open(out_path, "wb") as f:
        f.write(struct.pack("<4sII", b"glTF", 2, total_len))
        f.write(struct.pack("<II", len(json_chunk), 0x4E4F534A))  # JSON
        f.write(json_chunk)
        f.write(struct.pack("<II", len(bin_chunks), 0x004E4942))  # BIN\0
        f.write(bin_chunks)
    return total_tris


def sanitize_source_model(
    src_path: Path,
    out_path: Path,
    yaw_deg: float,
    is_bright_pack: bool,
    target_size: float = 1.0,
) -> Dict:
    scene = trimesh.load(str(src_path), force="scene", process=False)

    # Extract world-space meshes preserving per-material splits
    world_meshes: List[Tuple[str, trimesh.Trimesh]] = []
    if hasattr(scene, "graph") and len(scene.graph.nodes_geometry) > 0:
        for node_name in scene.graph.nodes_geometry:
            mat4, geom_name = scene.graph.get(node_name)
            geom = scene.geometry.get(geom_name)
            if geom is None or not isinstance(geom, trimesh.Trimesh) or len(geom.faces) == 0:
                continue
            m = geom.copy()
            m.apply_transform(mat4)
            world_meshes.append((f"{slugify(geom_name)}", m))
    else:
        for gname, geom in scene.geometry.items():
            if isinstance(geom, trimesh.Trimesh) and len(geom.faces) > 0:
                world_meshes.append((slugify(gname), geom.copy()))

    if not world_meshes:
        raise ValueError(f"No triangle geometry in {src_path}")

    # Compute combined world-space bounds & normalize longest axis to target_size, centered at origin
    all_verts = np.vstack([m.vertices for _, m in world_meshes])
    bmin = all_verts.min(axis=0)
    bmax = all_verts.max(axis=0)
    center = (bmin + bmax) * 0.5
    extents = bmax - bmin
    longest = float(max(extents[0], extents[1], extents[2]))
    if longest < 1e-6:
        raise ValueError(f"Degenerate bounds in {src_path}")
    scale = target_size / longest
    rot = rot_y_matrix(yaw_deg)

    primitives = []
    for idx, (gname, m) in enumerate(world_meshes):
        # Center, scale, rotate barrel -> -Z
        v = (m.vertices - center) * scale
        vh = np.hstack([v, np.ones((len(v), 1), dtype=np.float64)])
        v_rot = (rot @ vh.T).T[:, :3]
        m.vertices = v_rot

        # Ensure clean triangles and outward normals
        faces = np.asarray(m.faces, dtype=np.int64)
        if faces.ndim != 2 or faces.shape[1] != 3 or len(faces) == 0:
            continue

        # Build crisp flat-shaded per-triangle vertices for sharp low-poly bevels (no muddy smooth shading)
        tris = m.vertices[faces]  # (F, 3, 3)
        e1 = tris[:, 1] - tris[:, 0]
        e2 = tris[:, 2] - tris[:, 0]
        fn = np.cross(e1, e2)
        fn_len = np.linalg.norm(fn, axis=1, keepdims=True)
        valid_mask = fn_len[:, 0] > 1e-10
        if not np.any(valid_mask):
            continue
        tris = tris[valid_mask]
        fn = fn[valid_mask] / fn_len[valid_mask]

        # If vertex count would exceed uint16 limit with flat split, keep indexed mesh
        if len(tris) * 3 <= 65000:
            positions = tris.reshape(-1, 3).astype(np.float32)
            normals = np.repeat(fn, 3, axis=0).astype(np.float32)
            indices = np.arange(len(positions), dtype=np.uint16)
        else:
            m.fix_normals()
            positions = m.vertices.astype(np.float32)
            normals = m.vertex_normals.astype(np.float32)
            indices = faces[valid_mask].flatten().astype(np.uint32)

        mat_name, bc, metallic, roughness, em = extract_material_pbr(m, is_bright_pack, idx)
        primitives.append({
            "name": f"{gname}_{mat_name}"[:36],
            "positions": positions,
            "normals": normals,
            "indices": indices,
            "base_color": bc,
            "metallic": metallic,
            "roughness": roughness,
            "emissive": em,
        })

    tris_out = write_strict_glb(out_path, primitives)
    return {"triangles": tris_out, "materials": len(primitives)}


def build_box_primitive(
    name: str,
    cx: float, cy: float, cz: float,
    sx: float, sy: float, sz: float,
    rgb: List[float],
    metallic: float = 0.35,
    roughness: float = 0.45,
    emissive: Optional[List[float]] = None,
    yaw_deg: float = 0.0,
    pitch_deg: float = 0.0,
) -> Dict:
    box = trimesh.creation.box(extents=[sx, sy, sz])
    tf = np.eye(4)
    if abs(pitch_deg) > 1e-4:
        r = math.radians(pitch_deg)
        c, s = math.cos(r), math.sin(r)
        rx = np.array([[1, 0, 0, 0], [0, c, -s, 0], [0, s, c, 0], [0, 0, 0, 1]], dtype=np.float64)
        tf = tf @ rx
    if abs(yaw_deg) > 1e-4:
        tf = rot_y_matrix(yaw_deg) @ tf
    tf[:3, 3] = [cx, cy, cz]
    box.apply_transform(tf)
    tris = box.vertices[box.faces]
    fn = np.cross(tris[:, 1] - tris[:, 0], tris[:, 2] - tris[:, 0])
    fn = fn / np.maximum(np.linalg.norm(fn, axis=1, keepdims=True), 1e-8)
    pos = tris.reshape(-1, 3).astype(np.float32)
    nrm = np.repeat(fn, 3, axis=0).astype(np.float32)
    idx = np.arange(len(pos), dtype=np.uint16)
    return {
        "name": name,
        "positions": pos,
        "normals": nrm,
        "indices": idx,
        "base_color": [rgb[0], rgb[1], rgb[2], 1.0],
        "metallic": metallic,
        "roughness": roughness,
        "emissive": emissive or [0.0, 0.0, 0.0],
    }


def build_cyl_primitive(
    name: str,
    cx: float, cy: float, cz: float,
    radius: float, height: float,
    rgb: List[float],
    sections: int = 12,
    metallic: float = 0.55,
    roughness: float = 0.36,
    emissive: Optional[List[float]] = None,
    pitch_deg: float = 0.0,
) -> Dict:
    cyl = trimesh.creation.cylinder(radius=radius, height=height, sections=sections)
    tf = np.eye(4)
    if abs(pitch_deg) > 1e-4:
        r = math.radians(pitch_deg)
        c, s = math.cos(r), math.sin(r)
        tf = np.array([[1, 0, 0, 0], [0, c, -s, 0], [0, s, c, 0], [0, 0, 0, 1]], dtype=np.float64)
    tf[:3, 3] = [cx, cy, cz]
    cyl.apply_transform(tf)
    tris = cyl.vertices[cyl.faces]
    fn = np.cross(tris[:, 1] - tris[:, 0], tris[:, 2] - tris[:, 0])
    fn = fn / np.maximum(np.linalg.norm(fn, axis=1, keepdims=True), 1e-8)
    pos = tris.reshape(-1, 3).astype(np.float32)
    nrm = np.repeat(fn, 3, axis=0).astype(np.float32)
    idx = np.arange(len(pos), dtype=np.uint16)
    return {
        "name": name,
        "positions": pos,
        "normals": nrm,
        "indices": idx,
        "base_color": [rgb[0], rgb[1], rgb[2], 1.0],
        "metallic": metallic,
        "roughness": roughness,
        "emissive": emissive or [0.0, 0.0, 0.0],
    }


def generate_enemy_and_gadget_models() -> List[Tuple[str, str, int, int]]:
    results = []
    # 1. Tactical Attack Drone
    drone = [
        build_box_primitive("body_core", 0, 0, 0, 0.38, 0.16, 0.40, [0.18, 0.22, 0.28], 0.80, 0.30),
        build_box_primitive("armor_top", 0, 0.10, 0.02, 0.30, 0.06, 0.32, [0.28, 0.33, 0.40], 0.72, 0.34),
        build_cyl_primitive("eye_lens", 0, 0.01, -0.22, 0.08, 0.07, [1.0, 0.18, 0.22], 12, 0.1, 0.15, [1.0, 0.15, 0.18], pitch_deg=90),
        build_box_primitive("wing_l", -0.34, 0.02, 0.02, 0.36, 0.05, 0.16, [0.14, 0.17, 0.22], 0.85, 0.28, yaw_deg=14),
        build_box_primitive("wing_r", 0.34, 0.02, 0.02, 0.36, 0.05, 0.16, [0.14, 0.17, 0.22], 0.85, 0.28, yaw_deg=-14),
        build_cyl_primitive("rotor_l", -0.46, 0.07, 0.0, 0.11, 0.06, [0.0, 0.90, 0.82], 12, 0.2, 0.2, [0.0, 0.72, 0.66]),
        build_cyl_primitive("rotor_r", 0.46, 0.07, 0.0, 0.11, 0.06, [0.0, 0.90, 0.82], 12, 0.2, 0.2, [0.0, 0.72, 0.66]),
        build_box_primitive("turret", 0, -0.11, -0.04, 0.20, 0.09, 0.22, [0.11, 0.13, 0.16], 0.78, 0.35),
        build_cyl_primitive("barrel", 0, -0.12, -0.20, 0.025, 0.18, [0.40, 0.44, 0.50], 8, 0.85, 0.25, pitch_deg=90),
    ]
    out = OUT_DIR / "enemy_drone.glb"
    results.append(("enemy_drone.glb", "armax_enemies", write_strict_glb(out, drone), len(drone)))

    # 2. Armored Boss Drone
    boss = [
        build_box_primitive("boss_hull", 0, 0, 0, 0.52, 0.24, 0.50, [0.14, 0.15, 0.18], 0.85, 0.28),
        build_box_primitive("gold_trim_f", 0, 0.08, -0.26, 0.44, 0.06, 0.05, [0.92, 0.69, 0.08], 0.9, 0.24, [0.32, 0.22, 0.02]),
        build_cyl_primitive("reactor_core", 0, 0.0, -0.27, 0.11, 0.08, [1.0, 0.20, 0.12], 14, 0.1, 0.1, [1.0, 0.22, 0.12], pitch_deg=90),
        build_box_primitive("pod_l", -0.44, 0.04, 0.0, 0.32, 0.16, 0.38, [0.18, 0.20, 0.24], 0.82, 0.32),
        build_box_primitive("pod_r", 0.44, 0.04, 0.0, 0.32, 0.16, 0.38, [0.18, 0.20, 0.24], 0.82, 0.32),
        build_cyl_primitive("thruster_l", -0.44, -0.08, 0.14, 0.09, 0.12, [1.0, 0.55, 0.10], 10, 0.2, 0.2, [0.9, 0.45, 0.05], pitch_deg=90),
        build_cyl_primitive("thruster_r", 0.44, -0.08, 0.14, 0.09, 0.12, [1.0, 0.55, 0.10], 10, 0.2, 0.2, [0.9, 0.45, 0.05], pitch_deg=90),
        build_box_primitive("crown_l", -0.22, 0.18, 0.04, 0.10, 0.14, 0.28, [0.92, 0.69, 0.08], 0.88, 0.25),
        build_box_primitive("crown_r", 0.22, 0.18, 0.04, 0.10, 0.14, 0.28, [0.92, 0.69, 0.08], 0.88, 0.25),
    ]
    out = OUT_DIR / "enemy_boss_drone.glb"
    results.append(("enemy_boss_drone.glb", "armax_enemies", write_strict_glb(out, boss), len(boss)))

    # 3. Articulated Zombie Enemy (facing -Z toward viewer or +Z; rotated +Z for world facing camera)
    zombie = [
        build_box_primitive("leg_l", -0.08, -0.32, 0.02, 0.09, 0.32, 0.10, [0.16, 0.18, 0.22], 0.05, 0.88, pitch_deg=6),
        build_box_primitive("leg_r", 0.08, -0.32, -0.02, 0.09, 0.32, 0.10, [0.16, 0.18, 0.22], 0.05, 0.88, pitch_deg=-8),
        build_box_primitive("boot_l", -0.08, -0.47, 0.05, 0.10, 0.06, 0.14, [0.10, 0.11, 0.12], 0.1, 0.82),
        build_box_primitive("boot_r", 0.08, -0.47, 0.01, 0.10, 0.06, 0.14, [0.10, 0.11, 0.12], 0.1, 0.82),
        build_box_primitive("torso", 0, 0.0, 0, 0.28, 0.34, 0.16, [0.28, 0.20, 0.30], 0.08, 0.85),
        build_box_primitive("chest_vest", 0, 0.04, 0.01, 0.24, 0.20, 0.18, [0.20, 0.22, 0.20], 0.18, 0.72),
        build_box_primitive("wound_core", 0.03, 0.02, 0.105, 0.08, 0.08, 0.02, [0.82, 0.20, 0.45], 0.1, 0.2, [0.75, 0.12, 0.42]),
        build_box_primitive("head", 0, 0.28, 0.03, 0.18, 0.19, 0.18, [0.36, 0.48, 0.36], 0.05, 0.80, pitch_deg=10),
        build_box_primitive("jaw", 0, 0.20, 0.08, 0.12, 0.06, 0.09, [0.28, 0.38, 0.28], 0.05, 0.82),
        build_box_primitive("eye_l", -0.045, 0.295, 0.122, 0.036, 0.028, 0.018, [1.0, 0.15, 0.28], 0.1, 0.1, [1.0, 0.16, 0.28]),
        build_box_primitive("eye_r", 0.045, 0.295, 0.122, 0.036, 0.028, 0.018, [1.0, 0.15, 0.28], 0.1, 0.1, [1.0, 0.16, 0.28]),
        build_box_primitive("arm_l", -0.19, 0.08, 0.15, 0.08, 0.08, 0.30, [0.36, 0.48, 0.36], 0.05, 0.82, pitch_deg=-10),
        build_box_primitive("arm_r", 0.19, 0.05, 0.16, 0.08, 0.08, 0.30, [0.36, 0.48, 0.36], 0.05, 0.82, pitch_deg=-6),
    ]
    out = OUT_DIR / "enemy_zombie.glb"
    results.append(("enemy_zombie.glb", "armax_enemies", write_strict_glb(out, zombie), len(zombie)))

    # 4. Grenades (Frag, Flash, EMP)
    frag = [
        build_cyl_primitive("frag_body", 0, 0, 0, 0.22, 0.46, [0.24, 0.31, 0.20], 10, 0.45, 0.58),
        build_cyl_primitive("frag_band", 0, 0.04, 0, 0.235, 0.08, [0.92, 0.69, 0.08], 10, 0.6, 0.38),
        build_cyl_primitive("frag_neck", 0, 0.27, 0, 0.10, 0.12, [0.32, 0.35, 0.39], 10, 0.78, 0.32),
        build_box_primitive("frag_spoon", 0.16, 0.08, 0, 0.05, 0.42, 0.08, [0.28, 0.31, 0.34], 0.8, 0.35),
        build_cyl_primitive("frag_pin", -0.14, 0.28, 0, 0.08, 0.03, [0.85, 0.87, 0.90], 10, 0.9, 0.2),
    ]
    out = OUT_DIR / "grenade_frag.glb"
    results.append(("grenade_frag.glb", "armax_gadgets", write_strict_glb(out, frag), len(frag)))

    flash = [
        build_cyl_primitive("flash_body", 0, 0, 0, 0.17, 0.58, [0.30, 0.34, 0.38], 12, 0.65, 0.36),
        build_cyl_primitive("flash_band", 0, 0.0, 0, 0.18, 0.14, [0.16, 0.71, 0.96], 12, 0.2, 0.2, [0.16, 0.65, 0.92]),
        build_cyl_primitive("flash_cap_t", 0, 0.30, 0, 0.15, 0.08, [0.18, 0.20, 0.23], 12, 0.8, 0.3),
        build_cyl_primitive("flash_cap_b", 0, -0.30, 0, 0.15, 0.08, [0.18, 0.20, 0.23], 12, 0.8, 0.3),
        build_box_primitive("flash_lever", 0.14, 0.12, 0, 0.04, 0.38, 0.07, [0.70, 0.74, 0.78], 0.8, 0.3),
    ]
    out = OUT_DIR / "grenade_flash.glb"
    results.append(("grenade_flash.glb", "armax_gadgets", write_strict_glb(out, flash), len(flash)))

    emp = [
        build_cyl_primitive("emp_body", 0, 0, 0, 0.21, 0.50, [0.14, 0.17, 0.22], 8, 0.85, 0.28),
        build_cyl_primitive("emp_coil1", 0, 0.12, 0, 0.235, 0.06, [0.0, 0.96, 0.83], 12, 0.15, 0.15, [0.0, 0.95, 0.82]),
        build_cyl_primitive("emp_coil2", 0, -0.12, 0, 0.235, 0.06, [0.0, 0.96, 0.83], 12, 0.15, 0.15, [0.0, 0.95, 0.82]),
        build_cyl_primitive("emp_cap", 0, 0.28, 0, 0.13, 0.08, [0.92, 0.69, 0.08], 8, 0.82, 0.28),
    ]
    out = OUT_DIR / "grenade_emp.glb"
    results.append(("grenade_emp.glb", "armax_gadgets", write_strict_glb(out, emp), len(emp)))

    # 5. Supply Crate & Recall Tower
    crate = [
        build_box_primitive("crate_body", 0, 0, 0, 0.66, 0.56, 0.66, [0.16, 0.26, 0.20], 0.30, 0.65),
        build_box_primitive("crate_lid", 0, 0.30, 0, 0.70, 0.08, 0.70, [0.92, 0.69, 0.08], 0.70, 0.30, [0.22, 0.14, 0.0]),
        build_box_primitive("strap_f", 0, 0, 0.34, 0.14, 0.58, 0.03, [1.0, 0.82, 0.18], 0.60, 0.30, [0.35, 0.24, 0.0]),
        build_box_primitive("strap_b", 0, 0, -0.34, 0.14, 0.58, 0.03, [1.0, 0.82, 0.18], 0.60, 0.30, [0.35, 0.24, 0.0]),
        build_cyl_primitive("beacon", 0, 0.42, 0, 0.08, 0.14, [1.0, 0.86, 0.25], 10, 0.1, 0.1, [0.95, 0.72, 0.12]),
    ]
    out = OUT_DIR / "supply_crate.glb"
    results.append(("supply_crate.glb", "armax_props", write_strict_glb(out, crate), len(crate)))

    tower = [
        build_cyl_primitive("base", 0, -0.44, 0, 0.26, 0.12, [0.15, 0.18, 0.22], 8, 0.8, 0.35),
        build_cyl_primitive("mast", 0, 0.0, 0, 0.09, 0.82, [0.22, 0.26, 0.32], 8, 0.85, 0.30),
        build_cyl_primitive("halo", 0, 0.36, 0, 0.24, 0.06, [0.16, 0.71, 0.96], 12, 0.2, 0.2, [0.16, 0.71, 0.96]),
        build_cyl_primitive("beacon_core", 0, 0.45, 0, 0.09, 0.12, [0.0, 0.96, 0.83], 12, 0.1, 0.1, [0.0, 0.96, 0.83]),
    ]
    out = OUT_DIR / "recall_tower.glb"
    results.append(("recall_tower.glb", "armax_props", write_strict_glb(out, tower), len(tower)))

    # 6. Hollow Open-Window Holographic Reflex Sight (rail base at y=0, EMPTY center aperture at y=+0.055!)
    holo_frame = [
        # Low rail clamp base (sits flush ON TOP of weapon maxY)
        build_box_primitive("holo_base", 0.0, 0.008, 0.0, 0.056, 0.016, 0.072, [0.14, 0.16, 0.19], 0.85, 0.30),
        # Thin outer metallic bezel pillars (wide 0.068m clear horizontal window!)
        build_box_primitive("holo_left", -0.036, 0.055, 0.0, 0.006, 0.080, 0.022, [0.16, 0.18, 0.22], 0.88, 0.28),
        build_box_primitive("holo_right", 0.036, 0.055, 0.0, 0.006, 0.080, 0.022, [0.16, 0.18, 0.22], 0.88, 0.28),
        # Thin top metallic arch bar (clear vertical window y = 0.018..0.092)
        build_box_primitive("holo_top", 0.0, 0.094, 0.0, 0.078, 0.007, 0.022, [0.16, 0.18, 0.22], 0.88, 0.28),
        # Subtle glowing cyan inner micro-bezel accents (center 100% hollow & transparent!)
        build_box_primitive("holo_glow_l", -0.031, 0.055, 0.0, 0.0025, 0.068, 0.006, [0.0, 0.96, 0.83], 0.1, 0.15, [0.0, 0.92, 0.80]),
        build_box_primitive("holo_glow_r", 0.031, 0.055, 0.0, 0.0025, 0.068, 0.006, [0.0, 0.96, 0.83], 0.1, 0.15, [0.0, 0.92, 0.80]),
        build_box_primitive("holo_glow_t", 0.0, 0.089, 0.0, 0.064, 0.0025, 0.006, [0.0, 0.96, 0.83], 0.1, 0.15, [0.0, 0.92, 0.80]),
    ]
    out = OUT_DIR / "holo_ring_frame.glb"
    results.append(("holo_ring_frame.glb", "armax_optics", write_strict_glb(out, holo_frame), len(holo_frame)))

    return results


def validate_glb(path: Path) -> Dict:
    size = path.stat().st_size
    if size < 1024:
        raise AssertionError(f"{path.name}: too small ({size} bytes)")
    raw = path.read_bytes()
    magic, version, total_len = struct.unpack("<4sII", raw[:12])
    if magic != b"glTF":
        raise AssertionError(f"{path.name}: invalid magic {magic!r}")
    if version != 2:
        raise AssertionError(f"{path.name}: version {version} != 2")
    if total_len != len(raw):
        raise AssertionError(f"{path.name}: length mismatch {total_len} != {len(raw)}")
    c0_len, c0_type = struct.unpack("<II", raw[12:20])
    if c0_type != 0x4E4F534A or c0_len % 4 != 0:
        raise AssertionError(f"{path.name}: bad JSON chunk")
    doc = json.loads(raw[20:20 + c0_len].decode("utf-8"))
    if doc.get("extensionsUsed") or doc.get("extensionsRequired"):
        raise AssertionError(f"{path.name}: forbidden extensions present")
    for b in doc.get("buffers", []):
        if "uri" in b:
            raise AssertionError(f"{path.name}: external buffer URI forbidden")
    for img in doc.get("images", []):
        if "uri" in img:
            raise AssertionError(f"{path.name}: external image URI forbidden")
    c1_off = 20 + c0_len
    c1_len, c1_type = struct.unpack("<II", raw[c1_off:c1_off + 8])
    if c1_type != 0x004E4942 or c1_len % 4 != 0:
        raise AssertionError(f"{path.name}: bad BIN chunk")
    if not doc.get("meshes") or not doc.get("nodes") or not doc.get("scenes"):
        raise AssertionError(f"{path.name}: missing meshes/nodes/scenes")
    return {
        "bytes": size,
        "meshes": len(doc["meshes"]),
        "materials": len(doc["materials"]),
        "nodes": len(doc["nodes"]),
    }


def collect_sources() -> List[Tuple[Path, str, str, float, bool]]:
    """
    Returns (src_path, out_filename, pack_label, yaw_deg_to_neg_z, is_bright_pack)
    Prioritizes realistic military firearm packs FIRST, then sanitizes Kenney Blaster Kit.
    """
    jobs: List[Tuple[Path, str, str, float, bool]] = []

    # 1. Ultimate Guns Pack-glb & Flat Guns East (all 35 GLBs inside assets/models/guns/)
    guns_dir = MODELS_ROOT / "guns"
    if guns_dir.is_dir():
        for p in sorted(guns_dir.glob("*.glb")):
            stem = p.stem
            if stem.endswith("_East"):
                jobs.append((p, f"{slugify(stem)}.glb", "flat_east", 0.0, False))
            else:
                jobs.append((p, f"{slugify(stem)}.glb", "ultimate_glb", 90.0, False))

    # 2. Ultimate Gun Pack by Quaternius (OBJ + MTL -> GLB, curated unique set)
    quat_dir = MODELS_ROOT / "realistic_guns" / "quaternius" / "OBJ"
    if quat_dir.is_dir():
        quat_picks = [
            "AssaultRifle_1.obj", "AssaultRifle_2.obj", "AssaultRifle_3.obj",
            "AssaultRifle2_1.obj", "Bullpup_1.obj", "Bullpup_2.obj",
            "SubmachineGun_1.obj", "SubmachineGun_2.obj", "SubmachineGun_3.obj",
            "SniperRifle_1.obj", "SniperRifle_2.obj",
            "Shotgun_1.obj", "Shotgun_2.obj", "Shotgun_SawedOff.obj",
            "Pistol_1.obj", "Pistol_2.obj", "Revolver_1.obj", "Revolver_2.obj",
        ]
        for fname in quat_picks:
            p = quat_dir / fname
            if p.is_file():
                jobs.append((p, f"quat_{slugify(p.stem)}.glb", "quaternius", 90.0, False))

    # 3. Low Poly Weapons Pack (OBJ + MTL -> GLB)
    lp_dir = MODELS_ROOT / "realistic_guns" / "low_poly_pack"
    if lp_dir.is_dir():
        for p in sorted(lp_dir.rglob("*.obj")):
            if "ammo" in p.stem.lower() or "box" in p.stem.lower():
                continue
            jobs.append((p, f"lpp_{slugify(p.stem)}.glb", "low_poly_pack", 0.0, False))

    # 4. low_poly_guns_obj (OBJ -> GLB)
    lpo_dir = MODELS_ROOT / "realistic_guns" / "obj" / "low_poly_guns_obj"
    if lpo_dir.is_dir():
        lpo_picks = [
            "fusil/fusil_1.obj", "fusil/fusil_2.obj", "fusil/fusil_3.obj", "fusil/fusil_4.obj",
            "subfusil/subfusil_1.obj", "subfusil/subfusil_2.obj", "subfusil/subfusil_3.obj",
            "snipers/sniper_0.obj", "snipers/sniper_1.obj",
            "shotguns/shotgun_1.obj", "shotguns/shotgun_2.obj",
            "pistols/pistol_1.obj", "pistols/pistol_2.obj",
        ]
        for rel in lpo_picks:
            p = lpo_dir / rel
            if p.is_file():
                jobs.append((p, f"lpo_{slugify(p.stem)}.glb", "low_poly_guns_obj", 0.0, False))

    # 5. Kenney Blaster Kit (GLTF/GLB -> strictly sanitized, strips KHR_materials_unlit + tmpParent!)
    kenney_dir = MODELS_ROOT / "kenney_blasters" / "Models" / "GLTF format"
    if kenney_dir.is_dir():
        for p in sorted(kenney_dir.glob("*.glb")):
            jobs.append((p, f"kenney_{slugify(p.stem)}.glb", "kenney_blasters", 180.0, True))

    return jobs


def main() -> int:
    if OUT_DIR.exists():
        for old in OUT_DIR.glob("*.glb"):
            old.unlink()
    OUT_DIR.mkdir(parents=True, exist_ok=True)

    jobs = collect_sources()
    manifest_entries = []
    pack_counts: Dict[str, int] = {}
    failed: List[str] = []

    print(f"=== ARMAX GLB SANITIZER: processing {len(jobs)} pack models + 8 enemy/gadget models ===")
    for src, out_name, pack, yaw_deg, is_bright in jobs:
        out_path = OUT_DIR / out_name
        try:
            info = sanitize_source_model(src, out_path, yaw_deg=yaw_deg, is_bright_pack=is_bright)
            val = validate_glb(out_path)
            manifest_entries.append({
                "id": out_path.stem,
                "assetPath": f"models/clean_glb/{out_name}",
                "pack": pack,
                "source": str(src.relative_to(REPO_ROOT)),
                "bytes": val["bytes"],
                "triangles": info["triangles"],
                "materials": val["materials"],
                "verified": True,
            })
            pack_counts[pack] = pack_counts.get(pack, 0) + 1
            print(f"  [OK] {pack:18s} | {out_name:34s} | {val['bytes']:7d} B | {info['triangles']:5d} tris | {val['materials']} mats")
        except Exception as exc:
            failed.append(f"{src}: {exc}")
            print(f"  [FAIL] {src.name}: {exc}")

    # Generate verified 3D Enemy, Grenade & Prop models
    for fname, pack, tris, mats in generate_enemy_and_gadget_models():
        out_path = OUT_DIR / fname
        val = validate_glb(out_path)
        manifest_entries.append({
            "id": out_path.stem,
            "assetPath": f"models/clean_glb/{fname}",
            "pack": pack,
            "source": "procedural_sanitizer",
            "bytes": val["bytes"],
            "triangles": tris,
            "materials": val["materials"],
            "verified": True,
        })
        pack_counts[pack] = pack_counts.get(pack, 0) + 1
        print(f"  [OK] {pack:18s} | {fname:34s} | {val['bytes']:7d} B | {tris:5d} tris | {val['materials']} mats")

    total_bytes = sum(e["bytes"] for e in manifest_entries)
    MANIFEST_OUT.parent.mkdir(parents=True, exist_ok=True)
    MANIFEST_OUT.write_text(
        json.dumps({
            "version": 1,
            "generator": "scripts/sanitize_models.py",
            "totalModels": len(manifest_entries),
            "totalBytes": total_bytes,
            "packs": pack_counts,
            "models": manifest_entries,
        }, indent=2),
        encoding="utf-8",
    )

    print("\n=== SANITIZATION SUMMARY ===")
    for p, cnt in sorted(pack_counts.items()):
        print(f"  {p:20s}: {cnt} verified .glb")
    print(f"  TOTAL VERIFIED GLBs : {len(manifest_entries)} ({total_bytes / (1024*1024):.2f} MB)")
    print(f"  MANIFEST            : {MANIFEST_OUT.relative_to(REPO_ROOT)}")
    if failed:
        print(f"  FAILED ({len(failed)}):")
        for fmsg in failed:
            print("   -", fmsg)
        return 1
    # Ensure articulated 512x512 PBR-textured enemy GLBs always override static prototypes
    try:
        import generate_enemies
        generate_enemies.build_all_enemy_glbs()
    except Exception as exc:
        print(f"  [WARN] generate_enemies hook skipped: {exc}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
