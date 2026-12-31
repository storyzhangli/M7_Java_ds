# D78 运行手册（草稿 · 统一错误 / 超时 / 降级运维面）

- 状态：草稿（D78 R1 交付面；**R2 整改轮修订**：超时臂 cause 链定相、池耗尽收口 5031，见 §2/§3 与 `failure-drill-report.md §六`）
- 权威来源：`ApiErrorCatalog`（错误码/映射）＋ `DegradationCatalog`（降级账）＋ `application.yml`（超时值）——本手册不另立数值账，引用生成时间 2026-12-31
- 适用：two 线 M7_Java_ds / D78_UETAD（本机开发态；生产部署参数经环境变量覆盖，见 §5）

## 1. 一页排障总图

```
请求 → [入口] → [模型环 5s/30s/90s] → [Embedding环 5s/30s] → [DB环 MySQL/PG 5s/60s + 池5s]
                ↘ [工具环 per-tool ≤10s + 预算不等式]      ↘ [Redis 3s]
异常统一走 GlobalExceptionHandler → Result(code,msg)（HTTP 恒 200）
排障第一轴 = code 的分类（CLIENT/SERVER/UPSTREAM/TIMEOUT）+ 服务端日志 category
```

## 2. 收到非 200 业务码先做什么（按分类分流）

| 分类 | 典型码 | 第一动作 | 第二动作 |
| --- | --- | --- | --- |
| CLIENT | 4001/4031/4041/409x | 修请求（参数/身份/状态前置），重试无效 | 4031 带 reasonCode 细分（TOOL_DENIED_*）走授权流程 |
| TIMEOUT | 5041 | **先判幂等**：写语义（工单/审批/导入）禁止盲目重放——先看对应台账（工具 late_completion / 同步失败态 / 审批幂等键）确认副作用是否已发生 | 读语义可直接重试；持续 5041 → 按 §3 环表定位挂起上游 |
| UPSTREAM | 5002/4222/5031 | 5031（建连轴：建连失败/**建连超时**/**池取连接超时**，R2 起同轴收口）可安全重试；5002/4222 有限重试 | 查上游进程/网络；DB 类 5031 看 MySQL/PG 可达性与池占用（active/waiting） |

**超时定相口径（R2 起）**：5041/5031 不再按最外层异常类型划分，由 GEH `classifyUpstreamPhase()` 沿 cause 链限深判定——链含建连契约（ConnectException/NoRouteToHost/HttpConnectTimeout/池取连接失败/CannotGetJdbcConnection）或 SocketTimeout 携 JDK connect 契约字面量 `"Connect timed out"` → 5031；读取/预算相 → 5041；`SocketTimeout` message 非契约字面量 → 保守 5041；纯 SQL 错误等非网络相 → 5000。排障时服务端日志 `classification=connect/timeout/unattributed` 即定相结果，响应 msg 恒为枚举话术（无驱动原文）。
| SERVER | 5000/5001/5003/422x | 看服务端日志 `category=` 与堆栈（堆栈不进响应） | 5003=审计不可用→审批全部回滚属预期 fail-closed，先修审计载体 |
| NOT_FAILURE | 200/201 | 无需处置 | 需要区分降级成功/正常时用响应 reasonCode 与降级账（§4） |

## 3. 超时预算表（改配置前先读这里）

| 环 | 建连 | 读/响应 | 总量 | 重试 | 配置位 | 越界后果 |
| --- | --- | --- | --- | --- | --- | --- |
| 模型 | 5s | 30s | 90s（流 180s） | 2 次，500ms~10s 退避 | `application.yml` AI 段（ModelCallProperties） | 5002；装配期链预算校验拦配置 |
| Embedding | 5s | 30s | — | HTTP≤2 次 | BailianEmbeddingModel 常量（FI-10 钉） | EmbeddingException |
| MySQL 驱动 | 5s | 60s | 单 SQL≤60s | 驱动层无 | MYSQL_URL 默认值内参数（毫秒口径） | CommunicationsException 链定相→5031/5041（R2P_1/2 实测） |
| Hikari 池 | 5s | — | — | — | spring.datasource.hikari.connection-timeout | 池耗尽快速失败（5s）→**5031**（R2 收口，R2P_5 实测） |
| PG 驱动 | 5s | 60s | 单 SQL≤60s | 驱动层无 | PG_VECTOR_URL 默认值内参数（**秒口径**） | PSQLException 链定相→5031/5041（R2P_3/4 实测） |
| Redis | — | 3s | — | — | spring.data.redis.timeout | Lettuce 超时上抛 |
| 工具 | — | per-tool timeoutMillis≤10000 | 不等式 acquireWait+n×timeout+Σbackoff≤chainBudget（默认 3250≤10000） | DEFAULT n=1 fail-closed | tool 段 yml | 超时→TOOL_TIMEOUT/5041；**配置越界=启动失败**（禁调小 timeout-millis 蒙过，在册裁决） |
| MCP client | — | 3s | — | — | mcp client request-timeout | 上抛 |
| Rerank | — | 10s | — | ≤1 | rerank 段 yml | RERANK_TIMEOUT→5041 |

**变更纪律**：① 超时参数改动必须同时满足装配不等式（FI-05 负向必炸是特性不是故障）；② MySQL 毫秒/PG 秒口径禁互抄；③ `MYSQL_URL`/`PG_VECTOR_URL` 环境变量整体覆盖默认值时，**覆盖串必须自带超时参数**（覆盖即丢默认参数，演练 T-01~03 实测口径）。

## 4. 降级状态判读（DegradationCatalog 为唯一机读册）

- 判断"现在是降级态还是正常态"：看响应 reasonCode/统计面（如 rerank 的 `RERANK_FALLBACK_LOCAL`、stats.provider 双账）——降级永不伪装成无痕迹成功。
- 8 条降级路径、触发/影响/恢复动作：见 `error-code-catalog.md §六`（由 DegradationCatalog 同构生成）。
- 特别口径：
  - **5041 副作用未知态**：工具超时不重试是设计（late_completion 计数=证据件），人工核对副作用后决定是否重发。
  - **5003 审批回滚**：审计不可信则审批不可信，宁可拒绝；恢复后重裁天然幂等（同人同键 201 重放）。
  - **同步 RETRY_EXHAUSTED**：转人工，ADMIN retry 重置尝试计数，勿直接清行。

## 5. 环境变量与部署口径

| 变量 | 用途 | 缺失行为 |
| --- | --- | --- |
| MYSQL_URL / MYSQL_USER / MYSQL_PASSWORD | MySQL 主库 | url 缺失用默认（含超时参）；口令无默认 |
| PG_VECTOR_URL / PG_VECTOR_USERNAME / PG_VECTOR_PASSWORD | pgvector 向量库 | **口令缺失=启动即失败（fail-fast 在册）**；覆盖 url 须带超时参 |
| AI_API_KEY / AI_MODE | 模型链路 | 非真实模式不受影响；真实模式缺 key→5001 |
| APP_LOG_HOME | 日志根 | 缺省=仓根相对 `../../logs`（CL-12 钉解析落本仓），代际子目录 logs/D78 |

## 6. 故障演练入口（复现本报告证据）

```powershell
# DB 环三黑洞臂（驱动 jar 从本地仓取，进程即起即灭无残留）
& "D:\SoftwareInstall\JDK\JDK21\bin\java.exe" -cp "<mysql-connector-j>;<postgresql>" `
  docs\temp_docs\D78\D78DbTimeoutDrill.java
# 正常路径带参探针（口令走环境变量，禁写入命令行明文/文件）
& "D:\SoftwareInstall\JDK\JDK21\bin\java.exe" -cp "<两驱动 jar>" `
  docs\temp_docs\D78\D78DbNormalPathProbe.java
# 契约守卫族（默认回归轮已含，单跑——必须走 lifecycle test，surefire:test 单跑会丢 mockito argLine）
mvn -o -B test "-Dtest=UnifiedErrorTimeoutDegradationTest"
# R2 API 码实测探针（真驱动异常→GEH→码值；需 target/classes+cp.txt 全依赖在 -cp）
$deps=([IO.File]::ReadAllText("docs\temp_docs\D78\cp.txt") -split "`n" | ?{ $_.Trim() }) -join ';'
& "D:\SoftwareInstall\JDK\JDK21\bin\java.exe" -cp "D78\D78_UETAD\target\classes;$deps" docs\temp_docs\D78\D78R2ApiCodeProbe.java
```

## 7. 待办与边界（草稿如实申报）

- R1 申报的 N-02（池耗尽）/N-03（真 PG 读超时）已在 **R2 补实测**（R2P_4/5，PASS）；剩余未演练项=N-01（真模型上游 hang）/N-04（带外进程 kill），升版运行手册前补。
- 运行手册升版触发条件：超时值变更、新增降级路径（必须同改 DegradationCatalog+守卫）、新增第三方根包（AB-10/DA-05 册同步）。
