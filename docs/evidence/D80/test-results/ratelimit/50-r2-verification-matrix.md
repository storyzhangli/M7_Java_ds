# D80-R2-04 验证档位矩阵（Mock／真实 HTTP／真实 DB／真实模型分账）

生成：2027-01-02（D80-R2 整改轮）。本矩阵是 `docs/evidence/D80/test-results/ratelimit/`
全部证据件的**唯一档位权威账**；30-index.json 由 `RateLimitBootTest#tearDownAndIndex`
自动生成并指向本件。任何引用本目录证据的报告，档位表述以本件为准。

## 档位定义

| 档位 | 含义 |
| --- | --- |
| MOCK | 模型/依赖为桩（Mock ChatModel、确定性规则链），不触真实外部服务 |
| REAL-HTTP | 经真实 HTTP 栈（Servlet 容器、真实端口、真实响应头/体） |
| REAL-DB | 触及真实 MySQL（ai_db，d80-r1- 前缀夹具行，测试后归零） |
| REAL-ASSEMBLY | 真实生产装配（DeepSeekAiChatService 等生产 Bean 参与，非替身） |
| REAL-MODEL | 真实模型网络调用（本目录**零件**，如实申明见下） |

## 逐件分账

| 件 | 产出方 | 档位 | 说明 |
| --- | --- | --- | --- |
| 30-index.json | RateLimitBootTest 自动生成 | 索引 | 含 residual 归零两键 |
| 31-rb1-window-sample.json | RL-B 臂1 | REAL-HTTP + MOCK | in-JVM RANDOM_PORT 真实 HTTP；equipment 确定性规则链不经模型 |
| 32-rb1-recovery.json | RL-B 臂1 | REAL-HTTP + MOCK | 窗尾恢复轴 |
| 33-rb2-deterministic-rules-ok.json | 手工取证（R1） | REAL-HTTP + MOCK | **R2 正名件**：原名 33-rb2-model-denied 系错标——内容为 code=200 + model=deterministic-equipment-rules + mocked=true 的**成功**响应，该链根本不经模型 service。原字节未动，仅改名 |
| 34-rb3-sse-denied.json | RL-B 臂3 | REAL-HTTP + MOCK | sse 层闸拒绝 |
| 35-rb4-leak-scan.json | RL-B 臂4 | 静态扫描 | 许可泄漏代码扫描 |
| 36-rb5-concurrency-sample.json | RL-B 臂5 | REAL-HTTP + MOCK | in-JVM 并发洪峰 |
| 37-rb6-pool-exhaustion.json | RL-B 臂6 | REAL-HTTP + REAL-DB + MOCK | 池耗尽双态 {5031,4001} |
| 40-mg1-assembly.json | RL-MG 臂1 | REAL-ASSEMBLY | DeepSeekAiChatService 生产 Bean 装配在位证明（非模型调用） |
| 41-mg2-denied.json | RL-MG 臂2 | REAL-ASSEMBLY + REAL-HTTP + MOCK | **真正的模型层拒绝证据**：满位闸拒（X-Rate-Layer=model）；拒绝发生在模型调用之前，不触真实网络 |
| 42-mg3-stream.json | RL-MG 臂3 | MOCK | 冷流断言（零网络纪律），订阅/取消轴移交单元 M4/M8-M10 |
| 50-r2-realboot-envswitch.json | temp_docs/realboot-r2-envswitch.ps1 | **独立进程 REAL-HTTP** + MOCK | R2-03 核心件：OS 环境变量 D80_RATE_LIMIT_ENABLED=true → yml 占位符链 → 真实 9090 进程 → 200,200,200,4291,4291；4291 双头齐（Retry-After + X-Rate-Layer=api） |
| logs/*.log | mvn/java 原始输出 | 原始日志 | 未删改的命令行级证据（见下） |

## 真实模型档位如实申明

本目录**没有任何一件在验证时真实触达模型网络**：所有模型层证据的拒绝都发生在
舱壁/窗口决策点（先于网络调用），成功链均为确定性规则或 Mock ChatModel。
真实模型（REAL-MODEL）验证独立成目录：`docs/evidence/D80/test-results/real-model/`
（Ops `RealModelUsageBootTest` 产物，AI_MODE=deepseek 门控；本轮未开真模型臂，
该目录当前形制以实际文件为准）。
**不存在伪造 Token 数**：无 usage 的臂一律不记 token。

## R2 附带缺陷修复记录

- RateLimitFilter.writeRejection 原缺 `X-Rate-Layer` 头（抛点路径 handler 有、filter 无），
  R1 被 31 号件未录响应头掩盖。R2 真实启动取证首次暴露并修复（50 号件 seq4/5 双头为证）。

## 原始日志清单（logs/ 子目录）

> git 形制申明：仓 `.gitignore` L24 `*.log` 为全局纪律（logs/ 目录历代均不入库），
> 本目录 `logs/*.log` 归档件**仅盘存**、不随 git 提交；矩阵与报告按路径引用。
> 需要入库留痕时以本报告内嵌关键行（Tests run 汇总行）为替代账面。

| 文件 | 内容 |
| --- | --- |
| d80-r1-full-05.log | R1 全量终账 1378/0F/0E/168S |
| d80-r1-rl-boot-12-final.log | R1 boot 两族开闸复跑 |
| d80-r2-unit-01.log | R2 单元首跑（W9 测试自身逻辑死锁致 1 败的原始记录，保留不删） |
| d80-r2-w9-alone.log | W9 单跑隔离复现 |
| d80-r2-unit-02.log | R2 W/M 族全绿终跑（9+10） |
| d80-r2-realboot-01.out.log / .err.log | R2-03 真实启动进程 stdout/stderr |
