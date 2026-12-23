# share-card-and-shortcuts Specification

## Purpose

TBD - created by archiving change build-poop-journal-android. Update Purpose after archive.

## Requirements

### Requirement: 桌面快捷方式

应用 MUST 通过 `ShortcutManager` 声明静态快捷方式，使长按桌面图标出现「记一笔」；并 MUST 提供可固定到桌面的独立快捷方式（`requestPinShortcut`），点击后直达记录器而不经过首页。从任意快捷方式进入并保存成功后，返回栈顶层 MUST 为时间线（MUST NOT 停留在记录器）。

#### Scenario: 从快捷方式直达记录器并在保存后回到时间线

- **WHEN** 用户长按应用图标点「记一笔」（或点击已固定的独立快捷方式）并完成一次保存
- **THEN** 进入即为记录器（不出现首页），保存成功后返回栈顶层为时间线，返回键不再回到记录器

### Requirement: 本地分享竖图

分享竖图 MUST 在设备本地生成：尺寸 1080×1920 PNG，默认展示日期、形状图形、颜色、顺畅度、便后感受、场景；默认隐藏备注、自定义场景名与分钟级时刻（时刻 MUST 显示为「上午 / 下午」）。用户在时间线记录卡点「分享」后 MUST 直接生成并进入应用内「分享预览」全屏浮层，MUST NOT 先弹出字段勾选弹窗（原「分享竖图」弹窗移除）；若生成失败 MUST NOT 进入预览。预览页内 MUST 提供「显示备注」「显示自定义场景名」两个开关（默认均关），切换后 MUST 按新选项即时重新生成预览图并更新后续「去分享」使用的同一份 PNG。备注勾选后 MUST 缩略为最多 3 行。生成成功 MUST 记 `share_card_exported`（事件白名单仍 8 个，不新增事件）。预览页 MUST 提供「保存图片」「去分享」与关闭；「去分享」MUST 仅经系统分享面板（`FileProvider` + `ACTION_SEND`，`image/png`）交付，MUST NOT 自动发布。生成结果 MUST NOT 含外链、二维码、活动信息或流量券信息。

#### Scenario: 点分享直接进入预览（无中间弹窗）

- **WHEN** 在时间线记录卡点「分享」
- **THEN** 不出现「分享竖图」字段勾选弹窗，直接打开全屏「分享预览」浮层并显示竖图预览；`cache/share-card/` 新增 PNG 文件且 `share_card_exported` 事件记录一次

#### Scenario: 预览页内切换显示备注与自定义场景名即时重渲染

- **WHEN** 一条记录含备注与自定义场景名，在预览页打开「显示备注」开关，再打开「显示自定义场景名」
- **THEN** 每次切换后预览图立即重渲染更新（备注最多 3 行缩略、自定义场景名显示）；默认状态下两者均不显示、时刻为「上午 / 下午」；点「去分享」时分享的是切换后的最新 PNG

#### Scenario: 去分享与保存图片沿用最新预览

- **WHEN** 在预览页切换开关后点「保存图片」或「去分享」
- **THEN** 保存到相册/系统分享的 PNG 内容与当前预览一致；预览页保持打开，关闭后回到时间线；Android 10+ 直存相册提示「已保存到相册」，Android 8/9 走系统另存为且不申请存储权限

### Requirement: 分享预览页与保存图片

「分享预览」页 MUST 为应用内全屏弹层：顶部标题「分享预览」+ 关闭按钮，中部竖图预览，底部「保存图片」（次按钮）与「去分享」（主按钮，带 IP 小铅笔前导）。点「去分享」MUST 用同一份已生成的 PNG 拉起系统分享面板，预览页 MUST 保持打开（返回后仍可保存或关闭），MUST NOT 重复渲染。点「保存图片」时：Android 10+（API ≥ 29）MUST 经 `MediaStore` 直接写入系统相册 `Pictures/便便日记/便便日记-yyyyMMdd-HHmm.png`，成功后在预览页提示「已保存到相册」；Android 8/9（API 26–28）MUST 走系统「另存为」（`CREATE_DOCUMENT`，`image/png`，默认文件名同规则），成功提示「已保存到你选的位置」；保存失败 MUST 提示「保存失败，请重试」且可再次点击重试。保存流程 MUST NOT 新增任何 Android 权限（Manifest 仍仅 `INTERNET` 与 `VIBRATE`），MUST NOT 新增依赖。关闭预览页 MUST 回到时间线且不改变记录数据。预览图解码失败（文件缺失/损坏）时 MUST 显示占位区域而不崩溃。

#### Scenario: 预览页点去分享拉起系统面板且不重复生成

- **WHEN** 在分享预览页点「去分享」
- **THEN** 系统分享面板弹出且分享内容为当前预览对应的 PNG（`image/png`，`FileProvider` URI 可读）；`cache/share-card/` 下未新增第二个 PNG；返回应用后仍停留在分享预览页

#### Scenario: Android 10+ 保存到系统相册

- **WHEN** 在 Android 10 及以上设备预览页点「保存图片」
- **THEN** 系统相册 `Pictures/便便日记/` 下新增 `便便日记-yyyyMMdd-HHmm.png`，内容与预览竖图一致；预览页出现提示「已保存到相册」；未弹出任何权限申请框；Manifest 权限仍恰为 `INTERNET` + `VIBRATE`

#### Scenario: Android 8/9 走系统另存为且不申请存储权限

- **WHEN** 在 Android 8 或 9（API 26–28）设备预览页点「保存图片」
- **THEN** 弹出系统文件保存界面（默认文件名 `便便日记-yyyyMMdd-HHmm.png`，类型 `image/png`）；用户确认保存后预览页提示「已保存到你选的位置」；取消另存为不报错不提示失败；全程不申请 `WRITE_EXTERNAL_STORAGE` 权限

#### Scenario: 保存失败可重试且关闭预览回到时间线

- **WHEN** 保存图片过程中写入失败（如存储不可写），随后点关闭按钮
- **THEN** 预览页提示「保存失败，请重试」且「保存图片」按钮仍可再次点击；点关闭后回到时间线，记录数量与内容不变

#### Scenario: 预览页可保存后再去分享

- **WHEN** 在分享预览页先点「保存图片」成功，再点「去分享」
- **THEN** 「去分享」仍拉起系统分享面板并分享同一张 PNG；预览页保持打开，未重复渲染
