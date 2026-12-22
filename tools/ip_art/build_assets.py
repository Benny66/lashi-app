#!/usr/bin/env python3
"""噗噗 IP 分层贴图生产管线（pupu-ip-artwork / 批次 1）。

用法（本机）：
    /Users/shahao/miniconda/bin/python3 tools/ip_art/build_assets.py            # 生成全部 80 张
    /Users/shahao/miniconda/bin/python3 tools/ip_art/build_assets.py --selfcheck # 仅自检既有产物
    /Users/shahao/miniconda/bin/python3 tools/ip_art/build_assets.py --preview   # 生成 7×8 预览拼图

输入（tools/ip_art/raw/）：
    body_<shape>.png            7 张形状中性底图（奶油底，棕色，无五官无配饰）
    face_<expr>.png             9 张 768×768 已对齐的表情透明层（smooth 基准）
    outfit_<name>.png           5 张 768×768 已对齐的服饰透明层
    prop_<name>.png             6 张 768×768 已对齐的感受道具透明层
    marker_<name>.png           4 张 768×768 已对齐的异常标记透明层
    anchors.json                7 形状锚点表（由本脚本 --anchors 生成初值，人工微调）

输出（app/src/main/res/drawable-nodpi/pupu_*.webp，Android res 不支持嵌套子目录故平铺）：80 张 768×768 透明底 WebP
    56 = pupu_body_<shape>_<tone>.webp
     9 = pupu_face_<expr>.webp
     5 = pupu_outfit_<name>.webp
     6 = pupu_prop_<name>.webp
     4 = pupu_marker_<name>.webp
"""
from __future__ import annotations

import argparse
import colorsys
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
RAW = HERE / "raw"
OUT = ROOT / "app" / "src" / "main" / "res" / "drawable-nodpi"
PREVIEW = HERE / "preview"

CANVAS = 768
BODY_WIDTH_RATIO = 0.84
WIDE_WIDTH_RATIO = 0.88  # mushy / watery / soft_blob
BOTTOM_BASELINE = 0.92  # 主体底边落在画布 92% 高度

SHAPES = ["lumps", "lumpy", "cracked", "smooth", "soft_blob", "mushy", "watery"]
WIDE_SHAPES = {"mushy", "watery", "soft_blob"}
# 与 ui/design/Palette.kt 的 tintLight 完全一致（RGB）
TONES = {
    "brown": 0xA9683F,
    "dark_brown": 0x7A4B28,
    "yellow": 0xD8A21E,
    "green": 0x6F9A3C,
    "black_tarry": 0x3F3A36,
    "red": 0xC0504A,
    "pale": 0xCBBFAF,
    "other": 0x9A8C7D,
}
EXPRS = ["laugh", "grin", "smile", "soft_smile", "calm", "tense", "uneasy", "frown", "eyes_shut"]
OUTFITS = ["easy", "smooth", "effortful", "hot_headband", "dumbbell"]
PROPS = [
    "relieved_rainbow",
    "satisfied_thumb",
    "neutral_sprout",
    "incomplete_tissue",
    "unwell_patch",
    "unwell_bag",
]
MARKERS = ["mucus", "blood", "undigested", "oily"]

BG_TOL = 40  # 与奶油底色差 <= 40 视为背景候选
EDGE_SOFT = 70  # 边缘 alpha 渐变带宽


def expected_names() -> list[str]:
    names = [f"pupu_body_{s}_{t}.webp" for s in SHAPES for t in TONES]
    names += [f"pupu_face_{e}.webp" for e in EXPRS]
    names += [f"pupu_outfit_{o}.webp" for o in OUTFITS]
    names += [f"pupu_prop_{p}.webp" for p in PROPS]
    names += [f"pupu_marker_{m}.webp" for m in MARKERS]
    return names


# ---------------------------------------------------------------- 去背 / 归一化


def strip_bg(rgb: np.ndarray, tol: int = BG_TOL, soft: int = EDGE_SOFT) -> np.ndarray:
    """奶油底去背：边界连通 flood-fill 判背景，边缘环按色差渐变 alpha。返回 RGBA uint8。"""
    h, w, _ = rgb.shape
    a = rgb.astype(np.int16)
    # 角点众数色作为背景基准
    corners = np.concatenate(
        [a[:8, :8].reshape(-1, 3), a[:8, -8:].reshape(-1, 3), a[-8:, :8].reshape(-1, 3), a[-8:, -8:].reshape(-1, 3)]
    )
    bg = np.median(corners, axis=0)
    diff = np.abs(a - bg).sum(axis=2)  # 0..765

    cand = (diff < tol).astype(np.uint8) * 255
    mask = Image.fromarray(cand).copy()
    # 从四角 flood fill（连通到边界的才是背景）
    for seed in [(0, 0), (w - 1, 0), (0, h - 1), (w - 1, h - 1)]:
        if mask.getpixel(seed) == 255:
            ImageDraw.floodfill(mask, seed, 128)
    bg_mask = np.asarray(mask) == 128

    alpha = np.full((h, w), 255, dtype=np.float32)
    alpha[bg_mask] = 0
    # 与背景相邻的 3px 前景带 → 柔和 alpha
    bg_img = Image.fromarray((bg_mask * 255).astype(np.uint8))
    near = np.asarray(bg_img.filter(ImageFilter.MaxFilter(7))) > 0
    ring = near & (~bg_mask)
    alpha[ring] = np.clip((diff[ring] - tol) / soft * 255.0, 0, 255)

    out = np.zeros((h, w, 4), dtype=np.uint8)
    out[..., :3] = rgb
    out[..., 3] = alpha.astype(np.uint8)
    return out


def content_bbox(alpha: np.ndarray, thr: int = 40):
    ys, xs = np.where(alpha > thr)
    if len(xs) == 0:
        raise ValueError("空图：没有前景像素")
    return int(xs.min()), int(ys.min()), int(xs.max()) + 1, int(ys.max()) + 1


def normalize(rgba: np.ndarray, width_ratio: float = BODY_WIDTH_RATIO) -> np.ndarray:
    """裁内容 bbox → 缩放到目标宽度 → 水平居中、底边贴 92% 基线，放入 768×768。"""
    x0, y0, x1, y1 = content_bbox(rgba[..., 3])
    crop = Image.fromarray(rgba[y0:y1, x0:x1]).copy()
    cw, ch = crop.size
    target_w = CANVAS * width_ratio
    scale = target_w / cw
    max_h = CANVAS * 0.86
    if ch * scale > max_h:
        scale = max_h / ch
    nw, nh = max(1, round(cw * scale)), max(1, round(ch * scale))
    resized = crop.resize((nw, nh), Image.LANCZOS)
    canvas = Image.new("RGBA", (CANVAS, CANVAS), (0, 0, 0, 0))
    ox = round((CANVAS - nw) / 2)
    oy = round(CANVAS * BOTTOM_BASELINE - nh)
    if oy < 8:
        oy = 8
    canvas.paste(resized, (ox, oy), resized)
    return np.asarray(canvas)


def content_metrics(rgba: np.ndarray, thr: int = 40) -> dict:
    x0, y0, x1, y1 = content_bbox(rgba[..., 3], thr)
    return {"x0": x0, "y0": y0, "x1": x1, "y1": y1, "w": x1 - x0, "h": y1 - y0}


# ---------------------------------------------------------------- 重着色


def _rgb_to_hsv_arr(rgb: np.ndarray) -> np.ndarray:
    return rgb / 255.0  # placeholder (replaced below)


def recolor(rgba: np.ndarray, base_hsv: tuple, target_hex: int) -> np.ndarray:
    """把基准棕色的主体重着色到目标色调：只改 H/S/V 的缩放，保持光影结构，alpha 逐字节不变。

    base_hsv = (h_deg, s, v)：基准棕色的代表色（中调）。
    target: 目标 tint 的 (h_deg, s, v)。
    """
    f = rgba.astype(np.float32) / 255.0
    r, g, b = f[..., 0], f[..., 1], f[..., 2]
    mx = f[..., :3].max(axis=-1)
    mn = f[..., :3].min(axis=-1)
    v = mx
    s = np.where(mx > 1e-6, (mx - mn) / np.maximum(mx, 1e-6), 0.0)
    # hue
    d = mx - mn
    h = np.zeros_like(mx)
    nz = d > 1e-6
    rc = np.where(nz, (mx - r) / np.maximum(d, 1e-6), 0)
    gc = np.where(nz, (mx - g) / np.maximum(d, 1e-6), 0)
    bc = np.where(nz, (mx - b) / np.maximum(d, 1e-6), 0)
    h = np.where(mx == r, bc - gc, np.where(mx == g, 2.0 + rc - bc, 4.0 + gc - rc))
    h = (h / 6.0) % 1.0
    h = np.where(nz, h, 0.0)

    bh, bs, bv = base_hsv
    tr, tg, tb = ((target_hex >> 16) & 255) / 255.0, ((target_hex >> 8) & 255) / 255.0, (target_hex & 255) / 255.0
    th, ts, tv = colorsys.rgb_to_hsv(tr, tg, tb)

    # 高光（低饱和且很亮）：保留白色高光，只极轻染色
    spec = (s < 0.22) & (v > 0.86)
    ns = np.clip(s * (ts / max(bs, 1e-3)), 0.0, 1.0)
    nv = np.clip(v * (tv / max(bv, 1e-3)), 0.0, 1.0)
    # 高光保持接近原色（仅混 25% 目标色相）
    ns = np.where(spec, s * 0.6, ns)
    nv = np.where(spec, np.clip(v * 0.97, 0, 1), nv)
    nh = np.where(spec, h * 0.5 + th * 0.5, th)

    # HSV → RGB
    i = np.floor(nh * 6.0).astype(np.int32) % 6
    fr = nh * 6.0 - np.floor(nh * 6.0)
    p = nv * (1 - ns)
    q = nv * (1 - fr * ns)
    t = nv * (1 - (1 - fr) * ns)
    out_r = np.select([i == 0, i == 1, i == 2, i == 3, i == 4, i == 5], [nv, q, p, p, t, nv])
    out_g = np.select([i == 0, i == 1, i == 2, i == 3, i == 4, i == 5], [t, nv, nv, q, p, p])
    out_b = np.select([i == 0, i == 1, i == 2, i == 3, i == 4, i == 5], [p, p, t, nv, nv, q])

    res = np.empty_like(rgba)
    res[..., 0] = np.clip(out_r * 255.0, 0, 255).astype(np.uint8)
    res[..., 1] = np.clip(out_g * 255.0, 0, 255).astype(np.uint8)
    res[..., 2] = np.clip(out_b * 255.0, 0, 255).astype(np.uint8)
    res[..., 3] = rgba[..., 3]
    return res


def base_brown_hsv(rgba: np.ndarray) -> tuple:
    """取主体中调代表色（排除高光与深描边）：用中位 RGB 估算 HS。"""
    a = rgba[..., 3] > 200
    px = rgba[a][:, :3].astype(np.float32)
    lum = px.mean(axis=1)
    lo, hi = np.percentile(lum, [30, 75])
    mid = px[(lum >= lo) & (lum <= hi)]
    med = np.median(mid, axis=0) / 255.0
    h, s, v = colorsys.rgb_to_hsv(*med)
    return (h * 360.0, s, v)


# ---------------------------------------------------------------- 主流程


def save_webp(rgba: np.ndarray, name: str):
    OUT.mkdir(parents=True, exist_ok=True)
    Image.fromarray(rgba).save(OUT / name, "WEBP", quality=90, method=6)


def build_bodies():
    OUT.mkdir(parents=True, exist_ok=True)
    metrics = {}
    for shape in SHAPES:
        raw = RAW / f"body_{shape}.png"
        if not raw.exists():
            raise SystemExit(f"缺少 {raw}")
        rgb = np.asarray(Image.open(raw).convert("RGB"))
        rgba = normalize(strip_bg(rgb), WIDE_WIDTH_RATIO if shape in WIDE_SHAPES else BODY_WIDTH_RATIO)
        base_hsv = base_brown_hsv(rgba)
        for tone, hexv in TONES.items():
            if tone == "brown":
                out = rgba  # 基准棕直接使用原图（保留生成稿的原始色）
            else:
                out = recolor(rgba, base_hsv, hexv)
            save_webp(out, f"pupu_body_{shape}_{tone}.webp")
        metrics[shape] = {"base_hsv": [round(x, 3) for x in base_hsv], **content_metrics(rgba)}
        # 存中间件：smooth 的中性主体（供对齐用）
        Image.fromarray(rgba).save(PREVIEW / f"_body_{shape}_768.png")
    return metrics


# 配饰 / 道具 / 标记在 768 画布上的基准落位（相对 smooth 主体：x 62..707, y 173..707）：(cx, cy, 目标宽度)
LAYOUT = {
    "outfit_easy": (384, 110, 195),
    "outfit_smooth": (384, 612, 500),
    "outfit_effortful": (384, 288, 470),
    "outfit_hot_headband": (384, 288, 470),
    "outfit_dumbbell": (88, 455, 125),
    "prop_relieved_rainbow": (384, 300, 680),
    "prop_satisfied_thumb": (690, 400, 190),
    "prop_neutral_sprout": (384, 110, 150),
    "prop_incomplete_tissue": (128, 515, 170),
    "prop_unwell_patch": (384, 240, 235),
    "prop_unwell_bag": (384, 575, 185),
    "marker_mucus": (150, 260, 150),
    "marker_blood": (640, 265, 110),
    "marker_undigested": (150, 553, 150),
    "marker_oily": (640, 553, 140),
}

# 各槽位的基准中心（768 画布坐标）与目标位置公式（相对形状 bbox：x0,y0,w,h）
SLOTS = {
    "face": {"canon": (385, 458), "target": lambda x0, y0, w, h: (CANVAS / 2, y0 + 0.53 * h)},
    "top": {"canon": (384, 110), "target": lambda x0, y0, w, h: (CANVAS / 2, y0 - max(45.0, 0.11 * h))},
    "neck": {"canon": (384, 585), "target": lambda x0, y0, w, h: (CANVAS / 2, y0 + 0.77 * h)},
    "band": {"canon": (384, 288), "target": lambda x0, y0, w, h: (CANVAS / 2, y0 + 0.215 * h)},
    "brow": {"canon": (384, 240), "target": lambda x0, y0, w, h: (CANVAS / 2, y0 + 0.125 * h)},
    "back": {"canon": (384, 300), "target": lambda x0, y0, w, h: (CANVAS / 2, y0 + 0.24 * h)},
    "handL": {"canon": (88, 455), "target": lambda x0, y0, w, h: (x0 + 0.04 * w, y0 + 0.53 * h)},
    "handR": {"canon": (690, 400), "target": lambda x0, y0, w, h: (x0 + 0.97 * w, y0 + 0.43 * h)},
    "handL2": {"canon": (128, 515), "target": lambda x0, y0, w, h: (x0 + 0.102 * w, y0 + 0.64 * h)},
    "belly": {"canon": (384, 575), "target": lambda x0, y0, w, h: (CANVAS / 2, y0 + 0.75 * h)},
    "markTL": {"canon": (150, 260), "target": lambda x0, y0, w, h: (x0 + 0.16 * w, y0 + 0.18 * h)},
    "markTR": {"canon": (640, 265), "target": lambda x0, y0, w, h: (x0 + 0.84 * w, y0 + 0.16 * h)},
    "markBL": {"canon": (150, 553), "target": lambda x0, y0, w, h: (x0 + 0.15 * w, y0 + 0.78 * h)},
    "markBR": {"canon": (640, 553), "target": lambda x0, y0, w, h: (x0 + 0.85 * w, y0 + 0.75 * h)},
}
SLOT_SCALE_BASE = 534.0  # smooth 主体高度

# 人工微调覆盖（按预览拼图 qa_*.png 目检后写死）：(shape, slot) -> [dx, dy, scale]
MANUAL_ANCHORS = {
    # 水样主体很扁，表情层缩小并下移到水洼上（眼睛略高于水洼上沿，与 06 设定一致）
    ("watery", "face"): [-0.8, 118.3, 0.78],
}


def _slot_scale(h: float, floor: float) -> float:
    return round(max(floor, min(1.0, floor + (1.0 - floor) * (h / SLOT_SCALE_BASE))), 3)


def derive_anchors() -> dict:
    """7 形状 × 14 槽位锚点 (dx, dy, scale)：画布按 pivot=(384,384) 缩放 scale 后再平移 (dx,dy)。"""
    out = {}
    for shape in SHAPES:
        arr = np.asarray(Image.open(PREVIEW / f"_body_{shape}_768.png").convert("RGBA"))
        m = content_metrics(arr)
        x0, y0, w, h = m["x0"], m["y0"], m["w"], m["h"]
        entry = {}
        for slot, spec in SLOTS.items():
            ccx, ccy = spec["canon"]
            tcx, tcy = spec["target"](x0, y0, w, h)
            if slot == "face":
                sc = round(max(0.65, min(1.0, 0.62 + 0.38 * h / SLOT_SCALE_BASE)), 3)
            elif slot == "top":
                sc = _slot_scale(h, 0.78)
            elif slot == "neck":
                sc = _slot_scale(h, 0.72)
            else:
                sc = _slot_scale(h, 0.70)
            dx = tcx - (CANVAS / 2 + (ccx - CANVAS / 2) * sc)
            dy = tcy - (CANVAS / 2 + (ccy - CANVAS / 2) * sc)
            entry[slot] = MANUAL_ANCHORS.get((shape, slot), [round(dx, 1), round(dy, 1), sc])
        out[shape] = entry
    return out


def drop_small_components(arr: np.ndarray, min_area: int = 200) -> np.ndarray:
    """去掉 alpha>40 的孤立小连通域（表情层裁切残留的小噪点）。"""
    from collections import deque

    m = arr[..., 3] > 40
    h, w = m.shape
    seen = np.zeros((h, w), bool)
    out = arr.copy()
    for y in range(h):
        for x in range(w):
            if m[y, x] and not seen[y, x]:
                q = deque([(y, x)])
                seen[y, x] = True
                pts = []
                while q:
                    cy, cx = q.popleft()
                    pts.append((cy, cx))
                    for dy in (-1, 0, 1):
                        for dx in (-1, 0, 1):
                            ny, nx = cy + dy, cx + dx
                            if 0 <= ny < h and 0 <= nx < w and m[ny, nx] and not seen[ny, nx]:
                                seen[ny, nx] = True
                                q.append((ny, nx))
                if len(pts) < min_area:
                    for cy, cx in pts:
                        out[cy, cx, 3] = 0
    return out


def place_accessory(rgba: np.ndarray, cx: int, cy: int, target_w: int) -> np.ndarray:
    """裁内容 bbox → 缩放到 target_w → 以 (cx, cy) 为中心贴进 768×768。"""
    x0, y0, x1, y1 = content_bbox(rgba[..., 3])
    crop = Image.fromarray(rgba[y0:y1, x0:x1]).copy()
    cw, ch = crop.size
    k = target_w / cw
    nw, nh = max(1, round(cw * k)), max(1, round(ch * k))
    resized = crop.resize((nw, nh), Image.LANCZOS)
    canvas = Image.new("RGBA", (CANVAS, CANVAS), (0, 0, 0, 0))
    canvas.paste(resized, (round(cx - nw / 2), round(cy - nh / 2)), resized)
    return np.asarray(canvas)


def build_simple():
    """face / outfit / prop / marker：face 已是 768 对齐层（去噪点）；配饰/道具/标记按 LAYOUT 落位。"""
    groups = [
        ("face", EXPRS, "pupu_face_{}.webp"),
        ("outfit", OUTFITS, "pupu_outfit_{}.webp"),
        ("prop", PROPS, "pupu_prop_{}.webp"),
        ("marker", MARKERS, "pupu_marker_{}.webp"),
    ]
    missing = []
    for kind, names, tpl in groups:
        for n in names:
            raw = RAW / f"{kind}_{n}.png"
            if not raw.exists():
                missing.append(raw.name)
                continue
            im = Image.open(raw).convert("RGBA")
            arr = np.asarray(im).copy()
            if kind == "face" and (arr.shape[0] != CANVAS or arr.shape[1] != CANVAS):
                arr = np.asarray(im.resize((CANVAS, CANVAS), Image.LANCZOS)).copy()
            if arr[..., 3].min() == 255:  # 不透明 → 视为奶油底，去背
                arr = strip_bg(arr[..., :3])
            if kind == "face":
                arr = drop_small_components(arr, 220)
            else:
                key = f"{kind}_{n}"
                if key in LAYOUT:
                    cx, cy, tw = LAYOUT[key]
                    arr = place_accessory(arr, cx, cy, tw)
            save_webp(arr, tpl.format(n))
            Image.fromarray(arr).save(PREVIEW / f"_layer_{kind}_{n}_768.png")
    return missing


def build_layer_preview():
    """7 形状 × (人脸/皇冠/围巾/白头带/退热贴/暖水袋) 合成检查拼图。"""
    PREVIEW.mkdir(parents=True, exist_ok=True)
    cell = 256
    combos = ["face_smile", "outfit_easy", "outfit_smooth", "outfit_effortful", "prop_unwell_patch", "prop_unwell_bag"]
    sheet = Image.new("RGBA", (cell * len(combos), cell * len(SHAPES)), (255, 246, 234, 255))
    for r, shape in enumerate(SHAPES):
        body = Image.open(PREVIEW / f"_body_{shape}_768.png").convert("RGBA")
        for c, layer in enumerate(combos):
            comp = body.copy()
            fp = PREVIEW / f"_layer_{layer}_768.png"
            if fp.exists():
                comp.alpha_composite(Image.open(fp).convert("RGBA"))
            sheet.alpha_composite(comp.resize((cell, cell), Image.LANCZOS), (c * cell, r * cell))
    out = PREVIEW / "sheet_layers_7x6.png"
    sheet.convert("RGB").save(out)
    print("preview:", out)


def selfcheck(verbose: bool = True) -> int:
    ok = True
    exp = set(expected_names())
    if not OUT.exists():
        print("SELFCHECK FAIL: 输出目录不存在", OUT)
        return 1
    # UI 场景贴图（pupu_ui_*.webp，10 张）与语义小图标（pupu_icon_*.webp，11 张）分别由
    # build_ui_assets.py / build_icon_assets.py 生产并自检，这里不计入 80 张分层贴图清单
    actual = {
        p.name for p in OUT.iterdir()
        if p.is_file() and p.name.startswith("pupu_")
        and not p.name.startswith("pupu_ui_") and not p.name.startswith("pupu_icon_")
    }
    missing = sorted(exp - actual)
    extra = sorted(actual - exp)
    if missing:
        print(f"SELFCHECK FAIL: 缺少 {len(missing)} 个：{missing[:10]}")
        ok = False
    if extra:
        print(f"SELFCHECK FAIL: 多出 {len(extra)} 个：{extra[:10]}")
        ok = False
    bad_size, no_alpha = [], []
    alpha_by_shape = {}
    for name in sorted(exp & actual):
        im = Image.open(OUT / name)
        if im.size != (CANVAS, CANVAS):
            bad_size.append((name, im.size))
            continue
        arr = np.asarray(im.convert("RGBA"))
        if arr[..., 3].min() == 255:
            no_alpha.append(name)
        if name.startswith("pupu_body_") and name.endswith("_brown.webp"):
            shape = name[len("pupu_body_") : -len("_brown.webp")]
            alpha_by_shape[shape] = arr[..., 3]
    if bad_size:
        print(f"SELFCHECK FAIL: 尺寸异常 {bad_size[:5]}")
        ok = False
    if no_alpha:
        print(f"SELFCHECK FAIL: 无透明像素 {no_alpha[:5]}")
        ok = False
    # 同形状 8 色 alpha 一致
    for shape in SHAPES:
        ref = alpha_by_shape.get(shape)
        if ref is None:
            continue
        for tone in TONES:
            p = OUT / f"pupu_body_{shape}_{tone}.webp"
            if p.exists():
                a = np.asarray(Image.open(p).convert("RGBA"))[..., 3]
                if not np.array_equal(a, ref):
                    print(f"SELFCHECK FAIL: alpha 不一致 {p.name}")
                    ok = False
    total = len(exp & actual)
    print(f"TOTAL={total}/{len(exp)} " + ("OK" if ok else "FAIL"))
    return 0 if ok else 1


def build_preview():
    """7 形状 × 8 色调 拼图（每格 192，棋盘底），供人工检视。"""
    PREVIEW.mkdir(parents=True, exist_ok=True)
    cell = 192
    sheet = Image.new("RGBA", (cell * len(TONES), cell * len(SHAPES)), (255, 250, 240, 255))
    for i, shape in enumerate(SHAPES):
        for j, tone in enumerate(TONES):
            p = OUT / f"pupu_body_{shape}_{tone}.webp"
            if not p.exists():
                continue
            im = Image.open(p).convert("RGBA").resize((cell, cell), Image.LANCZOS)
            sheet.alpha_composite(im, (j * cell, i * cell))
    out = PREVIEW / "sheet_bodies_7x8.png"
    sheet.convert("RGB").save(out)
    print("preview:", out)


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("--selfcheck", action="store_true")
    ap.add_argument("--preview", action="store_true")
    ap.add_argument("--bodies-only", action="store_true")
    ap.add_argument("--simple-only", action="store_true")
    ap.add_argument("--anchors", action="store_true")
    args = ap.parse_args(argv)

    if args.selfcheck:
        return selfcheck()
    if args.preview:
        build_preview()
        build_layer_preview()
        return 0
    if args.anchors:
        a = derive_anchors()
        (HERE / "anchors.json").write_text(json.dumps(a, ensure_ascii=False, indent=2))
        print("anchors:", HERE / "anchors.json")
        return 0

    if not args.simple_only:
        metrics = build_bodies()
        print("bodies metrics:")
        for k, v in metrics.items():
            print(" ", k, v)
    if not args.bodies_only:
        missing = build_simple()
        if missing:
            print("缺少 raw 素材（尚未产出）：", missing)
        a = derive_anchors()
        (HERE / "anchors.json").write_text(json.dumps(a, ensure_ascii=False, indent=2))
    rc = selfcheck()
    if rc == 0:
        build_preview()
        build_layer_preview()
    return rc


if __name__ == "__main__":
    sys.exit(main())