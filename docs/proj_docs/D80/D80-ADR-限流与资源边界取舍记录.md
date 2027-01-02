# D80 限流与资源边界 取舍记录（ADR）

模块：`M7_Java_ds/D80/D80_TARB`（包根 `com.zl.d80`，骨架=D79 迁移，基线 `53f0ce0`）
代次：D80-R1（统一主题：限流与资源边界）
日期：2027-01-02
状态：R1 已落实（本文件为在册决策集，验收后随文档1 归档）

> 体例：每条 ADR = 背景 → 决策 → 理由 → 备选与放弃原因 → 翻案条件。
> 证据锚点均指向 `docs/evidence/D80/test-results/ratelimit/` 与
> `logs/D80/d80-r1-rl-boot-*.log`，未列证据的判断标注为设计申报。

---

## ADR-D80-01 限流状态放进程内，不引入 Redis 共享状态

**背景**：任务书「先实现适配当前部署形态的限流；只有共享状态/多实例需要时再使用 Redis」。

**决策**：全部限流状态（API 窗口计数、舱壁许可、key 登记表）进程内实现
（`ratelimit` 包 8 件），零 Redis 依赖参与限流路径。

**理由**：
1. 当前部署形态=本机单 JVM（Spring Boot 内嵌 Tomcat，测试端口 9094/9095 单实例），
   无负载均衡、无水平扩缩容需求——共享状态没有消费方。
2. Redis 版限流要把每请求路径改成网络往返（Lua EVAL），在模型调用本来就重的链路上
   增加一次跨进程依赖与其故障面（Redis 挂=限流挂=业务挂）。
3. 进程内实现的两个真实缺陷（多实例各算各的、重启清零）在本形态下均不构成问题。

**备选与放弃原因**：
- Redis + Lua 令牌桶：为不存在的多实例形态预付复杂度与可用性风险，放弃。
- Sentinel/Resilience4j 引入：新依赖+新学习面，且其窗口聚合语义与本项目「按租户/用户
  主体轴限频」的需求错位（需大量定制），放弃；本包自实现仅 8 个类。

**翻案条件（在册）**：出现第二个实例（多 JVM/容器副本）或接入 LB 时，
`RateLimitRegistry`/`BulkheadGuard` 的接口面不变、实现替换为 Redis（工程 pom 已含
`spring-data-redis`，零新增依赖）；翻案需另立 ADR。

---

## ADR-D80-02 拒绝形制=HTTP 200 + 业务码 4291 + `Retry-After`/`X-Rate-Layer` 头

**背景**：工程既有全局契约为「HTTP 恒 200 + Result{code,msg,data} 业务码」
（GlobalExceptionHandler 全部臂同形制，D78-R1 钉死）；标准 HTTP 限流语义是 429+Retry-After。

**决策**：限流拒绝返回 HTTP 200、`code=4291 RATE_LIMITED`（ResultCode 新增 1 枚，
无重复码）、msg 为固定安全话术、`data.retryAfterSeconds≥1`；同时响应头带标准
`Retry-After` 与观测头 `X-Rate-Layer`（api|model|sse）。

**理由**：
1. 改全局契约为真 429 会波及全部既有客户端断言与 D76/D77/D78 在册测试（约 1300+ 例），
   违背「不重写全局异常体系」约束。
2. 标准语义不丢：`Retry-After` 走头（HTTP 原生位置），普通调用方读 code=4291，
   网关/标准客户端读头，两类消费方各取所需。
3. 层定位（model/sse/api）走 `X-Rate-Layer` 头而非响应体——响应体维持固定消息
   是 D78 安全契约（不携带内部细节），层名虽非敏感信息，仍按「体=契约、头=观测」分账
   （boot-05 实测教训：断言 `body contains layer=` 是错误形制）。

**证据**：`31-rb1-window-sample.json`（4291+Retry-After+data.retryAfterSeconds 实样）、
`41-mg2-denied.json`（X-Rate-Layer=model 实样）。

**备选与放弃原因**：真 429 状态码（破全局契约）；错误码细分 4292/4293 按层分码
（码表爆炸，层是观测维度不是业务语义）——均放弃。

**翻案条件**：接入标准 API 网关要求真 HTTP 429 时，可在 filter 出口按
`X-Gateway-Mode` 分流，不动业务码面。

---

## ADR-D80-03 限流主体轴=鉴权后可信身份，未认证退 IP；不采 XFF

**背景**：限流要按「谁」计数——可选维度：XFF 头、remoteAddr、AuthContext 可信身份。

**决策**：`RateLimitFilter` 注册序=AuthContextFilter(+100) 之后 **+110**、
urlPatterns=/api/*；有可信身份取 `tenantId|userId` 轴，无身份回退 `remoteAddr` IP 轴。
**不读取 X-Forwarded-For**。

**理由**：
1. 身份轴必须是服务端已验证的值（D76 AuthContext 机制），否则客户端改头即可绕过——
   认证之后的 order 才能读到。
2. XFF 仅在存在可信反向代理改写时才可信；当前部署直连 Tomcat、无 LB/反代，
   XFF 完全由客户端伪造 → 采它等于没有限流轴。
3. 回退 IP 轴（remoteAddr）虽可被多 NAT 用户共享误伤，但它是未认证面上唯一
   服务端可见的事实，方向保守正确。

**证据**：`RateLimitFilterTest` F2（身份轴相互隔离）/F3（无身份退 IP）单元账；
`31-rb1` 真链同身份限频账。

**翻案条件**：接入 Nginx/LB 后，在可信代理层统一改写并显式配置信任链（新 ADR），
届时 XFF 取第一跳才具备安全性。

---

## ADR-D80-04 挂点三层=API 窗口(filter) / SSE 并发(controller) / 模型并发(service)；工具层与 mock 面不挂

**决策与实据**：
1. **API QPS**：filter 层，每身份每窗 `api-limit-per-window`（默认 300/60s）。
2. **SSE 长连接并发**：`ChatStreamController.acquireSseSlot()` 落在
   **PENDING 用户消息写入之前**——拒绝零脏行（rb3 真链断言：sess/msg 行数不变，
   `34-rb3-sse-denied.json`）。
3. **模型并发**：`DeepSeekAiChatService` 生产两参入口 `chat(ChatInvocation,…)`
   与 `streamChat(ChatInvocation,…)` 取位；流式用 `Flux.using` 订阅期取位、
   complete/error/cancel 三路释放（单元 M1/M4 账）。
4. **不挂点申报（设计债在册）**：
   - `MockAiChatService` 不挂——mock 链不消耗真实模型配额，挂它=演练噪声；
   - legacy 单参 `chat(String)` 与两参 `chat(String, ThinkingSettings)` 不挂——
     历史旁路入口，生产主链已收敛到 ChatInvocation 面（D59 记录），改造波及面大且
     无真实调用收益；R2 候选：入口废弃标注。
   - **工具层不独立挂舱壁**：工具调用由上游请求线程执行，已被 API/SSE/模型三层
     间接 bound；单独挂工具层会让「一次请求 N 次工具调用」语义变成新瓶颈，放弃。
5. **真链重要发现（boot-06 实测）**：`/api/v1/equipment/chat` 主链由确定性规则引擎
   成答（`model=deterministic-equipment-rules`，日志实样），**不经模型 service**——
   设备问答无模型环；模型闸的 HTTP 真链证据必须走 `/api/v1/ai/chat`
   （`41-mg2-denied.json`，4291+X-Rate-Layer=model）。

**翻案条件**：工具改为独立线程池/异步执行时（脱离请求线程 bound），工具层必须补舱壁。

---

## ADR-D80-05 舱壁 fail-fast 不排队（waitMillis=0）；登记表洪泛有界自保

**背景**：任务书「检查不会无限排队」。

**决策**：
1. `bulkhead-wait-millis=0`：取不到许可立即拒绝，**不存在等待队列**——
   排队=线程占用=隐性无界资源；预算参数保留（>0 时有界 tryAcquire 等待），
   默认 0 并在 yml 注释钉死语义。
2. `RateLimitRegistry` 键空间上限 `maximum-keys=20000` + 闲置清扫（4 倍窗宽）；
   **超限形制=新键放行+overflow 计数**（`decision=overflow` 指标）——限流器自身
   达到容量极限时选择「限流失效但业务存活」，绝不反噬（宁可漏限不可错杀全量）。
3. 空闲键清扫由决策路径惰性触发（无常驻线程），避免为限流器再引入调度资源面。

**证据**：单元 B4（3 许可并发占满+第 4 路拒、latch 精确账）、W5（overflow 自保）、
`36-rb5-concurrency-sample.json`（真链 8 线程 24 请求：拒绝 p99 fail-fast 实测、
结束后两层许可满额归还=零泄漏账）。

**翻案条件**：若业务需要削峰（排队换平滑），必须设**硬上限队列**（如 ≤permits×2，
超限直接拒）另立 ADR；无界队列永久禁止。

---

## ADR-D80-06 双槽近似滑动窗口，权重向上取整

**决策**：每键两槽（当前+上一窗口槽）近似滑动窗口；`estimated = ceil(prevCount×重叠比)
+ curCount + 1`。

**理由**：O(1) 内存/每键、无锁外复杂度（方法级 synchronized，单键竞争纳秒级）；
真实滑动窗口精度不配其成本。**ceil 方向修正是本轮实测产物**：单元 W3 首跑用
floor 在窗尾出现可击穿上限的低估（8.9→8 使 estimated 少 1），限流算法必须偏保守——
下取整允许超限、上取整只会提前拒绝，后者才是安全方向（`RateLimitWindowTest` 24 例账）。

**误差申报**：窗口边界处最多多拒/早拒一个槽宽的折算量；`api-window-seconds=2` 演练参数下
体现为「整窗滚过但 prev 权重未衰减完仍占顶」形态（W2 断言在册）。

---

## ADR-D80-07 配置面：默认关断（enabled=false），开闸显式

**背景**：ConfigLayeringTest 红线=主 yml ENV 默认 true 开关计数钉死（新增默认开即红）。

**决策**：`app.rate-limit.enabled=${D80_RATE_LIMIT_ENABLED:false}`——关断位装配
（ConditionalOnProperty）：过滤器与舱壁 bean 均不创建，`acquireModelSlot` 等挂点
经 `ObjectProvider.getIfAvailable()==null` 走 noop 透传，**关断=逐字节回到无闸形制**
（单元 M3 账）。现网回归零影响；演练/启用显式开闸（boot 族 TestPropertySource 全开）。

**数值基线申报**：api 300/60s、model=4、sse=8 为本地学习负载建议值（yml 注释同口径），
**非生产容量结论**——生产值需按压测样本方法重标定。

---

## ADR-D80-08 指标：1 枚计数器（第 17 枚），拒绝全量/放行可关

**决策**：`d80.ratelimit.decisions{layer,decision}`（layer∈{api,model,sse} 装配期
封闭登记、decision∈{allow,reject,overflow}），沿用 D79 OpsMetrics 低基数治理
（词表登记+越界值形状闸）；`record-allow=true` 默认开（本地观测优先），高负载可关
只计拒绝。

**放弃**：每层 gauge（available 数）——BulkheadGuard 内 `capacity()`/`available()`
已可进程内直读，boot 断言即证据；meter 化会把瞬时值固化成时间序列但当前无采集器
消费方，避免第 18 枚的无谓注册。翻案条件：接入 Prometheus 拉取面时再议。

---

## 汇总：与任务书条款的对账单

| 任务书要求 | 落实 | 证据 |
| --- | --- | --- |
| 适配当前部署形态的限流 | ADR-01 进程内 | 全族 |
| 仅共享/多实例需要才 Redis 并记录为何 | 未引入；本 ADR 记原因+翻案条件 | ADR-01 |
| 超过限额测试 | rb1 真链 3 放行 2 拒绝 | 31-rb1 |
| 并发冲突测试 | B4 单元 + rb5 真链并发 | 36-rb5 |
| 拒绝响应测试 | 4291/Retry-After/X-Rate-Layer/data.retryAfterSeconds | 31/34/41 |
| 异常恢复测试 | rb1 窗滚恢复、rb2→rb6 归还恢复、rb6 池耗尽自愈 | 32/37 |
| 不无限排队 | waitMillis=0 + p99 fail-fast 实测 | 36-rb5、ADR-05 |
| 压测样本 | 8×24 并发原始码序列+延迟分布 | 36-rb5-concurrency-sample.json |
| 限流配置 | application.yml rate-limit 节（L496~） | yml 在册 |

---

## D80-R2 增补（2027-01-02 整改轮）

### ADR-D80-04-R2：撤销"legacy 两参面不挂闸"豁免（推翻 R1 申报，不改写旧文）

R1 原结论允许 `chat(String, ThinkingSettings)` / `streamChat(String, ThinkingSettings)`
两个 legacy 面绕过模型舱壁（当时的调用面扫描显示业务主链已全部收敛到
invocation+settings 形制，legacy 面 main 侧零调用）。**R2 撤销该豁免**，理由：

1. 零调用≠零可达：public 接口对任何新调用方（含未来迭代、反射装配、测试外入口）
   仍然敞开，"当前没人调"不构成资源边界；真实模型并发是**全局预算**，只要存在
   一条不经舱壁的 public 路径，model-permits 上限就是可绕过的软约束。
2. 同类扫描还发现另外 4 个裸露 public 面（chat/streamChat 的 String 与
   ChatInvocation 单参重载）同样直达真实模型，全部一并挂闸。

**R2 终态**：`DeepSeekAiChatService` 全部 8 个 public 调用面统一经
`acquireModelSlot()`（BulkheadGuard model 层）；其中两个 legacy 面加
`@Deprecated`（接口 default 同步标注）——保留方法本身是兼容纪律，
废弃声明 + M7/M8 反射在位锁回归是"明确限制"的可执行形态。
回归锚：`DeepSeekAiChatServiceSlotTest` M5-M10（每面独立臂：同步面满位必拒、
流面冷态不占位/订阅占位/取消归还三轴、废弃面 @Deprecated 注解断言）。

### ADR-D80-05-R2：注册表键位上限的同监视器化

R2-01 修复：创建判据（size>=maximumKeys）与创建动作原先分属
get→size→computeIfAbsent 三个独立临界区，不同新键并发洪峰可越界。
R2 起创建路径与 sweep 共用同一监视器（creationLock），判据与创建同临界区，
键数硬上限由"统计上近似"升级为"结构上成立"。洪峰回归：W8（16×100 不同新键）
与 W9（2 清扫线程×14 建键线程同锁面）。

### ADR-D80-06-R2：验证档位分账与真实启动取证

R2-03/04 建立三档分账纪律（Mock／真实 HTTP（in-JVM boot）／真实进程真实 HTTP），
证据矩阵落 `docs/evidence/D80/test-results/ratelimit/50-r2-verification-matrix.md`；
33 号件错标（实为 mock 规则链成功响应，非模型拒绝）以改名+矩阵方式核销，原字节未动。
生产开关 `D80_RATE_LIMIT_ENABLED=true` 经真实 OS 环境变量链在 9090 独立进程验证：
低配额下 200,200,200,4291,4291 + 4291 双响应头（50-r2-realboot-envswitch.json）。
本轮模型层拒绝证据的拒绝点均在决策层先于网络，**零真实模型调用、零伪造 Token**。
