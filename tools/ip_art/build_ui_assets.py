#!/usr/bin/env python3
"""噗噗 UI 场景贴图生产管线（pupu-ui-presence / 批次 1）。

用法（本机）：
    /Users/shahao/miniconda/bin/python3 tools/ip_art/build_ui_assets.py            # 生成 10 张 pupu_ui_*.webp
    /Users/shahao/miniconda/bin/python3 tools/ip_art/build_ui_assets.py --selfcheck # 校验 90 张（80 + 10）
    /Users/shahao/miniconda/bin/python3 tools/ip_art/build_ui_assets.py --preview   # 生成 qa_ui_assets.png

输入（tools/ip_art/raw_ui/）：
    ui_write.png  ui_water.png  ui_walk.png  ui_cheer.png  ui_pat.png  ui_sleep.png   （docs/ip/04 六个动作裁切，奶油底）
    ui_hero.png   （docs/ip/05 主海报主角透明层）
    ui_peek.png   ui_pencil.png  ui_badge.png   （image_gen(transparent=true) 新生成，透明底）

输出（app/src/main/res/drawable-nodpi/pupu_ui_<name>.webp，平铺）：10 张 768×768 透明底 WebP（quality 90）
    不修改 build_assets.py 产出的 80 张分层贴图。
"""
from __future__ import annotations

import argparse
import sys
from collections import deque
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

from build_assets import (  # noqa: E402  （复用去背/归一化/自检风格）
    CANVAS,
    OUT,
    PREVIEW,
    expected_names as base_expected_names,
    normalize,
    strip_bg,
)

RAW_UI = HERE / "raw_ui"

# 顺序与 ui/design/PupuArtMap.kt 的 UI_KEYS 一致
UI_KEYS = ["write", "water", "walk", "cheer", "pat", "sleep", "hero", "peek", "pencil", "badge"]

# 11 张语义小图标的键（与 PupuArtMap.ICON_KEYS 一致；由 build_icon_assets.py 生产）
ICON_KEYS = ["today", "overview", "shape", "scene", "feeling", "records", "privacy", "prefs", "shortcut", "about", "example"]

# 每张的归一化宽度占比与底边基线（peek 探头贴底边，其余同主体 0.92）
WIDTH_RATIO = {
    "write": 0.80,
    "water": 0.80,
    "walk": 0.80,
    "cheer": 0.80,
    "pat": 0.86,
    "sleep": 0.86,
    "hero": 0.80,
    "peek": 0.86,
    "pencil": 0.78,
    "badge": 0.86,
}
BASELINE = {k: 0.92 for k in UI_KEYS}
BASELINE["peek"] = 0.98  # 探头：贴住画布底边，方便贴卡片上沿探出


def expected_names() -> list[str]:
    return [f"pupu_ui_{k}.webp" for k in UI_KEYS]


def icon_names() -> list[str]:
    return [f"pupu_icon_{k}.webp" for k in ICON_KEYS]


def largest_cc_mask(fg: np.ndarray) -> np.ndarray:
    """只保留最大 4-连通域（去掉散落装饰点/噪点）。"""
    h, w = fg.shape
    seen = np.zeros((h, w), bool)
    best: list[tuple[int, int]] = []
    for y in range(h):
        for x in range(w):
            if fg[y, x] and not seen[y, x]:
                q = deque([(y, x)])
                seen[y, x] = True
                comp: list[tuple[int, int]] = []
                while q:
                    cy, cx = q.popleft()
                    comp.append((cy, cx))
                    for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                        ny, nx = cy + dy, cx + dx
                        if 0 <= ny < h and 0 <= nx < w and fg[ny, nx] and not seen[ny, nx]:
                            seen[ny, nx] = True
                            q.append((ny, nx))
                if len(comp) > len(best):
                    best = comp
    m = np.zeros((h, w), bool)
    if best:
        ys, xs = zip(*best)
        m[list(ys), list(xs)] = True
    return m


def load_rgba(key: str) -> np.ndarray:
    """读 raw_ui/ui_<key>.png：有透明通道直接用 alpha（清低 alpha 噪点 + 最大连通域），否则奶油底去背。"""
    path = RAW_UI / f"ui_{key}.png"
    im = Image.open(path)
    has_alpha = im.mode in ("RGBA", "LA") or "transparency" in im.info
    if has_alpha:
        rgba = np.asarray(im.convert("RGBA")).copy()
        alpha = rgba[..., 3]
        if (alpha < 16).mean() > 0.05 and alpha.max() > 200:
            alpha[alpha < 16] = 0
            keep = largest_cc_mask(alpha > 16)
            rgba[..., 3] = np.where(keep, alpha, 0)
            return rgba
    rgb = np.asarray(im.convert("RGB"))
    rgba = strip_bg(rgb)
    keep = largest_cc_mask(rgba[..., 3] > 40)
    rgba[..., 3] = np.where(keep, rgba[..., 3], 0)
    return rgba


def normalize_ui(rgba: np.ndarray, key: str) -> np.ndarray:
    """复用 build_assets.normalize 的 bbox→缩放→居中；peek 底边贴 98%，其余 92%。"""
    out = normalize(rgba, width_ratio=WIDTH_RATIO[key])
    base = BASELINE[key]
    if base != 0.92:
        # 重新贴底：找到内容底部，整体上/下移到目标基线
        ys = np.where(out[..., 3] > 40)[0]
        if len(ys):
            dy = round(CANVAS * base) - int(ys.max()) - 1
            if dy != 0:
                shifted = np.zeros_like(out)
                if dy > 0:
                    shifted[dy:] = out[:-dy]
                else:
                    shifted[:dy] = out[-dy:]
                out = shifted
    return out


def build():
    OUT.mkdir(parents=True, exist_ok=True)
    for key in UI_KEYS:
        rgba = load_rgba(key)
        out = normalize_ui(rgba, key)
        im = Image.fromarray(out, "RGBA")
        dst = OUT / f"pupu_ui_{key}.webp"
        im.save(dst, "WEBP", quality=90, method=6)
        print(f"ui {key:6s} -> {dst.name} {im.size}  {(dst.stat().st_size / 1024):.0f}KB")


def selfcheck() -> int:
    # 全仓 101 张 = 80 分层贴图 + 10 UI 场景贴图 + 11 语义小图标（后两组分别由本脚本与 build_icon_assets.py 产出）
    exp = set(base_expected_names()) | set(expected_names()) | set(icon_names())
    actual = {p.name for p in OUT.glob("pupu_*.webp")}
    ok = True
    if exp != actual:
        print("SELFCHECK FAIL: 清单不一致 缺", sorted(exp - actual)[:5], "多", sorted(actual - exp)[:5])
        ok = False
    for name in sorted(expected_names() + icon_names()):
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
    """QA 拼图：10 张贴图 × 4 种底（奶油/深色/主色橙/白卡）+ 小尺寸可读性行。"""
    PREVIEW.mkdir(parents=True, exist_ok=True)
    bgs = [(255, 251, 244, 255), (35, 28, 22, 255), (242, 104, 31, 255), (255, 255, 255, 255)]
    cell = 192
    pad = 24
    rows = len(UI_KEYS)
    w = cell * len(bgs)
    h = cell * rows + pad + 120
    sheet = Image.new("RGBA", (w, h), (240, 240, 240, 255))
    for i, key in enumerate(UI_KEYS):
        p = OUT / f"pupu_ui_{key}.webp"
        if not p.exists():
            continue
        im = Image.open(p).convert("RGBA").resize((cell - 16, cell - 16), Image.LANCZOS)
        for j, bg in enumerate(bgs):
            tile = Image.new("RGBA", (cell, cell), bg)
            tile.alpha_composite(im, (8, 8))
            sheet.paste(tile, (j * cell, i * cell))
    # 小尺寸行：badge 20/40、pencil 22/44、peek 32/44、hero 56，浅底/深底各一
    y0 = cell * rows + pad
    x = 16
    for key, sizes in (("badge", (20, 40)), ("pencil", (22, 44)), ("peek", (32, 44)), ("hero", (56,)), ("write", (96,))):
        p = OUT / f"pupu_ui_{key}.webp"
        if not p.exists():
            continue
        for s in sizes:
            im = Image.open(p).convert("RGBA").resize((s, s), Image.LANCZOS)
            tile = Image.new("RGBA", (s + 12, s + 12), (255, 251, 244, 255))
            tile.alpha_composite(im, (6, 6))
            sheet.paste(tile, (x, y0))
            tile2 = Image.new("RGBA", (s + 12, s + 12), (35, 28, 22, 255))
            tile2.alpha_composite(im, (6, 6))
            sheet.paste(tile2, (x, y0 + 60))
            x += s + 20
    out = PREVIEW / "qa_ui_assets.png"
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