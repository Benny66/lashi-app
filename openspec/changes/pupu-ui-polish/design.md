# 技术设计（pupu-ui-polish）

## 0. 口径

**已定口径（用户明说）**

1. 记录器选填面板底部按钮应为「确认」，不是「关闭」。
2. 时间线点分享不弹「分享竖图」弹窗，直接到预览页面。
3. 标题前的 IP 图标要按标题语义分别设计（如「今天」= 噗噗拿日历），不要千篇一律。
4. 授权页（同意页）内容要居中，现在偏上。

**推断口径（待确认）**

1. 分享直达预览后，原字段弹窗里的「显示备注」「显示自定义场景名」两个开关移入预览页（默认关，切换即重渲染），避免 PRD 能力丢失；分享竖图生成与埋点（`share_card_exported`）仍只在生成时记一次（切换开关重渲染不重复记事件？→ 按现有 `renderShareCard` 行为每次生成记一次；为免刷量，预览内切换重渲染复用同一方法、仍记一次/次生成——可接受，保持现有白名单）。
2. 新增 **11 张** `pupu_icon_<name>.webp` 小图标（768×768、透明底、WebP q90、平铺），总计 **101 张**；由 `tools/ip_art/build_icon_assets.py` 用 `image_gen(transparent=true)` 批量生成后统一去背/最大连通域/归一化（与 UI 场景贴图同管线逻辑）。
3. SectionHeader 图标尺寸从 20dp 提到 22dp（同槽位、不改行高）；`pupu_ui_badge` 保留资源但不再用于标题。

---

## 1. 选填面板按钮

- `domain/Copy.kt` 新增 `const val OPTIONAL_CONFIRM: String = "确认"`，`STRING_RESOURCES` 增 `"optional_confirm" to OPTIONAL_CONFIRM`；`strings.xml` 增同名条目。
- `ui/RecorderScreen.kt` `OptionalPanel` 底部 `SecondaryButton(text = Copy.OPTIONAL_CONFIRM, onClick = onClose)`。
- `Copy.CLOSE` 保留（预览页关闭按钮 `contentDescription`、弹窗取消等仍用）。
- 行为不变：点确认收起面板，草稿中的选填保持不变；列表模式共用同一 `OptionalPanel`。

## 2. 分享直达预览

### 2.1 流程

```
时间线记录卡「分享」
  → JournalApp: onShare(record) → spec = ShareCardDefaults.default()
      → graph.renderShareCard(record, spec, now) → File?（成功记 share_card_exported）
      → sharePreview = SharePreviewState(record, spec, file)（不弹字段弹窗）
  → ShareCardPreviewDialog（全屏浮层）
      ├─ 顶部：标题「分享预览」+ 关闭
      ├─ 中部：SharePreviewImage(file)（9:16 fit、圆角描边）
      ├─ 两行紧凑开关：显示备注 / 显示自定义场景名（默认关；ToggleRow 压缩高度或自绘小行）
      │    切换 → onSpecChange(newSpec) → JournalApp 重新 renderShareCard(record, newSpec)
      │            → 更新 sharePreview.file（同一 State 对象 copy）
      ├─ 底部：保存图片（Secondary） | 去分享（Primary + pencil）
      └─ 去分享：graph.shareFile(sharePreview.file) → 系统面板（用最新 spec 生成的文件）
```

### 2.2 状态与签名

- `JournalApp`：`private data class SharePreviewState(val record: PoopRecord, val spec: ShareCardSpec, val file: File)`；`var sharePreview by remember { mutableStateOf<SharePreviewState?>(null) }`；删除 `shareTarget` 状态与 `ShareCardDialog(...)` 调用。
- `ShareCardPreviewDialog(file: File, spec: ShareCardSpec, onSpecChange: (ShareCardSpec) -> Unit, onShare: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier)`。
  - `remember(file.path)` 的保存提示状态保持：换文件（切换开关重渲染）时重置提示（`file.path` 变 → `remember` 重置）。
  - 开关使用 `ToggleRow(label = Copy.SHARE_CARD_NOTE / Copy.SHARE_CARD_SCENE_CUSTOM, checked = spec.isVisible(...), onChange = { onSpecChange(spec.with(field, it)) })`；为省高度放在预览下方、按钮上方（两行约 96dp，图片 `weight(1f)` 自动缩小）。
- 删除 `ProfileScreen.kt` 中 `ShareCardDialog`（无调用者）；`Copy.SHARE_CARD_TITLE/HINT/GENERATE` 常量与 strings 条目保留（无 UI 引用，避免删改扩散），`CopyComplianceTest` 不固定它们。
- 预览页 `onShare` 传当前 `file`（随 state 更新）。

## 3. 11 张按语义设计的 IP 小图标

### 3.1 清单（`PupuArtMap.ICON_KEYS`，11 张）

| 键 | 画面（统一风格：棕色三层卷卷 + 大眼 + 珊瑚腮红 + 墨线） | 落点 |
|---|---|---|
| `pupu_icon_today` | 噗噗抱着一本橙色小日历（印小格子/红点） | 时间线日期分组「今天/昨天」；日历页月份行 |
| `pupu_icon_overview` | 噗噗举着放大镜 | 统计「概览」 |
| `pupu_icon_shape` | 噗噗捧着一块小饼图/彩色扇形 | 统计「形状分布」 |
| `pupu_icon_scene` | 噗噗坐在小坐垫/小马桶圈旁比划 | 统计「场景 × 顺畅度」 |
| `pupu_icon_feeling` | 噗噗抱着珊瑚粉爱心/眯眼笑 | 统计「便后感受」 |
| `pupu_icon_records` | 噗噗抱着亮橙色小本子+铅笔 | 我的「记录与回顾」 |
| `pupu_icon_privacy` | 噗噗举着奶油橙小盾牌 | 我的「隐私与数据」 |
| `pupu_icon_prefs` | 噗噗拿着一枚小齿轮/小星星魔杖 | 我的「偏好」 |
| `pupu_icon_shortcut` | 噗噗举着一个小手机/桌面小方块 | 我的「桌面快捷方式」 |
| `pupu_icon_about` | 噗噗抱着爱心/圆 i 信息牌 | 我的「关于」 |
| `pupu_icon_example` | 噗噗捧着小礼盒/星星 | 时间线示例卡右上角 |

- 生产：`image_gen(transparent=true)` 11 张 → `tools/ip_art/raw_icon/icon_<name>.png`；`tools/ip_art/build_icon_assets.py` 复用 `build_ui_assets.py` 的读图/最大连通域/归一化（宽 0.86、居中）导出 `drawable-nodpi/pupu_icon_<name>.webp`。
- 代码：`PupuArtMap` 增 `ICON_KEYS`、`enum class PupuUiIcon(val key: String)`（TODAY/OVERVIEW/SHAPE/SCENE/FEELING/RECORDS/PRIVACY/PREFS/SHORTCUT/ABOUT/EXAMPLE）与 `iconKey()`；`allResourceKeys()` = 80 + 10 + 11 = 101；`PupuSprites.RES_DRAWABLES` +11 条。
- `ui/art/PupuUi.kt` 增 `@Composable fun Icon(icon: PupuUiIcon, size: Dp = 22.dp, modifier: Modifier = Modifier)`（`contentDescription = null`，不反色）。
- 落点替换：所有 `SectionHeader(mascot = { PupuUi.Badge() })` 按上表改为 `PupuUi.Icon(...)`；统计「概览」也加 `Icon(OVERVIEW)`；日历月份行 `Badge(20.dp)` → `Icon(TODAY, 22.dp)`；示例卡 `mascot = { PupuUi.Icon(PupuUiIcon.EXAMPLE, 22.dp) }`。`PupuUi.Badge()` 保留不再被标题/日历/示例卡使用。
- 白名单/自检：`smoke_static.py` `PUPU_EXPECTED` 101（新增 11 个 icon 名）、`PupuArtMap` 常量比对加 `ICON_KEYS`（1 行改 3 行）、`build_assets.py selfcheck` 同时忽略 `pupu_icon_*`、`build_ui_assets.py --selfcheck` 期望 101、`build_icon_assets.py --selfcheck` 输出 `TOTAL=101/101 OK`。`PupuArtMapTest` 改 101 + 新增 11 图标映射唯一性断言。

## 4. 同意页垂直居中

- `ConsentScreen` 的根 `Column`：`Modifier.fillMaxSize().background(colors.bg).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = PoopSpace.md, vertical = PoopSpace.md)`，加 `verticalArrangement = Arrangement.Center`。
- 说明：`fillMaxSize` 给 Column 最小高度 = 视口；内容 < 视口时 `Arrangement.Center` 均匀分配上下留白；内容 > 视口时滚动正常。
- 行为、文案、勾选逻辑、拒绝逻辑一律不动；深色同 token。

## 5. 兼容与边界

- 不改 `domain/` 除 `Copy.kt`；不改 `ShareCardRenderer`；不改 `AndroidManifest`；不新增依赖/埋点。
- `smoke_static.py`：更新 90→101 断言；新增断言（`OptionalPanel` 使用 `Copy.OPTIONAL_CONFIRM` 且不再使用 `Copy.CLOSE`；`JournalApp` 不再调用 `ShareCardDialog` 且 onShare 直接 renderShareCard；`ShareCardPreviewDialog` 含 `ToggleRow` 与 `SHARE_CARD_NOTE/HANDLED`；SectionHeader 使用 `PupuUi.Icon` 而非 `PupuUi.Badge`；ConsentScreen 含 `verticalArrangement = Arrangement.Center`）。原 `Copy.SHARE_CARD_GENERATE` 断言改为存在性检查。
- 风险：11 张生成图风格一致性 & 22dp 可辨性 → QA 拼图 + 真机截图检查，不合格单张重生成（≤3 轮）；预览页加两行开关后图片区变小 → `weight(1f)` 自适应，真机目检。
- 不改的文件：`PoopCanvas.kt`、`PupuSprites` 装配逻辑、`RecorderArt`、`domain/` 其它文件、`data/ShareCardRenderer.kt`。

---

## 6. 批次

- 批 1：11 张图标资源 + 管线 + 清单/白名单/单测（`tools/ip_art/build_icon_assets.py`）。
- 批 2：4 项代码改动 + 测试 + 烟测（`ui/art/PupuUi.kt`、`SharePreviewDialog.kt`、`JournalApp.kt`、各页面、`Copy.kt`）。
- 批 3：真机截图（含两变更合并验收）、文档与 `state.md`、`wbspec validate`。