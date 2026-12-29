# D76 鉴权启用策略（D76-R2／DEF-01 交付件）

- 批次：D76-R2-full-r2
- 生成件：`SecurityRemediationR2Test#SR2-01`（真值表由同进程现算，非手工誊写）
- 统计口径：下表 13 行 = AccessAssemblyGuard.verify(Environment, boolean) 的抛错／放行判定

## 一、三档启用策略

| 档 | 判定依据 | 默认态 | 能否关闭 | 关闭后果 |
| --- | --- | --- | --- | --- |
| 本地开发／CI 默认 | 无 active profile 命中 `required-profiles` | 启用（`app.access.enabled=${APP_ACCESS_ENABLED:true}`） | 可用 `APP_ACCESS_ENABLED=false` 应急降级 | 仅 WARN（R2-04），会话面自 DEF-03 起无可信身份即拒，不靠该开关兜底 |
| 测试（test／e2e 等在册 6 枚 profile） | 不在强制档内 | 启用 | 可 | 同上；在册 17 枚 *BootTest 已全部显式声明取值（14 枚 false／3 枚 true），本代仅把 2 枚未显式者补为显式 false，取值本身不变 |
| 生产（prod，或 `required-profiles` 命中的任一档） | `app.access.required-profiles`（默认 `prod`，支持 `*`） | 强制启用 | <b>不可</b> | R2-01 抛 `IllegalStateException` 拒启动 |

## 二、启动闸真值表（实测）

| active profiles | app.access.enabled | required-profiles | 放行 |
| --- | --- | --- | --- |
| `(无)` | true | (默认 prod) | 是 |
| `(无)` | false | (默认 prod) | 是 |
| `(无)` | (键缺失) | (默认 prod) | 是 |
| `prod` | true | (默认 prod) | 是 |
| `prod` | false | (默认 prod) | <b>否（拒启动）</b> |
| `prod` | (键缺失) | (默认 prod) | <b>否（拒启动）</b> |
| `prod,canary` | true | (默认 prod) | 是 |
| `prod,canary` | false | (默认 prod) | <b>否（拒启动）</b> |
| `prod` | true | prod,gray | 是 |
| `gray` | false | prod,gray | <b>否（拒启动）</b> |
| `gray` | true | prod,gray | 是 |
| `local` | false | * | <b>否（拒启动）</b> |
| `local` | true | * | 是 |

## 三、四条规则与语义

| 编号 | 条件 | 动作 | 目的 |
| --- | --- | --- | --- |
| R2-01 | 命中强制档且 `app.access.enabled` 非 `true`（含键缺失） | 拒启动 | 生产不得裸奔；配置写错或漏写都视为未装配 |
| R2-02 | 命中强制档且 `app.ai.history.dev-user-enabled=true` | 拒启动 | 生产禁止伪造身份入口（DEF-03 的不可回潮保证） |
| R2-03 | `app.access.enabled=true` 但 `AccessGuard` bean 缺席 | 拒启动 | 用户硬约束「鉴权组件未装配时禁止启动」；覆盖条件装配被打断与配置中心覆盖两种断裂 |
| R2-04 | 非强制档且鉴权关闭 | 仅 WARN | 保留测试/开发档的显式关闭能力，避免打挂既有回归；豁免登记 DEF-13 |

## 四、「默认启用」的实现分层（重要口径，勿混淆）

- 配置层默认值＝启用：`application.yml` 写 `${APP_ACCESS_ENABLED:true}`；
- 容器层「键缺失＝不装配」：`AccessConfiguration` 的 `@ConditionalOnProperty(name=..., havingValue="true")` 刻意<b>不加</b> `matchIfMissing`，故 `AccessProperties.enabled` 字段兜底仍为 `false`——两态分叉是设计，不是笔误；
- 启动层强制：`AccessAssemblyGuard` 不被该开关条件化（否则关闭态连监管一起消失），以 `SmartInitializingSingleton` 在 Bean 装配完成后、对外服务前判定；
- 形制来源：仓内既有 `knowledge/sync/SyncAdminBoundaryConfiguration` 的「开关与 bean 在场必须一致」手法，本闸复用同一形制而非另造启动钩子。

## 五、本轮同步项（重新冻结，非放宽）

- `ConfigLayeringTest.MUST_BE_FALSE` 移除 `APP_ACCESS_ENABLED`，保留 `APP_ACCESS_ENFORCE_ADMIN`；
- `ENV_BOOLEAN_TRUE` 集合纳入 `APP_ACCESS_ENABLED`（占位符仍为 `${ENV:true}` 形制，枚数口径不变）；
- `SD-02`／`SR-04` 中「默认关闭」三证已按新事实反向重写。
