# 依赖分析（D79 生成件）

- 生成：`DependencyAnalysisTest#writesDependencyAnalysis`（数字与本族断言同源）
- 批次：unset
- 取证口径：**POM 静态解析**（模块 300 行／父 177 行）。classpath 实际版本另有 surefire 报告取证，见 §五，两者口径不同不互替。

## 一、直接依赖（25 枚）

| groupId | artifactId | scope | 版本来源 |
|---|---|---|---|
| com.alibaba | dashscope-sdk-java | compile | ${dashscope.sdk.version} |
| com.openai | openai-java | compile | ${opanai.java.verison} |
| com.baomidou | mybatis-plus-generator | compile | BOM／parent 管版 |
| org.apache.velocity | velocity-engine-core | compile | 2.3 |
| com.baomidou | mybatis-plus-jsqlparser | compile | BOM／parent 管版 |
| com.baomidou | mybatis-plus-spring-boot3-starter | compile | BOM／parent 管版 |
| org.springframework.security | spring-security-crypto | compile | BOM／parent 管版 |
| org.springframework.boot | spring-boot-starter-data-redis | compile | BOM／parent 管版 |
| com.mysql | mysql-connector-j | compile | BOM／parent 管版 |
| org.springframework.boot | spring-boot-starter-web | compile | BOM／parent 管版 |
| org.springframework.boot | spring-boot-starter-validation | compile | BOM／parent 管版 |
| org.springframework.boot | spring-boot-starter-aop | compile | BOM／parent 管版 |
| org.springframework.ai | spring-ai-markdown-document-reader | compile | BOM／parent 管版 |
| org.springframework.ai | spring-ai-pdf-document-reader | compile | BOM／parent 管版 |
| org.apache.pdfbox | pdfbox | compile | BOM／parent 管版 |
| org.springframework.ai | spring-ai-jsoup-document-reader | compile | BOM／parent 管版 |
| org.springframework.ai | spring-ai-tika-document-reader | compile | BOM／parent 管版 |
| org.springframework.ai | spring-ai-starter-model-deepseek | compile | BOM／parent 管版 |
| org.springframework.ai | spring-ai-autoconfigure-mcp-server-common | compile | BOM／parent 管版 |
| org.springframework.ai | spring-ai-starter-mcp-client | compile | BOM／parent 管版 |
| io.projectreactor.netty | reactor-netty-http | compile | BOM／parent 管版 |
| org.springframework.ai | spring-ai-starter-vector-store-pgvector | compile | BOM／parent 管版 |
| org.postgresql | postgresql | compile | BOM／parent 管版 |
| org.projectlombok | lombok | compile | BOM／parent 管版 |
| org.springframework.boot | spring-boot-starter-test | test | BOM／parent 管版 |

## 二、版本在册（父 POM properties，现算）

| 属性 | 值 |
|---|---|
| `java.version` | 21 |
| `spring-ai.version` | 1.1.8 |
| `mybatis-plus.version` | 3.5.17 |
| `pdfbox.version` | 3.0.7 |
| `dashscope.sdk.version` | 2.23.6 |
| `opanai.java.verison` | 4.107.0 |
| `spring-cloud.version` | 2025.0.0 |
| `spring-cloud-alibaba.version` | 2025.0.0.0 |
| `maven-enforcer-plugin.version` | 3.3.0 |
| `enforce.java.range` | [21,) |

- 父 GAV：`org.ai.m7ds.qw:D79:1.0-SNAPSHOT`（自有 SNAPSHOT）
- Boot 基线：`spring-boot-starter-parent:3.5.16`；enforcer：requireJavaVersion＋requireMavenVersion（4 处引用）
- <b>命名卫生缺陷（登记不改）</b>：属性名 `opanai.java.verison` 双处拼错（少 `c`、`verison`），定义与引用一致故构建闭环无断链；改名需 POM 授权，属 DEC 登记项。

## 三、第三方命名空间归因（59 枚）

| 命名空间 | 引用文件数 | 归因 |
|---|---|---|
| `com.alibaba.dashscope` | 2 | 直接依赖 `com.alibaba:dashscope-sdk-java`（${dashscope.sdk.version}＝2.23.6） |
| `com.baomidou.mybatisplus` | 45 | 直接依赖 baomidou 三件（starter／jsqlparser／generator，${mybatis-plus.version}＝3.5.17） |
| `com.fasterxml.jackson` | 41 | 传递：`spring-boot-starter-web` → starter-json → jackson-databind |
| `com.zaxxer.hikari` | 2 | 传递：`mybatis-plus-spring-boot3-starter` → spring-boot-starter-jdbc → HikariCP |
| `io.micrometer.core` | 1 | 传递：spring-boot 可观测底座 → io.micrometer:micrometer-core（1.15.12，dependency:tree 留痕 docs/temp_docs/D79/dtree-micrometer.txt；D79-R1 观测指标面消费） |
| `io.micrometer.observation` | 1 | 传递：spring-ai 可观测面 → micrometer-observation（隐式，DA-07） |
| `io.modelcontextprotocol.client` | 3 | 传递：`spring-ai-starter-mcp-client` → io.modelcontextprotocol.sdk:mcp（0.18.3） |
| `io.modelcontextprotocol.common` | 2 | 传递：MCP SDK 公共件（同上） |
| `io.modelcontextprotocol.json` | 5 | 传递：MCP SDK JSON 抽象（同上） |
| `io.modelcontextprotocol.server` | 8 | 传递：`spring-ai-autoconfigure-mcp-server-common` → MCP SDK server |
| `io.modelcontextprotocol.spec` | 7 | 传递：MCP SDK 协议规范件（同上） |
| `io.netty.channel` | 2 | 传递：`reactor-netty-http` → netty-transport |
| `jakarta.annotation.PostConstruct` | 5 | 传递：`spring-boot-starter` → jakarta.annotation-api |
| `jakarta.annotation.PreDestroy` | 1 | 传递：`spring-boot-starter` → jakarta.annotation-api（D79 资源释放 @PreDestroy 挂接） |
| `jakarta.servlet.FilterChain` | 3 | 传递：`spring-boot-starter-web` → tomcat-embed-core（Servlet 6） |
| `jakarta.servlet.ServletConfig` | 1 | 传递：同上 |
| `jakarta.servlet.ServletException` | 4 | 传递：同上 |
| `jakarta.servlet.ServletInputStream` | 1 | 传递：同上 |
| `jakarta.servlet.ServletOutputStream` | 1 | 传递：同上 |
| `jakarta.servlet.WriteListener` | 1 | 传递：同上 |
| `jakarta.servlet.http` | 13 | 传递：同上（tomcat-embed-core） |
| `jakarta.validation.ConstraintViolationException` | 1 | 传递：同上 |
| `jakarta.validation.Valid` | 9 | 传递：同上 |
| `jakarta.validation.constraints` | 13 | 传递：`spring-boot-starter-validation` → jakarta.validation-api 3.0.2 |
| `lombok.AllArgsConstructor` | 1 | 直接依赖 `org.projectlombok:lombok`（注解处理器） |
| `lombok.Data` | 51 | 直接依赖 lombok |
| `lombok.Getter` | 1 | 直接依赖 lombok |
| `lombok.NoArgsConstructor` | 14 | 直接依赖 lombok |
| `lombok.ToString` | 3 | 直接依赖 lombok |
| `lombok.extern.slf4j` | 43 | 直接依赖 lombok（@Slf4j） |
| `org.apache.ibatis` | 15 | 传递：`mybatis-plus-spring-boot3-starter` → mybatis 内核 |
| `org.apache.pdfbox` | 3 | 直接依赖 `org.apache.pdfbox:pdfbox`（${pdfbox.version}＝3.0.7）＋ spring-ai-pdf-document-reader |
| `org.apache.tika` | 1 | 传递：`spring-ai-tika-document-reader` → tika-core |
| `org.aspectj.lang` | 1 | 传递：`spring-boot-starter-aop` → aspectjweaver |
| `org.jsoup.Jsoup` | 1 | 传递：`spring-ai-jsoup-document-reader` → jsoup |
| `org.jsoup.nodes` | 1 | 传递：同上 |
| `org.jsoup.select` | 1 | 传递：同上 |
| `org.slf4j.Logger` | 54 | 传递：`spring-boot-starter` → spring-boot-starter-logging → slf4j-api |
| `org.slf4j.LoggerFactory` | 55 | 传递：同上 |
| `org.slf4j.MDC` | 5 | 传递：同上（日志脱敏与 TraceId 的落地通道） |
| `org.springframework.ai` | 45 | `spring-ai-bom:1.1.8` 所辖（deepseek starter／commons／mcp／pgvector／document readers） |
| `org.springframework.beans` | 52 | `spring-boot-starter-parent:3.5.16` 所辖 spring-beans |
| `org.springframework.boot` | 74 | `spring-boot-starter-parent:3.5.16` 所辖 boot 核心 |
| `org.springframework.context` | 31 | 同上（spring-context，含 scheduling／stereotype） |
| `org.springframework.core` | 11 | 同上（spring-core，含 util） |
| `org.springframework.dao` | 14 | 传递：spring-tx／mybatis-plus → spring-tx（含 dao 抽象） |
| `org.springframework.data` | 2 | 直接依赖 `spring-boot-starter-data-redis` → spring-data-redis |
| `org.springframework.http` | 7 | 传递：`spring-boot-starter-web` → spring-web |
| `org.springframework.jdbc` | 16 | 传递：`mybatis-plus-spring-boot3-starter` → spring-jdbc |
| `org.springframework.retry` | 6 | 传递：spring-ai 重试面 → spring-retry（<b>隐式，DA-07 风险项</b>） |
| `org.springframework.scheduling` | 3 | spring-context 自带（后台任务／cron 通道） |
| `org.springframework.stereotype` | 74 | spring-context 自带 |
| `org.springframework.transaction` | 10 | 传递：spring-tx（经 jdbc／mybatis-plus） |
| `org.springframework.util` | 32 | spring-core 自带 |
| `org.springframework.validation` | 8 | spring-context 自带（validation 抽象） |
| `org.springframework.web` | 33 | 传递：`spring-boot-starter-web` → spring-webmvc |
| `reactor.core.Disposable` | 1 | 传递：`reactor-netty-http` → reactor-core |
| `reactor.core.publisher` | 6 | 传递：同上（SSE／流式返回的运行前提） |
| `reactor.netty.http` | 1 | 直接依赖 `io.projectreactor.netty:reactor-netty-http` |

## 四、隐式（传递）依赖风险面

- `com.fasterxml.jackson`：源码在用，POM 无直接声明
- `com.zaxxer.hikari`：源码在用，POM 无直接声明
- `io.micrometer.core`：源码在用，POM 无直接声明
- `io.micrometer.observation`：源码在用，POM 无直接声明
- `io.modelcontextprotocol.client`：源码在用，POM 无直接声明
- `io.modelcontextprotocol.common`：源码在用，POM 无直接声明
- `io.modelcontextprotocol.json`：源码在用，POM 无直接声明
- `io.modelcontextprotocol.server`：源码在用，POM 无直接声明
- `io.modelcontextprotocol.spec`：源码在用，POM 无直接声明
- `jakarta.annotation.PostConstruct`：源码在用，POM 无直接声明
- `jakarta.servlet.FilterChain`：源码在用，POM 无直接声明
- `jakarta.servlet.ServletConfig`：源码在用，POM 无直接声明
- `jakarta.servlet.ServletException`：源码在用，POM 无直接声明
- `jakarta.servlet.ServletInputStream`：源码在用，POM 无直接声明
- `jakarta.servlet.ServletOutputStream`：源码在用，POM 无直接声明
- `jakarta.servlet.WriteListener`：源码在用，POM 无直接声明
- `jakarta.servlet.http`：源码在用，POM 无直接声明
- `org.apache.ibatis`：源码在用，POM 无直接声明
- `org.apache.tika`：源码在用，POM 无直接声明
- `org.aspectj.lang`：源码在用，POM 无直接声明
- `org.jsoup.Jsoup`：源码在用，POM 无直接声明
- `org.jsoup.nodes`：源码在用，POM 无直接声明
- `org.jsoup.select`：源码在用，POM 无直接声明
- `org.slf4j.Logger`：源码在用，POM 无直接声明
- `org.slf4j.LoggerFactory`：源码在用，POM 无直接声明
- `org.slf4j.MDC`：源码在用，POM 无直接声明
- `org.springframework.retry`：源码在用，POM 无直接声明
- `reactor.core.Disposable`：源码在用，POM 无直接声明
- `reactor.core.publisher`：源码在用，POM 无直接声明

> 处置：本轮<b>不补声明、不 exclude</b>（POM 变更需授权，DEC-06）；风险是上游 BOM 换版即编译期暴雷。若后续要固化，最小动作是把 `org.springframework.retry`、`io.micrometer:micrometer-observation`、`io.modelcontextprotocol.sdk:mcp` 提为直接依赖并锁版本。

## 五、classpath 实际版本（另一口径，取证位置）

下表来自 surefire 报告内 classpath 现读（非 POM 声明值，二者不可互替），取证脚本与日志：`logs/D79/S1-baseline-single.log` 及 `target/surefire-reports/TEST-com.zl.d79.workflow.observ.ObservStructureTest.xml`：

| 构件 | 实测版本 |
|---|---|
| spring-boot | 3.5.16 |
| spring-framework | 6.2.19 |
| spring-ai | 1.1.8 |
| mcp sdk | 0.18.3 |
| mybatis-plus | 3.5.17 |
| mysql-connector-j | 9.7.0 |
| postgresql | 42.7.11 |
| tomcat-embed-core | 10.1.55 |
| junit-jupiter | 5.12.2 |
| mockito | 5.17.0 |
| assertj | 3.27.7 |
| logback | 1.5.34 |
| pdfbox | 3.0.7 |
| jsqlparser | 5.2 |
| reactor-netty | 1.2.18 |
| lettuce | 6.6.0 |
| jtokkit | 1.1.0 |

- 并存事实：`javax.validation:validation-api:1.1.0.Final`（经 `spring-ai-commons → jackson-module-jsonSchema` 传递）与 `jakarta.validation-api:3.0.2` 同时在 classpath；源码侧零 `javax.validation` 引用（DA-06 已锁），故不构成功能冲突，仅登记。

## 六、结论（依赖边界三句话）

1. 依赖面<b>收敛</b>：25 枚直接依赖全部在册，硬编码版本仅 1 枚，无第三方 SNAPSHOT。
2. 真实复杂度在<b>传递层</b>：57 个命名空间里 28 个是隐式引用，这是本代最大的升级风险，已在 §四逐条登记。
3. 本轮<b>未改 POM</b>（DEC-05／DEC-06），架构整理的落点在职责边界与配置口径，不制造依赖变更的连带回归成本。
