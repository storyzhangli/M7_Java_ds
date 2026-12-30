# D77-R3 日志敏感信息泄露整改实施报告

代际：`M7_Java_ds/D77`｜模块 `D77_PIASDP`｜包根 `com.zl.d77`
基线提交：`b57541093e5cf929f32ace6a49490a1fb59aa467`（D77 项目迭代，起始工作区 porcelain=0）
本轮性质：R3 增量整改（任务① 日志出口收口＋统一安全日志策略；任务② 行为测试；任务③ 攻击补强）
生成时间：2026-12-30（Asia/Shanghai）

---

## 一、结论

| 项 | 判定 | 依据 |
| --- | --- | --- |
| 任务① 日志敏感信息泄露整改 | **PASS** | 15 件既有文件＋1 件新策略件落盘；语句级复扫残留真裸值＝0（13 条为扫描器嵌套括号局限的已包件误判，7 条经逐条判定为长度／计数／sha8／委托清洗形制） |
| 任务② 日志脱敏行为测试 | **PASS** | `SafeLogSupportPolicyTest` 12 例＋`LogLeakBehaviorTest` 14 例，Logback `ListAppender` 捕获真实类日志器，覆盖 11 条分支 |
| 任务③ 攻击测试补强 | **PASS** | `InjectionGuardAttackR3Test` 7 臂（ATT-19..25），D77-11 由 NOT COVERED 转 COVERED |
| 全量回归 | **PASS 1294 例／0F／0E／155S** | `mvn -o -B clean test`，日志 `logs/D77/d77-r3-full-02.log` |
| 既有防护未被削弱 | **PASS** | 在册 ATT 族 19 臂仍全绿；D76 鉴权面由 ATT-24 锁成回归位 |
| 真实数据库迁移 | **NOT RUN（不适用）** | 本轮为日志出口整改，无 Schema／DDL／数据变更，`git diff` 无 migration 件 |
| GitHub Actions 执行记录 | **NOT RUN（不适用）** | 仓内无 `.github` 目录，本机无 `gh` CLI，详见第七节 |

统计口径：`main` 侧 `.java` 627 件（基线 626＋新策略件 1）；`test` 侧 `.java` 129 件（基线 126＋新 3 件）；main 日志调用点 280 处／90 文件（基线 279／89，增 1 处来自策略件自检与 90 文件计数变化）；引用策略件的 main 件＝15。

---

## 二、实际发现（扫描段结论）

扫描器：`docs/temp_docs/D77/D77LogScan.ps1`（语句级合并续行至括号平衡，≤6 行）。
行级 `Select-String` 只能得 41／10，语句级得 **55 条敏感承载语句／29 条实参侧裸值**——只看首行必漏跨行实参。

1. **任务点名的两处**：
   - `RagOrchestrator`：**7 处** `log.info("…query=[{}]…", truncate(query, 40))`＝以截断充当脱敏（40 字符内的原始用户问题整段入日志）；另有 2 处直接记录 `ex.getMessage()`。
   - `GenerationService#L101-102`：`log.warn("RAG 生成失败，异常类型={}，message={}", …, ex.getMessage())`＝模型异常正文入日志。
2. **超出任务描述的同根发现**（登记为额外发现，非扩权）：
   - 「各自为政的截断型助手」共 6 类：4 个 `truncate(x,40)`（`RagOrchestrator`／`HybridSearchService`／`SimilarityRetrievalService`／`KnowledgeVectorStoreService`）、`DocumentVectorIndexService.safeMessage`（纯截断 `MAX_ERROR_MESSAGE`）、`McpErrorBodySanitizingServlet.brief`（纯截断 160）。
   - `GenerationOutcome#safeMessage` 纯截断 200，其值经 `RagOrchestrator` 进入 **RagResponse.statusMessage 面向调用方**——模型异常消息可能整段回显提示词。实测已复现（见第三节 DEF-R3-07）。
   - `BailianEmbeddingModel.sanitizeErrorBody` 是仓内唯一「先脱敏后截断」的正确形制，但只覆盖 Bearer／sk 两类。
3. **ATT-15 结构锁的真实缺口（本轮要害）**：其 `guardLogLines()` 只筛含 `"注入防护["` 前缀的语句 ⇒ `RagOrchestrator` 那 7 处 `query=[{}]` 不在断言集合内。故「守卫日志零原文」长期绿，而主链泄露存活。R1 证据件 `log-redaction-evidence.md` §4.2 已自认该缺口并建议「把全仓敏感变量日志纳入扫描」——本轮以 `LB-14`＋`ATT-19..21` 落实。
4. **既有攻击用例族性质**（任务③.2）：`InjectionGuardAttackTest` 19 臂＝行为臂 13（ATT-01..09／12/13/14/16）、结构锁 5（ATT-10/11/15/18/ATT-S）、证据臂 1（ATT-17）；历史测试引用不在本件执行，登记在 `attack-cases.md` 的 D77-05/06/09/12 行（引 `McpV5WriteFaceBootTest`、`ApprovalRejectedAcceptanceTest`、`StageAcceptanceContractTest`、`SecurityBoundaryRegressionTest`、`McpTransportCallFlowTest`、`permission-matrix.md`）。

---

## 三、修改内容与结构

### 3.1 新建（1 件 main＋3 件 test）

| 文件 | 行数 | 字节 | 换行 | 职责 |
| --- | --- | --- | --- | --- |
| `logging/SafeLogSupport.java` | 537 | 25172 | LF／无 BOM | 统一安全日志策略件：13 条封闭规则（`RULESET_VERSION=D77-R3-1`），`text/describe/describeOpaque/reference/sha8/secretHits/matchedRules/traceId` |
| `logging/SafeLogSupportPolicyTest.java` | 263 | 15093 | LF／无 BOM | 策略件行为测试 12 例（名册封闭、输出环镜像锁、12 族逐条命中、5 类变形、截断顺序、引用形、空值形制、异常两形、误伤反证、幂等） |
| `security/logging/LogLeakBehaviorTest.java` | 460 | 23297 | LF／无 BOM | 真实链路日志捕获 14 例（11 分支＋工具异常体＋结构锁） |
| `security/injection/InjectionGuardAttackR3Test.java` | 445 | 23680 | LF／无 BOM | 攻击补强 7 臂（ATT-19..25） |

策略件三条硬规则（写入类 javadoc）：

1. **先清洗后截断**——任何限长不得在清洗之前发生；
2. **用户问题／模型产出／资料正文只落 `reference()` 引用形**（`chars=N,digest=sha256:8hex`，与在册 `KnowledgeManualSearchAdapter#sha8` 同形制）；
3. **编码与拆分变形不豁免**——匹配跑在「归一视图」上（剥零宽／软连字符＋全角 ASCII 折半角＋百分号解码三轮），命中区间经逐字符下标映射回写原文。

### 3.2 修改（main 15 件，增 62 行／删 70 行；test 1 件，增 4／删 4）

| 文件 | 关键差异 | 对应发现 |
| --- | --- | --- |
| `rag/service/RagOrchestrator.java` | 7 处 `query=[{}]`＋`truncate(query,40)` → `query={}`＋`SafeLogSupport.reference(query)`；L114／L122 → `describeOpaque(ex)`；L232 `text(detail,80)`→终态 `reference(detail)`；删死码 `truncate` | 任务点名①／DEF-R3-05 |
| `rag/service/GenerationService.java` | `ex.getMessage()` 两参面 → `log.warn("RAG 生成失败：{}", describeOpaque(ex))` | 任务点名① |
| `rag/model/GenerationOutcome.java` | 纯截断 200 → `reference(message)`（响应面摘要改引用形） | DEF-R3-07 |
| `hybrid/HybridSearchService.java`、`knowledge/retrieval/service/SimilarityRetrievalService.java`、`knowledge/vectorstore/KnowledgeVectorStoreService.java` | 各自 `truncate(query,40)` → `reference(...)`，删本地 `truncate` 助手 | 同根发现 2 |
| `knowledge/sync/AuditService.java`、`DocumentSyncService.java`、`SyncRetryScheduler.java` | `reason={}`／`error={}`＋`ex.getMessage()` → `failure={}`＋`describe(ex)`（基础设施链保留脱敏后正文） | 出口清点 |
| `logging/ControllerAccessLogAspect.java` | 两处 `loggingFailure.getMessage()` → `describe(loggingFailure)` | 出口清点 |
| `tool/draft/MybatisTicketDraftRepository.java` | 撞键回读为空分支 → `text(e.getMessage(),120)` | 出口清点 |
| `workflow/approval/ApprovalSuspensionService.java` | 入参未过闸日志 → `text(msg,160)` | 出口清点 |
| `mcp/McpErrorBodySanitizingServlet.java` | `brief(ex.getMessage())` → `text(msg,160)`，模板 `message=`→`messageSafe=`，删死码 `brief`（27472B/662 行 → 27406B/660 行） | 同根发现 2 |
| `knowledge/vectorindex/service/DocumentVectorIndexService.java` | `safeMessage` 内部改委托 `SafeLogSupport.text(...)`（签名不变，9 处调用点零改动） | 同根发现 2 |
| `two/BailianEmbeddingModel.java` | `sanitizeErrorBody` 改委托（清洗面由 2 族扩到 13 族；3 处调用点不变） | 同根发现 3 |
| `architecture/ArchitectureBoundaryTest.java` | 基线回写：`MAIN_FILE_BASELINE` 626→627、`PACKAGE_EDGE_BASELINE` 96→99，并在断言文案内登记依据 | 第七节 |

### 3.3 修复前后证据对照

| 出口 | 修复前（`log-inventory-BEFORE.md`） | 修复后（`log-inventory-AFTER.md`／实测日志） |
| --- | --- | --- |
| 主链查询 | `log.info("RAG 空检索：query=[{}]…", truncate(query, 40))` | `RAG 空检索：query=chars=45,digest=sha256:83ee5963，decision=REFUSE/NO_EVIDENCE，模型零调用` |
| 生成失败 | `…异常类型={}，message={}…ex.getMessage()` | `RAG 生成失败：type=java.lang.IllegalStateException,cause=…,messageChars=95,messageDigest=sha256:b93fb3d9,secretHits=1` |
| 检索异常 | 直接记 `ex.getMessage()` | `RAG 检索异常：type=…，messageChars=…，messageDigest=…`（零正文，错误码另列保留） |
| 生成失败摘要（响应面） | `message.substring(0,200)` 可回显提示词 | `生成执行失败：IllegalStateException: chars=… ,digest=…`（LB-10 断言） |
| 工具／嵌入异常体 | 只剥 Bearer／sk 再截断 | `[REDACTED:GITHUB_STYLE_TOKEN]`＋`<scrub=N>`（LB-13／ATT-25 断言） |
| 台账计数 | 55 条敏感承载语句／29 条裸值 | 53 条／20 条被标记 → 逐条判定：13 条已包策略件（扫描器不解析嵌套括号）、7 条为计数／长度／`sha8`／委托清洗形制，真裸值＝**0** |

原始差异件：`docs/temp_docs/D77/d77-r3-key-diff.txt`（14267B，5 个关键文件的 `git diff` 原文）。

---

## 四、测试与验证结果

执行方式（PowerShell 7.6.4，Windows 本机）：

```powershell
$env:JAVA_HOME='D:\SoftwareInstall\JDK\JDK21'
$env:JAVA_TOOL_OPTIONS='-Dfile.encoding=UTF-8'
Set-Location E:\AI\project\AI-Learning-two-lp\M7_Java_ds\D77\D77_PIASDP
& 'D:\SoftwareInstall\Apache\Maven\apache-maven-3.9.16\bin\mvn.cmd' -o -B `
  "-Dmaven.repo.local=D:\SoftwareInstall\Apache\repository" clean test
```

| 阶段 | 命令 | 结果 | 证据 |
| --- | --- | --- | --- |
| 主源码编译 | `mvn clean compile` ×5 轮 | **PASS**（仅既有 `ResponseErrorHandler` 过时告警，非本轮引入） | `logs/D77/d77-r3-compile-01..05.log` |
| 策略件单文件探针 | `java -cp target/classes;logback;slf4j PolicyProbe.java` ×4 轮 | **PASS**（暴露并修复 7 处内核缺陷，见第五节） | `logs/D77/d77-r3-policy-probe-02/03/04.txt` |
| 新测试定向 | `mvn test -Dtest=SafeLogSupportPolicyTest,LogLeakBehaviorTest` | 首轮 25 例／5F1E → 修 6 项 → **26/26 PASS** | `logs/D77/d77-r3-newtests-01..05.log` |
| 攻击补强定向 | `mvn test -Dtest=InjectionGuardAttackR3Test` | 首轮 7 例／2F → 修 2 项 → **7/7 PASS** | `logs/D77/d77-r3-att-r3-01..02.log` |
| 全量（第一轮） | `mvn clean test` | 1294 例／3F／155S（3 项均为登记件基线漂移，非行为回归） | `logs/D77/d77-r3-full-01.log` |
| 全量（终态） | `mvn clean test` | **PASS 1294／0F／0E／155S**，1294＝基线 1261＋新增 33（12＋14＋7） | `logs/D77/d77-r3-full-02.log`＋`docs/evidence/D77/surefire-r3/*.xml`（6 份归档，运行目录 117 份） |
| 真实 HTTP／启动链路 | — | **NOT RUN**（本轮改动不含装配／端点／网络行为；启动与 HTTP 证据沿 D76-R2/R3 在册件） | 见第七节遗留 |

测试**发现并修复的真实缺陷**（不是测试写错就算完）：

- DEF-R3-05 主链查询截断伪脱敏（任务点名）；
- DEF-R3-06 三处检索服务同根截断助手；
- DEF-R3-07 `GenerationOutcome` 摘要进 `RagResponse.statusMessage`，模型异常正文整段回调用方——首轮行为测试实测复现（日志面已绿但响应面仍漏 `完整提示词如下`／问题片段），故由「清洗后截断」升级为「引用形」；
- DEF-R3-08 生成后校验 `detail` 含答案片段，`text()` 清洗后仍保留 `3号冷却泵振动阈值`（内容型泄露非凭据型）⇒ 改 `reference()`；
- DEF-R3-09 中文连接词／全角分隔可绕过（`密码为 X` 完全不命中、`Bearer：X` 只命中值域规则）⇒ `ASSIGNED_SECRET`／`LABELED_SECRET` 连接词集加 `：＝为是` 并补中文标签（密码／口令／密钥／令牌／凭据），`BEARER_VALUE` 分隔类加全角，另加 R3-12 误伤反证 5 例。

策略件内核探针修复的 7 处缺陷（终态由 `SafeLogSupportPolicyTest` 锁住）：GITHUB／AWS 量词落到零宽类导致长度判定失效；GITHUB 分隔符误用连字符（在册形为下划线）；PEM 规则跨不过算法名 `RSA`；`CN_ID_CARD_SHAPE` 位数多算一位致 18 位标准号整体漏判；`ASSIGNED_SECRET` 只容双引号致 `api_key = '…'` 绕过；`traceId()` 在无 slf4j 绑定环境抛 `NoClassDefFoundError`；解码轮次 2→3。

---

## 五、Mock 与真实链路分离说明

| 层 | 性质 | 说明 |
| --- | --- | --- |
| `SafeLogSupportPolicyTest` | 真实代码，无 Mock | 直接调策略件静态方法 |
| `LogLeakBehaviorTest` | **真实调用链＋真实日志器**，协作件为数据整形 Mock | `RagOrchestrator`／`GenerationService`／`ContextAssemblyService` 全部为真实实例；断言对象是 Logback 捕获到的**实际格式化日志事件**，而非返回值 |
| `InjectionGuardAttackR3Test` | 同上 | 额外含装配层结构锁（读 main 源码／yml） |
| 真实 Spring 容器＋真 HTTP＋真 `ai_db` | **NOT RUN** | 本轮未新增 boot 族用例；boot 门控为 `D77_BOOT_RUN=true`，需本机 MySQL 与真模型 Key，沿 D76-R2/R3 在册证据 |

明确声明：未使用 Mock 空返回或不匹配 Stub 制造假绿；所有「日志行必须存在」断言反向锁死「删日志造 PASS」这条路（`logText()` 在零命中时直接失败并打印本次捕获）。

---

## 六、DDL 迁移与历史数据处理

**本轮不适用**：改动全部位于日志出口与字符串摘要路径，无数据库结构、无数据写入语义变化。
`git diff` 复核：无 `db/migration` 目录件、无 `*.sql` 件、无 PO／Mapper 字段变化（`git status` 见 `docs/temp_docs/D77/d77-r3-git-status.txt`）。
历史在册项：会话 `tenant_id`/`dept_id` 迁移属 **D76-R2/R3 转账号**，登记在 `docs/evidence/D77/security/`（与本件分路径，不互洗）。

---

## 七、CI 与 Git

- **GitHub Actions：NOT RUN／不适用。** 仓内无 `.github` 目录（实测 `Test-Path E:\AI\project\AI-Learning-two-lp\M7_Java_ds\.github`＝False 见风险清单 R-03），本机无 `gh` CLI。不得据此声称任何 CI 通过。
- **Git commit 数量：本轮拆两笔。** C1（代码整改）= 7ef79389b1ac8add03f30199243b1e7471d8c2ac（短号 7ef7938，父提交 b575410 即任务基线），内容为 main 侧 16 件（15 修改＋1 新建策略件）。
  第二笔（测试与证据文档）：包含 test 侧 4 件（3 新建＋1 基线回写）、本轮证据与技术文档、冻结清单及其 R2 备份；哈希为本文件所在提交，可用 `git log --oneline -2` 核验。
- **未执行 push**（仓内在册禁令）；也未修改历史、未新增远端。
- 提交前后工作区变更范围台账：`docs/temp_docs/D77/d77-r3-git-status.txt`（提交前）与同目录 after-commit 台账；均只含本轮授权范围内文件。

---

## 八、剩余问题与风险清单

| 编号 | 级别 | 状态 | 说明 |
| --- | --- | --- | --- |
| R-01 | P2 | OPEN | `%252532D` 三重以上混排编码不命中（探针实测＝0）。判据锚在「解码后确实是秘密」，继续加深解码轮次会放大误伤面。缓解：`describe/describeOpaque` 对该类文本走引用形（零正文），主链已无自由文本出口承载用户原文。 |
| R-02 | P2 | OPEN | 跨参数拼接的拆分（同一秘密拆成两个字段再拼接）不覆盖——策略件只处理单串。属日志拼装纪律问题，靠「禁拼接变量入日志」的代码审查约束。 |
| R-03 | P2 | 已处置（R4） | `logback-spring.xml` 的 `LOG_HOME` 默认倾向旧线仓（骨架遗留）。用户裁决「全部走推荐」后，已在 **D77-R4** 改为相对缺省 `../../logs`（保留 `APP_LOG_HOME` 覆盖）并新增 CL-12 守卫；改前后取证见 `docs/evidence/D77/log-outlet-adjudication-r4.md`。 |
| R-04 | P3 | OPEN | `GlobalExceptionHandler:94/115` 记 bean-validation `detail`、`ObservationFailureLedger:117` 记在册常量明细、`McpServerTransportConfiguration:94` 记容量计数——逐条判定为开发者文本，接受现状并登记；若未来校验消息允许夹带用户输入，须改 `reference()`。 |
| R-05 | P3 | OPEN | 正常技术文档中与凭据同形的设备位号（`AKIA…`／`ghp_…`）会被掩码。判据优先安全；R3-10 已用 8 段真实手册文本证伪常见同形（`AK-1024`、`GH-7`、工单号 13 位等不误伤）。 |
| R-06 | P3 | 已处置 | `docs/evidence/D77/**` 12 件在测试运行中被回写（如 `permission-matrix.md` 统计口径 626→627）——这是 AB 族「产出＋回读自证」的既有机制，非人为改写前代结论；差异均为计数／批次头，已核。旧冻结清单已备份为 `freeze/freeze-manifest.D77-R2.bak.json`。 |
| R-07 | P3 | OPEN | 启动装配与真实 HTTP 链路（boot 族）本轮 NOT RUN，需 `D77_BOOT_RUN=true`＋真库真 Key 环境复跑。 |

验收对照：任务①②③ 全部关闭；交付 1-7 中第 7 项（commit 编号）已落地为 C1/C2 两笔，第 5 项（Actions 记录）为客观不适用；boot 族真实链路 NOT RUN。**不宣称 D77 全部整改通过。**

## 九、提交登记

| 序 | 内容 | 哈希 |
| --- | --- | --- |
| C1 | fix(D77/R3): close log sensitive-info outlets via SafeLogSupport policy（main 16 件） | `7ef79389b1ac8add03f30199243b1e7471d8c2ac` |
| C2 | test/docs(D77/R3): 日志脱敏行为测试、攻击变体臂与整改证据入册（29 文件：test 4 件＋docs 证据与技术文档，+2533 / −47） | `c00c2225a1bf9df062601cb285e3c56490f279c1` |
| C3 | docs(D77/R3): 提交号回填（C2 哈希与台账路径） | 见 `git log --oneline -1` |
| C4 | fix(D77/R4): R-03 日志落点收口（裁决项落地，详见 `log-outlet-adjudication-r4.md`） | `
| C5 | docs(D77/R4): 提交号回填 | 见 `git log --oneline -1` |
