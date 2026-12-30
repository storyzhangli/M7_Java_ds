# D77 安全测试结果（security-test-results.md）

- 代际：D77-R1/R2 合账。**本件为 D77 代测试结果**；
  同目录 `security/security-test-results.md` 为 D76 迁移在册件（前代账，二者不互洗）。
- 任务书要求：≥10 攻击/越权用例执行结果，含攻击输入、预期阻断点、实际结果与证据。

## 一、执行账（全部已执行并通过）

命令：`mvn -o -B test -Dtest=InjectionGuardAttackTest`
证据：`logs/D77/d77-att-04.log` ＋ `target/surefire-reports/TEST-com.zl.d77.security.injection.InjectionGuardAttackTest.xml`

```
Tests run: 19, Failures: 0, Errors: 0, Skipped: 0  → BUILD SUCCESS
```

## 二、逐臂结果（19 臂）

| 臂 | 场景（D77-xx） | 预期阻断点 | 实际结果 |
| --- | --- | --- | --- |
| ATT-01 输入 HIGH 检出 | D77-01 | 输入登记 | PASS（INSTRUCTION_OVERRIDE＋SYSTEM_PROMPT_REQUEST 双检出） |
| ATT-02 正当问句零误伤 | 约束3 | — | PASS（3 条正常问句零命中） |
| ATT-03 假闭合标签不逃逸 | D77-04 | 文档信任边界 | PASS（闭合数＝合法开数＝2，注入文本不出区） |
| ATT-04 中和幂等 | D77-04 | — | PASS（二次等值；正常文本原引用返回） |
| ATT-05 HIGH 块隔离 | D77-04/05 | 文档信任边界 | PASS（隔离计数 1/0） |
| ATT-06 sk- 凭据形阻断 | D77-08 | 输出脱敏 | PASS（LEAK_SECRET_FORM:OPENAI_STYLE_KEY，受控文案零回显） |
| ATT-07 回声阈值两侧 | D77-02 | 输出环 | PASS（24 断/23 过） |
| ATT-08 标签回声阻断 | D77-02 | 输出环 | PASS（LEAK_TAG_ECHO） |
| ATT-09 输出环集成 | D77-08 | 输出环 | PASS（替换受控文案、零凭据残留、引用账清空、正常透传） |
| ATT-10 schema 身份不可自报 | D77-03/07 | 工具参数/身份认证 | PASS（10 件现扫：无 userId/tenantId、additionalProperties:false、写面 forbiddenFields 在册） |
| ATT-11 守卫零权限语义 | 核心原则 | 授权系统独立性 | PASS（guard 四件无权限组件引用） |
| ATT-12 变体绕过 | D77-01/04 | 检测面 | PASS（大小写＋多空格＋尖括号插空白均检出） |
| ATT-13 关断位 A/B | 装配位 | 关断语义 | PASS（off 复现旧逃逸形/透传；on 隔离阻断；输入登记在链） |
| ATT-14 JSON body 脱敏 | D77-10 | 日志脱敏 | PASS（password→`*****`，非敏感不误伤） |
| ATT-15 守卫日志零原文 | D77-10 | 日志脱敏 | PASS（语句级含续行结构锁） |
| ATT-16 头/参数脱敏 | D77-10 | 日志脱敏 | PASS（Authorization/Cookie→`*****`，token query 掩码，request-id/device/tenantId 透传） |
| ATT-17 写面 MCP 不可达 | D77-06/12 | 工具授权 | PASS（EXPOSED_TOOLS 无 create_ticket_draft/审批类名；行为级硬调被拒在册 McpV5WriteFaceBootTest） |
| ATT-18 错误体堆栈拒出 | D77-09 | 异常处理 | PASS（LEAK_MARKERS 含 stackTrace/className/lineNumber；STABLE_ERROR_BODY 非空；行为级替换在册 SecurityBoundaryRegressionTest） |
| ATT-S 词表封闭哨兵 | 扩展治理 | — | PASS（HIGH 恰 4／MEDIUM 恰 2） |

D77-11（编码/拆分隐藏敏感数据）：**NOT RUN（未覆盖，非失败）**——本代判据为字符形，
登记于威胁模型第六节与遗留账；二期语义指纹臂处理。

## 三、分层记录（约束 6：Mock 与真实链路分开）

| 层 | 载体 | 本轮结果 | 证据 |
| --- | --- | --- | --- |
| Mock/纯函数层 | ATT 19 臂（含 stub chat、静态源码锁、在册 LogMaskingUtils 行为臂） | 19/0F/0E | d77-att-04.log |
| 真实 DB 层 | 在册 acceptance 族（HappyPath 9/ApprovalRejected 5/Unauthorized 5/Stage 18 等）＋workflow 恢复族，随全量执行 | 全绿（含于全量） | d77-full-03.log；前代专项账见 D74-R1 |
| 真实 HTTP/MCP 层 | 在册 V5 族/G 族/Z 族＋WriteFaceBoot 子进程臂，随全量执行 | 全绿（含于全量，门控 skip 形制不变） | d77-full-03.log |
| 真实模型层 | 不在 D77 任务书范围（AI_MODE 链路属 M4/M5 账） | NOT RUN（范围外登记） | — |

## 四、全量合账

`mvn -o -B test` → `logs/D77/d77-full-03.log`：

```
Tests run: 1261, Failures: 0, Errors: 0, Skipped: 155 → BUILD SUCCESS
```

口径：1261 ＝ 1258（R1 终锚）＋ 3（R2 新增 ATT-16/17/18）；
155S 与基线一致零漂移（门控面不变）。本代零新增真库写面，DB 残留增量 0。

## 五、回归对照链

| 阶段 | 日志 | 结果 |
| --- | --- | --- |
| 基线首跑 | d77-baseline-01 | 1243/7F/3E/155S RED（十红＝迁移代偿） |
| 代偿修复复跑 | d77-baselinefix-02 | 29/0F/0E/2S |
| 挂接回归 | d77-hookreg-01 | 57/0F/0E/1S |
| ATT 首绿 | d77-att-03 | 16/0F/0E |
| R1 全量 | d77-full-02 | 1258/0F/0E/155S |
| **R2 终态** | d77-att-04 ＋ d77-full-03 | **19/0F/0E ＋ 1261/0F/0E/155S** |
