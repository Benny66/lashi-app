#!/usr/bin/env python3
"""从设计稿 docs/ip/03-噗噗表情页.png 裁切 9 张表情五官透明层 → tools/ip_art/raw/face_<expr>.png。

策略：
1. 3×3 网格按行/列投影自动定位 9 个角色 bbox（跳过标题与标签）；
2. 每格：边界 flood-fill 去掉奶油底得到轮廓，向内收 4px 排除身体描边；
3. 按颜色分类五官特征：白（眼白/牙/嘴弧）、粉红（腮红/舌头）、近黑（瞳/眼线/眉/嘴线）、蓝（汗滴）；
4. 以「轮廓宽度 → 645px（smooth 主体宽），水平居中，底边对齐 706」映射进 768×768 画布，
   输出 raw/face_<expr>.png（供 build_assets.py 去背校验后导出）。
"""
from __future__ import annotations

from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
SRC = ROOT / "docs" / "ip" / "03-噗噗表情页.png"
RAW = HERE / "raw"
PREVIEW = HERE / "preview"

CANVAS = 768
BODY_W = 645
BASELINE = 706

GRID = [
    # (row_idx, col_idx, name)
    (0, 0, "laugh"),
    (0, 1, "grin"),
    (0, 2, "smile"),
    (1, 0, "soft_smile"),
    (1, 1, "calm"),
    (1, 2, "tense"),
    (2, 0, "uneasy"),
    (2, 1, "frown"),
    (2, 2, "eyes_shut"),
]


def bands(v, thr):
    out, inb = [], False
    s = 0
    for i, x in enumerate(v):
        if x > thr and not inb:
            s, inb = i, True
        elif x <= thr and inb:
            out.append((s, i))
            inb = False
    if inb:
        out.append((s, len(v)))
    return [(a, b) for a, b in out if b - a > 60]


def main():
    im = Image.open(SRC).convert("RGB")
    a = np.asarray(im).astype(np.int16)
    h, w, _ = a.shape
    bg = np.median(
        np.concatenate([a[:10, :10].reshape(-1, 3), a[:10, -10:].reshape(-1, 3), a[-10:, :10].reshape(-1, 3), a[-10:, -10:].reshape(-1, 3)]),
        axis=0,
    )
    diff = np.abs(a - bg).sum(axis=2)
    fg = diff > 45

    # 行/列投影 → 三行 × 三列的角色 bbox
    row_bands = []
    for (s, e) in bands(fg.sum(axis=1), 20):
        if e - s < 220:  # 跳过标题（68-205）与标签（高度 ~65）
            continue
        row_bands.append((s, e))
    row_bands = row_bands[:3]
    assert len(row_bands) == 3, row_bands

    RAW.mkdir(parents=True, exist_ok=True)
    PREVIEW.mkdir(parents=True, exist_ok=True)

    for (r, c, name) in GRID:
        ry0, ry1 = row_bands[r]
        cb = fg[ry0:ry1].sum(axis=0)
        col_bands = bands(cb, 5)[:3]
        cx0, cx1 = col_bands[c]
        # 收紧 bbox：该格内实际前景的最小外接框
        sub = fg[ry0:ry1, cx0:cx1]
        ys, xs = np.where(sub)
        bx0, bx1 = cx0 + xs.min(), cx0 + xs.max() + 1
        by0, by1 = ry0 + ys.min(), ry0 + ys.max() + 1
        pad = 6
        X0, Y0 = max(0, bx0 - pad), max(0, by0 - pad)
        X1, Y1 = min(w, bx1 + pad), min(h, by1 + pad)
        cell = a[Y0:Y1, X0:X1].astype(np.float32)
        ch, cw, _ = cell.shape

        # 轮廓（非背景）mask：边界 flood fill
        cd = diff[Y0:Y1, X0:X1]
        mask_img = Image.fromarray(((cd < 45).astype(np.uint8) * 255)).copy()
        for seed in [(0, 0), (cw - 1, 0), (0, ch - 1), (cw - 1, ch - 1)]:
            if mask_img.getpixel(seed) == 255:
                ImageDraw.floodfill(mask_img, seed, 128)
        bgmask = np.asarray(mask_img) == 128
        sil = ~bgmask
        # 内收 5px（排除身体描边）
        sil_inner = np.asarray(Image.fromarray((sil * 255).astype(np.uint8)).filter(ImageFilter.MinFilter(9))) > 0

        r_, g_, b_ = cell[..., 0], cell[..., 1], cell[..., 2]
        mx = cell.max(axis=2)
        mn = cell.min(axis=2)
        v = mx / 255.0
        s = (mx - mn) / np.maximum(mx, 1.0)
        delta = np.maximum(mx - mn, 1.0)
        hue = np.where(
            mx == r_, ((g_ - b_) / delta) % 6.0, np.where(mx == g_, (b_ - r_) / delta + 2.0, (r_ - g_) / delta + 4.0)
        ) * 60.0  # 0..360

        white = (v > 0.86) & (s < 0.20)
        # 腮红/舌头：红粉色系（hue < 14° 或 > 348°），排除棕色身体高光（hue≈22°）
        pink = ((hue < 14.0) | (hue > 348.0)) & (s > 0.30) & (v > 0.50) & ((r_ - g_) > 35)
        dark = v < 0.30
        blue = (b_ - r_ > 12) & (v > 0.55) & (s > 0.12)

        # 相对 bbox 的归一化坐标（0..1），用于空间约束（排除两侧小手/手臂高光/下层分界线）
        gy, gx = np.mgrid[0:ch, 0:cw]
        bx = (gx + X0 - bx0) / max(1, bx1 - bx0)
        by = (gy + Y0 - by0) / max(1, by1 - by0)

        # 面部窗口：轮廓内 22%~80% 高度的区域
        yy = np.arange(ch)[:, None] / ch
        upper = yy < 0.80
        white_ok = white & (bx > 0.22) & (bx < 0.78) & (by > 0.22) & (by < 0.80)
        pink_ok = pink & (bx > 0.11) & (bx < 0.89) & (by > 0.34) & (by < 0.80)
        dark_ok = dark & (bx > 0.21) & (bx < 0.79) & (by > 0.24) & (by < 0.70)
        feat = (sil_inner & upper & (white_ok | pink_ok | dark_ok)) | (blue & (bx > 0.5) & (by < 0.6))
        # 用力（eyes_shut）：身体外的用力线也保留（画布上半部两侧，短横线）
        if name == "eyes_shut":
            outside = (~sil) & dark & (by > 0.12) & (by < 0.55) & ((bx < 0.22) | (bx > 0.78))
            feat = feat | outside

        # 清理孤立噪点：开运算（MinFilter→MaxFilter）
        fm = Image.fromarray((feat * 255).astype(np.uint8))
        fm = fm.filter(ImageFilter.MinFilter(3)).filter(ImageFilter.MaxFilter(3))
        # 轻微羽化边缘
        fm = fm.filter(ImageFilter.GaussianBlur(0.4))
        falpha = np.asarray(fm).astype(np.float32)

        # 去污染：把五官像素统一重涂为规范色（避免 03 页棕色身体底色被带进异色主体）
        out = np.zeros((ch, cw, 4), dtype=np.uint8)
        rgb = np.zeros((ch, cw, 3), dtype=np.float32)
        rgb[...] = (40, 26, 20)  # 默认：深色墨线/瞳孔
        rgb[white_ok | white] = (255, 250, 244)
        rgb[blue] = (176, 219, 240)
        blush = pink_ok & (v > 0.72)
        tongue = pink_ok & (v <= 0.72)
        rgb[blush] = (244, 141, 128)
        rgb[tongue] = (212, 78, 80)
        out[..., :3] = rgb.astype(np.uint8)
        out[..., 3] = np.clip(falpha, 0, 255).astype(np.uint8)

        # 映射到 768 画布：bbox 等比缩放后贴到 (水平居中, 底边 706)
        bw = bx1 - bx0
        k = BODY_W / bw
        crop = Image.fromarray(out).convert("RGBA")
        nw, nh = max(1, round(cw * k)), max(1, round(ch * k))
        crop = crop.resize((nw, nh), Image.LANCZOS)
        canvas_img = Image.new("RGBA", (CANVAS, CANVAS), (0, 0, 0, 0))
        ox = round(CANVAS / 2 - ((bx0 + bx1) / 2 - X0) * k)
        oy = round(BASELINE - (by1 - Y0) * k)
        canvas_img.paste(crop, (ox, oy), crop)
        canvas_img.save(RAW / f"face_{name}.png")
        print("face", name, "cell", (X0, Y0, X1, Y1), "size", (X1 - X0, Y1 - Y0), "k", round(k, 3))

    # 预览：把 9 张脸叠在 smooth 主体上（9 宫格）
    body_path = PREVIEW / "_body_smooth_768.png"
    if body_path.exists():
        body = Image.open(body_path).convert("RGBA")
        cell = 384
        sheet = Image.new("RGBA", (cell * 3, cell * 3), (255, 246, 234, 255))
        for (r, c, name) in GRID:
            comp = body.copy()
            face = Image.open(RAW / f"face_{name}.png").convert("RGBA")
            comp.alpha_composite(face)
            sheet.alpha_composite(comp.resize((cell, cell), Image.LANCZOS), (c * cell, r * cell))
        out = PREVIEW / "sheet_faces_3x3.png"
        sheet.convert("RGB").save(out)
        print("preview:", out)


if __name__ == "__main__":
    main()