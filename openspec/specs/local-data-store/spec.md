# local-data-store Specification

## Purpose

TBD - created by archiving change build-poop-journal-android. Update Purpose after archive.

## Requirements

### Requirement: 记录字段与取值约束

一条记录（表 `poop_record`）MUST 含以下字段并遵守约束：`id`（本地 UUID，主键与幂等键）、`occurred_at`（epoch 毫秒，分钟精度，MUST NOT 晚于当前时间）、`shape`（整数 1~7：1 硬球粒 / 2 结块 / 3 裂纹 / 4 光滑 / 5 软团 / 6 糊状 / 7 水样）、`color`（枚举 `BROWN` / `DARK_BROWN` / `YELLOW` / `GREEN` / `BLACK_TARRY` / `RED` / `PALE` / `OTHER`）、`abnormal_markers`（集合，元素属于 `MUCUS` / `BLOOD` / `UNDIGESTED` / `OILY` / `NONE`，`NONE` 与其他元素互斥、空集合表示未记录）、`ease`（整数 1 轻松 / 2 顺畅 / 3 费力 / 4 很费力）、`duration`（`LT3` / `3TO10` / `GT10`）、`feeling`（`RELIEVED` / `SATISFIED` / `NEUTRAL` / `INCOMPLETE` / `UNWELL`）、`posture`（`SQUAT` / `SIT`）、`stool`（0 不用 / 1 用，仅 `posture=SIT` 有效，其他姿势 MUST 归一化为空）、`scene`（`HOME` / `COMPANY` / `PUBLIC` / `FRIEND` / `OUTDOOR` / `OTHER`）、`scene_custom`（≤10 字，仅 `scene=OTHER` 时可非空）、`note`（≤200 字，超出 MUST 截断至 200 字）、`status`（`SAVED` / `TRASHED`）、`deleted_at`（`status=TRASHED` 时非空）、`created_at`、`updated_at`、`version`（起始 1，每次编辑 +1）、`schema_version`（当前 1）。写入前 MUST 完成校验与归一化；校验失败 MUST 拒绝写入且不产生半条记录。

#### Scenario: 蹲便时脚凳归一化为空

- **WHEN** 用户在坐便下打开「用脚凳」（`stool=1`）后改选蹲便（`posture=SQUAT`），再保存该记录
- **THEN** 落库记录为 `posture=SQUAT`、`stool` 为空，其余字段不受影响且记录正常保存

### Requirement: 记录状态机与回收站保留期

记录 MUST 仅在 `DRAFT`（草稿，未成为记录）、`SAVED`、`TRASHED`、`PURGED` 间按规则流转：保存成功即 `SAVED`；删除为软删除，转入 `TRASHED` 并写入 `deleted_at`；恢复 MUST 保留原 `id` 与 `occurred_at`；`TRASHED` 满 7×24 小时或用户手动彻底删除后 MUST 变为 `PURGED` 且不可恢复。仅 `SAVED` 记录参加统计、导出与默认继承；`TRASHED` 与 `PURGED` MUST NOT 参加。删除与恢复 MUST NOT 修改 `occurred_at`；编辑成功 MUST 更新 `updated_at` 并将 `version` +1。

#### Scenario: 删除转入回收站后不再参与统计、导出与继承

- **WHEN** 用户删除一条 `SAVED` 记录
- **THEN** 该记录 `status=TRASHED` 并写入 `deleted_at`，`id` 与 `occurred_at` 不变，且其不再计入统计分母、不出现在导出文件、不作为默认继承来源

#### Scenario: 回收站恢复保留原 id 与发生时间

- **WHEN** 用户在回收站内对未到期记录点击恢复
- **THEN** 记录 `status=SAVED`、`deleted_at` 清空，`id` 与 `occurred_at` 与原值一致，并重新出现在时间线原日期分组中、重新计入统计与导出

#### Scenario: 回收站到期自动彻底删除

- **WHEN** 某记录的 `deleted_at` 距当前已满 7×24 小时且应用启动
- **THEN** 该记录变为 `PURGED`，回收站不再列出且无法恢复，应用不向用户弹提示

### Requirement: 草稿单条覆盖

记录页存在任意未保存选择而失焦、退出或进程被杀时，MUST 落盘草稿；草稿至多 1 条，新草稿 MUST 覆盖旧草稿；保存成功或用户选择丢弃 MUST 清除草稿。草稿不构成记录，MUST NOT 出现在时间线、统计与导出中。

#### Scenario: 草稿被新选择覆盖且保存后被清除

- **WHEN** 已存在一条含形状与颜色的草稿，用户再次进入记录器选中顺畅度并退出，随后重新进入并保存成功
- **THEN** 退出后草稿更新为包含形状、颜色、顺畅度的一条且草稿数量仍为 1；保存成功后草稿被清除，再次进入记录器不出现草稿恢复弹窗

### Requirement: 本地加密与备份禁用

本地数据库 MUST 加密存储（主方案与退化等价方案见 `design.md` 的「加密与密钥」）；`AndroidManifest.xml` MUST 设置 `android:allowBackup="false"`，且 MUST NOT 声明存储、相机、定位、通知权限，权限清单仅 `INTERNET` 与 `VIBRATE`。清空数据时 MUST 执行 `secure_delete`；导出临时文件 MUST 置于应用私有缓存并在 24 小时内清理；日志 MUST NOT 打印任何记录字段值。

#### Scenario: 冒烟脚本断言权限清单与备份开关

- **WHEN** 执行 `bash scripts/smoke.sh` 的静态断言段
- **THEN** 断言 `AndroidManifest.xml` 含 `android:allowBackup="false"`、声明权限仅 `android.permission.INTERNET` 与 `android.permission.VIBRATE`，且全文不出现 `READ_EXTERNAL_STORAGE`、`WRITE_EXTERNAL_STORAGE`、`CAMERA`、`ACCESS_FINE_LOCATION`、`POST_NOTIFICATIONS`、`RECORD_AUDIO`

### Requirement: 清空全部数据

「我的 → 数据 → 清空全部记录」MUST 经二次确认弹窗执行，弹窗 MUST 含「回收站也会清空，无法恢复」说明与默认未勾选的确认框；未勾选时确认按钮 MUST 禁用。确认后 MUST 一次性清除本地记录、回收站、草稿、统计缓存与导出临时文件（内部顺序：`PRAGMA secure_delete=ON` → 事务内清空数据 → `VACUUM`），且操作不可撤销。清空 MUST NOT 删除数据库文件与数据库密钥、MUST NOT 清除隐私同意与偏好设置（清空不同于撤回同意），因此清空后重启 MUST 仍可正常打开数据库并呈现空态。清空中断后下一次启动 MUST 续做，MUST NOT 留下部分可读数据。

#### Scenario: 确认清空后重启仍为空

- **WHEN** 用户勾选确认框并确认清空全部数据
- **THEN** 时间线为空态、回收站为空、草稿不存在；应用重启后仍为空，且可导出记录数为 0
