package com.zl.d76.knowledge;

import com.zl.d76.access.AccessGuard;
import com.zl.d76.access.AccessPolicyService;
import com.zl.d76.access.AuthContext;
import com.zl.d76.access.AuthContextHolder;
import com.zl.d76.config.AiProperties;
import com.zl.d76.dto.CitationDto;
import com.zl.d76.knowledge.CitationRegistry;
import com.zl.d76.knowledge.KnowledgeChunk;
import com.zl.d76.knowledge.KnowledgeRetrievalService;
import com.zl.d76.knowledge.document.repository.KnowledgeDocumentRepository;
import com.zl.d76.service.*;
import com.zl.d76.tool.port.DocumentAttributionPort;
import com.zl.d76.tool.port.KnowledgeDocumentAttributionReader;
import com.zl.d76.tool.port.model.AttributionStatus;
import com.zl.d76.tool.port.model.DocumentAttribution;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import reactor.core.publisher.Flux;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;

/**
 * 知识问答编排器（Orchestrator）：把“检索 → 提示词增强 → 模型调用 → 引用校验”串成一条受控链路。
 *
 * <p>关键可信约束：</p>
 * <ul>
 *     <li>检索关闭或无命中时不拼装来源、不伪造引用，模型答案按普通问答返回；</li>
 *     <li>引用编号由 {@link CitationRegistry} 按真实命中分配，模型自造编号一律被清洗删除；</li>
 *     <li>离线 mock 模式下，答案末尾的编号行由服务端基于真实注册表确定性生成，
 *     保证无外网环境也能完整演示闭环，且编号必然可回溯；</li>
 *     <li>每个请求的注册表都是方法内局部对象，天然请求级隔离。</li>
 * </ul>
 *
 * <p><b>D76-R2／DEF-04（本代闭合项）</b>：Chat 主链的内存语料检索此前调用
 * {@code search(userMessage)} 单参重载，是「向量轨有权限、内存轨无权限」断链的
 * 最后一环——未授权片段可经 {@code contextBlock} 进入模型上下文并获得 [Sn] 引用。
 * 现改为调用既有的两参重载 {@code search(query, candidateFilter)}，
 * 谓词在评分／排序／截断<b>之前</b>生效（{@link KnowledgeRetrievalService} 在册语义），
 * 因此被拒片段既不占 Top-K 名额、也不进 {@link CitationRegistry}。</p>
 *
 * <p><b>判定复用，不另造体系</b>：三态形制逐字对齐
 * {@code tool/adapter/KnowledgeManualSearchAdapter} 与
 * {@code mcp/McpResourceRegistrationConfiguration#visible} 的在册口径——
 * 归因经 {@link DocumentAttributionPort}（缺席时以 {@link KnowledgeDocumentRepository}
 * 现场构造同一权威实现，杜绝第二套判定逻辑）；
 * PUBLIC＝放行；UNKNOWN／归因缺失＝拒绝（fail-closed，禁把「没登记」当「公共」）；
 * ATTRIBUTED＝交 {@link AccessPolicyService#canReadDocument}，通道不可用即拒绝。
 * 同步与流式两条链共用同一谓词构造点，保证两轨一致。</p>
 */
@Slf4j
@Component
public class KnowledgeChatOrchestrator {

    private final AiChatService aiChatService;

    private final KnowledgeRetrievalService retrievalService;

    private final boolean mockMode;

    /** 授权判定三件套：均为可选装配（{@code app.access.enabled}／{@code app.tool.enabled} 条件件）。 */
    private final ObjectProvider<AccessGuard> accessGuardProvider;

    private final ObjectProvider<AccessPolicyService> policyServiceProvider;

    private final ObjectProvider<DocumentAttributionPort> attributionPortProvider;

    private final ObjectProvider<KnowledgeDocumentRepository> documentRepositoryProvider;

    public KnowledgeChatOrchestrator(
            AiChatService aiChatService,
            KnowledgeRetrievalService retrievalService,
            AiProperties aiProperties,
            ObjectProvider<AccessGuard> accessGuardProvider,
            ObjectProvider<AccessPolicyService> policyServiceProvider,
            ObjectProvider<DocumentAttributionPort> attributionPortProvider,
            ObjectProvider<KnowledgeDocumentRepository> documentRepositoryProvider) {
        this.aiChatService = aiChatService;
        this.retrievalService = retrievalService;
        this.mockMode = "mock".equalsIgnoreCase(aiProperties.getMode());
        this.accessGuardProvider = accessGuardProvider;
        this.policyServiceProvider = policyServiceProvider;
        this.attributionPortProvider = attributionPortProvider;
        this.documentRepositoryProvider = documentRepositoryProvider;
    }

    /** 同步链路结果：结构化答案 + 本轮注册表（含实际引用与拦截计数）。 */
    public record SyncOutcome(AiChatResult result, CitationRegistry registry) {

        public List<CitationDto> citations() {
            return registry.citedCitations();
        }
    }

    /** 流式链路结果：类型化分片流 + 本轮注册表（complete 前读取实际引用）。 */
    public record StreamOutcome(Flux<StreamChunk> chunks, CitationRegistry registry) {
    }

    /**
     * 同步知识问答。
     */
    public SyncOutcome chat(ChatInvocation invocation, ThinkingSettings settings, boolean retrieveEnabled) {
        ScopeFilter scope = currentScopeFilter();
        List<KnowledgeChunk> hits = retrieveEnabled
                ? retrievalService.search(invocation.userMessage(), scope.predicate())
                : List.of();
        CitationRegistry registry = new CitationRegistry(hits);
        if (retrieveEnabled && scope.dropped().get() > 0) {
            log.info("内存语料检索权限前移生效：分配来源数={}，归因拒绝片段数={}",
                    registry.size(), scope.dropped().get());
        }

        if (!registry.hasSources()) {
            // 未启用检索或本轮无命中：走原始调用，空注册表同时兜底清洗任何自造 [Sn] 标记
            AiChatResult plain = aiChatService.chat(invocation, settings);
            String safeContent = registry.validateAndStrip(plain.content());
            return new SyncOutcome(replaceContent(plain, safeContent), registry);
        }

        ChatInvocation augmented = augment(invocation, registry.contextBlock());
        AiChatResult raw = aiChatService.chat(augmented, settings);
        String content = raw.content();
        if (mockMode) {
            // 离线演示：编号行由服务端生成，编号全部来自真实注册表
            content = nullSafe(content) + buildMockMarkerLine(registry);
        }
        String sanitized = registry.validateAndStrip(content);
        log.info("知识问答同步完成，分配来源数={}，实际引用数={}，拦截未知编号={}",
                registry.size(), registry.citedCitations().size(),
                registry.getDroppedUnknownMarkers());
        return new SyncOutcome(replaceContent(raw, sanitized), registry);
    }

    /**
     * 流式知识问答。内容分片逐块经过有状态标记清洗器，推理分片原样透传（默认不下发）；
     * mock 模式在答案尾部追加服务端生成的合法编号行。
     */
    public StreamOutcome stream(ChatInvocation invocation, ThinkingSettings settings, boolean retrieveEnabled) {
        // DEF-04：流式与同步共用同一权限谓词构造点，禁「同步已判、流式重扫」的双轨漂移
        ScopeFilter scope = currentScopeFilter();
        List<KnowledgeChunk> hits = retrieveEnabled
                ? retrievalService.search(invocation.userMessage(), scope.predicate())
                : List.of();
        CitationRegistry registry = new CitationRegistry(hits);
        CitationRegistry.MarkerSanitizer sanitizer = registry.markerSanitizer();

        ChatInvocation effective = registry.hasSources()
                ? augment(invocation, registry.contextBlock())
                : invocation;

        Flux<StreamChunk> sanitized = aiChatService.streamChat(effective, settings)
                .map(chunk -> {
                    if (chunk instanceof StreamChunk.ContentChunk content) {
                        return new StreamChunk.ContentChunk(sanitizer.accept(content.text()));
                    }
                    return chunk;
                });

        Flux<StreamChunk> tail = Flux.defer(() -> {
            if (mockMode && registry.hasSources()) {
                String safe = sanitizer.accept(buildMockMarkerLine(registry));
                StreamChunk.ContentChunk last =
                        new StreamChunk.ContentChunk(safe + sanitizer.finish());
                return StringUtils.hasText(last.text())
                        ? Flux.<StreamChunk>just(last)
                        : Flux.empty();
            }
            String residual = sanitizer.finish();
            return StringUtils.hasText(residual)
                    ? Flux.just(new StreamChunk.ContentChunk(residual))
                    : Flux.empty();
        });

        return new StreamOutcome(Flux.concat(sanitized, tail)
                .doOnComplete(() -> log.info("知识问答流式完成，分配来源数={}，实际引用数={}，拦截未知编号={}",
                        registry.size(), registry.citedCitations().size(),
                        registry.getDroppedUnknownMarkers())), registry);
    }

    /**
     * 本轮检索的权限谓词与拒绝计数（请求级对象，禁跨请求复用）。
     *
     * @param predicate 交给 {@link KnowledgeRetrievalService#search(String, Predicate)} 的候选过滤
     * @param dropped   因归因不可见被丢弃的片段数（证据面：证明确实执行了判定而非恒真）
     */
    public record ScopeFilter(Predicate<KnowledgeChunk> predicate, AtomicInteger dropped) {
    }

    /**
     * 构造当前请求的内存语料可见性谓词。
     *
     * <p>三档语义（与在册工具适配器一致，禁自造第四种）：</p>
     * <ol>
     *     <li>{@code app.access.enabled=false}（AccessGuard bean 缺席）→ 恒真：
     *     关闭态零差异，是既有裁决；启用已由 DEF-01 推到配置层默认 true；</li>
     *     <li>开启态且归因通道可用 → 三态判定（PUBLIC 放行／UNKNOWN 拒绝／ATTRIBUTED 交策略）；</li>
     *     <li>开启态但归因通道不可用（{@code app.tool.enabled=false} 且仓储缺席）
     *     → <b>拒绝一切非 PUBLIC 判定能力的片段？否</b>：此时无归因事实可用，
     *     按在册 fail-closed 口径拒绝全部候选并留痕（禁把「判定不可用」写成「全部放行」）。</li>
     * </ol>
     */
    ScopeFilter currentScopeFilter() {
        // Provider 自身为 null 只可能出现在手工构造的替身里（Spring 注入永不为 null），
        // 口径等同「bean 缺席」，不额外引入第三种语义。
        AccessGuard guard = accessGuardProvider == null ? null : accessGuardProvider.getIfAvailable();
        if (guard == null) {
            return new ScopeFilter(chunk -> true, new AtomicInteger(0));
        }
        DocumentAttributionPort port = attributionPort();
        if (port == null) {
            log.warn("内存语料权限判定不可用：DocumentAttributionPort 与 KnowledgeDocumentRepository 均缺席，"
                    + "按 fail-closed 拒绝全部检索候选");
            AtomicInteger dropped = new AtomicInteger(0);
            return new ScopeFilter(chunk -> {
                dropped.incrementAndGet();
                return false;
            }, dropped);
        }
        AuthContext context = AuthContextHolder.get();
        AccessPolicyService policy = policyServiceProvider == null
                ? null : policyServiceProvider.getIfAvailable();
        Map<String, Boolean> memo = new HashMap<>();
        AtomicInteger dropped = new AtomicInteger(0);
        Predicate<KnowledgeChunk> predicate = chunk -> {
            String documentId = chunk == null ? null : chunk.documentId();
            boolean visible = memo.computeIfAbsent(documentId == null ? "" : documentId,
                    id -> decide(port, context, policy, id));
            if (!visible) {
                dropped.incrementAndGet();
            }
            return visible;
        };
        return new ScopeFilter(predicate, dropped);
    }

    /** 单文档三态判定（每文档一次，结果进 memo）。 */
    private boolean decide(DocumentAttributionPort port, AuthContext context,
                           AccessPolicyService policy, String documentId) {
        if (!StringUtils.hasText(documentId)) {
            return false; // 无归因入口＝无法证明可见，拒绝
        }
        DocumentAttribution attribution = port.resolve(documentId);
        if (attribution == null || attribution.status() == null) {
            return false;
        }
        if (attribution.status() == AttributionStatus.PUBLIC) {
            return true;
        }
        if (attribution.status() == AttributionStatus.UNKNOWN) {
            return false; // 「没登记」不等于「公共」
        }
        if (context == null || policy == null) {
            return false; // 判定通道不可用，fail-closed
        }
        return policy.canReadDocument(context, attribution.tenantId(),
                attribution.deptId(), attribution.deviceId());
    }

    /**
     * 归因端口解析：优先取容器内的 {@link DocumentAttributionPort} bean；
     * 缺席时以 {@link KnowledgeDocumentRepository} 现场构造同一权威实现
     * （{@code app.tool.enabled=false} 的档下端口 bean 不装配），确保 chat 轨
     * 与工具轨使用同一个类、同一套判定，而非第二套逻辑。
     */
    private DocumentAttributionPort attributionPort() {
        DocumentAttributionPort port = attributionPortProvider == null
                ? null : attributionPortProvider.getIfAvailable();
        if (port != null) {
            return port;
        }
        KnowledgeDocumentRepository repository = documentRepositoryProvider == null
                ? null : documentRepositoryProvider.getIfAvailable();
        return repository == null ? null : new KnowledgeDocumentAttributionReader(repository);
    }

    private ChatInvocation augment(ChatInvocation invocation, String contextBlock) {
        String systemPrompt = StringUtils.hasText(invocation.systemPrompt())
                ? invocation.systemPrompt() + "\n\n" + contextBlock
                : contextBlock;
        return new ChatInvocation(systemPrompt, invocation.userMessage(), invocation.history());
    }

    private String buildMockMarkerLine(CitationRegistry registry) {
        StringBuilder line = new StringBuilder(" 参考来源：");
        registry.allCitations().forEach(c -> line.append('[').append(c.id()).append(']'));
        line.append('。');
        return line.toString();
    }

    private AiChatResult replaceContent(AiChatResult raw, String safeContent) {
        return new AiChatResult(raw.mode(), raw.model(), raw.mocked(), raw.thinkingEnabled(),
                safeContent, raw.reasoningContent());
    }

    private String nullSafe(String value) {
        return value == null ? "" : value;
    }
}
