# D75 全量回归轮次对账（架构整理与配置分层）

- 批次：`D75_BATCH_ID=D75-F4-final`（交付证据件批次回显）
- 仓库／模块：`M7_Java_ds` ／ `D75/D75_PLE_AOACL`
- 生成方式：本表数字逐条取自 `logs/D75/*.log` 的 mvn 汇总行与同名报告件，非手工填写
- 判定口径：`PASS`＝已执行且通过；`FAIL`＝已执行并失败（附实际计数）；`NOT RUN`＝未执行，不得视为通过

## 一、全量回归轮次

| 轮次 | 代码状态 | Tests run | F | E | S | 结果 | 耗时 | 日志 |
|---|---|---|---|---|---|---|---|---|
| round1 | 迁移缺口修复前 | 1192 | 2 | 1 | 151 | **FAIL**（3 枚均为骨架迁移缺口） | — | `F3-full-round1.log` |
| freeze＋hygiene 复跑 | 清单重建＋代际期望纠偏后 | 22 | 0 | 0 | 1 | **PASS** | — | `F3-freeze-fix.log` |
| round2 | AB 12 臂 | 1192 | 0 | 0 | 151 | **PASS** | 39.676s | `F3-full-round2.log` |
| round3 | AB 12 臂（同状态） | 1192 | 0 | 0 | 151 | **PASS** | 38.711s | `F3-full-round3.log` |
| round4 | AB 13 臂（补反证臂） | 1193 | 0 | 0 | 151 | **PASS** | 42.486s | `F3-full-round4.log` |
| round5 | AB 13 臂（同状态） | 1193 | 0 | 0 | 151 | **PASS** | 42.383s | `F3-full-round5.log` |
| **F4-final-round1** | 终态（含脱敏比对改造） | **1193** | **0** | **0** | **151** | **PASS** | 43.887s | `F4-final-round1.log` |
| **F4-final-round2** | 终态（同状态复跑） | **1193** | **0** | **0** | **151** | **PASS** | 42.502s | `F4-final-round2.log` |

**收口判据**：终态代码在不再改动的前提下连跑两轮，类数／用例数／F／E／S 逐轴一致（107／1193／0／0／151），且两轮 `BUILD SUCCESS`。

## 二、守卫族单独轮次（定位用）

| 批次 | 范围 | 结果 | 日志 |
|---|---|---|---|
| `D75-F1-ab-*` run1..4 | AB 族单独 | run1 12 例中 7 红（扫描器自身缺陷）→ run4 **12 例／F0／E0** | `F1-ab-run1..4.log` |
| `D75-F1-cl-*` run1..3 | CL 族单独 | run1 2 红（CRLF 与 `matchIfMissing` 误读）→ run3 **11 例／F0／E0** | `F1-cl-run1..3.log` |
| `D75-F1-abcd-*` run1..4 | 三族合批（31 臂） | run4 **31 例／F0／E0** | `F1-abcd-run1..4.log` |
| `D75-F1-ab-selftest` | AB 族 13 臂 | **13 例／F0／E0** | `F1-ab-run5-selftest.log` |
| `D75-F4-final` | 三族合批（32 臂） | **32 例／F0／E0，BUILD SUCCESS** | `F4-final-evidence.log` |
| `D75-F4-final` | CL 族（脱敏比对改造后） | **11 例／F0／E0** | `F4-cl-secretfix.log` |

## 三、未执行与跳过面（必须与「通过」区分）

| 面 | 状态 | 说明 |
|---|---|---|
| boot 真实链路（`D75_BOOT_RUN` 门控） | **NOT RUN** | S=151 的主体；需本机 MySQL 与 `MYSQL_PASSWORD`。`ObBootTest` 中被改文案所在臂即属此面，其证据刷新未发生 |
| `mvn dependency:tree` ／ `dependency:analyze` | **NOT RUN** | 离线可用性未验证；依赖分析以 POM 静态解析＋57 枚命名空间归因达成 |
| 跨仓迁移保真度（对 `M6-Java-ds/D74` 逐件比对） | **NOT RUN** | 未获跨仓读取授权；`freeze-manifest.json` 为本仓现算基线 |
| e2e／drill／mcp 子进程臂 | **NOT RUN** | 由 `d75.e2e.run`／`d75.e2e.drill`／`d75.mcp.subprocess.run` 默认 false 门控 |
| 编译 | **PASS** | `test-compile` BUILD SUCCESS（`F1-ab-compile2.log`） |

## 四、批次一致性说明

`target/surefire-reports` 每次运行会被覆盖，故 XML 派生报告件只对应当前最后一次运行：

- `test-report-D75-F4-final-round2.md`＝终态第二轮的 XML 现读结果；
- 终态第一轮的同状态证明取自其 mvn 汇总行（本表 §一），两套口径数字一致；
- 历史报告件 `test-report-D75-F3-full-round2/3/5.md` 保留，不做覆盖，便于追溯每次代码状态变化。
