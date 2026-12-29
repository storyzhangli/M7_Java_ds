# D76 缺陷清单（认证、授权与数据隔离）

- 批次：D76-F2-full-r2
- 生成件：`SecurityDefectRegisterTest#SD-06`（每条状态由同进程臂现算判定）
- 统计口径：登记 10 条 = OPEN 6 ＋ CLOSED 4 条
- 判定来源：AM 族（矩阵与代数）、SR 族（拒绝面与卫生）、SD 族（本件）；所有数字为当前源码/配置/DDL 现扫，未引用任何他代计数
- 处置原则：需 DDL／默认值翻转／契约收紧的一律登记不擅改；仅「承诺已写、门禁未接」类断轴在本轮修复

## 一、未闭合缺陷（OPEN）

| 编号 | 级别 | 事实 | 证据位置 | 处置建议 | 需授权 |
| --- | --- | --- | --- | --- | --- |
| DEF-01 | P0 | 默认态整套鉴权不装配：app.access.enabled 默认 false，且 AccessConfiguration 的 @ConditionalOnProperty 无 matchIfMissing | `src/main/resources/application.yml（app.access 块）；access/AccessConfiguration.java；AccessProperties.isEnabled()` | 本轮按零差异纪律不改默认值；若要让 /api/v1/** 默认受控，须用户裁决（会同时改变既有 boot 族测试前提） | 是（默认值翻转） |
| DEF-02 | P0 | 会话面无租户轴：ChatSession 与 chat_session 表只有 owner 维度，无 tenant_id/dept_id/device_id，而 two_* 业务表普遍带租户列 | `history/model/ChatSession.java；src/main/resources/db/schema-chat-history.sql；对照 db/schema-two-*.sql` | 跨租户同名 userId 可互见会话；修法需 ALTER 加列＋回填＋谓词改造，本轮只锁事实不修表 | 是（DDL 变更） |
| DEF-03 | P1 | 无身份态会话归属由客户端头决定：X-Dev-User 直接成为 owner（在册后门，供开发态使用） | `history/config/HistoryProperties.java（devUserHeader）；ChatHistoryService#resolveOwner 回退分支` | 建议增加独立开关在 enforce-admin 之外封死该头；本轮登记并锁定行为，不擅自封 | 是（行为收紧） |
| DEF-04 | P1 | 会话主链的检索段不消费 PermissionScope：走内存语料轨，文档可见域未在会话面下推 | `knowledge/KnowledgeChatOrchestrator.java；knowledge/KnowledgeRetrievalService.java；knowledge/KnowledgeCorpus.java` | 会话面当前仅有「归属隔离」没有「数据域隔离」；修法需决定 chat 轨是否并入相似度检索轨（架构级） | 是（架构改道） |
| DEF-05 | P1 | 三枚答案/检索端点需两跳以上才落到权限谓词，入口层无 require() | `rag/controller/RagController.java；hybrid/controller/HybridRagController.java；two/TwoKnowledgeRetrievalController.java#search` | 建议入口显式 AccessGuard.require() 让「无身份」在入口即拒，而非依赖下游自拒 | 是（入口加闸属新增门禁点，按最小必要留待下代） |
| DEF-06 | P2 | 七枚端点仅身份闸、无资源域判定（提示词读面 4＋工具目录 2＋embedding 模型信息 1） | `permission-matrix.md 的 FLT 行（AM-13 现算）` | 当前定性为「配置元信息非租户数据」；若模板正文含租户私有内容则须升级为范围判定 | 是（语义裁决） |

## 二、本轮闭合（CLOSED）

| 编号 | 级别 | 缺陷 | 闭合方式 | 防回潮守卫 |
| --- | --- | --- | --- | --- |
| DEF-07 | P1 | 拒绝面 javadoc 指向不存在的测试件 | 锚点改指 `SecurityBoundaryRegressionTest` | SD-06 |
| DEF-08 | P1 | 迁移 pin 三处未随代更新（跨代串前瞻、仓根代际封闭集、证据口径模块名） | 按现扫事实改正 | AB-05、G8a、SD-06 |
| DEF-09 | P1 | 冻结基线清单件未随骨架落盘，V5-G1/G2 恒红 | 以当前源码现算重建清单 | V5-G1/G2、SD-06 |
| DEF-10 | P1 | 提示词 4 枚写端点零门禁（承诺与实现分叉） | 接回既有 `AccessGuard.requireAdmin()` | AM-04/05、SD-05 |

## 三、待用户裁决（阻塞项）

| 项 | 关联缺陷 | 推荐方案 | 备选 | 影响 |
| --- | --- | --- | --- | --- |
| 是否翻转 `app.access.enabled` 默认值 | DEF-01 | 保持 false，另立开关在 boot 族开鉴权跑一轮 | 直接改 true | 改 true 会让既有 117 件测试与关闭态零差异前提全部改变 |
| 会话面补租户轴 | DEF-02 | 下代单独任务：ALTER＋回填＋谓词改造＋跨租户同名 owner 对账 | 仅加列不回填 | 需 DDL 授权，涉及历史数据 |
| 是否封死 `X-Dev-User` | DEF-03 | 加独立开关，默认沿用现状 | 直接封死 | 封死会影响开发态与既有 boot 用例 |
| chat 检索段是否并入权限轨 | DEF-04 | 本轮登记，下代评估 | 立即改道 | 改道是架构变更，牵动会话面响应结构 |
| 入口层是否为答案面显式加 require | DEF-05 | 保持下游自拒（已 fail-closed） | 入口再加一道 | 再叠一层不改变结论，只改变拒绝位置与延迟 |
| 提示词读面是否属租户数据 | DEF-06 | 维持 FLT（全局配置） | 升级为范围判定 | 若模板将含私有内容须改判据 |

## 四、路由轨身份语义（本轮判定为「不改判据」）

`RoutePrincipal.of(null, writeAdmitted)` 在身份缺席时仍保留写许可，看似缺陷，实测三重依据成立：
1. 类 javadoc 明文：`writeAdmitted` 取自 `ToolCatalog#isWriteAdmitted`，**不是自研判据**；
2. 在册测试锁定现状语义（路由入口身份与未授权族用例），改判据即破契约；
3. `RouteGate` 另有 `requiresIdentity()` 与 ROLE 闸（等价 `requireAdmin()`）构成纵深。
故本轮登记为**疑问项**（见 proj_docs 裁决清单），并以测试验证「无身份写轨确实被拒」，不制造假门禁。
