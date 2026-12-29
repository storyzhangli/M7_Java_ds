# D76 安全测试结果（SR 族现算）

- 批次：D76-F2-full-r2
- 生成件：`SecurityBoundaryRegressionTest#SR-08`（内容由同进程台账产出，非事后补写）
- 判定口径：`PASS`＝本进程已执行且通过；`NOT RUN`＝未执行，**不得当作通过**
- 被测体系：自研单套 `com.zl.d76.access`（11 件）；全仓 Spring Security 形制命中 0

## 一、逐臂结果

| 臂号 | 主题 | 结果 | 证据要点 |
| --- | --- | --- | --- |
| SR-01 | 拒绝码封闭集 | PASS | 八枚 `AUTH_*` 与在册清单全等（main 现扫） |
| SR-02 | REST 拒绝矩阵 | PASS | 六分支 200＋4001＋reasonCode（凭据表 mock 注入） |
| SR-03 | MCP 分流与生命周期 | PASS | 401/401/403/503；放行态三处建立、退出双清理 |
| SR-04 | fail-closed | PASS | 三通道 `AUTH_CONTEXT_MISSING`＋装配条件＋检索轨自拒 |
| SR-05 | 凭据卫生 | PASS | 哈希形状与确定性；日志与主配置零明文；表以哈希为键 |
| SR-06 | 矩阵执行器接轴 | PASS | P01–P10 十条在册用例首次被真实驱动，全 PASS 零泄漏 |
| SR-07 | 合成泄漏反证 | PASS | 植入泄漏即判 FAIL（证明矩阵具备检出能力，非恒绿） |
| SR-08 | 端点三处双锁 | PASS | 3 处字面量同值：`/api/v1/mcp` |
| AM-01…13 | 越权／伪造 userId／跨会话／跨部门／管理员边界 | PASS | 见 permission-matrix.md |

### 进程内台账（按执行顺序）

- SR-01 PASS :: 8 枚 AUTH_* 码与在册清单全等（AuthContextFilter＋AccessGuard 现扫）
- SR-02 PASS :: 六分支逐条对账（含长度闸使「Bearer＋空白」归 AUTH_FORMAT_INVALID、先于查表）
- SR-03 PASS :: 401/401/403/503 分流；放行态三处建立、退出后双清理
- SR-04 PASS :: 三通道异常码＋装配条件＋默认关闭＋检索轨自拒四事实
- SR-05 PASS :: 哈希形状/确定性；5 件源日志零明文；主配置零凭据明文；表结构以哈希为键
- SR-06 PASS :: 10 条在册权限用例首次被真实驱动（此前 test 侧引用数为 0）
- SR-07 PASS :: 植入泄漏后 P01 leakage=true、P06 判红（9 条 FAIL），矩阵具备检出能力

## 二、MCP 端点字面量三处双锁

| 源件 | 出现的端点字面量 |
| --- | --- |
| `McpErrorBodySanitizingServlet` | [] |
| `AuthContextFilter` | [/api/v1/mcp] |
| `McpServerTransportConfiguration` | [/api/v1/mcp] |

身份闸（`AuthContextFilter.MCP_ENDPOINT_PATH`）与传输面端点常量、错误收敛 Servlet 的注册路径必须同值：任一处改写，MCP 面的拒绝就会退回「HTTP 200＋业务信封」形制，客户端只能得到握手超时（在册 D-04 病灶）。

## 三、越权场景对账（任务书五类场景 → 用例臂）

| 场景 | 落点臂 | 判据 |
| --- | --- | --- |
| 越权（跨租户文档/设备） | AM-09、AM-13 | `AUTH_FORBIDDEN`；跨租户连 ADMIN 也拒 |
| 伪造 userId | AM-06、AM-07 | 有服务端身份时客户端头完全失效；非法头值被白名单拒 |
| 跨会话 | AM-08 | 不存在与他人会话同型同文案（不泄露存在性） |
| 跨部门 | AM-02、AM-09 | 真值表 `t-d76-a/d-d76-b` 行必拒 |
| 管理员边界 | AM-02、AM-13 | ADMIN 仅租户内 bypass 部门/设备，跨租户必拒 |
| 拒绝面传输语义 | SR-02、SR-03 | REST 200/4001；MCP 401/403/503＋`-32001` |
| 权限谓词下推 | AM-03 | 顶层 AND＋两个 Group 包裹的 OR＋in 值不嵌套 |

## 四、未执行项（NOT RUN，禁当作通过）

| 项 | 原因 | 替代证据 | 残余风险 |
| --- | --- | --- | --- |
| 真实 boot＋DB＋凭据行的 HTTP 越权全链路 | 需 `app.access.enabled=true` 启动态与真实凭据行（涉及库写授权） | SR-02/03 在 Filter 级用 mock 凭据表复现同一分支；AM 族在 Service 级取证 | 容器装配与传输层接线未被本轮覆盖 |
| `d76_admin_audit` 落库行对账 | 需数据库授权与真实管理员动作 | SR-06 以审计探针接口验证判定逻辑（在册 P08/P09 口径） | 审计行真实写入属 boot 族既有证据范围，本轮不复用他代数字 |
| 提示词写端点的开启态实测 | 该门禁仅在 `app.access.enabled=true` 装配生效 | AM-04/05 锁源码形制；SD-05 反向防回潮 | 关闭态行为与改动前逐字一致（零差异），开启态待 boot 轮验证 |

## 五、结论

- 任务书要求的五类越权场景全部有可执行守卫，且判据建立在当前源码与真实代数上（非注释、非历史数字）。
- 本代最严重的两个安全问题不在代码细节里：**默认态整套鉴权不装配**（DEF-01）与**会话面缺租户轴**（DEF-02）；两者分别需用户裁决与 DDL 授权，本轮只做锁定与登记。
- 在册执行器断轴已消除：`PermissionMatrixRunner` 从「零引用死代码」变为被 SR-06/07 驱动，并由 SR-07 自证检出能力。
