# D78 故障演练报告（统一错误 / 超时 / 降级）

- 代际：D78（two 线 M7_Java_ds / D78_UETAD），基线 HEAD=60a8764 之上 R1 增量（未 commit，porcelain 现场交验收）
- 纪律：**Mock/单元臂与真实 DB、真实端口臂分账**（D77 沿袭）；全部证据为现跑现录，未执行项如实标 `NOT RUN`
- 关联：错误码表 `error-code-catalog.md`；运行手册草稿 `runbook-draft.md`；测试族 `UnifiedErrorTimeoutDegradationTest`（FI-01..12，12/12 PASS）
- 演练工具：`docs/temp_docs/D78/D78DbTimeoutDrill.java`、`D78DbNormalPathProbe.java`（口令经环境变量注入，本报告零凭据）

## 一、结论速览

| 维度 | 判定 | 核心证据 |
| --- | --- | --- |
| 超时上限生效 | PASS（DB 三臂真 JDBC 实测） | T-01/02/03 |
| 错误码契约收口 | PASS | T-04/05/06/13/14 |
| 降级状态可机读 | PASS | T-12（降级账 8 条+守卫） |
| 日志与响应脱敏 | PASS | T-09（零泄露臂）＋在册 GEH 纪律 |
| 资源释放 | PASS | T-08（@PreDestroy 挂接+执行器真实终止） |
| 正常路径零回归 | PASS（真实 MySQL+真实 PG 带参连接） | T-15/16 |
| 全量回归 | 1307 run / 0F / 0E / 155S（d78-full-03.log） | 见收口账 |

## 二、演练账（16 臂）

### A 组｜真实端口 JDBC 故障注入（进程外探针，非 Mock）

| # | 臂 | 方法与口径 | 预期 | 实测（现跑） | 判定 |
| --- | --- | --- | --- | --- | --- |
| T-01 | MySQL 黑洞建连 | DriverManager 连 `10.255.255.1:3306`，url 带在册 `connectTimeout=5000`（毫秒口径） | ≈5s 内驱动主动断开，不再是 OS TCP 默认 ~21s | `CommunicationsException←SocketTimeoutException: Connect timed out`，**elapsed=5248ms** | **PASS** |
| T-02 | 挂起端口读超时 | 本机 `:3399` ServerSocket accept 后不回握手（服务挂起形），url 带演练口径 `socketTimeout=2000`（机制臂；在册值 60000） | ≈2s 读超时触发 | `CommunicationsException←SocketTimeoutException: Read timed out`，**elapsed=2092ms** | **PASS** |
| T-03 | PG 黑洞建连 | 连 `10.255.255.1:5432`，url 带在册 `connectTimeout=5`（**秒口径**，与 MySQL 毫秒口径分账） | ≈5s 触发 | `PSQLException←SocketTimeoutException: Connect timed out`，**elapsed=5072ms** | **PASS** |

**口径注**：三类异常根因都是 `SocketTimeoutException`——这正是 GEH 新增超时臂按类型收口 5041/5031 后，API 面不再依赖驱动异常原文即可分类的原因；建连失败（请求未达上游）收口 5031 可安全重试，读超时（结果未知）收口 5041 禁盲目重放。

### B 组｜契约与守卫臂（默认回归轮必跑，`UnifiedErrorTimeoutDegradationTest`）

| # | 臂（FI 编号） | 断言 | 判定 |
| --- | --- | --- | --- |
| T-04 | FI-01 超时收口 | SocketTimeout/TimeoutException→5041；ConnectException→5031 | PASS |
| T-05 | FI-02 双账完备 | 七家族 63 reasonCode 全映射（含 Sync 常量反射）；ResultCode 25 枚全分类；未知码兜底 5000 | PASS |
| T-06 | FI-03 逃逸清零 | main 源码 `Result.fail(硬编码数字)` 零残留（收编前 8 处：Rerank×5、Catalog×1、Invoke×2） | PASS |
| T-07 | FI-05 预算不等式 | n=0/n=4 区间炸；n=3 统一不等式（250+3×3000+750>10000）装配炸；n=1 在册默认过闸 | PASS |
| T-08 | FI-06 资源释放 | shutdown 挂 `@PreDestroy`（反射在册）；fixture 活体 shutdown 后执行器 `isShutdown=true` | PASS |
| T-09 | FI-11 响应零泄露 | 含 JDBC 串/主机/口令残片的异常 message 不进响应，msg=枚举固定话术 | PASS |
| T-10 | FI-10 Embedding 常量 | CONNECT=5s / REQUEST=30s / MAX_HTTP_ATTEMPTS=2（反射钉） | PASS |
| T-11 | FI-09 模型分类器 | SocketTimeout/Connect 经 `ModelFailureClassifier` 非空分类+收口码 | PASS |
| T-12 | FI-08 降级账机读 | 8 条全字段非空、稳定键唯一、API 码在册、关联键可解析、find 反查自洽 | PASS |
| T-13 | FI-12 码表唯一 | 25 枚码值零重复；5031=UPSTREAM、5041=TIMEOUT；四家族超时 reasonCode 全收口 5041 | PASS |
| T-14 | FI-04 DB url 机读 | MySQL 5000/60000 毫秒口径、PG×2 五秒/六十秒秒口径、Hikari connection-timeout=5000 在册 | PASS |

### C 组｜正常路径回归（真实库，带参 url 不破坏在册链路）

| # | 臂 | 对象 | 实测 | 判定 |
| --- | --- | --- | --- | --- |
| T-15 | MySQL 带超时参正常连接 | 127.0.0.1:3306/ai_db（口令环境变量注入） | `SELECT 1` OK，elapsed=350ms | **PASS** |
| T-16 | PG 带超时参正常连接 | 192.168.200.153:5432/spring_ai（PG_VECTOR_PASSWORD 注入） | `SELECT 1` OK，elapsed=542ms | **PASS** |

### D 组｜未执行项（如实申报）

| # | 项 | 状态 | 原因与替代证据 |
| --- | --- | --- | --- |
| N-01 | 真实模型上游 hang（DeepSeek 真链路） | **NOT RUN** | 需真实 API Key 且违背最小调用原则；替代：T-11 分类器臂＋装配期链预算校验在册＋错误码表链路口径 |
| N-02 | Hikari 池耗尽快速失败 | **NOT RUN** | 需并发压测工具面；替代：connection-timeout=5000 在册（T-14）＋默认 30s 收紧值入运行手册 |
| N-03 | 真实 PG 服务端挂起读超时 | **NOT RUN** | 需停止 VM 容器（越出本轮授权面）；替代：T-03 黑洞臂同机制验证＋T-16 参数兼容性实测 |
| N-04 | 带外进程 kill 崩溃恢复 | **NOT RUN** | 属 D74 面墙钟崩溃先例（two 线旧账禁互洗），本代以 @PreDestroy 优雅停止路径为交付面 |

## 三、日志脱敏与错误形态证据

- GEH 超时臂日志形态：`error("上游超时/建连失败收口，异常类型={}，classification={}", …)`——只记类型与分类轴，**不记异常 message**（对齐在册 NonTransient 臂"不记上游报文"纪律）。
- T-09 实测钉：响应体在含敏感串异常下 msg 恒为枚举话术；`handleUnexpected` 兜底臂全栈仅进服务端日志（在册形态，本代未削弱）。
- 在册 access log / Authorization 头治理为 D77 已验收面，本代零改动零削弱（全量回归含原臂）。

## 四、资源释放口径

- 容器停止 → `@PreDestroy shutdown()` → `virtualThreads.shutdownNow()`：在途任务取消、执行器进入关闭态（T-08 活体实证）。
- 工具超时既有面沿袭：gaveUp / late_completion 计数保留副作用未知态记录（D77/在册 I6 纪律，本代未动语义）。
- DB 环资源面：池连接超时 5s 快速失败后由 Hikari 正常回收；驱动 socketTimeout 触发后连接标记 broken 由池剔除。

## 五、原始输出留痕

- 演练 stdout：`docs/temp_docs/D78/drill-stdout.txt`（T-01/02/03 三行原文见上表）。
- T-15/16 stdout 见本报告表格（探针即一次性进程，环境无残留）。
- FI 族与全量回归：`logs/D78/d78-fi-02.log`（12/12）、`logs/D78/d78-guardrefresh-01.log`（36/0F/0E）、`logs/D78/d78-full-03.log`（终态全量）。
