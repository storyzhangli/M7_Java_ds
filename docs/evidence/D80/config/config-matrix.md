# 配置矩阵（D80 生成件）

- 生成：`ConfigLayeringTest#writesConfigMatrix`（数字与本族断言同源）
- 批次：unset
- 口径：ENV 名去重 130 枚；布尔默认 23 枚（true 8／false 15）；绑定前缀 22 枚

## 一、分层机制总览

| 机制 | 位置 | 数量 | 说明 |
|---|---|---|---|
| 主配置入口 | `src/main/resources/application.yml` | 1 份（569 行） | 唯一权威入口，无内嵌 `---` 分支 |
| ENV 占位符 | 主 yml `${ENV:default}` | 130 枚去重／135 次出现 | <b>本代真正的环境差异承载面</b> |
| profile 件 | `src/test/resources/application-<name>.yml` | 6 份 | 分层完全在测试侧，main 侧无 profile 件 |
| 模板件 | `application-local.yml.example` | 1 份 | 不参与激活（非 .yml 后缀） |
| 装配条件 | `@ConditionalOnProperty` | ≥55 处 | prefix＋name 双形态 |
| 绑定前缀 | `@ConfigurationProperties` | 22 枚 | 全部落 app. 命名空间 |
| 日志出口 | `src/main/resources/logback-spring.xml` | LOG_HOME 缺省 `../../logs`（可被 `APP_LOG_HOME` 覆盖）；跨线仓名命中 0 处 | 按模块目录解析即本线仓 `logs`，代际子目录 `D80/`（CL-12 锁） |

## 二、profile 矩阵

| 档名 | 文件 | 激活方式 | @ActiveProfiles 引用 | 说明 |
|---|---|---|---|---|
| draft | `application-draft.yml` | 命令行 {@code -Dsurefire.spring.profile=draft} | 0 处 | 无注解引用，默认回归轮<b>不会</b>激活（见 §四） |
| e2e | `application-e2e.yml` | 命令行 {@code -Dsurefire.spring.profile=e2e} | 0 处 | 无注解引用，默认回归轮<b>不会</b>激活（见 §四） |
| experiment | `application-experiment.yml` | 命令行 {@code -Dsurefire.spring.profile=experiment} | 0 处 | 无注解引用，默认回归轮<b>不会</b>激活（见 §四） |
| mcpclient | `application-mcpclient.yml` | 命令行 {@code -Dsurefire.spring.profile=mcpclient} | 0 处 | 无注解引用，默认回归轮<b>不会</b>激活（见 §四） |
| test | `application-test.yml` | 命令行 {@code -Dsurefire.spring.profile=test} | 0 处 | 无注解引用，默认回归轮<b>不会</b>激活（见 §四） |
| tool | `application-tool.yml` | `@ActiveProfiles("tool")` | 20 处 | 注解驱动，容器面主力 |

## 三、开关默认值清单（主 yml，现算）

### 3.1 默认 true（8 枚，全部在册）

- `ACCESS_LOG_ENABLED` = true
- `APP_ACCESS_ENABLED` = true
- `EMBEDDING_ENABLED` = true
- `KNOWLEDGE_TABLE_ENABLED` = true
- `PROMPT_CACHE_ENABLED` = true
- `TWO_EMBEDDING_ENABLED` = true
- `TWO_EMBEDDING_KEY_REQUIRED` = true
- `TWO_PGVECTOR_ENABLED` = true

### 3.2 默认 false（15 枚，fail-closed 面）

- `APP_ACCESS_ENFORCE_ADMIN` = false（安全／暴露／副作用项，必须保持 false）
- `APP_TOOL_ALLOW_WRITE` = false（安全／暴露／副作用项，必须保持 false）
- `APP_TOOL_ENABLED` = false（安全／暴露／副作用项，必须保持 false）
- `APP_TOOL_MODEL_FACING` = false（安全／暴露／副作用项，必须保持 false）
- `D80_FAULT_INJECTION_ENABLED` = false（安全／暴露／副作用项，必须保持 false）
- `D80_RATE_LIMIT_ENABLED` = false
- `D80_SYNC_RETRY_ENABLED` = false（安全／暴露／副作用项，必须保持 false）
- `EMBEDDING_KEY_REQUIRED` = false（安全／暴露／副作用项，必须保持 false）
- `HYBRID_ENABLED` = false（安全／暴露／副作用项，必须保持 false）
- `KNOWLEDGE_TABLE_OCR_ENABLED` = false（安全／暴露／副作用项，必须保持 false）
- `PG_VECTOR_INITIALIZE_SCHEMA` = false（安全／暴露／副作用项，必须保持 false）
- `PG_VECTOR_REMOVE_EXISTING` = false（安全／暴露／副作用项，必须保持 false）
- `RERANK_ENABLED` = false（安全／暴露／副作用项，必须保持 false）
- `RERANK_REMOTE_ENABLED` = false（安全／暴露／副作用项，必须保持 false）
- `VECTOR_INDEX_RECONCILE_ENABLED` = false（安全／暴露／副作用项，必须保持 false）

### 3.3 非布尔 ENV 默认（前 20 枚，余见 yml 原文）

- `MYSQL_URL` = jdbc***（长度 183）
- `MYSQL_USER` = <已脱敏>
- `MYSQL_PASSWORD` = <已脱敏>
- `REDIS_HOST` = 127.***（长度 9）
- `REDIS_PORT` = <已脱敏>
- `REDIS_DATABASE` = <已脱敏>
- `KNOWLEDGE_MAX_FILE_SIZE` = <已脱敏>
- `KNOWLEDGE_MAX_REQUEST_SIZE` = <已脱敏>
- `EMBEDDING_PROVIDER` = LOCA***（长度 5）
- `EMBEDDING_MODEL` = loca***（长度 19）
- `EMBEDDING_MODEL_VERSION` = 2026***（长度 7）
- `EMBEDDING_DIMENSIONS` = <已脱敏>
- `EMBEDDING_MAX_INPUT_LENGTH` = 1200***（长度 5）
- `EMBEDDING_LENGTH_UNIT` = UNIC***（长度 19）
- `EMBEDDING_DISTANCE_METRIC` = COSI***（长度 6）
- `EMBEDDING_INDEX_VERSION` = d80-***（长度 16）
- `EMBEDDING_API_URL` = loca***（长度 18）
- `EMBEDDING_COST_PER_MILLION_INPUT_TOKENS_USD` = <已脱敏>
- `TWO_EMBEDDING_PROVIDER` = BAIL***（长度 7）
- `TWO_EMBEDDING_MODEL` = qwen***（长度 22）

## 四、断链事实与影响（本轮不改 POM，DEC-05）

```text
模块 pom.xml:264  <systemPropertyVariables>
                     <spring.profiles.active>${surefire.spring.profile}</spring.profiles.active>
                   </systemPropertyVariables>
模块/父 pom.xml    <properties> 中无 surefire.spring.profile 默认值  ← 断链点
Maven 3.9.16       未定义属性 → 替换为空串
实测               System.getProperty("spring.profiles.active") = 空
```

- 影响 1：默认回归轮<b>零 profile 激活</b>，`application-test.yml` 与 `application-draft.yml` 等 4 份档名在无 `@ActiveProfiles` 时永不生效。
- 影响 2：`application-test.yml` 首行注释与实测矛盾（它自称由 surefire 激活）；`application-tool.yml` 注释与实测一致（写明需 `-Dsurefire.spring.profile=tool`）。
- 影响 3：需要 profile 的测试只能靠 `@ActiveProfiles`（实测 tool 20 处）。mcpclient 档的容器面须靠命令行或 yml 内嵌属性，属<b>待实测</b>项。
- 建议 diff（需授权，未执行）：`<properties><surefire.spring.profile></surefire.spring.profile></properties>` 给空默认值显式化，或改注释纠偏；两者都会改变装配前提，需全量回归。

## 五、配置分层判定（本轮结论）

1. <b>运行期分层</b>＝单文件 ＋ ENV 默认值（129 枚），没有多文档 profile，属「扁平＋环境变量」型。
2. <b>测试期分层</b>＝6 份 profile 件，但只有 `tool` 一档被注解稳定使用，其余为按需命令行档。
3. 分层<b>不需要搬代码</b>：本轮只做口径澄清＋断言锁定，符合任务书「避免为了分层大量搬代码」。
4. 风险点集中在「未定义属性被替换为空串」这类<b>静默失败</b>，已由 CL-07 转为显式红牌。
