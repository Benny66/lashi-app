#!/usr/bin/env python3
"""离线合成预览（与 App 的叠层逻辑一一对应），用于批次 1 人工 QA。

用法：
    python3 tools/ip_art/preview_compose.py            # 生成 QA 拼图 tools/ip_art/preview/qa_*.png
"""
from __future__ import annotations

import json
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
OUT = ROOT / "app" / "src" / "main" / "res" / "drawable-nodpi"
PREVIEW = HERE / "preview"

SHAPES = ["lumps", "lumpy", "cracked", "smooth", "soft_blob", "mushy", "watery"]
TONES = ["brown", "dark_brown", "yellow", "green", "black_tarry", "red", "pale", "other"]
EXPRS = ["laugh", "grin", "smile", "soft_smile", "calm", "tense", "uneasy", "frown", "eyes_shut"]

ANCHORS = json.loads((HERE / "anchors.json").read_text())


def load(name: str) -> Image.Image:
    return Image.open(OUT / f"{name}.webp").convert("RGBA")


def paste_centered(dst: Image.Image, src: Image.Image, x0: int, y0: int):
    """把 src 贴到 dst 的 (x0,y0)，容忍越界（裁剪）。"""
    dx0, dy0 = max(0, x0), max(0, y0)
    dx1, dy1 = min(dst.width, x0 + src.width), min(dst.height, y0 + src.height)
    if dx1 <= dx0 or dy1 <= dy0:
        return
    crop = src.crop((dx0 - x0, dy0 - y0, dx1 - x0, dy1 - y0))
    dst.alpha_composite(crop, (dx0, dy0))


def apply_anchor(layer: Image.Image, anchor) -> Image.Image:
    """按 (dx, dy, scale) 绕画布中心 (384,384) 缩放后平移，返回新 768 画布。"""
    dx, dy, sc = anchor
    w = max(1, round(768 * sc))
    scaled = layer.resize((w, w), Image.LANCZOS)
    canvas = Image.new("RGBA", (768, 768), (0, 0, 0, 0))
    paste_centered(canvas, scaled, round(384 - w / 2 + dx), round(384 - w / 2 + dy))
    return canvas


def compose(shape="smooth", tone="brown", expr="smile", outfit=None, props=(), markers=(), pale=False):
    """叠层顺序与 App 一致：身后彩虹 → 主体 → 表情 → 服饰 → 感受道具 → 标记。"""
    a = ANCHORS[shape]
    canvas = Image.new("RGBA", (768, 768), (0, 0, 0, 0))

    def put(name, slot, flip=False):
        img = load(name)
        if flip:
            img = img.transpose(Image.FLIP_LEFT_RIGHT)
        canvas.alpha_composite(apply_anchor(img, a[slot]))

    for p in props:
        if p == "relieved_rainbow":
            put("pupu_prop_relieved_rainbow", "back")
    body_tone = "pale" if pale else tone
    b = load(f"pupu_body_{shape}_{body_tone}")
    if pale:
        al = np.asarray(b).copy()
        al[..., 3] = (al[..., 3].astype(np.float32) * 0.45).astype(np.uint8)
        b = Image.fromarray(al)
    canvas.alpha_composite(apply_anchor(b, [0, 0, 1.0]))
    put(f"pupu_face_{expr}", "face")
    slots = {"easy": [("pupu_outfit_easy", "top", False)], "smooth": [("pupu_outfit_smooth", "neck", False)],
             "effortful": [("pupu_outfit_effortful", "band", False)], "hot_headband": [("pupu_outfit_hot_headband", "band", False)],
             "dumbbell": [("pupu_outfit_dumbbell", "handL", False), ("pupu_outfit_dumbbell", "handR", True)]}
    for o in ([outfit] if outfit else []):
        for nm, slot, flip in slots[o]:
            put(nm, slot, flip)
    for p in props:
        if p == "relieved_rainbow":
            continue
        if p in ("satisfied_thumb",):
            put(f"pupu_prop_{p}", "handR")
        elif p in ("neutral_sprout",):
            put(f"pupu_prop_{p}", "top")
        elif p in ("incomplete_tissue",):
            put(f"pupu_prop_{p}", "handL2")
        elif p in ("unwell_patch",):
            put(f"pupu_prop_{p}", "brow")
        elif p in ("unwell_bag",):
            put(f"pupu_prop_{p}", "belly")
    for m in markers:
        slot = {"mucus": "markTL", "blood": "markTR", "undigested": "markBL", "oily": "markBR"}[m]
        put(f"pupu_marker_{m}", slot)
    return canvas


def sheet(cells, cols, cell=256, path=None):
    rows = (len(cells) + cols - 1) // cols
    sh = Image.new("RGBA", (cell * cols, cell * rows), (255, 246, 234, 255))
    for i, c in enumerate(cells):
        sh.alpha_composite(c.resize((cell, cell), Image.LANCZOS), ((i % cols) * cell, (i // cols) * cell))
    if path:
        sh.convert("RGB").save(path)
        print("preview:", path)
    return sh


def main():
    # QA1：7 形状 × 4 表情（用 tone=green 验证异色主体 + 表情层贴合）
    cells = [compose(shape=s, tone="green", expr=e) for s in SHAPES for e in ["laugh", "smile", "tense", "uneasy"]]
    sheet(cells, 8, path=PREVIEW / "qa_shapes_x_faces.png")

    # QA2：8 色调（smooth + smile）
    cells = [compose(tone=t, expr="smile") for t in TONES]
    sheet(cells, 8, path=PREVIEW / "qa_tones.png")

    # QA3：服饰 4 档 + 感受 5 档 + 标记 + 未选色淡态
    cells = [
        compose(outfit="easy", expr="grin"),
        compose(outfit="smooth", expr="soft_smile"),
        compose(outfit="effortful", expr="frown"),
        compose(outfit="hot_headband", outfit_extra=True) if False else compose(outfit="hot_headband", props=["unwell_bag"], expr="frown"),
        compose(expr="laugh", props=["relieved_rainbow"], outfit="smooth"),
        compose(expr="smile", props=["satisfied_thumb"], outfit="smooth"),
        compose(expr="calm", props=["neutral_sprout"]),
        compose(expr="uneasy", props=["incomplete_tissue"]),
        compose(expr="tense", props=["unwell_patch", "unwell_bag"]),
        compose(expr="smile", markers=["mucus", "blood", "undigested", "oily"]),
        compose(shape="lumpy", outfit="dumbbell", expr="eyes_shut", props=["unwell_patch", "unwell_bag"]),
        compose(shape="soft_blob", pale=True, expr="calm"),
    ]
    sheet(cells, 4, path=PREVIEW / "qa_outfits_props_markers.png")


if __name__ == "__main__":
    main()