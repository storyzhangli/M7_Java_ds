# D79 权限矩阵（现扫生成，非手写）

- 批次：unspecified
- 生成件：`AccessControlMatrixTest#AM-13`（判据＝对 `src/main/java` 的端点与门禁字面量现扫）
- 统计口径：main 侧 .java 632 件；控制器端点 55 枚；在册登记 55 行
- 鉴权体系：自研单套（`com.zl.d79.access` 共 12 件，与 AM-01 在册集合同源现算）；全仓 Spring Security 形制命中 0（AM-01）
- 承担方式图例：`CTRL`＝控制器面门禁（直接或经类内私有门禁件一跳）；`SVC`＝服务层承载；`SVC2`＝两跳以上落到权限谓词；`FLT`＝仅身份闸无资源域判定；`PUB`＝设计豁免公开面

## 一、汇总

| 承担方式 | 端点枚数 | 含义 |
| --- | --- | --- |
| `SVC` | 11 | 入口无判据，由注入的服务承载件判定（承载件判据由 AM-05 双向核验） |
| `PUB` | 1 | 健康检查，设计豁免（无数据面） |
| `CTRL` | 43 | 门禁在 HTTP 入口即生效，拒绝码由 AccessGuard 统一给出 |

## 二、五面入口明细

### 面：会话（4 枚）

| 端点 | 动作 | 承担方式 | Java 方法 | 控制器面判据 | 承载件 |
| --- | --- | --- | --- | --- | --- |
| `POST /api/v1/ai/chat` | INVOKE | `SVC` | `chat` | — | ChatHistoryService |
| `POST /api/v1/ai/chat/stream` | INVOKE | `SVC` | `streamChat` | — | ChatHistoryService |
| `GET /api/v1/ai/sessions` | READ | `SVC` | `listSessions` | — | ChatHistoryService |
| `GET /api/v1/ai/sessions/{sessionId}/messages` | READ | `SVC` | `listMessages` | — | ChatHistoryService |

### 面：其它（1 枚）

| 端点 | 动作 | 承担方式 | Java 方法 | 控制器面判据 | 承载件 |
| --- | --- | --- | --- | --- | --- |
| `GET /api/v1/ai/health` | READ | `PUB` | `health` | — | - |

### 面：会话+设备（1 枚）

| 端点 | 动作 | 承担方式 | Java 方法 | 控制器面判据 | 承载件 |
| --- | --- | --- | --- | --- | --- |
| `POST /api/v1/equipment/chat` | INVOKE | `SVC` | `chat` | — | EquipmentChatService |

### 面：检索（9 枚）

| 端点 | 动作 | 承担方式 | Java 方法 | 控制器面判据 | 承载件 |
| --- | --- | --- | --- | --- | --- |
| `POST /api/v1/hybrid/rag/answer` | INVOKE | `CTRL` | `answer` | [REQ] | HybridRagController |
| `POST /api/v1/hybrid/retrieval/search` | READ | `SVC` | `search` | — | HybridSearchService |
| `POST /api/v1/hybrid/index/rebuild` | ADMIN | `CTRL` | `rebuild` | [ADMIN] | HybridSearchController |
| `POST /api/v1/knowledge/retrieval/search` | READ | `SVC` | `search` | — | SimilarityRetrievalService |
| `POST /api/v1/knowledge/retrieval/corpus/index` | ADMIN | `CTRL` | `indexCorpus` | [ADMIN] | KnowledgeRetrievalController |
| `POST /api/v1/rag/answer` | INVOKE | `CTRL` | `answer` | [REQ] | RagController |
| `POST /api/v1/rerank/search` | READ | `SVC` | `search` | — | SimilarityRetrievalService |
| `POST /api/v1/two/knowledge/retrieval/corpus/index` | ADMIN | `CTRL` | `indexCorpus` | [ADMIN] | TwoKnowledgeRetrievalController |
| `POST /api/v1/two/knowledge/retrieval/search` | READ | `CTRL` | `search` | [REQ] | TwoKnowledgeRetrievalController |

### 面：文档（20 枚）

| 端点 | 动作 | 承担方式 | Java 方法 | 控制器面判据 | 承载件 |
| --- | --- | --- | --- | --- | --- |
| `GET /api/v1/knowledge/documents/{documentId}/chunks` | READ | `CTRL` | `preview` | [DOC] | KnowledgeDocumentChunkingController |
| `GET /api/v1/knowledge/documents/{documentId}/chunks/compare` | READ | `CTRL` | `compare` | [DOC] | KnowledgeDocumentChunkingController |
| `POST /api/v1/knowledge/documents` | WRITE | `CTRL` | `register` | [ADMIN] | KnowledgeDocumentController |
| `POST /api/v1/knowledge/documents/{documentId}/import` | WRITE | `CTRL` | `importFile` | [ADMIN] | KnowledgeDocumentController |
| `GET /api/v1/knowledge/documents/{documentId}` | READ | `CTRL` | `detail` | [DOC] | KnowledgeDocumentController |
| `GET /api/v1/knowledge/documents/{documentId}/pages` | READ | `CTRL` | `pages` | [DOC] | KnowledgeDocumentController |
| `DELETE /api/v1/knowledge/documents/{documentId}` | WRITE | `CTRL` | `delete` | [ADMIN] | KnowledgeDocumentLifecycleController |
| `POST /api/v1/knowledge/documents/{documentId}/versions` | WRITE | `CTRL` | `publishVersion` | [ADMIN] | KnowledgeDocumentLifecycleController |
| `GET /api/v1/embeddings/model` | READ | `CTRL` | `model` | [REQ] | EmbeddingController |
| `GET /api/v1/knowledge/documents/{documentId}/embeddings` | READ | `CTRL` | `embedDocument` | [DOC] | EmbeddingController |
| `GET /api/v1/knowledge/documents/{documentId}/tables` | READ | `CTRL` | `tables` | [DOC]（经 requireVisible()） | TableController |
| `GET /api/v1/knowledge/tables/{tableId}/rows` | READ | `CTRL` | `rows` | [DOC]（经 requireVisible()） | TableController |
| `GET /api/v1/knowledge/documents/{documentId}/tables/query` | READ | `CTRL` | `query` | [DOC]（经 requireVisible()） | TableController |
| `POST /api/v1/knowledge/documents/{documentId}/tables/extract` | ADMIN | `CTRL` | `extract` | [ADMIN] | TableController |
| `POST /api/v1/knowledge/documents/{documentId}/vector-index` | WRITE | `CTRL` | `index` | [ADMIN] | VectorIndexController |
| `GET /api/v1/knowledge/documents/{documentId}/vector-index` | READ | `CTRL` | `status` | [DOC] | VectorIndexController |
| `GET /api/v1/knowledge/documents/{documentId}/vector-index/chunks` | READ | `CTRL` | `chunks` | [DOC] | VectorIndexController |
| `DELETE /api/v1/knowledge/documents/{documentId}/vector-index` | WRITE | `CTRL` | `delete` | [ADMIN] | VectorIndexController |
| `POST /api/v1/knowledge/documents/{documentId}/vector-index/recover` | WRITE | `CTRL` | `recover` | [ADMIN] | VectorIndexController |
| `POST /api/v1/knowledge/documents/{documentId}/vector-index/retry` | WRITE | `CTRL` | `retry` | [ADMIN] | VectorIndexController |

### 面：运维（6 枚）

| 端点 | 动作 | 承担方式 | Java 方法 | 控制器面判据 | 承载件 |
| --- | --- | --- | --- | --- | --- |
| `GET /api/v1/knowledge/sync/status` | READ | `CTRL` | `status` | [ADMIN]（经 requireAdminAndAudit()） | AiSyncController |
| `POST /api/v1/knowledge/sync/retry` | WRITE | `CTRL` | `retry` | [ADMIN]（经 requireAdminAndAudit()） | AiSyncController |
| `POST /api/v1/knowledge/sync/consistency` | ADMIN | `CTRL` | `consistency` | [ADMIN]（经 requireAdminAndAudit()） | AiSyncController |
| `POST /api/v1/knowledge/vector-index/reconcile` | ADMIN | `CTRL` | `reconcile` | [ADMIN] | VectorIndexController |
| `GET /api/v1/workflow-runs/{runId}/observation` | READ | `SVC` | `observe` | — | WorkflowObservationQueryService |
| `GET /api/v1/ops/metrics` | READ | `SVC` | `metrics` | — | OpsMetricsController |

### 面：提示词（8 枚）

| 端点 | 动作 | 承担方式 | Java 方法 | 控制器面判据 | 承载件 |
| --- | --- | --- | --- | --- | --- |
| `GET /api/v1/ai/prompts` | READ | `CTRL` | `list` | [REQ]（经 requireIdentityForRead()） | PromptTemplateController |
| `GET /api/v1/ai/prompts/{templateId}` | READ | `CTRL` | `detail` | [REQ]（经 requireIdentityForRead()） | PromptTemplateController |
| `GET /api/v1/ai/prompts/{templateId}/versions` | READ | `CTRL` | `versions` | [REQ]（经 requireIdentityForRead()） | PromptTemplateController |
| `POST /api/v1/ai/prompts` | WRITE | `CTRL` | `create` | [ADMIN]（经 requireAdminForWrite()） | PromptTemplateController |
| `PUT /api/v1/ai/prompts/{templateId}` | WRITE | `CTRL` | `update` | [ADMIN]（经 requireAdminForWrite()） | PromptTemplateController |
| `PATCH /api/v1/ai/prompts/{templateId}/status` | WRITE | `CTRL` | `changeStatus` | [ADMIN]（经 requireAdminForWrite()） | PromptTemplateController |
| `DELETE /api/v1/ai/prompts/{templateId}` | WRITE | `CTRL` | `delete` | [ADMIN]（经 requireAdminForWrite()） | PromptTemplateController |
| `GET /api/v1/ai/roles` | READ | `CTRL` | `roles` | [REQ]（经 requireIdentityForRead()） | PromptTemplateController |

### 面：工单（3 枚）

| 端点 | 动作 | 承担方式 | Java 方法 | 控制器面判据 | 承载件 |
| --- | --- | --- | --- | --- | --- |
| `POST /api/v1/ticket-drafts/{draftId}/approval` | ADMIN | `CTRL` | `approve` | [ADMIN]（经 requireAdminOrFail()） | TicketApprovalController |
| `GET /api/v1/ticket-drafts/{draftId}/approval` | READ | `CTRL` | `view` | [ADMIN]（经 requireAdminOrFail()） | TicketApprovalController |
| `GET /api/v1/ticket-drafts/{draftId}/audit-trail` | READ | `CTRL` | `trail` | [ADMIN]（经 requireAdminOrFail()） | TicketApprovalController |

### 面：工具（3 枚）

| 端点 | 动作 | 承担方式 | Java 方法 | 控制器面判据 | 承载件 |
| --- | --- | --- | --- | --- | --- |
| `GET /api/v1/tools/catalog` | READ | `CTRL` | `catalog` | [REQ]（经 requireIdentity()） | ToolCatalogController |
| `GET /api/v1/tools/{name}/schema` | READ | `CTRL` | `schema` | [REQ]（经 requireIdentity()） | ToolCatalogController |
| `POST /api/v1/tools/invoke` | INVOKE | `SVC` | `invoke` | — | ToolInvokeService |

## 三、行级代数（唯一权威，三轨共用）

`PermissionScope(tenantId, deptIds, deviceIds, admin).allows(行租户, 行部门, 行设备)`：

1. 行租户为 null 或不等于主体租户 → 拒；**ADMIN 亦不豁免**（H7 租户硬边界）。
2. `admin=true` → 租户内放行（bypass 部门与设备，由 admin 位表达，不靠塞哨兵）。
3. 行部门为 null 或不在 `deptIds` → 拒；USER 的 `deptIds` 恒含哨兵 `ALL`（哨兵必须显式打标签，null＝权限空间外）。
4. 行设备为 null 或不在 `deviceIds` → 拒；USER 的 `deviceIds` 恒含哨兵。

三轨等价纪律：关键词路（内存 `allows`）、向量路（`vectorFilter` 下推）、文档级（`requireDocumentVisible`）必须共用本代数；向量路结构由 AM-03 锁定为「顶层 AND＋两个 Group 包裹的 OR＋设备段 in 值不嵌套」，这是防止 OR 优先级丢失导致跨租户泄漏的唯一机器证据。

## 四、拒绝面契约

| 通道 | 触发 | 机器码 | HTTP 表现 |
| --- | --- | --- | --- |
| REST（含业务码） | 身份缺失 | `AUTH_CONTEXT_MISSING` | 200＋`Result.fail(4001,…)` |
| REST | 越权（租户/部门/设备/非 ADMIN） | `AUTH_FORBIDDEN` | 200＋4001，文案不区分轴 |
| Filter（REST 面） | 凭据缺失/非法/未命中/禁用/过期/存储不可达 | `AUTH_REQUIRED`／`AUTH_FORMAT_INVALID`／`AUTH_INVALID`／`AUTH_DISABLED`／`AUTH_EXPIRED`／`AUTH_STORE_UNAVAILABLE` | 200＋4001 |
| Filter（MCP 面） | 同上拒绝 | 同上＋JSON-RPC `code=-32001` | DISABLED→403、STORE_UNAVAILABLE→503、余→401 |

## 五、R2 整改落点与残留缺口

- **DEF-01（P0，已闭合）**：主配置默认值翻为 `enabled: ${APP_ACCESS_ENABLED:true}`，并新增不受该开关条件化的 `access/AccessAssemblyGuard`（R2-01 强制档未启用拒启动／R2-02 强制档仍开 dev 身份拒启动／R2-03 enabled=true 但 AccessGuard bean 缺席拒启动／R2-04 非强制档关闭仅 WARN）。真实容器取证：`profile=prod`＋`--app.access.enabled=false` 启动失败且异常链含 R2-01；默认档不设任何键时 `app.access.enabled` 解析为 true 且 `AccessGuard` bean 实装配（`r2-boot-http-evidence.md`）。
- **DEF-02（P0，已闭合）**：`chat_session`／`chat_message` 增 `tenant_id`＋`dept_id`（varchar(64) 可空）与两枚租户索引；`requireOwnedSession`／`getContextWindow`／`pageSessions`／`pageMessages`／`lockSessionForUpdate`／`selectMaxSequence` 全部带可信租户条件，并在行内做租户交叉核对；语义为「NULL＝未归属＝读取一律拒绝」，不做 NOT NULL 收紧。真实库已执行迁移（行数 2604／5168 不变，归属列仍全 NULL）。
- **DEF-03（P1，已闭合）**：删除 `HistoryProperties.defaultOwner` 与 `default-owner` 键；开发身份改由独立开关 `app.ai.history.dev-user-enabled`（主配置字面 false）控制，无可信身份直接 `AUTH_REQUIRED`；开启态租户/部门取服务端常量，不接受请求侧值。
- **DEF-04（P1，已闭合）**：`KnowledgeChatOrchestrator` 的 `chat()`／`stream()` 改调 `search(userMessage, scope.predicate())`，谓词在评分/排序/截断之前生效；归因判定复用工具轨同一 `KnowledgeDocumentAttributionReader`＋`AccessPolicyService#canReadDocument`，不另造第二套。与工具轨的有意差异：chat 轨在归属端口缺席时拒全部候选（工具轨 port==null 属在册 fixture 放行档），因为会话面默认无工具域 bean，放行等于把未归属文档送进模型上下文。
- **DEF-05（P1，已闭合）**：`RagController#answer`／`HybridRagController#answer`／`TwoKnowledgeRetrievalController#search` 三枚入口补 `guard.require()`（表中记为 `[REQ]`，承担方式由 `SVC2` 升为 `CTRL`），下游 `vectorFilterOp`／`scopeFor` 谓词全部保留（纵深而非替代）。
- **DEF-06（P2，已定性并落授权）**：提示词读面 4 枚＝`GLOBAL_CONFIG`（表无租户列，读面不适用行级过滤，但已取消匿名可读）；工具目录 2 枚＝`GLOBAL_CAPABILITY`；`GET /api/v1/embeddings/model`＝`GLOBAL_OPS_METADATA`（原「非租户私有资产」结论不变，不再匿名可读）。
- **残留缺口**（逐条含证据、处置与是否需授权，见 defect-register.md）：DEF-11 历史 2604 行无法可靠归属（P1 OPEN）；DEF-12 `prompt_template` 无租户列致提示词正文跨租户可读（P2 OPEN）；DEF-13 默认启用的可用性反转与凭据发放策略（P1 OPEN）；DEF-14 `d79_admin_audit` 实测不存在，拒绝事件不可持久化审计（P2 OPEN）；DEF-15 本代自抓并已修的取证形制缺陷（P1 CLOSED）。
