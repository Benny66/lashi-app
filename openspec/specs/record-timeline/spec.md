# record-timeline Specification

## Purpose

TBD - created by archiving change build-poop-journal-android. Update Purpose after archive.

## Requirements

### Requirement: 时间线分组与卡片

首页时间线 MUST 仅展示 `status=SAVED` 的记录，按自然日分组为「今天」「昨天」「具体日期」，组内按 `occurred_at` 倒序。每张卡片 MUST 展示发生时间、形状图形、颜色、顺畅度、便后感受与场景；未填便后感受时卡片 MUST 展示「补感受」入口，未填备注时 MAY 展示「补备注」入口；保存成功返回时新卡片 MUST 高亮 1.2 秒。卡片 MUST 支持点击进入编辑态，长按或左滑 MUST 触发删除，且 MUST 提供「分享」入口（生成分享竖图，见 share-card-and-shortcuts）。

#### Scenario: 记录按日期分组且组内倒序

- **WHEN** 存在 3 条 `SAVED` 记录，分属今天（10:20、08:05）与昨天（21:30）
- **THEN** 时间线依次展示「今天」组（10:20 在前、08:05 在后）与「昨天」组（21:30），且回收站中的记录不出现

### Requirement: 空态引导与示例记录

无任何 `SAVED` 记录时 MUST 展示空态引导卡与文案「拉完记一笔，只要 3 下」，并展示至少 1 条示例记录；示例记录 MUST 可一键删除，且 MUST NOT 计入任何统计、导出与默认继承。

#### Scenario: 空态展示引导与可删示例

- **WHEN** 本地无 `SAVED` 记录，用户打开首页
- **THEN** 展示空态引导文案与至少 1 条示例记录，概览卡与统计页显示「还没有足够的数据」；删除示例后仍为空态且统计口径不变

### Requirement: 日历回看

日历页 MUST 以月历形式标记「当天至少有 1 条 `SAVED` 记录」的日期；点选日期 MUST 筛选时间线只显示该日记录；补记或删除记录后标记 MUST 实时更新。

#### Scenario: 点选日期筛选时间线

- **WHEN** 12 月 20 日有 1 条 `SAVED` 记录，用户打开日历并点选 20 日
- **THEN** 20 日带标记，时间线只显示 12 月 20 日的记录；把记录补记到 12 月 21 日后，21 日标记立即出现

### Requirement: 编辑复用记录器

任意 `SAVED` 记录 MUST 可编辑全部字段（含发生时间）；编辑 MUST 复用记录器界面并预填原值，且逐字段执行与新建相同的校验；保存成功 MUST 更新 `updated_at` 并将 `version` +1，且 MUST 按新值重新参与统计。

#### Scenario: 编辑顺畅度后版本递增且统计按新值计算

- **WHEN** 用户把一条记录的顺畅度由「顺畅」改为「费力」并保存
- **THEN** 该记录 `updated_at` 变化、`version` +1、`id` 与 `occurred_at` 不变，场景 × 顺畅度统计按新值计算

### Requirement: 删除、5 秒撤销与回收站操作

删除 MUST 为软删除（进入回收站，见 local-data-store），删除后 MUST 展示 5 秒可撤销提示，5 秒内点「撤销」MUST 立即恢复该记录且保留原 `id`；提示消失后记录留在回收站，回收站内 MUST 可恢复或彻底删除，彻底删除 MUST 经二次确认。

#### Scenario: 删除后 5 秒内撤销恢复原记录

- **WHEN** 用户删除今日一条记录并在 5 秒内点击「撤销」
- **THEN** 该记录以原 `id` 恢复为 `SAVED` 并回到时间线原分组位置；若未在 5 秒内撤销，则记录仅在回收站可见且带恢复与彻底删除操作
