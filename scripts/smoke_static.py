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

# ---------------------------------------------------------------- 无位图 / 字体资产
res_dir = os.path.join(MAIN, "res")
bad_assets = []
for base, _dirs, files in os.walk(res_dir):
    for name in files:
        ext = os.path.splitext(name)[1].lower()
        if ext in (".png", ".jpg", ".jpeg", ".webp", ".gif", ".bmp", ".ttf", ".otf", ".woff", ".woff2"):
            bad_assets.append(os.path.relpath(os.path.join(base, name), res_dir))
check(not bad_assets, "res/ 不得引入位图或字体资产：%s" % bad_assets)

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

# 2) 图形一律自绘：ui/ 下不得出现位图 / 矢量资源 API
art_api_offenders = [
    os.path.relpath(path, JAVA_SRC)
    for path in ui_kotlin_files()
    if any(token in read(path) for token in ("painterResource(", "Image(", "BitmapFactory"))
]
check(
    not art_api_offenders,
    "ui/ 下不得使用 painterResource( / Image( / BitmapFactory（图形一律 Canvas 自绘）：%s"
    % art_api_offenders[:3],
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
        if rel.split("/")[0].startswith(("drawable", "mipmap")):
            if rel not in LAUNCHER_ICON_RES:
                art_resources.append(rel)
        elif ext in (".png", ".jpg", ".jpeg", ".webp", ".gif", ".bmp", ".ttf", ".otf", ".woff", ".woff2"):
            art_resources.append(rel)
check(
    not art_resources,
    "res/ 除桌面图标白名单（ic_launcher 矢量）外不得引入 drawable/mipmap/位图/字体：%s" % art_resources[:3],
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

# ---------------------------------------------------------------- 交付
if failures:
    print("静态断言失败 %d 项（共 %d 项）：" % (len(failures), checks))
    for item in failures:
        print("  - %s" % item)
    sys.exit(1)

print("静态断言全部通过（共 %d 项）" % checks)
