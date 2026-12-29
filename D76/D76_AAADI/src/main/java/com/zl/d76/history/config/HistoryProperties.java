package com.zl.d76.history.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 对话历史与上下文窗口配置（前缀 {@code app.ai.history}）。
 *
 * <p>窗口按消息条数控制而非 Token 预算：本项目没有 Token 计数能力，
 * 因此不声称精确 Token 控制，所有参数均支持环境变量外部化覆盖。</p>
 *
 * <p><b>D76-R2／DEF-03</b>：{@code X-Dev-User} 由「无条件生效的开发便利」改为
 * 「独立开关闸控的开发身份入口」——{@link #devUserEnabled} 默认 {@code false}，
 * 关闭时 {@code ChatHistoryService#currentActor} 在无服务端可信身份（AuthContext）
 * 的情况下直接拒绝（稳定码 {@code AUTH_REQUIRED}），不再回退到任何匿名归属。
 * 原 {@code default-owner}（匿名归属 {@code dev-user}）随本轮移除：
 * 无身份即可获得他人可读的 owner 值，本身即越权面。
 * 开启态下租户／部门取自服务端常量 {@link #devTenant}／{@link #devDept}，
 * 客户端无法用请求值指定租户（可信来源纪律）。生产档禁止开启，
 * 由 {@code AccessAssemblyGuard}（R2-02）在启动期拒绝。</p>
 */
@Data
@ConfigurationProperties(prefix = "app.ai.history")
public class HistoryProperties {

    /** 单次模型请求允许携带的最近历史消息条数（用户与助手合计），默认 10 条（约 5 个问答轮次）。 */
    private int contextWindowMessages = 10;

    /** 历史查询接口默认分页大小。 */
    private int defaultPageSize = 20;

    /**
     * 开发身份请求头名称；仅在 {@link #devUserEnabled} 为 true 时参与归属判定。
     * 该值是开发环境归属标识，不是鉴权凭据，永不用于生产。
     */
    private String devUserHeader = "X-Dev-User";

    /**
     * 开发身份头入口总开关（DEF-03）。默认 false＝封死：
     * 无服务端可信身份时一律拒绝，杜绝「任何调用方自称 dev-user 读他人会话」。
     */
    private boolean devUserEnabled = false;

    /** 开发身份头模式下的服务端租户常量（禁止由请求值提供）。 */
    private String devTenant = "dev-tenant";

    /** 开发身份头模式下的服务端部门常量（禁止由请求值提供）。 */
    private String devDept = "dev-dept";

    /** 会话标题取首条用户消息的最大截断字符数。 */
    private int titleMaxLength = 50;
}
