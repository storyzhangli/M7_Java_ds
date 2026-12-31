# D78 错误码表（统一 API 错误契约）

- 代际：D78（two 线 M7_Java_ds / 模块 D78_UETAD / 包 com.zl.d78）
- 权威来源：`src/main/java/com/zl/d78/common/ResultCode.java`（25 枚）＋ `src/main/java/com/zl/d78/common/errors/ApiErrorCatalog.java`（分类账 25 行 + 映射账 63 行）＋ `DegradationCatalog.java`（降级账 8 条）
- 一致性守卫：`UnifiedErrorTimeoutDegradationTest` FI-02（漏登即红）/ FI-12（码值唯一）；本表由在册代码现算生成，非另行人肉账
- 生成时间：2026-12-31（基线 HEAD=60a8764 之上 R1 增量，用户已 commit 为 58a567f；**R2 整改轮修订**：GEH 超时臂链定相扩型，见第四节 R2 注与 `failure-drill-report.md` 第六节）

## 一、响应契约总则

- HTTP 状态恒 200，业务结果走 `Result(code, msg, data)`。
- **API 码封闭**：所有出口首参必须走 `ResultCode` 枚举 `.getCode()`；`Result.fail(硬编码数字,…)` 逃逸通道由 FI-03 源码扫描钉零残留（`Result\.fail\(\s*\d` 全仓 main 零命中）。
- **msg 纪律**：超时/兜底/降级臂响应只用枚举固定话术，异常 message、JDBC 串、主机端口、堆栈不进响应（FI-11 实测钉）；细分信息保留在 reasonCode 字段与台账。
- **拒绝响应第一账仍是 reasonCode**（在册裁决沿袭），API 码是收口归类，不是替代。

## 二、ResultCode 全表（25 枚 = 存量 23 + D78 新增 2）

| 码 | 枚举 | 分类（ErrorClass） | 语义 | 重试口径 |
| --- | --- | --- | --- | --- |
| 200 | SUCCESS | NOT_FAILURE | 成功（含降级成功与注记形态，reasonCode 可辨） | — |
| 201 | APPROVAL_IDEMPOTENT_REPLAY | NOT_FAILURE | 审批幂等重放（重复不是失败） | — |
| 4001 | PARAM_INVALID | CLIENT | 入参校验失败（含工具参数/未知工具/写语义请求拒绝；D78 收编 rerank 400 与工具面 4001 字面量） | 修参再发 |
| 4002 | EMBEDDING_INPUT_INVALID | CLIENT | Embedding 输入不合法 | 修参再发 |
| 4003 | APPROVAL_ARGS_INVALID | CLIENT | 审批入参非法 | 修参再发 |
| 4031 | APPROVAL_FORBIDDEN | CLIENT | 无权限（未认证/非 ADMIN/越权；工具面三个 TOOL_DENIED_* 统一收口，细分在 reasonCode） | 不重放，走授权 |
| 4041 | DOCUMENT_NOT_FOUND | CLIENT | 知识文档不存在 | — |
| 4042 | APPROVAL_DRAFT_NOT_FOUND | CLIENT | 草稿不存在或对当前身份不可见（同型不泄露存在性） | — |
| 4091 | DOCUMENT_STATE_CONFLICT | CLIENT | 当前状态不允许导入 | 状态变化后 |
| 4092 | DOCUMENT_DUPLICATE | CLIENT | 相同内容文档已存在 | — |
| 4093 | VECTOR_INDEX_INCOMPATIBLE | CLIENT | 向量索引与模型向量空间不兼容 | 重建索引后 |
| 4094 | VECTOR_INDEX_STATE_CONFLICT | CLIENT | 索引任务状态冲突（含同步 SNAPSHOT_MISSING 收口） | 状态收敛后 |
| 4095 | APPROVAL_ALREADY_DECIDED | CLIENT | 真冲突：已被裁决（CAS 0 行） | — |
| 4096 | APPROVAL_TICKET_EXPIRED | CLIENT | 草稿超审批时限（库内态不变） | — |
| 4097 | APPROVAL_IDEMPOTENCY_CONFLICT | SERVER | 防御位：uk 命中回读空（理论不应出现） | 人工排查 |
| 4101 | DOCUMENT_FILE_INVALID | CLIENT | 上传文件不满足安全/格式限制 | 换文件 |
| 4221 | DOCUMENT_PARSE_FAILED | SERVER | 文件基础解析失败 | 修文件后可 |
| 4222 | EMBEDDING_RESPONSE_INVALID | UPSTREAM | 上游响应校验失败（空向量/维度/非法数值；rerank 三个 MISMATCH/INVALID 收口） | 有限重试 |
| 4223 | VECTOR_INDEX_FAILED | SERVER | 索引写入/核对失败（可恢复态，见降级账条 7） | 可重试 |
| 5000 | SYSTEM_ERROR | SERVER | 未预期兜底（堆栈仅服务端日志） | 看日志再定 |
| 5001 | AI_CONFIG_ERROR | SERVER | AI 配置/鉴权错误（占位密钥、上游 4xx 含 401） | 修配置 |
| 5002 | AI_UNAVAILABLE | UPSTREAM | AI 服务暂不可用（5xx/超时/限流且重试耗尽） | 有限重试 |
| 5003 | APPROVAL_AUDIT_UNAVAILABLE | SERVER | 审计写入不可用→整体回滚 fail-closed（见降级账条 8） | 恢复审计后 |
| **5031** | **DEPENDENCY_UNAVAILABLE**（D78 新增） | UPSTREAM | 依赖不可用：建连失败/建连超时（R2：含 JDBC 包装链与 JDK connect 契约字面量定相）/**连接池取连接超时（R2 收口）**/上游不可达/同步重试耗尽 | 可安全重试（请求未达上游） |
| **5041** | **UPSTREAM_TIMEOUT**（D78 新增） | TIMEOUT | 上游超时：读取超时/执行预算耗尽（R2：message 不可判相的 SocketTimeout 保守归此轴）；TOOL_TIMEOUT/RERANK_TIMEOUT/MODEL_TIMEOUT/MEASUREMENT_TIMEOUT 收口 | **结果未知态：读可重试，写语义禁盲目重放** |

分类语义：CLIENT=调用方修参；SERVER=本服务排障（日志 category 轴）；UPSTREAM=依赖方（按有限恢复策略）；TIMEOUT=结果未知态（对齐工具面 late_completion 副作用未知纪律）；NOT_FAILURE=不构成错误。

## 三、reasonCode → ResultCode 映射账（63 枚，七家族全集）

守卫 FI-02 按 `values()`/常量反射逐值核对，新增枚举值漏登映射行即红。

### E2e 家族（9，e2e 包，code()=name()）
| reasonCode | API 码 |
| --- | --- |
| E2E_FIXTURE_MISSING | 4001 |
| E2E_PRECONDITION_BLOCKED | 5000 |
| E2E_ASSERTION_FAILED | 5000 |
| E2E_STORAGE_UNAVAILABLE | 5031 |
| E2E_AUTH_CODE_UNKNOWN | 5000 |
| E2E_LEAKAGE_DETECTED | 4031 |
| E2E_SATURATION_NOTED | 200（注记非失败） |
| E2E_SEMANTIC_NOT_AUTHORIZED | 4031 |
| E2E_REPORT_WRITE_FAILED | 5000 |

### Rag 家族（10，rag.model 包，key=name()，无 code() 访问器）
| reasonCode | API 码 |
| --- | --- |
| NO_EVIDENCE / LOW_RELEVANCE / INSUFFICIENT_EVIDENCE | 200（有理由的正常返回态） |
| MISSING_REQUIRED_CONTEXT | 4001 |
| EVIDENCE_CONFLICT / INVALID_CITATION / UNSUPPORTED_CLAIM / GENERATION_VALIDATION_FAILED / FABRICATED_URL | 5000 |
| CITATION_TARGET_DELETED | 4041 |

### Rerank 家族（12，rerank 包，code()=name()）
| reasonCode | API 码 |
| --- | --- |
| RERANK_EMPTY_CANDIDATES / RERANK_FALLBACK_LOCAL | 200（降级成功形态，stats 双账可辨） |
| RERANK_CONFIG_INVALID | 4001（RerankController 收编：原逃逸 400→4001） |
| RERANK_KEY_MISSING / RERANK_REMOTE_DISABLED | 5001 |
| RERANK_API_FAILED / RERANK_API_RETRYABLE_FAILED | 5002 |
| RERANK_TIMEOUT | 5041 |
| RERANK_RESULT_COUNT_MISMATCH / RERANK_ID_MISMATCH / RERANK_SCORE_INVALID | 4222 |
| RERANK_LEDGER_WRITE_FAILED | 5000 |

### Tool 家族（12，tool 包，code()=name()；javadoc 钉"12 码冻结"）
| reasonCode | API 码 |
| --- | --- |
| TOOL_OK / TOOL_EMPTY | 200 |
| TOOL_ARGS_INVALID / TOOL_ARGS_UNKNOWN_FIELD / TOOL_UNKNOWN / TOOL_SIDE_EFFECT_FORBIDDEN | 4001 |
| TOOL_DENIED_CONTEXT / TOOL_DENIED_SCOPE / TOOL_DENIED_ROLE | 4031（细分保留 reasonCode 第一账） |
| TOOL_DATA_UNAVAILABLE | 5031 |
| TOOL_TIMEOUT | 5041（在册裁决不变：工具台账第一账仍是 TOOL_TIMEOUT reasonCode） |
| TOOL_UPSTREAM_ERROR | 5002 |

### Mainline 家族（2，workflow.model 包）
| reasonCode | API 码 |
| --- | --- |
| INTENT_CLASSIFY_FAILED | 5002 |
| MODEL_TIMEOUT | 5041 |

### Experiment 家族（12，experiment 包）
| reasonCode | API 码 |
| --- | --- |
| CONFIG_INVALID / ID_MAPPING_AMBIGUOUS / K_EXCEEDS_INDEXED_CHUNKS | 4001 |
| CHUNKING_FAILED | 4221 |
| EMBEDDING_FAILED | 5002 |
| INDEX_FAILED | 4223 |
| SEARCH_FAILED / REPEAT_RESULT_DIVERGED / GROUP_ISOLATION_CONFLICT / RESULT_WRITE_FAILED | 5000 |
| ZERO_HITS_AFTER_THRESHOLD | 200（非失败） |
| MEASUREMENT_TIMEOUT | 5041 |

### Sync 家族（6，knowledge.sync 包，字符串常量形制非枚举）
| reasonCode | API 码 |
| --- | --- |
| PG_UNREACHABLE | 5031 |
| PG_DELETE_FAILED / CONFIRM_MISMATCH / MARK_FAILED | 5000 |
| SNAPSHOT_MISSING | 4094 |
| RETRY_EXHAUSTED | 5031（转人工 ADMIN retry 重放） |

## 四、GEH 分臂总表（14 臂 = 存量 13 + D78 超时臂 1）

| 异常 | API 码 | 响应内容 | 日志 |
| --- | --- | --- | --- |
| KnowledgeDocumentException / EmbeddingException / VectorIndexException | 各自携带的在册 ResultCode | 在册清洗提示 | warn（code+异常类型） |
| MaxUploadSizeExceededException / MultipartException | 4101 | 固定话术 | warn |
| MethodArgumentNotValid / ConstraintViolation / HttpMessageNotReadable / IllegalArgumentException | 4001 | 校验明细或固定话术 | warn |
| DataIntegrityViolationException | 4001 | 固定业务提示（SQL 状态只进日志） | warn |
| AiConfigurationException / NonTransientAiException | 5001（分类器） | 固定话术 | error（category/status） |
| TransientAiException / ResourceAccessException | 5002（分类器） | 固定话术 | error（category） |
| **SocketTimeoutException / TimeoutException**（R2 定相后） | **按 cause 链定相：建连相→5031，读取/预算相→5041** | 枚举固定话术（FI-11 钉零泄露） | error（异常类型+classification=connect/timeout/unattributed） |
| **ConnectException / 建连契约链形**（R2 扩型） | **5031**（链含 ConnectException/NoRouteToHost/HttpConnectTimeout/CannotGetJdbcConnection/SQLTransientConnection，或 SocketTimeout message=JDK 契约字面量 "Connect timed out"） | 枚举固定话术 | error（classification=connect） |
| **SQLException / DataAccessException**（R2 扩型收编） | **链定相 5031/5041；无法归相（如纯 SQL 语法错）→5000 兜底**，不冒充超时码 | 枚举固定话术 | error（classification 三档） |
| IOException（SSE 断流） | 已提交→静默；未提交→5000 | — | info |
| Exception 兜底 | 分类器收口码 | 通用提示（堆栈仅日志） | error（category+全栈） |

注：SocketTimeoutException 是 IOException 子类，Spring 按最近类型匹配优先命中 D78 超时臂；SSE 断流臂只接其余 IOException。
R2 整改要点（P1-01/03）：**建连/读取不再按最外层类型判定**——真实 JDBC 驱动建连超时呈 `CommunicationsException←SocketTimeout("Connect timed out")`、池耗尽呈 `SQLTransientConnectionException`/`CannotGetJdbcConnectionException`，统一由 `GlobalExceptionHandler.classifyUpstreamPhase()` cause 链限深（16 层+防环）定相；建连识别只用类型级契约与 JDK connect 契约字面量，其余 message 不猜阶段、保守归 5041（结果未知轴）；测试 FI-13..20 八臂钉死。

## 五、超时与恢复策略总表（在册值，环级）

| 环 | 建连 | 读/响应 | 总预算 | 重试 | 越界行为 |
| --- | --- | --- | --- | --- | --- |
| 模型（ModelCallProperties） | 5s | 30s | 90s（流式 180s） | max 2 次，backoff 500ms~10s±jitter0.2 | 耗尽→5002；装配期链预算校验 |
| Embedding（BailianEmbeddingModel） | 5s | 30s | — | HTTP 尝试上限 2（FI-10 常量钉） | 耗尽→EmbeddingException（5002/4222） |
| MySQL 驱动（D78 新增） | 5s（5000ms） | 60s（60000ms） | 单 SQL 墙钟≤60s | 驱动层不重试 | CommunicationsException 链定相：建连形→5031、读形→5041（R2 探针 R2P_1/2 API 码实测） |
| Hikari 池（D78 新增） | connection-timeout 5s | — | — | — | 池耗尽快速失败（5s，非默认 30s）→SQLTransientConnection 定相 **5031**（R2 收口，R2P_5 实测 3147ms） |
| PG 驱动（D78 新增） | 5s（5=秒口径） | 60s（60=秒口径） | 单 SQL 墙钟≤60s | 驱动层不重试 | PSQLException 链定相：建连形→5031、读形→5041（R2 探针 R2P_3/4 实测，含真 PG pg_sleep 读超时臂） |
| Redis | — | 3s（命令超时） | — | — | Lettuce 超时上抛 |
| 工具（per-tool） | — | timeoutMillis≤10000 | 不等式：acquireWait+n×timeout+Σbackoff≤chainBudget（默认 250+1×3000=3250≤10000） | ToolRetryPolicy.DEFAULT n=1 fail-closed | 超时→TOOL_TIMEOUT reasonCode→5041；装配越界启动失败（FI-05 n=3 负向钉） |
| MCP client | — | request-timeout 3s | — | — | 上抛 |
| Rerank | — | timeout-millis 10000 | — | retry max 1 | 耗尽→RERANK_TIMEOUT→5041 |

## 六、降级账（DegradationCatalog 8 条，运行手册直接引用）

| # | 稳定键 | 故障域 | 触发 | API 面 | 影响 | 恢复 |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | search.vectorArm | SEARCH | 向量臂不可用/超时 | 200 | 召回退纯词法 | 向量臂恢复自动回 hybrid |
| 2 | RERANK_FALLBACK_LOCAL | SEARCH | 远端重排失败/禁用 | 200 | 排序退本地词法 | 修 5001 配置后按请求恢复 |
| 3 | EMBEDDING_FAILED | EMBEDDING | 有界重试耗尽 | 5002 | 向量化停止，不伪装不落伪向量 | 上游恢复重触发，totalAttempts 台账 |
| 4 | MODEL_TIMEOUT | MODEL | 90s 预算+重试耗尽 | 5002 | 本轮生成失败 | 按调用粒度恢复 |
| 5 | TOOL_TIMEOUT | TOOL | per-tool 超时/预算拒 | 5041 | 副作用未知态（late_completion 计数） | 只读可显式重试；预算拒先修不等式 |
| 6 | RETRY_EXHAUSTED | DB | 同步 maxAttempts 耗尽 | 5031 | 同步行滞留，向量短暂残留 | ADMIN retry 重置重放 |
| 7 | INDEX_FAILED | DB | 索引写入/核对失败 | 4223 | 停可恢复态，检索走旧快照 | 重试索引任务 |
| 8 | AUDIT_UNAVAILABLE | APPROVAL | 审计写失败 | 5003 | 整体回滚，审批不生效 | 恢复审计后重裁（幂等） |
