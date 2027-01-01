# RT-B 族 boot 证据（DEC-08 乙 ＋ DEC-10 乙 ＋ DEC-12 甲 只读臂）　生成时刻=2027-01-01 18:43:07
# 门控：D79_BOOT_RUN=true；本族零库面写入（DEC-12 甲），只读臂取证件

容器已启动（profile=tool、app.tool.enabled=true、mcp.server.enabled=false、app.ai.mode=mock、app.access.enabled=false、台账文件面重定向至 boot 子目录）
台账实现类 = com.zl.d79.workflow.route.MybatisRouteDecisionRepository$$SpringCGLIB$$0
工具门面实现类 = com.zl.d79.tool.ToolInvokeService
前态全部 two_ 表行数基线 = {two_approval_resume_task=0, two_auth_principal=0, two_mainline_step=0, two_route_decision=4, two_spare_part_stock=0, two_ticket_approval=0, two_ticket_draft=0, two_vector_chunk_index=8, two_vector_index_task=3, two_workflow_recovery=0, two_workflow_run=0, two_workflow_state=4}

## 结论

- 装配轴：台账实现 bean／mapper 单枚／路由四 bean／MainlineClock 单例——全部实测在册。
- 三口径：表存在＝真、有数据＝假、可查询＝真（列投影与未知列拒读双向取证）。
- 第 10 枚端口真库回读：未登记追踪轴回显 found=false；会话轴未报＝null、报而不中＝false。
- 门面门形：app.access.enabled=false 时 G3 必拦（TOOL_DENIED_CONTEXT、零数据出栈、不触库）；
  端到端放行臂需真主体（写 two_auth_principal），由在册 McpTransportCallFlowTest 的 B/D 族承担。
- 枚数轴：目录 10／MCP 暴露 9／执行器 10，写面唯一枚不在暴露面。
- 写入轴：前后全部 two_ 表行数逐项相等，本表收尾 0 行，无需清理件。
- 未验证（NOT RUN，交由后续代次或授权）：found=true 的读回臂与 uk_two_route_decision_trace 的真库重复拦——二者都需要真实写入行，被 DEC-12 甲 的零写入约束排除，现由 RT-4-10 的仓储替身与 RT-7-05 的列轴三向对账代证。
