# data-export Specification

## Purpose

TBD - created by archiving change build-poop-journal-android. Update Purpose after archive.

## Requirements

### Requirement: 导出 JSON 与 CSV

应用 MUST 提供两种导出：JSON（含 `schema_version` 与全部字段，可用于完整恢复）与 CSV（表格可读）。两种格式 MUST 仅导出 `status=SAVED` 记录，MUST NOT 包含回收站记录、草稿与设置。导出 MUST 经系统文件选择器（SAF，`ACTION_CREATE_DOCUMENT`）写入用户所选位置，MUST NOT 申请任何存储权限；导出文件 MUST 为 UTF-8（CSV 带 BOM）；CSV MUST 使用固定表头：`发生时间,形状,颜色,异常特征,顺畅度,时长,便后感受,姿势,脚凳,场景,自定义场景,备注`；字段名与取值 MUST 与 `design.md` 字段表（代码名与枚举代码）一致。导出缓存临时文件 MUST 在 24 小时内清理；用户取消或写入失败时 MUST 提示「导出未完成」且 MUST NOT 留下残留临时文件。

#### Scenario: JSON 导出排除回收站记录并含 schema_version

- **WHEN** 本地有 10 条 `SAVED` 记录与 2 条 `TRASHED` 记录，用户导出 JSON
- **THEN** 文件为 UTF-8 编码、含顶层 `schema_version` 字段且记录数为 10，不含 2 条回收站记录，字段名与取值与字段表一致

#### Scenario: CSV 含 BOM 与固定 12 列表头

- **WHEN** 用户导出 CSV
- **THEN** 文件首字节为 UTF-8 BOM（`EF BB BF`），首行表头逐字等于 `发生时间,形状,颜色,异常特征,顺畅度,时长,便后感受,姿势,脚凳,场景,自定义场景,备注`，且每个数据行列数为 12（备注含逗号 / 引号 / 换行时按 RFC 4180 转义）
