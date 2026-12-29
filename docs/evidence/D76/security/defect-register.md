# D76 缺陷清单（认证、授权与数据隔离）

- 批次：D76-R2-full-r2
- 生成件：`SecurityDefectRegisterTest#SD-06`（每条状态由同进程臂现算判定）
- 统计口径：登记 15 条 = OPEN 4 ＋ CLOSED 11 条
- 判定来源：AM 族（矩阵与代数）、SR 族（拒绝面与卫生）、SD 族（本件）；所有数字为当前源码/配置/DDL 现扫，未引用任何他代计数
- 处置原则：R1 口径为「需 DDL／默认值翻转／契约收紧一律登记不擅改」；R2 起该口径按用户本轮授权收窄——仅 DEF-01（默认值翻转）与 DEF-02（可空叠加列 DDL）两项已获明确授权并落地，其余仍需授权的一律保留 OPEN，不得借整改之名扩大授权面

## 一、未闭合缺陷（OPEN）

| 编号 | 级别 | 事实 | 证据位置 | 处置建议 | 需授权 |
| --- | --- | --- | --- | --- | --- |
| DEF-11 | P1 | 历史会话无法可靠归属：真实库 ai_db 的 chat_session 实测 2604 行（owner 分布 ut-default 2488／userA 28／adminT1 24／userB 24／userC 24／dev-user 11／TEST-U-USER-A 4／TEST-U-USER-B 1），而唯一在册的可信归属来源 two_auth_principal 实测 0 行；按 owner 名推断租户无任何在册证据 | `docs/temp_docs/D76/r2-probe-D-db-baseline.txt（现算行数与 owner 分布）；db/migration/D76-R2-02-chat-session-backfill.sql 的探测段与对账段` | 按用户硬约束「无法可靠确认归属的历史数据不得默认放行」执行 fail-closed：列可空、NULL＝未归属、读取一律拒；回填只承认两类证据（凭据表唯一映射、人工决策登记表 chat_session_tenant_backfill_map）；匿名池 ut-default/dev-user 明确不回填。备选处置（人工登记表逐条归属、或授权一次性清理）待用户裁决 | 是（历史数据归属或清理均需另行授权） |
| DEF-12 | P2 | 提示词面 GLOBAL_CONFIG 定性的结构性缺口：prompt_template 全链（主表＋版本＋角色绑定）实测无租户列，故本轮只能封匿名枚举，无法做行级隔离——任一带身份的主体都可读到全部模板正文，而正文会进入模型系统提示词 | `src/main/resources/db/schema-prompt-template.sql（零租户轴，SD-05 现算对账）；PromptTemplateController 类 javadoc 的定性前提` | 本轮不做加列（DDL 未授权，且需先裁决「模板是否允许租户私有化」这一产品语义）；已在 SD-05 落双向防漂移锁：schema 一旦出现租户列而读面未升级判据即红 | 是（DDL 变更＋语义裁决） |
| DEF-13 | P1 | 默认启用带来的可用性反转：鉴权总开关默认改为 true 后，真实库无在册凭据（two_auth_principal 平时为 0 行），开启态下所有 /api/v1/** 直接 AUTH_REQUIRED／AUTH_INVALID；本机既有依赖 dev 头或关闭态的联调前提被改变 | `AccessAssemblyGuard（R2-01/R2-04）；db/migration/D76-R2-03-dev-principal-template.sql；实测在册 17 枚 *BootTest 已全部显式声明 access 取值（14 枚 false ＋ 3 枚 true；R2 前 WorkflowRunBootTest 与 WorkflowStateBootTest 为未显式，继承默认值，本代补为显式 false）；docs/evidence/D76/security/r2-boot-http-evidence.md（SR2-B02 现测：不设任何键时 enabled=true 且匿名 8 枚端点全拒）` | R2 已把三条通道走通并取证：① 应急降级＝显式 APP_ACCESS_ENABLED=false（非强制档仅 WARN，R2-04）；② 真实链路＝D76-R2-03 形制登记 d76-r2-* 合成凭据，SR2-B03 已跑通可信身份正向面与跨租户拒绝面并按前缀清理归零；③ boot 件取值显式化已完成。仍开放部分：日常联调与生产的凭据发放、撤销与降级审批属运维裁决，不在本代擅设 | 是（凭据发放策略与生产降级审批需用户／运维裁决） |
| DEF-14 | P2 | 拒绝事件不可审计：在册设计的 d76_admin_audit 落库对账在真实库实测表不存在，越权/拒绝仅有应用日志，无持久化审计面（R1 结转 NOT RUN 项，本轮仍未转 PASS） | `r2-probe-D-db-baseline.txt（表存在性探测：two_vector_store／d76_admin_audit 均不存在）；docs/evidence/D76/security/security-test-results.md 的 R1 NOT RUN 清单` | 本代不落审计表（建表属 DDL，需授权）；已在交付报告中作为 NOT RUN 如实保留，不以 Mock 断言冒充真实链路 | 是（DDL 变更） |

## 二、已闭合（CLOSED，由 REGISTER 现算渲染）

| 编号 | 级别 | 缺陷事实与整改 | 处置说明 | 防回潮证据锚点 |
| --- | --- | --- | --- | --- |
| DEF-01 | P0 | R1 事实：默认态整套鉴权不装配（app.access.enabled 默认 false，装配条件无 matchIfMissing）。R2 整改：主配置默认值翻为 ${APP_ACCESS_ENABLED:true}，并新增不受该开关条件化的 AccessAssemblyGuard（生产档强制启用、开启态下开发身份入口必须关闭、dev-user 与鉴权关闭的组合直接拒启动） | 默认值翻转属「重新冻结」而非放宽：已同步 ConfigLayeringTest 的 MUST_BE_FALSE／ENV_BOOLEAN_TRUE 集合并在证据写明理由；字段兜底刻意保持 false 以与条件注解「键缺失＝不装配」同语义 | `src/main/resources/application.yml（app.access 块＋三档策略注释）；access/AccessAssemblyGuard.java（R2-01..R2-04）；AccessProperties.getRequiredProfiles()；由 SD-02／SR-04／SecurityRemediationR2Test 的 SR2-01 现算锁定` |
| DEF-02 | P0 | R1 事实：会话面无租户轴（chat_session 只有 owner）。R2 整改：chat_session/chat_message 双表加 tenant_id/dept_id（可空）＋租户复合索引；会话读写、父行锁、取号、分页、上下文窗口、消息分页全部带可信租户条件；PO↔领域双向映射补齐；租户值只承认可信上下文或开发态服务端常量 | 语义取「NULL＝未归属＝读取一律拒绝」，不做 NOT NULL 收紧（收紧不可逆且会把历史行永久封死）；历史行归属问题另立 DEF-11，本项只关闭「新写入无租户」「读取不校验租户」两个缺陷面 | `history/ChatHistoryService.java（trustedTenant／requireSessionTenant／各读位点条件）；db/schema-chat-history.sql；db/migration/D76-R2-01-chat-session-tenant.sql；由 AM-08／SD-03／SR2-02 锁定` |
| DEF-03 | P1 | R1 事实：无身份态会话归属由客户端 X-Dev-User 决定，且缺身份时回退 defaultOwner。R2 整改：删除 defaultOwner 字段与 default-owner 配置键；新增独立开关 app.ai.history.dev-user-enabled（默认 false）；无可信身份即抛带 AUTH_REQUIRED 的拒绝；开启态租户/部门取服务端常量 dev-tenant/dev-dept | 拒绝文案与「会话不存在」同型，不因是否带头而区分（防枚举）；异常沿用既有 4001 通道，未在 access 包外新增异常类型（避免新增层间边） | `history/config/HistoryProperties.java；ChatHistoryService#currentActor/#resolveOwner/#validateDevUser；application.yml（app.ai.history 块）；AccessAssemblyGuard R2-02（生产禁开）；由 AM-07／SD-04／SR2-03 锁定` |
| DEF-04 | P1 | R1 事实：会话主链走内存语料轨且不消费 PermissionScope，未授权语料可进模型上下文与引用。R2 整改：KnowledgeChatOrchestrator 在检索前构造 ScopeFilter（Policy＋AttributionReader），chat/stream 改调带谓词重载；谓词在评分/排序/截断之前生效；归属判定复用工具轨同一 KnowledgeDocumentAttributionReader；被剔除条数入观测面 | 与工具轨的有意差异：chat 轨在归属端口缺席时 fail-closed 拒全部（工具轨 port==null 是在册 fixture 放行档）；理由是会话面默认无端口 Bean（ToolAssemblyConfiguration 受 app.tool.enabled=false 约束），放行等于把 DEF-04 改回原状 | `knowledge/KnowledgeChatOrchestrator.java（currentScopeFilter／decide／dropped）；KnowledgeRetrievalService#search(String,Predicate)；由 SD-04／SR2-04 与 KnowledgeCorpusPermissionTest 行为臂锁定` |
| DEF-05 | P1 | R1 事实：rag/hybrid/two 三枚答案与检索端点需两跳以上才落到权限谓词，入口层无 require()。R2 整改：三枚入口补 AccessGuard.require()（ObjectProvider＋bean 缺席即拒），下游 vectorFilterOp／scopeFor 判据逐条保留未动 | 入口加闸是叠加不是替代：加闸后仍是「入口拒匿名 + 下游拒越权数据域」双层，纵深不减 | `rag/controller/RagController.java；hybrid/controller/HybridRagController.java；two/TwoKnowledgeRetrievalController.java；权限矩阵对应行 mode 由 SVC2 改 CTRL（AM-05 现算对账）；由 SD-07／SR2-05 锁定` |
| DEF-06 | P2 | R1 事实：提示词读 4＋工具目录 2＋embedding 模型信息 1 共 7 枚端点仅身份闸、无资源属性定性。R2 整改：显式定性 prompt 读面＝GLOBAL_CONFIG、工具目录＝GLOBAL_CAPABILITY、模型元信息＝GLOBAL_OPS_METADATA，三类均为全局/租户级共享资源⇒不适用行级过滤，但一律补入口 require() 取消匿名可读；并写下 schema 出现租户列⇔读面必须升级判据的防漂移双向锁 | 结构性缺口的真实边界：GLOBAL_CONFIG 定性的成立前提是 prompt_template 全链零租户列（实测）；一旦内容开始承载租户私有数据，本项结论失效，见 DEF-12 | `prompt/PromptTemplateController.java（类 javadoc＋requireIdentityForRead）；tool/web/ToolCatalogController.java；knowledge/embedding/EmbeddingController.java；由 SD-05／SD-07／SR2-06 锁定` |
| DEF-07 | P1 | 断轴证据引用：AuthContextFilter javadoc 声称由 AuthContextFilterRejectSplitTest 锁定三处双锁，而该测试件在全仓不存在 | 本轮把锚点改指真实在册的 SecurityBoundaryRegressionTest，并由 SR-02/03/08 实际取证 | `access/AuthContextFilter.java（MCP 端点判定注释）；本仓 Get-ChildItem 零命中` |
| DEF-08 | P1 | 迁移 pin 未随代更新：跨代串负向前瞻仍排除上一代编号；仓根代际封闭集合漏登本仓上一代；架构图证据口径的模块名字面量错误 | 基线实测三臂恒红（AB-05 与 G8a 两臂），本轮按现扫事实改为排除本代、集合含上一代、模块名改正 | `architecture/LayerModel.java；mcp/McpGenerationHygieneTest.java；architecture/ArchitectureBoundaryTest.java` |
| DEF-09 | P1 | 骨架迁移未带冻结基线：守卫件读取 docs/evidence/D76/freeze/freeze-manifest.json，但该清单件未随迁移落盘，V5-G1/G2 两臂结构性判红 | 本轮以当前源码现算重建本仓清单（15 件指纹＋9 枚暴露工具），未删除也未放宽守卫 | `mcp/McpV5FreezeGuardTest.java；docs/evidence/D76/freeze/freeze-manifest.json（本轮生成前不存在）` |
| DEF-10 | P1 | 提示词写面零门禁：4 枚写端点（POST/PUT/PATCH/DELETE）无任何身份判定，而该类 javadoc 自 D15 起即承诺「接入鉴权后统一加拦截」 | 本轮接回既有 AccessGuard.requireAdmin()（ObjectProvider＋私有门禁件，形制照 TicketApprovalController），关闭态 bean 缺席＝零差异 | `prompt/PromptTemplateController.java（基线扫描：方法体判据为空）` |
| DEF-15 | P1 | R2 取证形制缺陷（自抓并已修）：SR2-B01 首两轮用 SpringApplicationBuilder.properties(...) 注入 app.access.enabled=false，该形制落进 defaultProperties，优先级低于打包内 application.yml，装配诊断实测 enabled(raw)=true 且闸件 bean（accessAssemblyGuard）确已在册——即「prod 档关闭鉴权」这一场景当时根本没被关掉，拒绝面无法取证；若只跑单元层（SR2-01 十三行真值表）与结构族（SD-02 行首注解判定），会误判 DEF-01 已被真实验证 | 修复＝取证注入改为命令行形制（优先级高于配置文件，且与真实部署 java -jar app.jar --app.access.enabled=false 同形制），并把属性优先级事实与实测值写进 baseArgs javadoc，防下代退回 properties(...)。本项还纠偏一处误诊：首轮曾怀疑闸件被 @ConditionalOnProperty 条件化，经源码与写入轨迹双向核查该注解从未落进本件（「摘除」编辑实为无操作），故只登记取证形制缺陷、不虚构代码缺陷。结论分层已固化：属性优先级与真实装配只能由真容器给出，单元与结构族均测不到 | `logs/D76/R2-boot-1.log 与 logs/D76/R2-boot-3.log（两次 SR2-B01 失败原文）；logs/D76/R2-boot-probe.log（决定性诊断：activeProfiles=[prod]｜required-profiles=prod｜enabled(raw)=true｜guardBeans=[accessAssemblyGuard]）；AccessAssemblyR2BootTest#baseArgs 的形制注释；docs/evidence/D76/security/r2-boot-http-evidence.md（改用 --key=value 命令行形制后 SR2-B01 PASS，异常链含 R2-01）` |

## 三、R2 之后仍开放的用户裁决项

| 项 | 关联缺陷 | 已采推荐（用户默许推荐案） | 备选 | 影响 |
| --- | --- | --- | --- | --- |
| 历史 2604 行未归属会话如何处置 | DEF-11 | 保持 fail-closed（NULL＝拒读），需找回的会话由人工逐条写入 chat_session_tenant_backfill_map 后再回填 | 授权一次性清理匿名池（ut-default／dev-user） | 不裁决则历史会话在任何租户视图中持续不可见 |
| 是否给 prompt_template 加租户列 | DEF-12 | 本轮不加：先裁决「模板是否允许租户私有化」；已落双向防漂移锁 | 加列并迁移 26 行 | 不加则任一持身份主体可读全部模板正文（正文进系统提示词） |
| 是否建 d76_admin_audit 拒绝审计表 | DEF-14 | 下代建表；本轮如实保留 NOT RUN，不以 Mock 断言冒充持久化审计 | 以应用日志替代 | 不建表则越权／拒绝事件无法事后对账 |
| 生产发布参数如何固定 | DEF-01／DEF-13 | 双证部署：SPRING_PROFILES_ACTIVE=prod ＋ APP_ACCESS_ENABLED=true；required-profiles 刻意不挂环境变量占位符，防一个变量解除强制面 | 依赖默认值不设 profile | 显式把 enabled 置 false 会被启动闸拒启动，这是设计而非故障 |
| 本机／CI 联调如何取身份 | DEF-13 | 用 D76-R2-03 模板登记 d76-r2-* 合成凭据，验收后按前缀 DELETE（SR2-B03 即此形制，实测归零） | 常驻开发凭据（不推荐） | 无凭据则开启态全部 /api/v1/** 为 AUTH_REQUIRED，属预期行为 |

## 四、路由轨身份语义（本轮判定为「不改判据」）

`RoutePrincipal.of(null, writeAdmitted)` 在身份缺席时仍保留写许可，看似缺陷，实测三重依据成立：
1. 类 javadoc 明文：`writeAdmitted` 取自 `ToolCatalog#isWriteAdmitted`，**不是自研判据**；
2. 在册测试锁定现状语义（路由入口身份与未授权族用例），改判据即破契约；
3. `RouteGate` 另有 `requiresIdentity()` 与 ROLE 闸（等价 `requireAdmin()`）构成纵深。
故本轮登记为**疑问项**（见 proj_docs 裁决清单），并以测试验证「无身份写轨确实被拒」，不制造假门禁。
