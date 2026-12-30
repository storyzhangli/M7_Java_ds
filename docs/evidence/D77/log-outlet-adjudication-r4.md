# D77-R4 裁决项落地与日志出口收口（R-03）

代际：`M7_Java_ds/D77`｜模块 `D77_PIASDP`｜日期：2026-12-30
上游：R3 整改报告 `docs/evidence/D77/log-leak-remediation-r3.md`（基线 b575410 → C1/C2/C3）
本轮性质：用户裁决「全部走推荐」后的落地轮（R4），只处理 R3 遗留的裁决项，不扩范围。

---

## 一、裁决登记

| 裁决项 | 用户裁决 | 本轮动作 | 状态 |
| --- | --- | --- | --- |
| ① `GenerationOutcome` 摘要改引用形，导致 GENERATION_FAILED 的 `statusMessage` 文案变化 | 走推荐＝接受 | 保留现实现；在配置/行为测试中已有 LB 臂锁（零泄露＋日志行必存在） | **ACCEPTED** |
| ② `BailianEmbeddingModel.sanitizeErrorBody` 尾标由 `...(truncated)` 变 `<trunc,originChars=N>` | 走推荐＝接受 | 保留现实现；R3-11 幂等臂与既有异常面测试锁形制 | **ACCEPTED** |
| ③ 与凭据同形的设备位号（`AKIA…`/`ghp_…`）被掩码 | 走推荐＝接受安全优先 | 保留；R3-10 的 13 段真实手册文本反证继续作误伤下界 | **ACCEPTED** |
| R-03 `logback-spring.xml` 的 `LOG_HOME` 缺省指向另一条线仓 | 走推荐＝本轮收口 | 改为相对缺省 `../../logs`＋保留 `APP_LOG_HOME` 覆盖；新增 CL-12 守卫；配置矩阵增列日志出口行 | **CLOSED** |

---

## 二、R-03 改前事实（为什么是真缺陷，不只是口径问题）

| 证据 | 实测值 |
| --- | --- |
| 改前配置文本 | `<property name="LOG_HOME" value="${APP_LOG_HOME:-E:/AI/project/AI-Learning-two-lp/M5-Java-ds/logs}"/>`（main resources 全域跨线仓名命中 **2 处**，均在 `logback-spring.xml`） |
| 旧线目录内的本代日志 | `M5-Java-ds\logs\D77\D77-access.log`，**25,622 B**，末次写入 2026-12-30 17:08:12 |
| 该文件内容定性 | 首行 `Starting D77SpringAiApplication ... started by zl in E:\...\M7_Java_ds`，尾行为本代 `PgVectorStoreConfiguration`／Hikari 关闭日志 ⇒ 确为 **D77 运行期日志**，非前代残留 |
| 同类遗留范围 | D75／D76 的 `logback-spring.xml` 携带同一跨线缺省值（属前代在册件，本轮**未改动**，见第四节） |

处置边界：旧线目录内的历史日志**只登记位置、不搬运、不删除**（遵守「禁删用户文件与历史证据」）。

---

## 三、R-03 改后实现与取证

### 3.1 配置改动（1 件）

`src/main/resources/logback-spring.xml`：

- `LOG_HOME` 缺省改为相对值 `../../logs`，仍保留 `${APP_LOG_HOME:-…}` 覆盖形；
- 头部注释与属性注释写明语义：相对**进程工作目录**解析，模块目录启动即落 `M7_Java_ds/logs`，代际子目录由 appender 追加为 `logs/D77/`；部署期必须用 `-DAPP_LOG_HOME` 或环境变量指定绝对路径。

选相对值而非另一条盘符绝对路径的理由：绝对值仍会把机器布局写进配置（换盘符即失效），且无法被静态断言验证「是否本线仓」；相对值可由 CL-12 用 `Path.normalize()` 现算证明落点在本仓内。依据属 logback 变量替换与相对文件路径的标准语义（《Logback Manual — Appenders | Logback 手册：追加器（开源官方文档）》：https://logback.qos.ch/manual/appenders.html ）。

### 3.2 真实机制取证（非 Mock、非断言重述）

探针 `docs/temp_docs/D77/D77R4LogOutletProbe.java`：用 logback 自身的 Joran 引擎加载改后配置，读 FILE appender 实际解析路径并写一行日志。输出留痕 `logs/D77/d77-r4-log-outlet-probe.txt`。

| 臂 | 条件 | FILE appender 解析结果 | 判定 |
| --- | --- | --- | --- |
| ARM A 缺省 | CWD＝`D77/D77_PIASDP`，无覆盖 | `file=../../logs/D77/D77-access.log` ⇒ 绝对 `E:\...\M7_Java_ds\logs\D77\D77-access.log`，`EXISTS=true SIZE=89`，`IN_OLD_LINE=false`，`STATUS_ERROR_COUNT=0` | **PASS** |
| ARM B 覆盖 | `-DAPP_LOG_HOME=<仓内探针目录>` | `file=<APP_LOG_HOME>/D77/D77-access.log`，文件实际生成 89 B | **PASS**（覆盖生效；表内 `RESULT=CHECK` 仅因探针的 `endsWith("logs\D77\...")` 判据按缺省落点写死，属探针判据口径，非配置缺陷） |
| 改后复核 | `Test-Path` | 本线 `M7_Java_ds\logs\D77\D77-access.log` 存在；旧线目录无新增写入（末次仍为 17:08:12 的 25,622 B） | **PASS** |

### 3.3 回归守卫（1 件测试改动）

`src/test/java/com/zl/d77/architecture/ConfigLayeringTest.java`：

- 新增 **CL-12**（`logHomeStaysInsideThisLine`）四条判据：main resources 全域零跨线仓名；`LOG_HOME` 必须保留 `APP_LOG_HOME` 覆盖形；缺省值不得是盘符绝对路径且按模块目录解析后必须等于仓根 `logs`；文件 appender 必须带代际子目录 `${LOG_HOME}/D77/`。
- **CL-11** 配置矩阵增列「日志出口」行（缺省值、覆盖入口、跨线命中数**现算**），落 `docs/evidence/D77/config/config-matrix.md`；本轮实测输出：`LOG_HOME 缺省 ../../logs（可被 APP_LOG_HOME 覆盖）；跨线仓名命中 0 处`。
- 跨线扫描与矩阵两处共用 `crossLineHitsInMainResources()`，避免同一口径两份实现。
- 类 javadoc 补记 R4 增臂理由：文件落点错误只在写盘时暴露，而 boot 族默认门控关断，故锁配置文本使默认回归轮每次都会验。

### 3.5 全量回归（改后必须重跑）

| 项 | 命令 | 结果 | 取证 |
| --- | --- | --- | --- |
| 全量 | `mvn -o -B clean test` | **PASS 1295 / 0F / 0E / 155S**（1295＝R3 末态 1294＋CL-12；耗时 1:46） | `logs/D77/d77-r4-full-01.log` |
| CL 族 | `mvn test -Dtest=ConfigLayeringTest` | **PASS 12 / 0F / 0E / 0S**（11→12） | `logs/D77/d77-r4-cl-01.log`＋`docs/evidence/D77/surefire-r4/`（XML `tests="12" failures="0" errors="0"`，含 `logHomeStaysInsideThisLine`） |
| 旧线监听 | 全量跑后复核 `M5-Java-ds\logs\D77\D77-access.log` | 仍 **25,622 B / 17:08:12 未变**（无新增写入） | 上行命令同时取得 | 
CL-11 写入的配置矩阵日志出口行（现算）：`LOG_HOME 缺省 ../../logs（可被 APP_LOG_HOME 覆盖）；跨线仓名命中 0 处`。

### 3.4 定向测试结果

```powershell
# PowerShell 7.6.4｜模块目录执行
mvn -o -B "-Dmaven.repo.local=D:\SoftwareInstall\Apache\repository" test "-Dtest=ConfigLayeringTest"
```

`logs/D77/d77-r4-cl-01.log`：**Tests run 12／0F／0E／0S，BUILD SUCCESS**（CL 族 11 例→12 例）。

---

## 四、未改动项与后续建议

| 项 | 处置 | 理由 |
| --- | --- | --- |
| D75／D76 的 `logback-spring.xml` 同一跨线缺省值 | **OPEN（建议下一轮或各自代际内单独授权）** | 属前代在册交付；跨代改配置会改变前代运行态，违反「不覆盖既有交付」，且不在本轮任务范围 |
| 旧线 `M5-Java-ds\logs\D77\D77-access.log`（25,622 B） | **保留不动**，仅登记 | 禁删用户文件与历史证据；如需清理由用户自行决定 |
| boot 族真实启动＋真 HTTP＋真库写臂（`D77_BOOT_RUN=true`） | **NOT RUN** | 该族会连真实 MySQL/PG 并写合成行，属数据操作，需单独授权；R-03 的文件落点已由 §3.2 的 logback 引擎实测覆盖，不依赖该族 |
| `McpGenerationHygieneTest.java:257` 注释仍写「本仓是 M6-Java-ds」 | **OPEN**（R-08 新登记） | 骨架迁移带来的陈旧仓名口径，仅注释不影响行为；改动涉及前代在册测试件文案，建议随下一次该文件的功能变更一并纠偏 |

---

## 五、本轮改动账（口径：git diff --numstat，提交前现算）

| 类别 | 件数 | 增／删 |
| --- | --- | --- |
| main resources | 1（`logback-spring.xml`） | 注释与缺省值合计 |
| test | 1（`ConfigLayeringTest`） | CL-12 臂＋CL-11 增列＋helper |
| evidence 生成件 | 1（`config/config-matrix.md`，由 CL-11 重写） | 现算 |
| 本轮新登证据件 | 1（本件） | — |

## 六、提交登记

R3 三笔：C1 `7ef79389b1ac8add03f30199243b1e7471d8c2ac`；C2 `c00c2225a1bf9df062601cb285e3c56490f279c1`；C3 `f7db4297e5e24289423d08ab870feb154ad8397b`。

| 序 | 内容 | 哈希 |
| --- | --- | --- |
| C4 | fix(D77/R4)：日志落点收口（`logback-spring.xml` +6／−3）＋ CL-12 守卫＋ R4 证据件；合计 16 文件 +307／−27 | `910626247b0c5ab34a344a4e6f84e2fbe3dfa3aa` |
| C5 | docs(D77/R4)：回填 C4 号（本节与 R3 报告登记） | `c4b1bf649a0871944440c02f763211faf3ebc9cc` |
| C6 | docs(D77/R4)：定向复跑 90 例（0F／0E）后刷新 AB 族生成件时间戳 | `54e2f0dd4e67acceb19514df5afe7461ad9d803f` |

均未执行 `git push`；工作区变更范围台账见 `docs/temp_docs/D77/d77-r4-git-status.txt`。
