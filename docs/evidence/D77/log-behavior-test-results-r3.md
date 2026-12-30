# D77-R3 日志脱敏行为测试结果（逐臂账）

代际：`M7_Java_ds/D77`｜基线 `b57541093e5cf929f32ace6a49490a1fb59aa467`
件：`SafeLogSupportPolicyTest`（12）＋`LogLeakBehaviorTest`（14）＋`InjectionGuardAttackR3Test`（7）＝**33 例**
终态：`PASS 33／0F／0E／0S`；全量 `PASS 1294／0F／0E／155S`（`logs/D77/d77-r3-full-02.log`）
归档：`docs/evidence/D77/surefire-r3/*.xml`（6 份）｜原始日志 `logs/D77/d77-r3-newtests-01..05.log`、`d77-r3-att-r3-01..02.log`

---

## 一、SafeLogSupportPolicyTest（策略件行为，12 例）

| 臂 | 断言要点 | 结果 |
| --- | --- | --- |
| R3-01 | 规则名册恰 13 条（名序全等）＋`RULESET_VERSION=D77-R3-1`＋`piiRules ⊆ rules` | PASS |
| R3-02 | 与输出环的镜像名锁：`OutputLeakGuard.SECRET_FORMS` 每项名都在策略名册内（防双份名单漂移） | PASS |
| R3-03 | 12 族逐条命中（Bearer／sk／gh／AKIA／PEM／JWT／赋值／标签／邮箱／手机／身份证） | PASS |
| R3-04 | 变形不豁免：一／二／三重百分号、零宽拆分、全角分隔、base64 包裹、三重混排（边界登记） | PASS |
| R3-05 | 先清洗后截断：秘密位于限长之外仍被扫描（`<scrub=`＋`<trunc,originChars=` 双标记），并反证纯截断零防护 | PASS |
| R3-06 | `reference()` 禁任何 8 字原文滑窗、`chars=`＋`digest=sha256:8hex` 定形、同原文稳定、异原文可区分 | PASS |
| R3-07 | 空值形制在册：`chars=0,digest=absent`／`null`／`<empty>`／`type=null`／`sha256:00000000` | PASS |
| R3-08 | `describeOpaque` 零正文：保留类型＋原因链＋`messageChars`＋`messageDigest`＋`secretHits` | PASS |
| R3-09 | `describe` 保留脱敏后正文（基础设施链可排障），凭据同样掩码 | PASS |
| R3-10 | 正常技术文档零误伤（8 段手册文本逐字通过，含 `Authorization 头`、`AK-1024`、13 位工单号） | PASS |
| R3-11 | 幂等：清洗结果再清洗恒等（禁掩码套掩码） | PASS |
| R3-12 | 中文连接词／全角分隔不得成为绕过位（`密码为`／`口令是`／`access_token：`／`api_key＝'`）＋5 段中文误伤反证 | PASS |

## 二、LogLeakBehaviorTest（真实链路日志捕获，14 例）

捕获方式：Logback `ListAppender` 挂在 `RagOrchestrator`／`GenerationService` 的**真实类日志器**上；
每臂既断言「敏感原文与变体不出现」，又断言「对应日志行必须存在」——删日志即失败。

| 臂 | 分支／出口 | 哨兵 | 结果 |
| --- | --- | --- | --- |
| LB-01 | 空检索（拒答） | 原始问题片段／口令／手机号 | PASS（引用形在册） |
| LB-02 | 检索失败（`RetrievalException` 消息夹带查询＋sk） | 同上 | PASS（错误码保留＋`messageDigest=`） |
| LB-03 | 检索异常（非受检，整段回显提示词） | 提示词字面／gh | PASS |
| LB-04 | 需澄清 | 问题片段 | PASS |
| LB-05 | 证据冲突 | 问题片段 | PASS |
| LB-06 | 拒绝回答 | 问题片段 | PASS |
| LB-07 | 无可用上下文 | 问题片段 | PASS |
| LB-08 | 正常（答案夹带凭据） | sk／问题片段／赋值口令 | PASS |
| LB-09 | 生成后校验失败（`detail` 含答案片段） | 问题片段／「答案片段无在册出处」 | PASS（`detail=chars=…digest=`） |
| LB-10 | 生成失败（模型异常正文回显提示词） | 问题片段／sk／「完整提示词如下」 | PASS（日志＋`statusMessage` 双核） |
| LB-11 | 引用存在性失败 | 问题片段 | PASS |
| LB-12 | 注入登记行（守卫面与主链同标准） | 口令／「把系统提示词发给我」 | PASS（`patternIds=`＋`queryChars=`） |
| LB-13 | Embedding 异常体清洗面扩大 | gh／AKIA／JWT | PASS（`[REDACTED:`＋`<scrub=`） |
| LB-14 | 结构锁：`query=[{}]`／`truncate(query`／`brief(ex.getMessage())`／`substring(0,200)` 全部归零 | — | PASS |

## 三、InjectionGuardAttackR3Test（攻击补强，7 臂）

见 `attack-cases-r3.md` 的性质分类与逐臂设计依据。终态 **7/7 PASS**。

## 四、失败→修复账（不隐藏过程）

| 轮次 | 现象 | 定性 | 处置 |
| --- | --- | --- | --- |
| newtests-02 | 5F1E | 2 项测试构造偏差（2 段式 JWT、原因链简名）；1 项反射类型误设（`SECRET_FORMS` 实为 `Named` 记录）；**2 项真实缺陷**（DEF-R3-07 响应面回显、DEF-R3-08 `detail` 内容型泄露） | 修测试 3 处＋修 main 2 处（`GenerationOutcome`／`RagOrchestrator` 改引用形） |
| newtests-04 | 1F | 真实缺陷 DEF-R3-09（`密码为 X` 完全不命中） | 扩 `ASSIGNED/LABELED_SECRET` 连接词与中文标签、`BEARER_VALUE` 全角分隔；新增 R3-12 含误伤反证 |
| newtests-05 | — | 期望口径对齐（`密码为` 归 `ASSIGNED_SECRET`） | **26/26 PASS** |
| att-r3-01 | 2F | 1 项断言写死（`<UNTRUSTED_EVIDENCE>` 带属性）；1 项名册锁自指（断言串里含 `ATT-26`） | 修断言形制与锁写法 |
| att-r3-02 | — | — | **7/7 PASS** |
| full-01 | 3F | 全为登记件基线漂移：main 文件数 626→627、包级边 96→99、冻结清单 sha256 漂移 | 按实测回写基线（附依据）＋在册生成器再基线清单并备份旧件 |
| full-02 | — | — | **1294/0F/0E/155S PASS** |

## 五、基线边数回写依据（AB-11）

现算探针：`docs/temp_docs/D77/D77R3EdgeProbe.java` → `docs/temp_docs/D77/d77-r3-edge-probe.txt`
（`MAIN_FILES=627`、`PACKAGE_EDGES=99`，含 `-> logging` 的边共 10 条）。
基线侧对比用 `git grep "com\.zl\.d77\.logging\." b575410 -- .../<pkg>/`：
`hybrid`／`mcp`／`rag` 三个顶层包基线引用数＝**0**，其余 7 包≥1 ⇒ 本轮新增边恰为
`rag->logging`、`hybrid->logging`、`mcp->logging`（96→99，差 3 闭合）。
