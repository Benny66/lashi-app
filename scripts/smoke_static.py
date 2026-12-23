#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""静态断言（由 scripts/smoke.sh 调用）：合规红线、构建开关、文案违禁词、导出契约。

单源事实：
- 违禁词表从 `domain/ForbiddenWords.kt` 的 WORDS 解析（不在此处重复维护）
- CSV 表头从 `domain/Portable.kt` 的 CSV_HEADER 解析
- 白名单按「整句相等」豁免（免责声明整句、异常颜色中性提示整句）
"""

import os
import re
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
MAIN = os.path.join(ROOT, "app", "src", "main")
JAVA_SRC = os.path.join(MAIN, "java", "com", "poopjournal")
DOMAIN = os.path.join(JAVA_SRC, "domain")
DATA = os.path.join(JAVA_SRC, "data")

failures = []
checks = 0


def check(condition, message):
    global checks
    checks += 1
    if not condition:
        failures.append(message)


def read(path):
    with open(path, encoding="utf-8") as handle:
        return handle.read()


def unescape_kt(literal):
    return (
        literal.replace('\\"', '"')
        .replace("\\n", "\n")
        .replace("\\t", "\t")
        .replace("\\r", "\r")
        .replace("\\\\", "\\")
    )


def kt_literals(text):
    return [unescape_kt(m) for m in re.findall(r'"((?:[^"\\]|\\.)*)"', text)]


def block(text, start_marker, end_marker):
    start = text.index(start_marker)
    end = text.index(end_marker, start)
    return text[start:end]


# ---------------------------------------------------------------- Manifest
manifest = read(os.path.join(MAIN, "AndroidManifest.xml"))
permissions = re.findall(r'<uses-permission[^>]*android:name="([^"]+)"', manifest)
check(
    permissions == ["android.permission.INTERNET", "android.permission.VIBRATE"],
    "Manifest 权限必须且仅 INTERNET 与 VIBRATE，实际：%s" % permissions,
)
check('android:allowBackup="false"' in manifest, 'Manifest 必须 allowBackup="false"')
check("android:dataExtractionRules=" in manifest, "Manifest 缺 dataExtractionRules", )
check("android:fullBackupContent=" in manifest, "Manifest 缺 fullBackupContent")
check("android.app.shortcuts" in manifest, "Manifest 缺静态快捷方式 meta-data")
check("android:screenOrientation=\"portrait\"" in manifest, "Manifest 必须竖屏锁定")
check(
    manifest.count("<activity") == 1,
    "只允许一个 Activity，实际 %d 个" % manifest.count("<activity"),
)

banned_permissions = [
    "READ_EXTERNAL_STORAGE",
    "WRITE_EXTERNAL_STORAGE",
    "CAMERA",
    "ACCESS_FINE_LOCATION",
    "POST_NOTIFICATIONS",
    "RECORD_AUDIO",
    "READ_CONTACTS",
]
for name in banned_permissions:
    check(name not in manifest, "Manifest 不得出现禁用权限 %s" % name)

# ---------------------------------------------------------------- 构建仓库与开关
settings = read(os.path.join(ROOT, "settings.gradle.kts"))
app_build = read(os.path.join(ROOT, "app", "build.gradle.kts"))
for path, text in (("settings.gradle.kts", settings), ("app/build.gradle.kts", app_build)):
    check("repo1.maven.org" not in text, "%s 不得出现 repo1.maven.org" % path)
check("google()" in settings and "mavenCentral()" in settings, "依赖仓库必须含 google() 与 mavenCentral()")
check("buildConfig = true" in app_build, "app/build.gradle.kts 必须开启 buildFeatures.buildConfig = true")
check(
    re.search(r'buildConfigField\(\s*"String"\s*,\s*"ANALYTICS_ENDPOINT"\s*,\s*"\\"\\""\s*\)', app_build)
    is not None,
    'app/build.gradle.kts 必须有 buildConfigField("String","ANALYTICS_ENDPOINT","\\"\\"")（默认空）',
)

# ---------------------------------------------------------------- data/ 不写死上报地址
for name in sorted(os.listdir(DATA)):
    if not name.endswith(".kt"):
        continue
    text = read(os.path.join(DATA, name))
    check(
        '"http://' not in text and '"https://' not in text,
        "data/%s 不得写死上报地址（只能从 BuildConfig.ANALYTICS_ENDPOINT 注入）" % name,
    )

# ---------------------------------------------------------------- 违禁词（哨兵）
forbidden_src = read(os.path.join(DOMAIN, "ForbiddenWords.kt"))
words_block = block(forbidden_src, "val WORDS: List<String> = listOf(", ")")
words = kt_literals(words_block)
check(len(words) == 17, "违禁词表必须 17 个词，实际 %d" % len(words))

strings_xml_path = os.path.join(MAIN, "res", "values", "strings.xml")
strings_xml = read(strings_xml_path)
xml_values = [m.strip() for m in re.findall(r"<string[^>]*>(.*?)</string>", strings_xml, re.S)]

copy_kt = read(os.path.join(DOMAIN, "Copy.kt"))
copy_literals = kt_literals(copy_kt)

disclaimer = next(v for v in xml_values if v.startswith("本应用仅用于个人记录"))
color_notice = next(v for v in xml_values if v.startswith("这个颜色建议留意"))
whitelist = {disclaimer, color_notice, "满足正常"}


def scan(texts):
    hits = []
    for text in texts:
        if text.strip() in whitelist:
            continue
        for word in words:
            if word in text:
                hits.append((word, text))
    return hits


xml_hits = scan(xml_values)
copy_hits = scan(copy_literals)
check(not xml_hits, "strings.xml 违禁词命中：%s" % xml_hits[:3])
check(not copy_hits, "domain/Copy.kt 违禁词命中：%s" % copy_hits[:3])

# 扫描器自检：注入样例必须命中 >0（证明扫描器有效）
injected = ["这个颜色说明你有血便，可以根治"]
injected_hits = scan(injected)
check(len(injected_hits) >= 2, "违禁词扫描器自检失败：注入样例命中 %d（应 >= 2）" % len(injected_hits))

# 白名单是整句豁免，不是子串豁免
sneaky = scan([disclaimer + "坚持服用可痊愈"])
check(len(sneaky) >= 1, "白名单必须整句豁免：拼接句应命中")

# ---------------------------------------------------------------- 导出契约
portable = read(os.path.join(DOMAIN, "Portable.kt"))
header_block = block(portable, "val CSV_HEADER: List<String> = listOf(", ")")
header = kt_literals(header_block)
expected_header = "发生时间,形状,颜色,异常特征,顺畅度,时长,便后感受,姿势,脚凳,场景,自定义场景,备注"
check(len(header) == 12, "CSV 表头必须 12 列，实际 %d" % len(header))
check(
    ",".join(header) == expected_header,
    "CSV 表头必须逐字匹配：%s" % ",".join(header),
)
check('const val BOM: String = "\\uFEFF"' in portable, "Portable.BOM 必须是 \\uFEFF")
csv_body = portable[portable.index("fun csv("):portable.index("fun csvRow(")]
check("BOM +" in csv_body, "CSV 写入前必须先拼 UTF-8 BOM")

model = read(os.path.join(DOMAIN, "Model.kt"))
check("const val SCHEMA_VERSION: Int = 1" in model, "SCHEMA_VERSION 必须等于 1")
schema = read(os.path.join(DATA, "Schema.kt"))
check("const val VERSION: Int = SCHEMA_VERSION" in schema, "Schema.VERSION 必须跟随 SCHEMA_VERSION")

# ---------------------------------------------------------------- 位图资产白名单（pupu-ip-artwork）
# 「零位图」约束已解除：res/ 仅允许 res/drawable-nodpi/ 下平铺的 `pupu_*.webp`（101 张 = 80 分层贴图 + 10 UI 场景贴图 + 11 语义图标；Android res 不支持嵌套子目录），
# 字体（ttf/otf/woff）仍全仓为 0；其它位图 / 矢量 drawable / mipmap 仍禁止（桌面图标见下方白名单）。
res_dir = os.path.join(MAIN, "res")
PUPU_EXPECTED = {
    "pupu_body_%s_%s.webp" % (shape, tone)
    for shape in ("lumps", "lumpy", "cracked", "smooth", "soft_blob", "mushy", "watery")
    for tone in ("brown", "dark_brown", "yellow", "green", "black_tarry", "red", "pale", "other")
}
PUPU_EXPECTED |= {"%s.webp" % key for key in (
    "pupu_face_laugh", "pupu_face_grin", "pupu_face_smile", "pupu_face_soft_smile", "pupu_face_calm",
    "pupu_face_tense", "pupu_face_uneasy", "pupu_face_frown", "pupu_face_eyes_shut",
    "pupu_outfit_easy", "pupu_outfit_smooth", "pupu_outfit_effortful", "pupu_outfit_hot_headband",
    "pupu_outfit_dumbbell",
    "pupu_prop_relieved_rainbow", "pupu_prop_satisfied_thumb", "pupu_prop_neutral_sprout",
    "pupu_prop_incomplete_tissue", "pupu_prop_unwell_patch", "pupu_prop_unwell_bag",
    "pupu_marker_mucus", "pupu_marker_blood", "pupu_marker_undigested", "pupu_marker_oily",
    # UI 场景贴图（pupu-ui-presence）
    "pupu_ui_write", "pupu_ui_water", "pupu_ui_walk", "pupu_ui_cheer", "pupu_ui_pat",
    "pupu_ui_sleep", "pupu_ui_hero", "pupu_ui_peek", "pupu_ui_pencil", "pupu_ui_badge",
    # 语义小图标（pupu-ui-polish）
    "pupu_icon_today", "pupu_icon_overview", "pupu_icon_shape", "pupu_icon_scene", "pupu_icon_feeling",
    "pupu_icon_records", "pupu_icon_privacy", "pupu_icon_prefs", "pupu_icon_shortcut", "pupu_icon_about",
    "pupu_icon_example",
)}
check(len(PUPU_EXPECTED) == 101, "噗噗贴图清单常量必须是 101 张（80 分层 + 10 UI 场景 + 11 语义图标），实际 %d" % len(PUPU_EXPECTED))

pupu_files = set()
bad_assets = []
font_assets = []
for base, _dirs, files in os.walk(res_dir):
    for name in files:
        ext = os.path.splitext(name)[1].lower()
        rel = os.path.relpath(os.path.join(base, name), res_dir).replace(os.sep, "/")
        if ext in (".ttf", ".otf", ".woff", ".woff2"):
            font_assets.append(rel)
        elif ext in (".png", ".jpg", ".jpeg", ".webp", ".gif", ".bmp"):
            # 仅允许 drawable-nodpi/ 根下的 pupu_*.webp（平铺，不允许子目录）
            if rel.startswith("drawable-nodpi/") and "/" not in rel[len("drawable-nodpi/"):] and rel.endswith(".webp"):
                pupu_files.add(name)
            else:
                bad_assets.append(rel)
check(not font_assets, "res/ 不得引入字体资产（字体全仓为 0）：%s" % font_assets[:3])
check(
    not bad_assets,
    "res/ 位图只允许 drawable-nodpi/pupu_*.webp（平铺）：%s" % bad_assets[:3],
)
check(
    len(pupu_files) == 101,
    "res/drawable-nodpi/ 必须恰好 101 张 pupu_*.webp，实际 %d" % len(pupu_files),
)
check(
    pupu_files == PUPU_EXPECTED,
    "res/drawable-nodpi/ 文件名集合必须与 101 张清单一致：缺 %s / 多 %s"
    % (sorted(PUPU_EXPECTED - pupu_files)[:3], sorted(pupu_files - PUPU_EXPECTED)[:3]),
)

# ---------------------------------------------------------------- 设计系统（redesign-poop-journal-ui）
UI_DIR = os.path.join(JAVA_SRC, "ui")
DESIGN_DIR = os.path.join(UI_DIR, "design")


def ui_kotlin_files():
    for base, _dirs, files in os.walk(UI_DIR):
        for name in sorted(files):
            if name.endswith(".kt"):
                yield os.path.join(base, name)


def in_design_dir(path):
    return os.path.abspath(path).startswith(os.path.abspath(DESIGN_DIR) + os.sep)


# 1) 颜色唯一来源：ui/（除 ui/design/ 的 token 定义）不得出现 Color(0x 字面量
color_offenders = [
    os.path.relpath(path, JAVA_SRC)
    for path in ui_kotlin_files()
    if not in_design_dir(path) and "Color(0x" in read(path)
]
check(
    not color_offenders,
    "ui/ 下不得写死 Color(0x 字面量（颜色只能取自 ui/design 的 token）：%s" % color_offenders[:3],
)

# 2) 位图 API 只允许出现在 ui/art/（贴图加载层）；ui/ 其它文件仍禁止 painterResource( / Image( / BitmapFactory
ART_DIR = os.path.join(UI_DIR, "art")


def in_art_dir(path):
    return os.path.abspath(path).startswith(os.path.abspath(ART_DIR) + os.sep)


# 用正则避免误伤 drawImage(（Canvas 绘制 API，不是资源加载）
BITMAP_API_PATTERN = re.compile(r"painterResource\(|imageResource\(|BitmapFactory|(?<![A-Za-z_])Image\(")
art_api_offenders = [
    os.path.relpath(path, JAVA_SRC)
    for path in ui_kotlin_files()
    if not in_art_dir(path) and BITMAP_API_PATTERN.search(read(path))
]
check(
    not art_api_offenders,
    "位图 API 只允许出现在 ui/art/（imageResource( / painterResource( / Image( / BitmapFactory）：%s"
    % art_api_offenders[:3],
)
check(
    os.path.isdir(ART_DIR) and any(name.endswith(".kt") for name in os.listdir(ART_DIR)),
    "ui/art/ 必须存在并含贴图加载层（PupuSprites.kt）",
)

# 3) token 与对比度层保持纯 Kotlin：ui/design/ 无 import android.，
#    且 Palette.kt / Contrast.kt / Metrics.kt 无 import androidx.
pure_violations = [
    os.path.relpath(path, JAVA_SRC)
    for path in ui_kotlin_files()
    if in_design_dir(path) and "import android." in read(path)
]
for pure_name in ("Palette.kt", "Contrast.kt", "Metrics.kt"):
    pure_path = os.path.join(DESIGN_DIR, pure_name)
    if not os.path.exists(pure_path):
        pure_violations.append("ui/design/%s（缺失）" % pure_name)
    elif "import android." in read(pure_path) or "import androidx." in read(pure_path):
        pure_violations.append("ui/design/%s" % pure_name)
check(
    not pure_violations,
    "ui/design/ 不得 import android.*，Palette/Contrast/Metrics 必须是纯 Kotlin：%s" % pure_violations[:3],
)
pupu_art_map_path = os.path.join(DESIGN_DIR, "PupuArtMap.kt")
pupu_art_map = read(pupu_art_map_path) if os.path.exists(pupu_art_map_path) else ""
check(
    bool(pupu_art_map) and "import android." not in pupu_art_map and "import androidx." not in pupu_art_map,
    "ui/design/PupuArtMap.kt 必须是纯 Kotlin（不得 import android. / androidx.）",
)

# 3.5) PupuArtMap 常量清单 == res/drawable-nodpi 贴图目录 == PupuSprites 资源映射（三处逐名一致）


def kt_list_const(source, name):
    match = re.search(r"val %s: List<String> = listOf\(([^)]*)\)" % name, source, re.S)
    return re.findall(r'"([^"]+)"', match.group(1)) if match else []


map_shapes = kt_list_const(pupu_art_map, "SHAPE_KEYS")
map_tones = kt_list_const(pupu_art_map, "TONE_KEYS")
map_faces = kt_list_const(pupu_art_map, "FACE_KEYS")
map_outfits = kt_list_const(pupu_art_map, "OUTFIT_KEYS")
map_props = kt_list_const(pupu_art_map, "PROP_KEYS")
map_markers = kt_list_const(pupu_art_map, "MARKER_KEYS")
map_ui = kt_list_const(pupu_art_map, "UI_KEYS")
map_icons = kt_list_const(pupu_art_map, "ICON_KEYS")
map_expected_files = {"pupu_body_%s_%s.webp" % (shape, tone) for shape in map_shapes for tone in map_tones}
map_expected_files |= {"%s.webp" % key for key in map_faces + map_outfits + map_props + map_markers + map_ui + map_icons}
check(
    len(map_expected_files) == 101 and len(map_faces) == 9 and len(map_outfits) == 5
    and len(map_props) == 6 and len(map_markers) == 4 and len(map_ui) == 10 and len(map_icons) == 11,
    "PupuArtMap 常量清单必须为 7×8 + 9 + 5 + 6 + 4 + 10 + 11 = 101，实际 %d" % len(map_expected_files),
)
check(
    map_expected_files == pupu_files,
    "PupuArtMap 清单与 res/drawable-nodpi 贴图目录不一致：%s"
    % sorted(map_expected_files ^ pupu_files)[:3],
)
pupu_sprites_path = os.path.join(ART_DIR, "PupuSprites.kt")
pupu_sprites_src = read(pupu_sprites_path) if os.path.exists(pupu_sprites_path) else ""
missing_res_map = [
    key
    for key in sorted(map_expected_files)
    if ('"%s" to R.drawable.%s' % (key[:-5], key[:-5])) not in pupu_sprites_src
]
check(
    not missing_res_map,
    "ui/art/PupuSprites.kt 的 RES_DRAWABLES 必须覆盖 101 张资源键：缺 %s" % missing_res_map[:3],
)

# 4) 不引新依赖：app/build.gradle.kts 的 dependencies 条目数等于重设计前快照（10 个 implementation + 1 个 testImplementation）
deps_block = block(app_build, "dependencies {", "\n}")
dep_entries = [
    line.strip()
    for line in deps_block.splitlines()
    if line.strip().startswith(("implementation(", "testImplementation(", "androidTestImplementation("))
]
check(
    len(dep_entries) == 11,
    "app/build.gradle.kts 依赖条目数必须等于重设计前快照 11 条（不引新依赖），实际 %d 条" % len(dep_entries),
)

# 5) 设计系统不引资源型图形：res/ 仅允许桌面自适应图标（纯矢量 XML），其余 drawable/mipmap/位图/字体一律禁止
LAUNCHER_ICON_RES = {
    "mipmap-anydpi-v26/ic_launcher.xml",
    "drawable/ic_launcher_background.xml",
    "drawable/ic_launcher_foreground.xml",
    "drawable/ic_launcher_monochrome.xml",
}
art_resources = []
for base, _dirs, files in os.walk(res_dir):
    for name in files:
        ext = os.path.splitext(name)[1].lower()
        rel = os.path.relpath(os.path.join(base, name), res_dir).replace(os.sep, "/")
        # 噗噗 IP 贴图（drawable-nodpi/pupu_*.webp）已在上方位图白名单断言里逐名核对，这里放行
        if rel.startswith("drawable-nodpi/") and "/" not in rel[len("drawable-nodpi/"):] and ext == ".webp":
            continue
        if rel.split("/")[0].startswith(("drawable", "mipmap")):
            if rel not in LAUNCHER_ICON_RES:
                art_resources.append(rel)
        elif ext in (".png", ".jpg", ".jpeg", ".webp", ".gif", ".bmp", ".ttf", ".otf", ".woff", ".woff2"):
            art_resources.append(rel)
check(
    not art_resources,
    "res/ 除桌面图标白名单（ic_launcher 矢量）与 pupu_*.webp 贴图外不得引入 drawable/mipmap/位图/字体：%s"
    % art_resources[:3],
)
check(
    'android:icon="@mipmap/ic_launcher"' in manifest
    and 'android:roundIcon="@mipmap/ic_launcher"' in manifest,
    "Manifest 必须挂载 android:icon / android:roundIcon = @mipmap/ic_launcher",
)
adaptive_icon = read(os.path.join(res_dir, "mipmap-anydpi-v26", "ic_launcher.xml"))
check(
    all(tag in adaptive_icon for tag in ("<adaptive-icon", "<background", "<foreground", "<monochrome")),
    "ic_launcher.xml 必须是含 background / foreground / monochrome 的 adaptive-icon",
)

# 6) 新增 11 条文案必须双写：常量在 domain/Copy.kt 且同名资源在 strings.xml
NEW_COPY_ENTRIES = {
    "SCREEN_TIMELINE": "screen_timeline",
    "BACK": "back",
    "PREV_MONTH": "prev_month",
    "NEXT_MONTH": "next_month",
    "TIME_HOUR": "time_hour",
    "TIME_MINUTE": "time_minute",
    "DELETED_ONE": "deleted_one",
    "TRASH_EMPTY": "trash_empty",
    "CONSENT_POINT_LOCAL": "consent_point_local",
    "CONSENT_POINT_OFFLINE": "consent_point_offline",
    "CONSENT_POINT_EXPORT": "consent_point_export",
}
missing_copy = [
    name for name in NEW_COPY_ENTRIES if ("const val %s: String" % name) not in copy_kt
]
missing_res = [
    res_name
    for res_name in NEW_COPY_ENTRIES.values()
    if ('<string name="%s">' % res_name) not in strings_xml
]
check(
    not missing_copy and not missing_res,
    "新增 11 条文案必须双写：Copy.kt 缺 %s / strings.xml 缺 %s" % (missing_copy, missing_res),
)

# 7) 真机缺陷回归（2026-12-22）
journal_ui = read(os.path.join(JAVA_SRC, "ui", "JournalApp.kt"))
consent_gate_src = read(os.path.join(DATA, "ConsentGate.kt"))

check(
    "var declined by mutableStateOf(false)" in journal_ui,
    "同意页「拒绝」态必须是 Compose 状态（var declined by mutableStateOf），否则拒绝无即时反馈",
)
check(
    re.search(
        r"Intent\.createChooser\(intent, Copy\.SHARE\)\s*\n?\s*\.addFlags\(Intent\.FLAG_ACTIVITY_NEW_TASK\)",
        journal_ui,
    )
    is not None,
    "分享 chooser 必须带 FLAG_ACTIVITY_NEW_TASK（applicationContext 启动 chooser，否则系统面板不弹出）",
)
check(
    "graph.resetUnreadable()" in journal_ui and "fun resetUnreadable()" in journal_ui,
    "「数据无法读取」页的「清空并重新开始」必须调用 resetUnreadable 删库/密钥/门控，而不是空转的 clearAll",
)
revoke_block = block(consent_gate_src, "fun revoke(now: Long): Settings {", "private fun log(")
check(
    "ClearPolicy.markFinished(prefs.load(), ClearKind.REVOKE)" not in revoke_block
    and "runCatching { prefs.save(finished) }" in revoke_block,
    "撤回同意不得在关库后再读 prefs（必须用关库前快照推算，且落盘失败不阻断门控删除）",
)

# 8) pupu-ui-presence：IP 进入 UI 组件 + 分享预览与保存
preview_dialog = read(os.path.join(JAVA_SRC, "ui", "SharePreviewDialog.kt"))
share_preview_art = read(os.path.join(ART_DIR, "SharePreview.kt"))
share_store = read(os.path.join(DATA, "ShareCardStore.kt"))
pupu_ui_art = read(os.path.join(ART_DIR, "PupuUi.kt"))
check(
    "ShareCardPreviewDialog" in preview_dialog and "Copy.SHARE_SAVE_IMAGE" in preview_dialog
    and "Copy.SHARE_GO_SHARE" in preview_dialog and "ShareCardStore.saveToGallery" in preview_dialog
    and "Copy.SHARE_SAVED" in preview_dialog and "Copy.SHARE_SAVE_FAILED" in preview_dialog,
    "SharePreviewDialog.kt 必须提供保存图片/去分享/已保存提示/失败重试，并走 ShareCardStore.saveToGallery",
)
check(
    "ToggleRow(" in preview_dialog and "Copy.SHARE_CARD_NOTE" in preview_dialog
    and "Copy.SHARE_CARD_SCENE_CUSTOM" in preview_dialog and "onSpecChange" in preview_dialog,
    "分享预览页内必须提供「显示备注 / 显示自定义场景名」开关并回调 onSpecChange 重渲染",
)
check(
    "ShareCardDialog" not in journal_ui and "shareTarget" not in journal_ui
    and "graph.renderShareCard(record, spec, stamp)" in journal_ui and "SharePreviewState(" in journal_ui,
    "时间线点分享必须直达预览：JournalApp 不得再调用 ShareCardDialog，onShare 直接 renderShareCard 进 sharePreview",
)
check(
    'const val OPTIONAL_CONFIRM: String = "确认"' in read(os.path.join(DOMAIN, "Copy.kt"))
    and "text = Copy.OPTIONAL_CONFIRM" in read(os.path.join(UI_DIR, "RecorderScreen.kt")),
    "记录器选填面板底部按钮必须为「确认」（Copy.OPTIONAL_CONFIRM），不得再用「关闭」",
)
check(
    "verticalArrangement = Arrangement.Center" in read(os.path.join(UI_DIR, "ConsentScreen.kt")),
    "同意页 ConsentScreen 内容必须垂直居中（verticalArrangement = Arrangement.Center）",
)
check(
    all("PupuUi.Icon(" in read(os.path.join(UI_DIR, name)) for name in ["TimelineScreen.kt", "StatsScreen.kt", "ProfileScreen.kt", "CalendarScreen.kt"]),
    "时间线/统计/我的/日历必须使用按语义设计的 PupuUi.Icon 而不是统一圆徽",
)
badge_calls = [
    os.path.basename(path)
    for path in ui_kotlin_files()
    if not path.endswith("PupuUi.kt") and "PupuUi.Badge(" in read(path)
]
check(
    not badge_calls,
    "标题/示例卡/日历不得再复用统一圆徽 PupuUi.Badge()：%s" % badge_calls,
)
check(
    "SharePreviewImage" in share_preview_art and "BitmapFactory.decodeFile" in share_preview_art,
    "ui/art/SharePreview.kt 必须在 ui/art/ 内解码预览 PNG（SharePreviewImage）",
)
check(
    "MediaStore.Images.Media" in share_store and "IS_PENDING" in share_store
    and "SaveOutcome.NEEDS_SAF" in share_store and "Pictures/便便日记" in share_store,
    "data/ShareCardStore.kt 必须实现 Android 10+ MediaStore 直存与 API<29 NEEDS_SAF 分支",
)
check(
    "PupuUi" in pupu_ui_art and "BrandArt" in pupu_ui_art and "PupuUi.Pose" in read(os.path.join(DESIGN_DIR, "Components.kt")),
    "ui/art/PupuUi.kt 与 Components.kt 必须提供 IP 贴图展示层（Pose/BrandArt/EmptyState 默认插画）",
)
ip_pages = ["TimelineScreen.kt", "StatsScreen.kt", "ProfileScreen.kt", "CalendarScreen.kt", "ConsentScreen.kt", "RecorderScreen.kt"]
missing_ip_pages = [name for name in ip_pages if "PupuUi." not in read(os.path.join(UI_DIR, name))]
if "PupuUiPose" not in read(os.path.join(UI_DIR, "TrashScreen.kt")):
    missing_ip_pages.append("TrashScreen.kt")
check(not missing_ip_pages, "以下页面必须使用 PupuUi IP 贴图：%s" % missing_ip_pages)
copy_src = read(os.path.join(DOMAIN, "Copy.kt"))
check(
    'const val SHARE_PREVIEW_TITLE: String = "分享预览"' in copy_src
    and 'const val IP_EMPTY_TIMELINE_BODY: String = ' in copy_src
    and 'const val OPTIONAL_CONFIRM: String = "确认"' in copy_src,
    "Copy.kt 必须包含「分享预览 / IP 空态副文案 / 选填确认」常量",
)
check(
    "renderShareCard" in journal_ui and "sharePreview" in journal_ui and "ShareCardPreviewDialog(" in journal_ui,
    "JournalApp.kt 必须接线 renderShareCard → sharePreview → ShareCardPreviewDialog（生成后先预览）",
)
analytics_src = read(os.path.join(DOMAIN, "Analytics.kt"))
analytics_block = analytics_src.split("enum class AnalyticsEvent", 1)[-1].split(";", 1)[0]
analytics_entries = re.findall(r"^\s{4}([A-Z_]+)\(", analytics_block, re.M)
check(
    len(analytics_entries) == 8 and "SHARE_CARD_EXPORTED" in analytics_entries and "SHARE_SAVED" not in analytics_src,
    "埋点事件白名单必须保持 8 个（保存图片不上报、不新增事件），实际 %d" % len(analytics_entries),
)

# ---------------------------------------------------------------- 记录器眨眼（pupu-blink）
blink_path = os.path.join(DESIGN_DIR, "PupuBlink.kt")
blink_src = read(blink_path)
poop_canvas = read(os.path.join(UI_DIR, "PoopCanvas.kt"))
check(
    "fun blinkAmount" in blink_src and "PERIOD_MS" in blink_src and "DOUBLE_EVERY" in blink_src
    and "Expression.LAUGH" in blink_src and "Expression.EYES_SHUT" in blink_src,
    "ui/design/PupuBlink.kt 必须实现眨眼节拍（单眨 + 连眨）并排除 LAUGH / EYES_SHUT",
)
check(
    "PupuBlink.blinkAmount" in poop_canvas and "withFrameNanos" in poop_canvas
    and "private fun DrawScope.drawBlinkLids" in poop_canvas and "PupuBlink.eyesFor" in poop_canvas
    and "if (!still && blink >= PupuBlink.CLOSED_THRESHOLD)" in poop_canvas
    and "blink = 0f" in poop_canvas,
    "PoopCanvas.kt 必须用帧时钟驱动眨眼、闭眼只画眼位补丁，并在静态档保持 blink = 0",
)
share_poop_block = poop_canvas.split("fun DrawScope.drawSharePoop", 1)[-1].split("internal fun DrawScope.drawCharacter", 1)[0]
check(
    "blink = 0f" in share_poop_block,
    "drawSharePoop 必须传 blink = 0f（分享竖图保持静态）",
)
pupu_drawables = [n for n in os.listdir(os.path.join(MAIN, "res", "drawable-nodpi")) if n.startswith("pupu_") and n.endswith(".webp")]
check(
    len(pupu_drawables) == 101,
    "pupu-blink 不新增贴图资源：drawable-nodpi 下 pupu_*.webp 仍应为 101 张，实际 %d" % len(pupu_drawables),
)

# ---------------------------------------------------------------- 噗噗待机与换装演出（pupu-life）
life_src = read(os.path.join(DESIGN_DIR, "PupuLife.kt"))
check(
    "enum class IdleAction" in life_src and "enum class SelectCue" in life_src
    and "fun idlePose" in life_src and "fun cuePose" in life_src and "fun cueOf" in life_src
    and "fun poseAt" in life_src and "OUTFIT_DROP_DP" in life_src,
    "ui/design/PupuLife.kt 必须实现待机动作、换装演出判定与四种演出包络",
)
check(
    "PupuLife.cueOf" in poop_canvas and "PupuLife.poseAt" in poop_canvas
    and "rememberUpdatedState" in poop_canvas and "pose = PupuPose()" in poop_canvas
    and "rotationDeg + pose.spinDeg + pose.tiltDeg" in poop_canvas
    and "pose.scaleX" in poop_canvas and "SelectCue.COLOR" in poop_canvas,
    "PoopCanvas.kt 必须用单帧时钟驱动待机/换装演出姿态，静态档归零，并绘制颜色扩散圆环",
)
bubble_src = read(os.path.join(UI_DIR, "BubbleTrack.kt"))
check(
    "LocalHapticFeedback" in bubble_src and "HapticFeedbackType.TextHandleMove" in bubble_src
    and "onPick(option)" in bubble_src,
    "BubbleTrack.kt 点选气泡必须先触发轻触感反馈（TextHandleMove）再 onPick",
)
check(
    "blink = 0f" in share_poop_block and "pose = PupuPose()" in share_poop_block,
    "drawSharePoop 必须保持静态（blink = 0f、pose = PupuPose()）",
)

# ---------------------------------------------------------------- 交付
if failures:
    print("静态断言失败 %d 项（共 %d 项）：" % (len(failures), checks))
    for item in failures:
        print("  - %s" % item)
    sys.exit(1)

print("静态断言全部通过（共 %d 项）" % checks)
