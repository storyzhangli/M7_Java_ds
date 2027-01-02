# 架构图 v2（D80 生成件）

- 生成：`ArchitectureBoundaryTest#writesArchitectureGraphV2`（数字与本族断言同源）
- 生成时刻：2027-01-02 16:08:26
- 批次：unset
- 统计口径：节点＝8 层＋包根；边权＝跨层<b>包级边枚数</b>（不是 import 次数）；main 文件 640 件、包级边 112 条

## 一、分层依赖图 v2

```mermaid
graph TD
  API["API rank=1"]
  APP_SERVICE["APP_SERVICE rank=2"]
  AI_ORCHESTRATION["AI_ORCHESTRATION rank=3"]
  RETRIEVAL["RETRIEVAL rank=4"]
  TOOL_ADAPTER["TOOL_ADAPTER rank=5"]
  DOMAIN_DATA["DOMAIN_DATA rank=6"]
  SUPPORT["SUPPORT rank=7"]
  DRILL["DRILL rank=8"]
  AI_ORCHESTRATION -->|x4| APP_SERVICE
  AI_ORCHESTRATION -->|x5| DOMAIN_DATA
  AI_ORCHESTRATION -->|x8| RETRIEVAL
  AI_ORCHESTRATION -->|x9| SUPPORT
  API -->|x2| RETRIEVAL
  API -->|x4| APP_SERVICE
  API -->|x7| DOMAIN_DATA
  API -->|x7| SUPPORT
  APP_SERVICE -->|x17| AI_ORCHESTRATION
  APP_SERVICE -->|x25| DOMAIN_DATA
  APP_SERVICE -->|x30| RETRIEVAL
  APP_SERVICE -->|x38| SUPPORT
  APP_SERVICE -->|x46| TOOL_ADAPTER
  DOMAIN_DATA -->|x6| SUPPORT
  DRILL -->|x22| RETRIEVAL
  DRILL -->|x3| AI_ORCHESTRATION
  RETRIEVAL -->|x1| DRILL
  RETRIEVAL -->|x2| APP_SERVICE
  RETRIEVAL -->|x2| DOMAIN_DATA
  RETRIEVAL -->|x2| TOOL_ADAPTER
  RETRIEVAL -->|x58| SUPPORT
  RETRIEVAL -->|x9| AI_ORCHESTRATION
  SUPPORT -->|x2| DOMAIN_DATA
  SUPPORT -->|x4| RETRIEVAL
  TOOL_ADAPTER -->|x14| APP_SERVICE
  TOOL_ADAPTER -->|x20| RETRIEVAL
  TOOL_ADAPTER -->|x32| SUPPORT
  TOOL_ADAPTER -->|x5| DOMAIN_DATA
  TOOL_ADAPTER -->|x7| AI_ORCHESTRATION
```

- 同层内部边（不画入图，避免噪声）：APP_SERVICE x31、RETRIEVAL x27、TOOL_ADAPTER x6、SUPPORT x12、DRILL x1

## 二、层间边矩阵（行＝源层，列＝目标层，值＝包级边枚数）

| 源\目标 | API | APP_SERVICE | AI_ORCHESTRATION | RETRIEVAL | TOOL_ADAPTER | DOMAIN_DATA | SUPPORT | DRILL |
|---|---|---|---|---|---|---|---|---|
| API | 0 | 4 | 0 | 2 | 0 | 7 | 7 | 0 |
| APP_SERVICE | 0 | 31 | 17 | 30 | 46 | 25 | 38 | 0 |
| AI_ORCHESTRATION | 0 | 4 | 0 | 8 | 0 | 5 | 9 | 0 |
| RETRIEVAL | 0 | 2 | 9 | 27 | 2 | 2 | 58 | 1 |
| TOOL_ADAPTER | 0 | 14 | 7 | 20 | 6 | 5 | 32 | 0 |
| DOMAIN_DATA | 0 | 0 | 0 | 0 | 0 | 0 | 6 | 0 |
| SUPPORT | 0 | 0 | 0 | 4 | 0 | 2 | 12 | 0 |
| DRILL | 0 | 0 | 3 | 22 | 0 | 0 | 0 | 1 |

## 三、互指包对（冻结基线 B2，共 9 对）

- access<->knowledge(1/12)
- common<->knowledge(3/28)
- common<->model(1/1)
- config<->model(1/2)
- equipment<->workflow(4/18)
- knowledge<->rag(1/8)
- knowledge<->tool(2/19)
- logging<->ops(1/2)
- tool<->workflow(9/44)

## 四、反向层边（冻结基线 B3，共 16 条）

- AI_ORCHESTRATION(3)->APP_SERVICE(2) 边=rag->equipment x3
- AI_ORCHESTRATION(3)->APP_SERVICE(2) 边=rag->service x1
- RETRIEVAL(4)->AI_ORCHESTRATION(3) 边=hybrid->rag x8
- RETRIEVAL(4)->AI_ORCHESTRATION(3) 边=knowledge->rag x1
- RETRIEVAL(4)->APP_SERVICE(2) 边=hybrid->equipment x1
- RETRIEVAL(4)->APP_SERVICE(2) 边=knowledge->service x1
- SUPPORT(7)->DOMAIN_DATA(6) 边=common->model x1
- SUPPORT(7)->DOMAIN_DATA(6) 边=config->model x1
- SUPPORT(7)->RETRIEVAL(4) 边=access->knowledge x1
- SUPPORT(7)->RETRIEVAL(4) 边=common->knowledge x3
- TOOL_ADAPTER(5)->AI_ORCHESTRATION(3) 边=mcp->prompt x3
- TOOL_ADAPTER(5)->AI_ORCHESTRATION(3) 边=tool->rag x4
- TOOL_ADAPTER(5)->APP_SERVICE(2) 边=tool->equipment x5
- TOOL_ADAPTER(5)->APP_SERVICE(2) 边=tool->workflow x9
- TOOL_ADAPTER(5)->RETRIEVAL(4) 边=mcp->knowledge x1
- TOOL_ADAPTER(5)->RETRIEVAL(4) 边=tool->knowledge x19

## 五、三态判定

| 判据 | 结果 |
|---|---|
| G1 运行期零触达 `e2e` | PASS（0 命中） |
| G2 控制器零直连数据层 | PASS（0 命中／24 件控制器） |
| G3 main 零测试库引用 | PASS（0 命中） |
| G4 main 零跨代包名串 | PASS（0 命中） |
| G5/G6 反向依赖 API 层 | PASS（0 命中） |
| G7 javax 混用 | PASS（0 命中） |
| B2 互指对 | 冻结＝7，实测＝9 |
| B3 反向层边 | 冻结＝16，实测＝16 |
| B4 第三方根包 | 冻结＝57，实测＝59 |

## 六、边界与射程（不得假称全覆盖）

1. 本族只看<b>显式 import</b>，不解析全限定名直引（如 `new com.zl.d80.x.Y()`）；本代 main 侧全限定直引面实测为零星注释文本，不构成依赖边。
2. 判定粒度＝顶层包；包内子包（如 `workflow/observ`）不单独成节点，故同层内部边只报总数，不做方向判定。
3. 未接入构建期字节码校验（ArchUnit 需新增依赖，属未授权动作）；运行期真实装配面由既有 boot 臂（`@ActiveProfiles("tool")` 等 17＋2 件）承担。
4. 反射／SPI／`Class.forName` 引入的依赖不在本族射程内，属已知盲区。
