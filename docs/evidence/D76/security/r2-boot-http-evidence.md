# D76-R2 真实启动与 HTTP 越权链路取证

- 批次：D76-R2-full-r2
- 生成件：`AccessAssemblyR2BootTest`（真实 Spring 容器＋真实 HTTP＋真实 ai_db）
- 门控：需环境变量 `D76_BOOT_RUN=true`；未执行时本件在报告中标 `NOT RUN`
- 统计口径：下列 3 行为本类实际执行到的臂（每行由臂内断言全绿后追加，不预先写结论）

- SR2-B01 PASS｜prod 档＋enabled=false → 启动失败：java.lang.IllegalStateException: D76-R2／DEF-01 鉴权装配启动闸拒绝启动：R2-01 生产档鉴权未启用：active=[prod] 命中 required-profiles=[prod]，但 app.access.enabled 非 true（缺失或 false 一律视为未装配）。生产形态禁止「鉴权关闭＝默认放行」
- SR2-B02 PASS｜默认档装配鉴权＋匿名与伪造身份全拒（8 枚端点）
- SR2-B03 PASS｜可信身份正向可读＋历史未归属不可见＋跨租户拒＋合成行归零

## 边界

1. token 明文只存在于本进程内存与请求头，库内仅 SHA-256 摘要，本件不落任何凭据值。
2. 合成数据以 `d76-r2-` 前缀标识并在同一次运行内删除，跑完归零（由 SR2-B03 第 6 步断言自证）。
3. 历史 2604 行未归属会话全程未被 UPDATE／DELETE，仅被证明「读不到」。
