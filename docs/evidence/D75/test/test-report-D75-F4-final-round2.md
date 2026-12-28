# D75 测试报告（D75-F4-final-round2）

- 仓库：`M7_Java_ds`　模块：`D75/D75_PLE_AOACL`　批次：`D75-F4-final-round2`
- 生成：`docs/temp_docs/D75/D75TestReport.ps1`（现读 surefire XML，无历史数字复用）
- 生成时刻：2026-12-28 14:11:18
- 判定：**PASS**（F=0　E=0　S=151）

## 一、统计口径（多套数字，不可互替）

| 口径 | 数值 | 说明 |
|---|---|---|
| 测试类枚数（执行） | 107 | `target/surefire-reports/TEST-*.xml` 文件数 |
| 执行用例数 | 1193 | `<testcase>` 元素计数（权威执行面） |
| testsuite 声明 @tests 合计 | 1193 | 与元素计数差 0（差值非 0 须说明） |
| 字面 `@Test` 注解数 | 1069 | 源码静态计数（含被门控跳过者） |
| 字面 `@ParameterizedTest` 数 | 12 | 1 个注解可展开为多个执行用例 |
| 字面 `@Nested` 内部类数 | 0 | 嵌套类内方法亦计入注解字面数 |
| 字面注解合计 | 1081 | 与执行数差 112（参数化展开所致） |
| 测试源文件枚数 | 117 | `src/test/java` 下 .java 枚数 |
| 含测试注解的源文件数 | 107 | 与上一行差 10 件为支撑类（夹具／台账），不计用例 |
| 失败 / 错误 / 跳过 | 0 / 0 / 151 | FAIL 须附原文；跳过属 NOT RUN，不得记为通过 |
| 总耗时 | 31.6s | 各 suite time 之和 |

## 二、按顶层包分布（口径：FQCN 第 4 段）

| 顶层包 | 测试类 | 用例 | F | E | S |
|---|---|---|---|---|---|
| workflow | 93 | 959 | 0 | 0 | 119 |
| mcp | 10 | 177 | 0 | 0 | 32 |
| architecture | 3 | 32 | 0 | 0 | 0 |
| tool | 1 | 25 | 0 | 0 | 0 |

## 三、门控与跳过登记

- `com.zl.d75.mcp.McpGenerationHygieneTest`　S=1　原因：
  - （XML 未记录原因文本，属 JUnit 假设／门控的静默跳过，须回源码定性）
- `com.zl.d75.mcp.McpTransportCallFlowTest`　S=24　原因：
  - Environment variable [D75_BOOT_RUN] does not exist
- `com.zl.d75.mcp.McpV5WriteFaceBootTest`　S=7　原因：
  - Environment variable [D75_BOOT_RUN] does not exist
- `com.zl.d75.workflow.acceptance.AcceptanceBootTest`　S=1　原因：
  - System property [D75_ACCEPTANCE_BOOT] with value [false] does not match regular expression [true]
- `com.zl.d75.workflow.acceptance.DemoSixStageWalkthroughTest`　S=1　原因：
  - System property [D75_ACCEPTANCE_BOOT] with value [false] does not match regular expression [true]
- `com.zl.d75.workflow.approval.ApprovalFlowBootTest`　S=6　原因：
  - Environment variable [D75_BOOT_RUN] does not exist
- `com.zl.d75.workflow.approval.ApprovalResumeHardeningBootTest`　S=7　原因：
  - Environment variable [D75_BOOT_RUN] does not exist
- `com.zl.d75.workflow.approval.ApprovalResumeReliabilityBootTest`　S=8　原因：
  - Environment variable [D75_BOOT_RUN] does not exist
- `com.zl.d75.workflow.eval.EvalReplayBootTest`　S=9　原因：
  - Environment variable [D75_BOOT_RUN] does not exist
- `com.zl.d75.workflow.execution.ExecutionRecoveryBootTest`　S=11　原因：
  - Environment variable [D75_BOOT_RUN] does not exist
- `com.zl.d75.workflow.failure.RecoveryBootTest`　S=6　原因：
  - Environment variable [D75_BOOT_RUN] does not exist
- `com.zl.d75.workflow.mainline.WorkflowMainlineBootTest`　S=10　原因：
  - Environment variable [D75_BOOT_RUN] does not exist
- `com.zl.d75.workflow.observ.ObBootTest`　S=8　原因：
  - Environment variable [D75_BOOT_RUN] does not exist
- `com.zl.d75.workflow.observ.ObservRuntimeBootTest`　S=13　原因：
  - Environment variable [D75_BOOT_RUN] does not exist
- `com.zl.d75.workflow.regress.RegressBootTest`　S=8　原因：
  - Environment variable [D75_BOOT_RUN] does not exist
- `com.zl.d75.workflow.route.entry.RouteEntryBootTest`　S=8　原因：
  - Environment variable [D75_BOOT_RUN] does not exist
- `com.zl.d75.workflow.route.RouteDecisionBootTest`　S=10　原因：
  - Environment variable [D75_BOOT_RUN] does not exist
- `com.zl.d75.workflow.run.WorkflowRunBootTest`　S=5　原因：
  - Environment variable [D75_BOOT_RUN] does not exist
- `com.zl.d75.workflow.state.WorkflowStateBootTest`　S=8　原因：
  - Environment variable [D75_BOOT_RUN] does not exist

- 在册门控（模块 POM 现读，默认全 false）：`d75.e2e.run`／`d75.e2e.drill`／`d75.mcp.subprocess.run`／`d75.acceptance.boot`，另有环境变量门控 `D75_BOOT_RUN`（真实链路 boot 臂的开关）。
- <b>profile 断链事实</b>：surefire 以 `systemPropertyVariables` 注入 `spring.profiles.active=${surefire.spring.profile}`，而该属性在模块与父 POM 均无默认值。
  - 该键不落 suite XML 的 properties 段（直接传给 fork JVM），故取证方式为 `ConfigLayeringTest` 的 CL-07：在 fork JVM 内读 `System.getProperty("spring.profiles.active")` 断言为空。本轮该臂 PASS。
  - 结论：本轮全量是在<b>零 profile 激活</b>前提下跑出的，`application-test.yml` 等 test 侧档未生效（DEC-05 不改 POM，只把该事实锁进断言）。

## 四、本轮 D75 新增守卫族明细

| 族 | 类 | 用例 | 判据 |
|---|---|---|---|
| AB | `architecture.ArchitectureBoundaryTest` | 13 | G1～G7 硬门禁（0 容忍）＋ B1～B8 冻结基线；产出架构图 v2 与模块边界说明 |
| CL | `architecture.ConfigLayeringTest` | 11 | profile 档名册、main 配置唯一入口、ENV 占位符口径、凭据白名单、开关默认值、注入链断链取证；产出配置矩阵 |
| DA | `architecture.DependencyAnalysisTest` | 8 | 25 枚直接依赖在册、版本治理、硬编码版本最小化、SNAPSHOT 边界、57 命名空间归因、28 枚隐式依赖登记；产出依赖分析 |

- 支撑件 `LayerModel.java`（类名不以 Test 结尾）不计用例，承载层映射与源码扫描逻辑。
- 守卫族均为静态扫描：零容器、零数据库、零网络，故无需门控即可进常规回归轮（DEC-07）。

## 五、已知边界（本轮无失败项）

- `mvn dependency:tree`／`dependency:analyze` 的离线可用性<b>未在本轮实测</b>（NOT RUN，非通过）；依赖分析以 POM 静态解析＋命名空间归因达成。
- 架构守卫射程＝显式 `import`，不解析全限定名直引、反射与 SPI（已写入架构图 v2 §六）。
- 全限定 classpath 版本以 surefire 报告现读为口径，POM 声明值与实测值分列，不互推。
- 本轮<b>未改 POM</b>（DEC-05／DEC-06），`surefire.spring.profile` 断链采实测锁定。
- 迁移自带的历史证据件（`docs/evidence/D75/` 下 db／demo／verify／trace 等）属骨架继承件，<b>非本轮产物</b>，本轮未改写；本轮新增目录为 architecture／config／dependency／test／freeze。
- S=151 均为门控或假设跳过（真实链路 boot 面需 `D75_BOOT_RUN`），其状态属 <b>NOT RUN</b>，本报告的 PASS 判定<b>不覆盖</b>该面。
