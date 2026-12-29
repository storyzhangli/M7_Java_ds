package com.zl.d76.history;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zl.d76.history.config.HistoryProperties;
import com.zl.d76.history.mapper.ChatSessionMapper;
import com.zl.d76.history.mapper.HistoryMessageMapper;
import com.zl.d76.history.model.ChatSession;
import com.zl.d76.history.model.HistoryMessage;
import com.zl.d76.history.model.MessageStatus;
import com.zl.d76.history.model.SessionStatus;
import com.zl.d76.history.po.ChatSessionPO;
import com.zl.d76.history.po.HistoryMessagePO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 对话历史核心服务：负责会话生命周期、消息状态机、上下文窗口选取与历史分页查询。
 *
 * <p>设计要点：</p>
 * <ul>
 *     <li>写入路径只此一条，不引入 Spring AI ChatMemory/Advisor，从结构上避免双写；</li>
 *     <li>每个状态变更都是独立短事务，模型 HTTP 调用在事务外，不持有数据库连接等待外部响应；</li>
 *     <li>会话内序号分配先对 chat_session 父行加排他记录锁（父行 X 锁），同会话写事务被
 *     完全串行化后再以普通 SELECT 取最大序号加一，唯一约束 uk_session_sequence 兜底；
 *     不使用消息表 {@code SELECT MAX ... FOR UPDATE}，避免间隙锁与插入意向锁互斥导致的
 *     InnoDB 1213 死锁；</li>
 *     <li>父行锁必须是写事务内的第一条语句、先于任何普通 SELECT：REPEATABLE READ
 *     （可重复读）隔离级别下首次一致性读会建立读视图，若先读后锁，锁等待结束后取号
 *     仍走旧视图而读不到并发事务已提交的序号，会触发 uk_session_sequence 重复键；</li>
 *     <li>上下文窗口只包含 COMPLETED 消息，PENDING/FAILED/INTERRUPTED 不进入模型请求。</li>
 * </ul>
 *
 * <p><b>D76-R2／DEF-02＋DEF-03 的归属纪律（本类是会话面唯一归属判定点）</b>：</p>
 * <ol>
 *     <li>身份三元组（userId／tenantId／deptId）只承认两个来源——
 *     服务端 {@link com.zl.d76.access.AuthContext}（{@code app.access.enabled=true} 时由
 *     {@code AuthContextFilter} 从凭据表解析），或 {@code app.ai.history.dev-user-enabled=true}
 *     时的开发身份头＋服务端租户常量。请求体、模型输出、{@code owner} 入参本身一律不作为租户来源；</li>
 *     <li>会话与消息的<b>每一条</b> SQL（锁行、取号、单行读、分页、上下文窗口）都带
 *     {@code tenant_id} 条件，禁止「仅凭 userId／sessionId 查询」；</li>
 *     <li>历史遗留行 {@code tenant_id IS NULL}＝未归属，读取一律拒绝（fail-closed），
 *     不视为公共可读；回填口径与不可归属处置见
 *     {@code docs/evidence/D76/migration/}；</li>
 *     <li>入参 {@code owner} 必须与可信身份的 userId 逐字相等，否则
 *     {@code AUTH_OWNER_MISMATCH} 拒绝——关闭「传他人 userId 即读他人会话」；</li>
 *     <li>拒绝异常沿用本类既有通道（{@link IllegalArgumentException} ＋ 全局异常处理器
 *     → 4001 ＋ 稳定原因码），不新增 ResultCode、不引入 access 包异常类型（避免新增层间边）。</li>
 * </ol>
 */
@Slf4j
@Service
public class ChatHistoryService {

    /** 用户消息角色。 */
    public static final String ROLE_USER = "user";

    /** 助手消息角色。 */
    public static final String ROLE_ASSISTANT = "assistant";

    /** 分页大小硬上限，防止客户端一次拉取超大结果集。 */
    private static final int MAX_PAGE_SIZE = 100;

    /** 稳定拒绝原因码：无服务端可信身份，且开发身份入口未开启。 */
    public static final String REASON_AUTH_REQUIRED = "AUTH_REQUIRED";

    /** 稳定拒绝原因码：可信身份存在但缺租户标识（凭据表数据不完整）。 */
    public static final String REASON_TENANT_MISSING = "AUTH_TENANT_MISSING";

    /** 稳定拒绝原因码：入参 owner 与可信身份 userId 不一致（伪造归属）。 */
    public static final String REASON_OWNER_MISMATCH = "AUTH_OWNER_MISMATCH";

    /** 稳定拒绝原因码：会话行租户未归属或与可信租户不一致（对客户端统一收敛为不存在/无权）。 */
    static final String REASON_TENANT_MISMATCH = "AUTH_TENANT_MISMATCH";

    /** 客户端可见的统一拒绝文案：不区分「不存在」与「无权」，不泄露资源存在性（OWASP 口径）。 */
    private static final String DENY_SESSION = "会话不存在或无权访问";

    private final ChatSessionMapper sessionMapper;

    private final HistoryMessageMapper messageMapper;

    private final HistoryProperties properties;

    public ChatHistoryService(ChatSessionMapper sessionMapper,
                              HistoryMessageMapper messageMapper,
                              HistoryProperties properties) {
        this.sessionMapper = sessionMapper;
        this.messageMapper = messageMapper;
        this.properties = properties;
    }

    /**
     * 一轮开始的返回：会话与已落库的 PENDING 用户消息。
     */
    public record TurnStart(ChatSession session, HistoryMessage userMessage) {
    }

    /**
     * 领域分页结果，不向上层暴露 MyBatis-Plus 的 Page 类型。
     */
    public record PageResult<T>(List<T> records, long total, long page, long size) {
    }

    /**
     * 服务端可信归属三元组（D76-R2／DEF-02）。
     *
     * @param userId   归属用户；来源只可能是 {@code AuthContext.userId} 或开启态开发身份头
     * @param tenantId 归属租户；来源只可能是 {@code AuthContext.tenantId} 或服务端常量
     * @param deptId   归属部门；同上，允许为空（表示上下文未提供，不参与等值判定）
     */
    public record SessionActor(String userId, String tenantId, String deptId) {
    }

    /**
     * 解析开发身份标识（唯一身份入口，四枚控制器共用）。
     *
     * <p>判定顺序：服务端 {@code AuthContext} 优先（此时 {@code headerValue} 完全不参与判定）；
     * 无上下文且 {@code app.ai.history.dev-user-enabled=true} 时才接受请求头；
     * 其余情形一律拒绝——不再有「无身份即归属 dev-user」的匿名兜底（DEF-03）。</p>
     *
     * @param headerValue 请求头原始值（仅开启态参与判定）
     * @throws IllegalArgumentException 无可信身份（稳定原因码 {@value #REASON_AUTH_REQUIRED}）
     *                                  或开发身份值非法
     */
    public String resolveOwner(String headerValue) {
        com.zl.d76.access.AuthContext context = com.zl.d76.access.AuthContextHolder.get();
        if (context != null) {
            String userId = context.userId();
            if (!StringUtils.hasText(userId)) {
                throw reject(REASON_AUTH_REQUIRED, "可信身份缺少 userId");
            }
            return userId.trim();
        }
        if (!properties.isDevUserEnabled()) {
            // 生产默认形态：请求头不被采信，无服务端身份即拒绝，不降级为匿名归属
            throw reject(REASON_AUTH_REQUIRED,
                    "缺少服务端可信身份，且开发身份入口未开启（app.ai.history.dev-user-enabled=false）");
        }
        return validateDevUser(headerValue);
    }

    /**
     * 解析当前请求的可信归属三元组（DEF-02 的全部 SQL 位点共用此唯一出口）。
     *
     * @param claimedOwner 调用侧已解析的归属标识；与可信身份不一致时拒绝
     */
    public SessionActor currentActor(String claimedOwner) {
        String owner = StringUtils.hasText(claimedOwner) ? claimedOwner.trim() : null;
        com.zl.d76.access.AuthContext context = com.zl.d76.access.AuthContextHolder.get();
        if (context != null) {
            String trusted = StringUtils.hasText(context.userId()) ? context.userId().trim() : null;
            if (trusted == null) {
                throw reject(REASON_AUTH_REQUIRED, "可信身份缺少 userId");
            }
            if (owner != null && !trusted.equals(owner)) {
                throw reject(REASON_OWNER_MISMATCH,
                        "入参归属与可信身份不一致，禁止以参数指定他人身份读取会话");
            }
            if (!StringUtils.hasText(context.tenantId())) {
                throw reject(REASON_TENANT_MISSING, "可信身份缺少租户标识，拒绝访问会话");
            }
            return new SessionActor(trusted, context.tenantId().trim(),
                    StringUtils.hasText(context.deptId()) ? context.deptId().trim() : null);
        }
        if (!properties.isDevUserEnabled() || owner == null) {
            throw reject(REASON_AUTH_REQUIRED,
                    "缺少可信身份与服务端租户来源，拒绝访问会话（开发身份入口未开启或无归属标识）");
        }
        validateDevUser(owner);
        String devTenant = properties.getDevTenant();
        if (!StringUtils.hasText(devTenant)) {
            throw reject(REASON_TENANT_MISSING, "开发身份模式的租户常量未配置（app.ai.history.dev-tenant）");
        }
        return new SessionActor(owner, devTenant.trim(),
                StringUtils.hasText(properties.getDevDept()) ? properties.getDevDept().trim() : null);
    }

    /**
     * 无 owner 入参的读位点（如上下文窗口）所用的服务端租户条件。
     *
     * <p>调用前提：本轮会话已在同请求内经 {@link #requireOwnedSession} 闸门；
     * 本方法只负责把租户条件带进 SQL，不替代归属校验。</p>
     */
    private String trustedTenant() {
        com.zl.d76.access.AuthContext context = com.zl.d76.access.AuthContextHolder.get();
        if (context != null) {
            if (!StringUtils.hasText(context.tenantId())) {
                throw reject(REASON_TENANT_MISSING, "可信身份缺少租户标识，拒绝访问会话");
            }
            return context.tenantId().trim();
        }
        if (!properties.isDevUserEnabled() || !StringUtils.hasText(properties.getDevTenant())) {
            throw reject(REASON_AUTH_REQUIRED, "缺少可信租户来源，拒绝读取会话上下文");
        }
        return properties.getDevTenant().trim();
    }

    /** 开发身份头值的合法性校验（仅开启态调用）。 */
    private String validateDevUser(String headerValue) {
        if (!StringUtils.hasText(headerValue)) {
            throw reject(REASON_AUTH_REQUIRED, "开启态开发身份入口仍要求请求头携带身份");
        }
        String value = headerValue.trim();
        if (value.length() > 64 || !value.matches("[A-Za-z0-9_-]+")) {
            throw new IllegalArgumentException("开发身份标识非法，仅允许字母数字、下划线与连字符，长度不超过64");
        }
        return value;
    }

    /** 统一拒绝构造：复用既有 {@link IllegalArgumentException} → 4001 通道，附带稳定原因码。 */
    private static IllegalArgumentException reject(String reasonCode, String detail) {
        return new IllegalArgumentException(detail + "（" + reasonCode + "）");
    }


    /**
     * 一轮开始（短事务）：创建或打开会话，并写入 PENDING 用户消息。
     *
     * @param owner               开发归属
     * @param requestedSessionId  客户端指定的会话标识，空表示新建会话
     * @param scene               角色场景，普通链路为空串
     * @param templateId          角色链路绑定模板，普通链路为空串
     * @param templateVersion     绑定时刻模板版本
     * @param userMessage         用户输入正文
     */
    @Transactional
    public TurnStart startTurn(String owner, String requestedSessionId, String scene,
                               String templateId, int templateVersion, String userMessage) {
        SessionActor actor = currentActor(owner);
        boolean openingExisting = StringUtils.hasText(requestedSessionId);
        // 已有会话：父行锁必须是事务内第一条语句，先于任何一致性读。
        // REPEATABLE READ 下普通 SELECT 会在首次读取时建立一致性读视图，若先执行
        // requireOwnedSession 的普通查询，FOR UPDATE 阻塞结束后同事务的 MAX 仍用旧视图，
        // 读不到并发事务已提交的序号，会导致唯一约束重复键。
        if (openingExisting) {
            sessionMapper.lockSessionForUpdate(requestedSessionId, actor.tenantId());
        }
        ChatSession session = openOrCreateSession(actor, requestedSessionId,
                nullToEmpty(scene), nullToEmpty(templateId), templateVersion, userMessage);
        if (!openingExisting) {
            // 新会话：父行由本事务插入后再加锁；INSERT 不创建一致性读视图，不影响后续取号
            sessionMapper.lockSessionForUpdate(session.getSessionId(), actor.tenantId());
        }
        HistoryMessage user = newMessage(session, nextSequence(session.getSessionId(), actor.tenantId()),
                ROLE_USER, userMessage, MessageStatus.PENDING);
        HistoryMessagePO userPO = toMessagePO(user);
        messageMapper.insert(userPO);
        // 自增主键回写领域对象，保证后续 updateById 能命中本行
        user.setId(userPO.getId());
        touchSession(session);
        sessionMapper.updateById(toSessionPO(session));
        log.info("对话轮次开始，sessionId={}，owner={}，sequence={}",
                session.getSessionId(), owner, user.getSequenceNo());
        return new TurnStart(session, user);
    }

    /**
     * 正常完成一轮（短事务）：用户消息置为 COMPLETED，插入 COMPLETED 助手消息。
     *
     * @param turn             startTurn 返回的轮次上下文
     * @param assistantContent 助手完整回复
     * @param modelName        产出回复的模型名
     */
    @Transactional
    public HistoryMessage completeTurn(TurnStart turn, String assistantContent, String modelName) {
        ChatSession session = turn.session();
        HistoryMessage user = turn.userMessage();
        // 父行 X 锁：与其他写事务串行，保证取号看到的是已提交的最大序号
        // R2／DEF-02：锁位点带可信租户条件，且行内租户必须与当前可信上下文一致
        String tenant = requireSessionTenant(session);
        sessionMapper.lockSessionForUpdate(session.getSessionId(), tenant);
        user.setStatus(MessageStatus.COMPLETED);
        user.setUpdatedAt(LocalDateTime.now());
        messageMapper.updateById(toMessagePO(user));

        HistoryMessage assistant = newMessage(session, nextSequence(session.getSessionId(), tenant),
                ROLE_ASSISTANT, assistantContent, MessageStatus.COMPLETED);
        assistant.setModelName(nullToEmpty(modelName));
        messageMapper.insert(toMessagePO(assistant));

        touchSession(session);
        sessionMapper.updateById(toSessionPO(session));
        log.info("对话轮次完成，sessionId={}，用户序号={}，助手序号={}",
                session.getSessionId(), user.getSequenceNo(), assistant.getSequenceNo());
        return assistant;
    }

    /**
     * 模型调用失败（短事务）：用户消息置为 FAILED 并记录安全错误信息，不伪造助手成功消息。
     */
    @Transactional
    public void failTurn(TurnStart turn, String errorCode, String errorMessage) {
        ChatSession session = turn.session();
        HistoryMessage user = turn.userMessage();
        user.setStatus(MessageStatus.FAILED);
        user.setErrorCode(safeTruncate(errorCode, 32));
        user.setErrorMessage(safeTruncate(errorMessage, 500));
        user.setUpdatedAt(LocalDateTime.now());
        messageMapper.updateById(toMessagePO(user));

        touchSession(session);
        sessionMapper.updateById(toSessionPO(session));
        log.warn("对话轮次失败，sessionId={}，errorCode={}，用户序号={}",
                session.getSessionId(), user.getErrorCode(), user.getSequenceNo());
    }

    /**
     * 流式输出中断（短事务）：用户消息置为 INTERRUPTED；存在部分正文时保留一条
     * INTERRUPTED 助手消息，无任何正文时不插入助手消息。
     */
    @Transactional
    public HistoryMessage interruptTurn(TurnStart turn, String partialContent, String modelName,
                                        String errorCode, String errorMessage) {
        ChatSession session = turn.session();
        HistoryMessage user = turn.userMessage();
        // 父行 X 锁：串行化同会话写事务，保证部分助手消息序号正确
        String tenant = requireSessionTenant(session);
        sessionMapper.lockSessionForUpdate(session.getSessionId(), tenant);
        user.setStatus(MessageStatus.INTERRUPTED);
        user.setErrorCode(safeTruncate(errorCode, 32));
        user.setErrorMessage(safeTruncate(errorMessage, 500));
        user.setUpdatedAt(LocalDateTime.now());
        messageMapper.updateById(toMessagePO(user));

        HistoryMessage assistant = null;
        if (StringUtils.hasText(partialContent)) {
            assistant = newMessage(session, nextSequence(session.getSessionId(), tenant),
                    ROLE_ASSISTANT, partialContent, MessageStatus.INTERRUPTED);
            assistant.setModelName(nullToEmpty(modelName));
            assistant.setErrorCode(safeTruncate(errorCode, 32));
            assistant.setErrorMessage(safeTruncate(errorMessage, 500));
            messageMapper.insert(toMessagePO(assistant));
        }

        touchSession(session);
        sessionMapper.updateById(toSessionPO(session));
        log.warn("对话轮次中断，sessionId={}，保留助手部分内容={}",
                session.getSessionId(), assistant != null);
        return assistant;
    }

    /**
     * 选取送入模型的上下文窗口：最近 N 条 COMPLETED 消息，按序号正序返回。
     *
     * <p>若窗口首条为孤立 assistant 消息，则向前补一条 user，保证问答轮次完整。
     * 非成功状态消息一律不进入窗口，避免失败/中断内容污染下一轮上下文。</p>
     */
    public List<HistoryMessage> getContextWindow(String sessionId) {
        int limit = Math.max(1, properties.getContextWindowMessages());
        // R2／DEF-02：窗口读取不得「仅凭 sessionId」——补服务端可信租户条件
        String tenant = trustedTenant();
        List<HistoryMessagePO> rows = messageMapper.selectList(
                new LambdaQueryWrapper<HistoryMessagePO>()
                        .eq(HistoryMessagePO::getSessionId, sessionId)
                        .eq(HistoryMessagePO::getTenantId, tenant)
                        .eq(HistoryMessagePO::getStatus, MessageStatus.COMPLETED.name())
                        .orderByDesc(HistoryMessagePO::getSequenceNo)
                        .last("LIMIT " + limit));
        List<HistoryMessage> window = new ArrayList<>(rows.stream().map(this::toMessage).toList());
        Collections.reverse(window);

        if (!window.isEmpty() && ROLE_ASSISTANT.equals(window.get(0).getRole())) {
            HistoryMessage precedingUser = findPrecedingUser(sessionId, tenant, window.get(0).getSequenceNo());
            if (precedingUser != null) {
                List<HistoryMessage> expanded = new ArrayList<>(window.size() + 1);
                expanded.add(precedingUser);
                expanded.addAll(window);
                window = expanded;
            }
        }
        return window;
    }

    /**
     * 会话分页查询：仅返回当前归属的会话，按最近消息时间倒序。
     */
    public PageResult<ChatSession> pageSessions(String owner, int page, int size) {
        SessionActor actor = currentActor(owner);
        Page<ChatSessionPO> query = new Page<>(normalizePage(page), normalizeSize(size));
        Page<ChatSessionPO> result = sessionMapper.selectPage(query,
                new LambdaQueryWrapper<ChatSessionPO>()
                        .eq(ChatSessionPO::getOwnerId, actor.userId())
                        // R2／DEF-02：owner 之外必须叠加可信租户；NULL（未归属）天然被排除
                        .eq(ChatSessionPO::getTenantId, actor.tenantId())
                        .orderByDesc(ChatSessionPO::getLastMessageAt));
        List<ChatSession> records = result.getRecords().stream().map(this::toSession).toList();
        return new PageResult<>(records, result.getTotal(), result.getCurrent(), result.getSize());
    }

    /**
     * 消息分页查询：先校验会话归属，再按序号正序返回。
     */
    public PageResult<HistoryMessage> pageMessages(String owner, String sessionId, int page, int size) {
        SessionActor actor = currentActor(owner);
        ChatSession session = requireOwnedSession(actor.userId(), sessionId);
        Page<HistoryMessagePO> query = new Page<>(normalizePage(page), normalizeSize(size));
        Page<HistoryMessagePO> result = messageMapper.selectPage(query,
                new LambdaQueryWrapper<HistoryMessagePO>()
                        .eq(HistoryMessagePO::getSessionId, sessionId)
                        // R2／DEF-02：消息分页同样带租户条件（冗余列），不只依赖调用顺序
                        .eq(HistoryMessagePO::getTenantId, session.getTenantId())
                        .orderByAsc(HistoryMessagePO::getSequenceNo));
        List<HistoryMessage> records = result.getRecords().stream().map(this::toMessage).toList();
        return new PageResult<>(records, result.getTotal(), result.getCurrent(), result.getSize());
    }

    /**
     * 校验会话存在且归属当前可信身份；不存在、未归属、跨租户、非本人一律抛同一文案，
     * 不泄露资源是否存在（OWASP Access Control 口径）。
     *
     * <p><b>D76-R2／DEF-02 判定顺序</b>（方法签名保持二参，租户来自可信上下文，
     * 不新增调用方必传参数）：</p>
     * <ol>
     *     <li>{@code currentActor(owner)}：无身份／owner 与可信 userId 不一致／上下文缺租户 → 拒绝；</li>
     *     <li>单行读带 {@code session_id + tenant_id} 双条件；</li>
     *     <li>行缺失，或行的 {@code tenant_id} 为 {@code NULL}（历史未归属）
     *     或与可信租户不一致 → 统一拒绝（fail-closed，禁默认放行）；</li>
     *     <li>{@code owner_id} 不等 → 统一拒绝。</li>
     * </ol>
     */
    public ChatSession requireOwnedSession(String owner, String sessionId) {
        if (!StringUtils.hasText(sessionId)) {
            throw new IllegalArgumentException("会话标识不能为空");
        }
        SessionActor actor = currentActor(owner);
        ChatSessionPO po = sessionMapper.selectOne(new LambdaQueryWrapper<ChatSessionPO>()
                .eq(ChatSessionPO::getSessionId, sessionId)
                .eq(ChatSessionPO::getTenantId, actor.tenantId())
                .last("LIMIT 1"));
        if (po == null) {
            // 不区分「不存在」「属于其他租户」「未归属」三类，避免租户枚举与归属探测
            log.info("会话归属校验拒绝: reason={}, tenant={}, sessionId={}",
                    REASON_TENANT_MISMATCH, actor.tenantId(), sessionId);
            throw new IllegalArgumentException(DENY_SESSION);
        }
        if (!actor.userId().equals(po.getOwnerId())) {
            log.warn("会话 owner 与可信身份不一致: sessionId={}, tenant={}", sessionId, actor.tenantId());
            throw new IllegalArgumentException(DENY_SESSION);
        }
        // 行内租户交叉核对（纵深防御，与本方法 javadoc 的声明逐字一致）：
        // SQL 已按 tenant_id 过滤，但「未归属行被返回」只可能来自映射/缓存/仓储被替换，
        // 此时必须拒而不是放行——历史 NULL 行默认放行正是 DEF-02 要消除的缺陷面。
        if (!StringUtils.hasText(po.getTenantId())
                || !actor.tenantId().equals(po.getTenantId().trim())) {
            log.info("会话归属校验拒绝: reason={}, tenant={}, sessionId={}",
                    REASON_TENANT_MISMATCH, actor.tenantId(), sessionId);
            throw new IllegalArgumentException(DENY_SESSION);
        }
        return toSession(po);
    }

    /**
     * 行内租户与可信上下文的交叉核对（写位点用：{@code TurnStart} 已在闸门内读过行，
     * 此处不重复单行读，直接用领域对象的租户并与上下文比对）。
     *
     * @return 可信租户（与行内租户逐字相等）
     */
    private String requireSessionTenant(ChatSession session) {
        if (session == null || !StringUtils.hasText(session.getTenantId())) {
            throw reject(REASON_TENANT_MISMATCH, DENY_SESSION);
        }
        String trusted = trustedTenant();
        if (!trusted.equals(session.getTenantId().trim())) {
            log.warn("会话租户与可信上下文不一致: sessionId={}", session.getSessionId());
            throw reject(REASON_TENANT_MISMATCH, DENY_SESSION);
        }
        return trusted;
    }

    // ------------------------------------------------------------------
    // 内部辅助
    // ------------------------------------------------------------------

    private ChatSession openOrCreateSession(SessionActor actor, String requestedSessionId, String scene,
                                           String templateId, int templateVersion, String userMessage) {
        if (StringUtils.hasText(requestedSessionId)) {
            ChatSession existing = requireOwnedSession(actor.userId(), requestedSessionId);
            if (!scene.equals(existing.getScene())) {
                throw new IllegalArgumentException("会话场景与当前请求不匹配，不同角色请新建会话");
            }
            return existing;
        }
        LocalDateTime now = LocalDateTime.now();
        ChatSession session = new ChatSession();
        session.setSessionId(java.util.UUID.randomUUID().toString().replace("-", ""));
        session.setOwnerId(actor.userId());
        // R2／DEF-02：新会话的租户／部门只来自可信上下文或服务端常量，落库即有归属
        session.setTenantId(actor.tenantId());
        session.setDeptId(actor.deptId());
        session.setScene(scene);
        session.setTitle(buildTitle(userMessage));
        session.setTemplateId(templateId);
        session.setTemplateVersion(templateVersion);
        session.setStatus(SessionStatus.ACTIVE);
        session.setCreatedAt(now);
        session.setUpdatedAt(now);
        session.setLastMessageAt(now);
        ChatSessionPO sessionPO = toSessionPO(session);
        sessionMapper.insert(sessionPO);
        // 自增主键回写领域对象，后续轮次的 updateById 才能命中本会话
        session.setId(sessionPO.getId());
        return session;
    }

    private HistoryMessage newMessage(ChatSession session, int sequenceNo, String role,
                                      String content, MessageStatus status) {
        LocalDateTime now = LocalDateTime.now();
        HistoryMessage message = new HistoryMessage();
        message.setSessionId(session.getSessionId());
        message.setOwnerId(session.getOwnerId());
        // R2／DEF-02：消息冗余归属列与会话逐字一致（会话行已经过租户闸门）
        message.setTenantId(session.getTenantId());
        message.setDeptId(session.getDeptId());
        message.setSequenceNo(sequenceNo);
        message.setRole(role);
        message.setContent(content == null ? "" : content);
        message.setStatus(status);
        message.setModelName("");
        message.setErrorCode("");
        message.setErrorMessage("");
        message.setCreatedAt(now);
        message.setUpdatedAt(now);
        return message;
    }

    /**
     * 取当前最大序号并加 1。调用方必须已持有会话父行 X 锁，
     * 因此本方法使用普通 SELECT，不再加 FOR UPDATE。
     */
    private int nextSequence(String sessionId, String tenantId) {
        Integer max = messageMapper.selectMaxSequence(sessionId, tenantId);
        return (max == null ? 0 : max) + 1;
    }

    private HistoryMessage findPrecedingUser(String sessionId, String tenantId, int beforeSequence) {
        HistoryMessagePO po = messageMapper.selectOne(new LambdaQueryWrapper<HistoryMessagePO>()
                .eq(HistoryMessagePO::getSessionId, sessionId)
                .eq(HistoryMessagePO::getTenantId, tenantId)
                .eq(HistoryMessagePO::getStatus, MessageStatus.COMPLETED.name())
                .eq(HistoryMessagePO::getRole, ROLE_USER)
                .lt(HistoryMessagePO::getSequenceNo, beforeSequence)
                .orderByDesc(HistoryMessagePO::getSequenceNo)
                .last("LIMIT 1"));
        return po == null ? null : toMessage(po);
    }

    private void touchSession(ChatSession session) {
        LocalDateTime now = LocalDateTime.now();
        session.setUpdatedAt(now);
        session.setLastMessageAt(now);
    }

    private String buildTitle(String userMessage) {
        String normalized = userMessage == null ? "" : userMessage.strip().replaceAll("\\s+", " ");
        if (normalized.length() <= properties.getTitleMaxLength()) {
            return normalized;
        }
        return normalized.substring(0, properties.getTitleMaxLength());
    }

    private long normalizePage(int page) {
        return page < 1 ? 1 : page;
    }

    private long normalizeSize(int size) {
        if (size <= 0) {
            return properties.getDefaultPageSize();
        }
        return Math.min(size, MAX_PAGE_SIZE);
    }

    private String safeTruncate(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        String trimmed = value.strip();
        return trimmed.length() <= maxLength ? trimmed : trimmed.substring(0, maxLength);
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    // ------------------------------------------------------------------
    // PO <-> 领域模型
    // ------------------------------------------------------------------

    private ChatSessionPO toSessionPO(ChatSession session) {
        ChatSessionPO po = new ChatSessionPO();
        po.setId(session.getId());
        po.setSessionId(session.getSessionId());
        po.setOwnerId(session.getOwnerId());
        po.setTenantId(session.getTenantId());
        po.setDeptId(session.getDeptId());
        po.setScene(session.getScene());
        po.setTitle(session.getTitle());
        po.setTemplateId(session.getTemplateId());
        po.setTemplateVersion(session.getTemplateVersion());
        po.setStatus(session.getStatus().name());
        po.setCreatedAt(session.getCreatedAt());
        po.setUpdatedAt(session.getUpdatedAt());
        po.setLastMessageAt(session.getLastMessageAt());
        return po;
    }

    private ChatSession toSession(ChatSessionPO po) {
        ChatSession session = new ChatSession();
        session.setId(po.getId());
        session.setSessionId(po.getSessionId());
        session.setOwnerId(po.getOwnerId());
        session.setTenantId(po.getTenantId());
        session.setDeptId(po.getDeptId());
        session.setScene(po.getScene());
        session.setTitle(po.getTitle());
        session.setTemplateId(po.getTemplateId());
        session.setTemplateVersion(po.getTemplateVersion() == null ? 0 : po.getTemplateVersion());
        session.setStatus(SessionStatus.valueOf(po.getStatus()));
        session.setCreatedAt(po.getCreatedAt());
        session.setUpdatedAt(po.getUpdatedAt());
        session.setLastMessageAt(po.getLastMessageAt());
        return session;
    }

    private HistoryMessagePO toMessagePO(HistoryMessage message) {
        HistoryMessagePO po = new HistoryMessagePO();
        po.setId(message.getId());
        po.setSessionId(message.getSessionId());
        po.setOwnerId(message.getOwnerId());
        po.setTenantId(message.getTenantId());
        po.setDeptId(message.getDeptId());
        po.setSequenceNo(message.getSequenceNo());
        po.setRole(message.getRole());
        po.setContent(message.getContent());
        po.setStatus(message.getStatus().name());
        po.setModelName(message.getModelName());
        po.setErrorCode(message.getErrorCode());
        po.setErrorMessage(message.getErrorMessage());
        po.setCreatedAt(message.getCreatedAt());
        po.setUpdatedAt(message.getUpdatedAt());
        return po;
    }

    private HistoryMessage toMessage(HistoryMessagePO po) {
        HistoryMessage message = new HistoryMessage();
        message.setId(po.getId());
        message.setSessionId(po.getSessionId());
        message.setOwnerId(po.getOwnerId());
        message.setTenantId(po.getTenantId());
        message.setDeptId(po.getDeptId());
        message.setSequenceNo(po.getSequenceNo());
        message.setRole(po.getRole());
        message.setContent(po.getContent());
        message.setStatus(MessageStatus.valueOf(po.getStatus()));
        message.setModelName(po.getModelName());
        message.setErrorCode(po.getErrorCode());
        message.setErrorMessage(po.getErrorMessage());
        message.setCreatedAt(po.getCreatedAt());
        message.setUpdatedAt(po.getUpdatedAt());
        return message;
    }
}
