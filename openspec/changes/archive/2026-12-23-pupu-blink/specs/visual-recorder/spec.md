## ADDED Requirements

### Requirement: 记录器噗噗眨眼动效

可视化记录页中心主体「噗噗」在默认动效档（`MotionTier.FULL`）且表情的眼睛可闭（非 `LAUGH`、非 `EYES_SHUT`）时，MUST 周期性眨眼：单次闭合约 160ms、周期约 3.6s，每第 3 个周期追加一次短连眨（double blink）；眨眼动效 MUST 只作用于双眼区域，在闭眼帧用主体贴图同色皮肤补丁覆盖原眼位并绘制 `faceInk` 色圆头描边闭眼弧线（未选颜色 `tint == null` 的 0.45 淡态 MUST 按 `bg` 以 `1 - bodyAlpha` 叠加还原淡态外观），MUST NOT 改变嘴型、腮红、表情贴图其余部分、服饰、道具、布局或任何记录字段。表情为 `LAUGH` 或 `EYES_SHUT` 时 MUST NOT 叠加眨眼遮罩；占位态（未选形状）MUST NOT 眨眼；`RecorderArt.isStaticArt(tier)` 为真（`REDUCED` / `DEGRADED`）时 MUST 保持静态睁眼稳定态；分享竖图（`drawSharePoop`，`still = true`）与时间线/记录卡缩略图 MUST NOT 受眨眼影响。眨眼 MUST NOT 新增 drawable 资源、埋点事件、文案或无障碍语义。

#### Scenario: 默认档记录页按节拍眨眼且不改其他内容

- **WHEN** 进入可视化记录页并选中形状，`tier = MotionTier.FULL`，当前表情为 `SMILE` / `GRIN` / `CALM` / `SOFT_SMILE` / `TENSE` / `UNEASY` / `FROWN` 之一
- **THEN** 进入页面后约每 3.6s 双眼闭合约 160ms 再睁开，每第 3 个周期连眨一次；闭眼帧仅双眼变为弧线，嘴型、腮红、服饰、道具、所属字段与页面布局不变

#### Scenario: 原本闭眼的表情与占位态不叠加眨眼

- **WHEN** 当前表情为 `LAUGH`（笑到闭眼）或 `EYES_SHUT`（很费力紧闭眼），或未选形状处于占位态
- **THEN** 不出现皮肤补丁与闭眼弧线；`LAUGH` / `EYES_SHUT` 保持原贴图表情不变

#### Scenario: 动效降级与静态渲染不眨眼

- **WHEN** `tier` 为 `REDUCED` 或 `DEGRADED`，或进行分享竖图离屏绘制 / 记录卡缩略图绘制，或从后台恢复
- **THEN** 不眨眼且处于睁眼稳定相位（不卡在半闭帧）；分享图与缩略图输出与改动前一致
