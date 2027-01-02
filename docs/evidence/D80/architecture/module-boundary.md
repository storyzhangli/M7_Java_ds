# 模块边界说明（D80 生成件）

- 生成：`ArchitectureBoundaryTest#writesModuleBoundary`
- 生成时刻：2027-01-02 15:24:01
- 批次：unset
- 口径：`M7_Java_ds\D80\D80_AAADI`，main 侧 640 件、顶层包 26 个（含包根）

## 一、层职责与允许／禁止

| 层 | 顶层包 | 件数 | 职责 | 允许 | 禁止（本轮判定） |
|---|---|---|---|---|---|
| API（rank=1） | controller | 2 | HTTP／SSE 出入口与参数校验 | APP_SERVICE、DOMAIN_DATA（dto／model）、SUPPORT | mapper／po／mybatis-plus 直连（G2，实测 0）；依赖 `e2e`（G1） |
| APP_SERVICE（rank=2） | conversation、equipment、service、two、workflow | 185 | 用例编排、工作流推进与租户边界 | AI_ORCHESTRATION、RETRIEVAL、TOOL_ADAPTER、DOMAIN_DATA、SUPPORT | 依赖 `e2e`／`experiment`（G1／B8）；依赖控制器（G5/G6 反向） |
| AI_ORCHESTRATION（rank=3） | prompt、rag | 49 | 模型调用编排与上下文装配 | RETRIEVAL、TOOL_ADAPTER、DOMAIN_DATA、SUPPORT | 依赖 `e2e`／`experiment`；依赖控制器 |
| RETRIEVAL（rank=4） | hybrid、knowledge、rerank | 183 | 摄取、切块、向量化、混合检索与重排 | DOMAIN_DATA、SUPPORT | 依赖 `e2e`（G1）；新增对 `experiment` 的入边（B8 冻结） |
| TOOL_ADAPTER（rank=5） | mcp、tool | 116 | 工具目录、参数校验、审批与协议适配 | DOMAIN_DATA、SUPPORT | 依赖 `e2e`（G1）；反向依赖 APP_SERVICE 的新增边（B3） |
| DOMAIN_DATA（rank=6） | dto、history、model | 29 | 领域模型、视图对象与持久化 | SUPPORT | 依赖 API（G5，实测 0）；依赖演练包 |
| SUPPORT（rank=7） | access、common、config、logging、observability、ops、ratelimit | 46 | 返回体、装配、日志脱敏、身份权限、可观测 | SUPPORT（同层）与第三方库 | 依赖 API（G6，实测 0）；新增对业务层的反向边（B3）；依赖演练包 |
| DRILL（rank=8） | e2e、experiment | 29 | 端到端演练与对照实验（非运行期） | 任意业务层（演练是消费者） | 被运行期包依赖（G1 对 `e2e` 实测 0） |

## 二、逐包事实表（现算）

| 顶层包 | 层 | 件数 | 控制器类 | mapper/po 类 | 端口/仓储 | 演练自斥 |
|---|---|---|---|---|---|---|
| access | SUPPORT | 12 | 0 | 0 | 1 | 否 |
| common | SUPPORT | 6 | 1 | 0 | 0 | 否 |
| config | SUPPORT | 7 | 0 | 0 | 0 | 否 |
| controller | API | 2 | 2 | 0 | 0 | 否 |
| conversation | APP_SERVICE | 6 | 0 | 0 | 0 | 否 |
| (包根) | ENTRY | 1 | 0 | 0 | 0 | 否 |
| dto | DOMAIN_DATA | 5 | 0 | 0 | 0 | 否 |
| e2e | DRILL | 11 | 0 | 0 | 0 | 是 |
| equipment | APP_SERVICE | 12 | 1 | 0 | 0 | 否 |
| experiment | DRILL | 18 | 0 | 0 | 0 | 是 |
| history | DOMAIN_DATA | 15 | 1 | 4 | 0 | 否 |
| hybrid | RETRIEVAL | 15 | 3 | 0 | 0 | 否 |
| knowledge | RETRIEVAL | 144 | 8 | 6 | 8 | 否 |
| logging | SUPPORT | 7 | 0 | 0 | 0 | 否 |
| mcp | TOOL_ADAPTER | 15 | 0 | 0 | 0 | 否 |
| model | DOMAIN_DATA | 9 | 0 | 0 | 0 | 否 |
| observability | SUPPORT | 3 | 0 | 0 | 0 | 否 |
| ops | SUPPORT | 3 | 1 | 0 | 0 | 否 |
| prompt | AI_ORCHESTRATION | 24 | 1 | 4 | 5 | 否 |
| rag | AI_ORCHESTRATION | 25 | 1 | 0 | 0 | 否 |
| ratelimit | SUPPORT | 8 | 0 | 0 | 0 | 否 |
| rerank | RETRIEVAL | 24 | 1 | 0 | 1 | 否 |
| service | APP_SERVICE | 9 | 0 | 0 | 0 | 否 |
| tool | TOOL_ADAPTER | 101 | 3 | 39 | 15 | 否 |
| two | APP_SERVICE | 6 | 1 | 0 | 1 | 否 |
| workflow | APP_SERVICE | 152 | 1 | 6 | 12 | 否 |

## 三、控制器散点（API 入口发散，登记不搬迁）

实测 25 个控制器类分布在 13 个顶层包。它们是「角色＝API、归属包＝各自域」的双坐标，搬迁会牵动路由与既有证据件，超本轮授权，故登记为待归位项：

- `common` → 1 件
- `controller` → 2 件
- `equipment` → 1 件
- `history` → 1 件
- `hybrid` → 3 件
- `knowledge` → 8 件
- `ops` → 1 件
- `prompt` → 1 件
- `rag` → 1 件
- `rerank` → 1 件
- `tool` → 3 件
- `two` → 1 件
- `workflow` → 1 件

## 四、越层登记（冻结基线，新增即红）

### 4.1 反向层边 16 条

- AI_ORCHESTRATION(3)->APP_SERVICE(2) 边=rag->equipment x3
- AI_ORCHESTRATION(3)->APP_SERVICE(2) 边=rag->service x1
- RETRIEVAL(4)->AI_ORCHESTRATION(3) 边=hybrid->rag x8
- RETRIEVAL(4)->AI_ORCHESTRATION(3) 边=knowledge->rag x1
- RETRIEVAL(4)->APP_SERVICE(2) 边=hybrid->equipment x1
- RETRIEVAL(4)->APP_SERVICE(2) 边=knowledge->service x1
- SUPPORT(7)->DOMAIN_DATA(6) 边=common->model x1
- SUPPORT(7)->DOMAIN_DATA(6) 边=config->model x1
- SUPPORT(7)->RETRIEVAL(4) 边=access->knowledge x1
- SUPPORT(7)->RETRIEVAL(4) 边=common->knowledge x3
- TOOL_ADAPTER(5)->AI_ORCHESTRATION(3) 边=mcp->prompt x3
- TOOL_ADAPTER(5)->AI_ORCHESTRATION(3) 边=tool->rag x4
- TOOL_ADAPTER(5)->APP_SERVICE(2) 边=tool->equipment x5
- TOOL_ADAPTER(5)->APP_SERVICE(2) 边=tool->workflow x9
- TOOL_ADAPTER(5)->RETRIEVAL(4) 边=mcp->knowledge x1
- TOOL_ADAPTER(5)->RETRIEVAL(4) 边=tool->knowledge x19

### 4.2 互指包对 9 对

- access<->knowledge(1/12)
- common<->knowledge(3/28)
- common<->model(1/1)
- config<->model(1/2)
- equipment<->workflow(4/18)
- knowledge<->rag(1/8)
- knowledge<->tool(2/19)
- logging<->ops(1/2)
- tool<->workflow(9/44)

### 4.3 演练包混置

- `e2e`：运行期入边 0 条（硬门禁 G1）
- `experiment`：运行期入边 1 条（rerank->experiment x1）——重排链需要实验度量件，属层职责混置，归位需搬迁授权

## 五、本轮唯一生产代码整改（DEC-04）

- `logging/TraceIdFilter.java`：`REQUEST_ATTRIBUTE` 由 `com.zl.d01.springai.logging.REQUEST_ID` 改为 `com.zl.d80.springai.logging.REQUEST_ID`。
  - 依据：该属性键全仓<b>只写不读</b>（跨请求传播实际经 `currentTraceId()` ThreadLocal 与 MDC），改名零行为影响；引用面实测 2 处（本件＋`ObBootTest` 证据文案），后者已同步。
  - 防回潮：G4 断言 main 侧不得再出现 `com.zl.dNN`（NN≠75）字面串。
  - 未改的同类串：`db/schema-two-workflow-run.sql` 注释中的 `com.zl.d64.…`（历史事实陈述）与守卫件自斥串（`McpGenerationHygieneTest`／`RecoveryStructureTest`），均登记保留。

## 六、后续建议（均需单独授权，本轮未动）

1. 控制器归位到 `controller` 层（涉及路由与证据件）。
2. 消 7 对互指包中的 `common<->knowledge`、`access<->knowledge`（支撑层反向依赖最伤可测性）。
3. `experiment` 度量件归位到 `SUPPORT` 或独立 `EVAL` 层，解除运行期混置。
4. 为 `knowledge`／`rag`／`history`／`prompt` 等零测试包补测（本轮登记为错配事实）。
5. 测试侧 `application-test.yml` 的激活链（见配置矩阵 CL-02）与 POM 注释纠偏。
