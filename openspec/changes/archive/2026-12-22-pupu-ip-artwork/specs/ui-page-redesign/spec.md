## MODIFIED Requirements

### Requirement: 视觉改造不改功能（回归护栏）

本次重设计 MUST NOT 改变任何功能行为：字段集合与取值范围、校验与拦截、草稿恢复、5 分钟防重与幂等、软删除与 5 秒撤销、回收站 7 天留存、统计口径、导出格式与分享竖图版式、快捷方式语义、匿名统计白名单、加密与启动门控顺序 MUST 与重设计前完全一致。既有 27 个测试类 MUST 全部保持通过；`scripts/smoke_static.py` 既有断言 MUST 保持通过（其中「res 无位图/字体」「`ui/` 无位图调用」两条已由 `pupu-ip-artwork` 变更为「位图仅限 `res/drawable-nodpi/pupu_*.webp` 80 张（平铺）、位图 API 仅限 `ui/art/`、字体仍全仓禁止」）并补充新增断言。

#### Scenario: 全量自动验收通过

- **WHEN** 执行 `bash scripts/smoke.sh`
- **THEN** `:app:assembleDebug` 成功、`testDebugUnitTest` 全绿（既有 27 个测试类 + 重设计新增 5 个测试类 + 本次 `PupuArtMapTest`）、静态断言全部通过（含「pupu 目录 80 张 .webp 与清单一致」「`ui/art/` 之外无位图 API」「字体仍为 0」「无新依赖」「`ui/` 无硬编码色值」断言）