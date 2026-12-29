# D76 测试报告（D76-R2-full-r2）

- 仓库：`M7_Java_ds`　模块：`D76/D76_AAADI`　批次：`D76-R2-full-r2`
- 生成：`docs/temp_docs/D76/D76TestReport.ps1`（现读 surefire XML 与当前源码，无历史数字复用）
- 生成时刻：2026-12-29 21:20:24
- 判定：**PASS**（F=0　E=0　S=154）

## 一、统计口径（多套数字，不可互替）

| 口径 | 数值 | 说明 |
|---|---|---|
| 测试类枚数（执行） | 112 | `target/surefire-reports/TEST-*.xml` 文件数 |
| 执行用例数 | 1230 | `<testcase>` 元素计数（权威执行面） |
| testsuite 声明 @tests 合计 | 1230 | 与元素计数差 0（差值来自参数化展开与动态用例） |
| 字面 `@Test` 注解数 | 1106 | 源码静态计数（含被门控跳过者） |
| 字面 `@ParameterizedTest` 数 | 12 | 1 个注解可展开为多个执行用例 |
| 字面 `@Nested` 内部类数 | 0 | 嵌套类内方法亦计入注解字面数 |
| 字面注解合计 | 1118 | 与执行数差 112（参数化展开所致） |
| 测试源文件枚数 | 123 | `src/test/java` 下 .java 枚数 |
| 含测试注解的源文件数 | 112 | 与上一行差 11 件为支撑类（夹具／台账／扫描件），不计用例 |
| main 源文件枚数 | 622 | `src/main/java` 枚数（架构守卫 AB 族的基线锚点） |
| 失败 / 错误 / 跳过 | 0 / 0 / 154 | FAIL 须附原文；跳过属 NOT RUN，不得记为通过 |
| 总耗时 | 43.7s | 各 suite time 之和 |

## 二、按顶层包分布（口径：FQCN 第 4 段）

| 顶层包 | 测试类 | 用例 | F | E | S |
|---|---|---|---|---|---|
| workflow | 93 | 959 | 0 | 0 | 119 |
| mcp | 10 | 177 | 0 | 0 | 32 |
| security | 5 | 37 | 0 | 0 | 3 |
| architecture | 3 | 32 | 0 | 0 | 0 |
| tool | 1 | 25 | 0 | 0 | 0 |

## 三、本轮 D76 新增守卫族明细（认证、授权与数据隔离）

| 族 | 类 | 用例 | 判据要点 |
|---|---|---|---|
| AM | `security.AccessControlMatrixTest` | 13 | 会话／文档／设备／工单／工具五面权限矩阵；`PermissionScope` 真值表冻结；向量表达式结构锁；端点封闭集对账；产出 permission-matrix.md |
| SR | `security.SecurityBoundaryRegressionTest` | 8 | 拒绝码封闭集；REST 与 MCP 双形制拒绝矩阵；fail-closed；凭据卫生；`PermissionMatrixRunner` 接轴＋合成泄漏反证；产出 security-test-results.md |
| SD | `security.SecurityDefectRegisterTest` | 7 | 缺陷封闭集对账（DEF-01～DEF-10）；OPEN 项事实锁定；CLOSED 项反向防回潮；产出 defect-register.md |
| SUP | `security.SecurityScan` | (NOT RUN) | 共享扫描支撑件（端点解析／门禁一跳归因／证据落盘回读自证），类名不以 Test 结尾故不计用例 |

- 三族均为静态扫描＋进程内 mock 验证：零容器、零数据库、零网络，无需门控即可进常规回归轮。
- 身份建立唯一入口为 `AuthContextHolder.restore(...)` ＋ `finally clear()`（`set(...)` 为包私有，跨包不可用，本轮实测）。

## 四、基线修复清单（骨架迁移 pin，非业务缺陷）

| 位点 | 首轮状态 | 根因 | 处置 |
|---|---|---|---|
| `architecture.LayerModel`（跨代串负向前瞻） | AB-05 FAIL | 前瞻仍排除上一代编号，致本代包名自引用被判跨代串 | 前瞻改为本代编号；注释刻意不含被禁字面串 |
| `mcp.McpGenerationHygieneTest`（G8a 仓根代际集合） | FAIL | 判据要求仓根只有本代，而 `git ls-tree HEAD` 实测含本仓上一代目录（合法在册） | 封闭集合改为「本仓两代」，来源仓代际仍为禁词 |
| `architecture.ArchitectureBoundaryTest`（证据件模块名字面量） | 内容漂移 | 证据口径抄自上一代模块名 | 现读改正为本代模块目录名 |
| `mcp.McpV5FreezeGuardTest`（V5-G1/G2） | 2 项 FAIL | 骨架迁移未带本代冻结清单件 | 以当前源码现算重建 freeze-manifest（守卫未放宽） |
| `prompt.PromptTemplateController`（main 侧唯一增量） | 在册缺陷 DEF-10 | javadoc 自早期代际承诺加拦截但从未落地 | 接回既有 `AccessGuard.requireAdmin()`，`ObjectProvider` 形制保证关闭态零差异 |

## 五、门控与跳过登记

- `com.zl.d76.mcp.McpGenerationHygieneTest`　S=1　原因：
  - （XML 未记录原因文本，属 JUnit 假设／门控的静默跳过，须回源码定性）
- `com.zl.d76.mcp.McpTransportCallFlowTest`　S=24　原因：
  - Environment variable [D76_BOOT_RUN] does not exist
- `com.zl.d76.mcp.McpV5WriteFaceBootTest`　S=7　原因：
  - Environment variable [D76_BOOT_RUN] does not exist
- `com.zl.d76.security.AccessAssemblyR2BootTest`　S=3　原因：
  - Environment variable [D76_BOOT_RUN] does not exist
- `com.zl.d76.workflow.acceptance.AcceptanceBootTest`　S=1　原因：
  - System property [D76_ACCEPTANCE_BOOT] with value [false] does not match regular expression [true]
- `com.zl.d76.workflow.acceptance.DemoSixStageWalkthroughTest`　S=1　原因：
  - System property [D76_ACCEPTANCE_BOOT] with value [false] does not match regular expression [true]
- `com.zl.d76.workflow.approval.ApprovalFlowBootTest`　S=6　原因：
  - Environment variable [D76_BOOT_RUN] does not exist
- `com.zl.d76.workflow.approval.ApprovalResumeHardeningBootTest`　S=7　原因：
  - Environment variable [D76_BOOT_RUN] does not exist
- `com.zl.d76.workflow.approval.ApprovalResumeReliabilityBootTest`　S=8　原因：
  - Environment variable [D76_BOOT_RUN] does not exist
- `com.zl.d76.workflow.eval.EvalReplayBootTest`　S=9　原因：
  - Environment variable [D76_BOOT_RUN] does not exist
- `com.zl.d76.workflow.execution.ExecutionRecoveryBootTest`　S=11　原因：
  - Environment variable [D76_BOOT_RUN] does not exist
- `com.zl.d76.workflow.failure.RecoveryBootTest`　S=6　原因：
  - Environment variable [D76_BOOT_RUN] does not exist
- `com.zl.d76.workflow.mainline.WorkflowMainlineBootTest`　S=10　原因：
  - Environment variable [D76_BOOT_RUN] does not exist
- `com.zl.d76.workflow.observ.ObBootTest`　S=8　原因：
  - Environment variable [D76_BOOT_RUN] does not exist
- `com.zl.d76.workflow.observ.ObservRuntimeBootTest`　S=13　原因：
  - Environment variable [D76_BOOT_RUN] does not exist
- `com.zl.d76.workflow.regress.RegressBootTest`　S=8　原因：
  - Environment variable [D76_BOOT_RUN] does not exist
- `com.zl.d76.workflow.route.entry.RouteEntryBootTest`　S=8　原因：
  - Environment variable [D76_BOOT_RUN] does not exist
- `com.zl.d76.workflow.route.RouteDecisionBootTest`　S=10　原因：
  - Environment variable [D76_BOOT_RUN] does not exist
- `com.zl.d76.workflow.run.WorkflowRunBootTest`　S=5　原因：
  - Environment variable [D76_BOOT_RUN] does not exist
- `com.zl.d76.workflow.state.WorkflowStateBootTest`　S=8　原因：
  - Environment variable [D76_BOOT_RUN] does not exist

- 在册门控（模块 POM 现读，命中 4 枚，默认全 false）：`d76.e2e.run`／`d76.e2e.drill`／`d76.mcp.subprocess.run`／`d76.acceptance.boot`；另有环境变量门控 `D76_BOOT_RUN`（源码现读命中 76 处）。
- 批次标识环境变量 `D76_BATCH_ID` 源码现读命中 40 处——证据件必须回显批次，否则写后回读自证失败。
- <b>profile 断链事实（现读 POM 确认 `surefire.spring.profile` 存在）</b>：surefire 以 `systemPropertyVariables` 注入 `spring.profiles.active=${surefire.spring.profile}`。
  该键不落 suite XML 的 properties 段（直接进 fork JVM），取证方式为 CL 族在 fork 内读 `System.getProperty("spring.profiles.active")` 断言为空——即本轮全量在<b>零 profile 激活</b>前提下跑出，test 侧档未生效（实测锁定，不擅改 POM）。

## 六、已知边界与 NOT RUN 台账（本轮无失败项）

- <b>NOT RUN①</b>：真实 boot＋DB＋凭据行的 HTTP 越权全链路（需 `app.access.enabled=true` 启动态与真实凭据行，涉及库写授权）。替代证据＝SR 族在 Filter 级以 mock 凭据表复现同一分支，AM 族在 Service 级取证。
- <b>NOT RUN②</b>：`d76_admin_audit` 落库行对账（需数据库授权）。替代证据＝SR-06 以审计探针接口验证在册 P08／P09 判定逻辑。
- <b>NOT RUN③</b>：提示词写端点门禁的开启态实测（该门禁仅在鉴权装配开启时生效，本轮改动的关闭态为零差异）。
- <b>NOT RUN④</b>：`mvn dependency:tree`／`dependency:analyze` 的离线可用性本轮未实测，依赖结论以 POM 静态解析为口径。
- 权限矩阵的端点判据射程＝显式注解与方法体字面量＋类内一跳私有门禁件，不解析跨类 AOP 与反射调用；该边界已写入 permission-matrix.md 的判据口径段。
- 迁移自带的历史证据件（`docs/evidence/D76/` 下骨架继承目录）属继承件，<b>非本轮产物</b>；本轮新增目录为 security 与 freeze（后者为重建的本代基线）。
- S=154 均为门控或假设跳过（真实链路 boot 面需 `D76_BOOT_RUN`），其状态属 <b>NOT RUN</b>，本报告 PASS 判定<b>不覆盖</b>该面。
