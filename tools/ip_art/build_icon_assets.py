#!/usr/bin/env python3
"""噗噗语义小图标生产管线（pupu-ui-polish / 批次 1）。

用法（本机）：
    /Users/shahao/miniconda/bin/python3 tools/ip_art/build_icon_assets.py            # 生成 11 张 pupu_icon_*.webp
    /Users/shahao/miniconda/bin/python3 tools/ip_art/build_icon_assets.py --selfcheck # 校验全仓 101 张（80 + 10 + 11）
    /Users/shahao/miniconda/bin/python3 tools/ip_art/build_icon_assets.py --preview   # 生成 qa_icon_assets.png

输入（tools/ip_art/raw_icon/）：icon_<name>.png（image_gen(transparent=true) 生成，透明底 1536×1536）
输出（app/src/main/res/drawable-nodpi/pupu_icon_<name>.webp，平铺）：11 张 768×768 透明底 WebP（quality 90）
"""
from __future__ import annotations

import argparse
import sys
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

from build_assets import CANVAS, OUT, PREVIEW, expected_names as base_expected_names, normalize  # noqa: E402
from build_ui_assets import ICON_KEYS, expected_names as ui_names, largest_cc_mask  # noqa: E402

RAW_ICON = HERE / "raw_icon"
WIDTH_RATIO = 0.86


def expected_names() -> list[str]:
    return [f"pupu_icon_{k}.webp" for k in ICON_KEYS]


def load_icon(key: str) -> np.ndarray:
    """读 raw_icon/icon_<key>.png：透明通道 + 清低 alpha 噪点 + 最大连通域（去散点）。"""
    path = RAW_ICON / f"icon_{key}.png"
    rgba = np.asarray(Image.open(path).convert("RGBA")).copy()
    alpha = rgba[..., 3]
    alpha[alpha < 16] = 0
    keep = largest_cc_mask(alpha > 16)
    rgba[..., 3] = np.where(keep, alpha, 0)
    return rgba


def build():
    OUT.mkdir(parents=True, exist_ok=True)
    for key in ICON_KEYS:
        rgba = load_icon(key)
        out = normalize(rgba, width_ratio=WIDTH_RATIO)
        im = Image.fromarray(out, "RGBA")
        dst = OUT / f"pupu_icon_{key}.webp"
        im.save(dst, "WEBP", quality=90, method=6)
        print(f"icon {key:8s} -> {dst.name} {im.size}  {(dst.stat().st_size / 1024):.0f}KB")


def selfcheck() -> int:
    exp = set(base_expected_names()) | set(ui_names()) | set(expected_names())
    actual = {p.name for p in OUT.glob("pupu_*.webp")}
    ok = True
    if exp != actual:
        print("SELFCHECK FAIL: 清单不一致 缺", sorted(exp - actual)[:5], "多", sorted(actual - exp)[:5])
        ok = False
    for name in sorted(expected_names()):
        p = OUT / name
        if not p.exists():
            print("SELFCHECK FAIL: 缺", name)
            ok = False
            continue
        im = Image.open(p).convert("RGBA")
        if im.size != (CANVAS, CANVAS):
            print(f"SELFCHECK FAIL: 尺寸 {name} {im.size}")
            ok = False
        a = np.asarray(im)[..., 3]
        if a.min() != 0 or a.max() < 200:
            print(f"SELFCHECK FAIL: 透明底异常 {name} alpha min={a.min()} max={a.max()}")
            ok = False
    total = len(exp & actual)
    print(f"TOTAL={total}/{len(exp)} " + ("OK" if ok else "FAIL"))
    return 0 if ok else 1


def build_preview():
    """QA 拼图：11 图标 × 3 底（奶油/深色/白），另加 22px 实际尺寸行（奶油/深色）。"""
    PREVIEW.mkdir(parents=True, exist_ok=True)
    bgs = [(255, 251, 244, 255), (35, 28, 22, 255), (255, 255, 255, 255)]
    cell = 120
    cols = len(bgs)
    rows = (len(ICON_KEYS) + 5) // 6
    grid_w = cell * cols * 6
    grid_h = cell * rows + 110
    sheet = Image.new("RGBA", (max(grid_w, 6 * 60), grid_h), (240, 240, 240, 255))
    # 大图：按 6 列 × 2 行的图标块，每块 3 个底色小格
    block_w = cell * cols
    for i, key in enumerate(ICON_KEYS):
        p = OUT / f"pupu_icon_{key}.webp"
        if not p.exists():
            continue
        im = Image.open(p).convert("RGBA").resize((cell - 16, cell - 16), Image.LANCZOS)
        bx = (i % 6) * block_w
        by = (i // 6) * cell
        for j, bg in enumerate(bgs):
            tile = Image.new("RGBA", (cell, cell), bg)
            tile.alpha_composite(im, (8, 8))
            sheet.paste(tile, (bx + j * cell, by))
    # 22px 实际尺寸行
    y0 = cell * rows + 16
    for i, key in enumerate(ICON_KEYS):
        p = OUT / f"pupu_icon_{key}.webp"
        if not p.exists():
            continue
        im = Image.open(p).convert("RGBA").resize((22, 22), Image.LANCZOS)
        x = 16 + i * 64
        for k, bg in enumerate([(255, 251, 244, 255), (35, 28, 22, 255), (255, 255, 255, 255)]):
            tile = Image.new("RGBA", (56, 32), bg)
            tile.alpha_composite(im, (17, 5))
            sheet.paste(tile, (x, y0 + k * 32))
    out = PREVIEW / "qa_icon_assets.png"
    sheet.convert("RGB").save(out)
    print("preview:", out)


def main(argv=None) -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--selfcheck", action="store_true")
    ap.add_argument("--preview", action="store_true")
    args = ap.parse_args(argv)
    if args.selfcheck:
        return selfcheck()
    if args.preview:
        build_preview()
        return 0
    build()
    rc = selfcheck()
    if rc == 0:
        build_preview()
    return rc


if __name__ == "__main__":
    raise SystemExit(main())