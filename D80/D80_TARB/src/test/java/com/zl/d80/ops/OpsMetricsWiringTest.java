package com.zl.d80.ops;

import com.zl.d80.access.AccessPolicyService;
import com.zl.d80.common.Result;
import com.zl.d80.common.ResultCode;
import com.zl.d80.hybrid.HybridSearchService;
import com.zl.d80.hybrid.RrfFusionService;
import com.zl.d80.hybrid.config.HybridProperties;
import com.zl.d80.hybrid.keyword.KeywordSearchService;
import com.zl.d80.knowledge.retrieval.RetrievalException;
import com.zl.d80.knowledge.retrieval.config.RetrievalProperties;
import com.zl.d80.knowledge.retrieval.dto.RetrievalQueryRequest;
import com.zl.d80.knowledge.retrieval.service.SimilarityRetrievalService;
import com.zl.d80.logging.AccessLogProperties;
import com.zl.d80.logging.ControllerAccessLogAspect;
import com.zl.d80.logging.LogMaskingUtils;
import com.zl.d80.logging.TraceIdFilter;
import com.zl.d80.observability.ModelCallRecorder;
import com.zl.d80.observability.ModelTokenUsage;
import com.zl.d80.ops.controller.OpsMetricsController;
import com.zl.d80.rag.config.RagProperties;
import com.zl.d80.rag.dto.RagRequest;
import com.zl.d80.rag.model.RagResponse;
import com.zl.d80.rag.model.RagStatus;
import com.zl.d80.rag.service.CitationExistenceValidator;
import com.zl.d80.rag.service.ContextAssemblyService;
import com.zl.d80.rag.service.EvidenceAssessmentService;
import com.zl.d80.rag.service.GenerationService;
import com.zl.d80.rag.service.PostGenerationValidator;
import com.zl.d80.rag.service.RagOrchestrator;
import com.zl.d80.rag.service.RagRetrievalService;
import com.zl.d80.equipment.EquipmentInformationExtractor;
import com.zl.d80.tool.ToolInvocationRequest;
import com.zl.d80.tool.ToolSurfaceFixture;
import com.zl.d80.workflow.WorkflowEngine;
import com.zl.d80.workflow.model.WorkflowNode;
import com.zl.d80.workflow.model.WorkflowStage;
import com.zl.d80.workflow.model.WorkflowVerdict;
import jakarta.servlet.http.HttpServletRequest;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.slf4j.MDC;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.beans.factory.ObjectProvider;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 上代-R1 观测挂点与指标面守卫（OBS2 族）。
 *
 * <p><b>口径纪律</b>：注册表是进程级单例（跨测试族共享），故全部断言走
 * <b>增量（delta）口径</b>——臂前读计数、动作、断言增量，绝不断言绝对值，
 * 避免族间顺序耦合造成的假红/假绿。</p>
 *
 * <p>覆盖：门面自证与定义表双向对账 / tag 消毒 / 模型环（含不伪造 usage 双臂）/
 * API 切面双臂 / RAG 壳形双臂 / 检索失败臂＋降级臂 / 工具环活体 / 内联挂点源码钉 /
 * 跨线程上下文 / 快照端点只读与身份拒绝 / Workflow verdict 计数。</p>
 */
@DisplayName("OBS2 D80 观测指标挂点守卫：七挂点增量断言与不伪造纪律")
class OpsMetricsWiringTest {

    // ==== 增量口径 helper（registry.get 未命中=0，避免依赖别族先跑） ====

    private static double cnt(String name, String... kv) {
        try {
            return OpsMetrics.registry().get(name).tags(kv).counter().count();
        } catch (io.micrometer.core.instrument.search.MeterNotFoundException ex) {
            return 0d;
        }
    }

    private static double tmrCount(String name, String... kv) {
        try {
            return OpsMetrics.registry().get(name).tags(kv).timer().count();
        } catch (io.micrometer.core.instrument.search.MeterNotFoundException ex) {
            return 0d;
        }
    }

    /** 按 tag key 前缀聚合计数（不锁 tag 全组合用；status 值域大的臂避免枚举爆炸）。 */
    private static double cntAgg(String name, String tagKey) {
        double sum = 0d;
        for (var m : OpsMetrics.registry().find(name).meters()) {
            if (m.getId().getTag(tagKey) == null) {
                continue;
            }
            for (var me : m.measure()) {
                if (me.getStatistic() == io.micrometer.core.instrument.Statistic.COUNT) {
                    sum += me.getValue();
                }
            }
        }
        return sum;
    }

    @Test
    @DisplayName("OBS2-01 门面自证：计数/耗时/快照三态与机读排序")
    void facadeSelfEvidence() {
        String probe = "d80.unit.probe01";
        OpsMetrics.count(probe, "axis", "A");
        OpsMetrics.count(probe, "axis", "B");
        OpsMetrics.time(probe + ".t", 7, "axis", "A");
        assertEquals(1d, cnt(probe, "axis", "A"));
        assertEquals(1d, cnt(probe, "axis", "B"));
        assertEquals(1d, tmrCount(probe + ".t", "axis", "A"));
        List<Map<String, Object>> snap = OpsMetrics.snapshot("d80.unit.probe01");
        assertEquals(3, snap.size(), "口径：探针前缀下 meter 枚数（2 counter＋1 timer）");
        // 快照机读排序：名称字典序，timer 名带 .t 在两位 counter 之后
        assertEquals("d80.unit.probe01", snap.get(0).get("name"));
        assertEquals("COUNTER", snap.get(0).get("kind"));
        @SuppressWarnings("unchecked")
        Map<String, String> tags = (Map<String, String>) snap.get(0).get("tags");
        assertEquals("A", tags.get("axis"));
        assertNotNull(snap.get(0).get("count"), "counter 聚合行必须含 count 统计");
    }

    @Test
    @DisplayName("OBS2-02 指标定义表双向对账：M_* 常量全入册且无幽灵条目")
    void metricDefinitionsAreAuthoritative() throws Exception {
        Set<String> constants = new HashSet<>();
        for (Field f : OpsMetrics.class.getDeclaredFields()) {
            if (Modifier.isPublic(f.getModifiers()) && Modifier.isStatic(f.getModifiers())
                    && f.getType() == String.class && f.getName().startsWith("M_")) {
                constants.add((String) f.get(null));
            }
        }
        List<String> defined = OpsMetrics.METRIC_DEFINITIONS.stream()
                .map(OpsMetrics.MetricDef::name).toList();
        assertEquals(new HashSet<>(defined), constants,
                "写点常量与定义表必须双向闭合（OBS2 纪律：新增指标先入册）");
        assertEquals(defined.size(), new HashSet<>(defined).size(), "定义表名禁重复");
        for (OpsMetrics.MetricDef def : OpsMetrics.METRIC_DEFINITIONS) {
            assertFalse(def.meaning().isBlank(), def.name() + " 定义必须含语义说明");
            assertFalse(def.axes().isBlank(), def.name() + " 定义必须含 tag 轴");
        }
        assertEquals(17, defined.size(), "口径：指标枚数（R1 七挂点 15 + R2 tag_rejected=16 + D80-R1 rate_decisions=17）");
    }

    @Test
    @DisplayName("OBS2-03 tag 消毒：控制字符剔除/64 截断/空值 NONE/不成对显式失败")
    void tagSanitization() {
        assertEquals("NONE", OpsMetrics.sanitizeTagValue(null));
        assertEquals("NONE", OpsMetrics.sanitizeTagValue("  "));
        assertEquals("ab", OpsMetrics.sanitizeTagValue("a\nb\t"));
        String longVal = "x".repeat(200);
        assertEquals(OpsMetrics.TAG_VALUE_MAX_LEN, OpsMetrics.sanitizeTagValue(longVal).length());
        OpsMetrics.count("d80.unit.probe03", "k", "v\u0000alue");
        assertEquals(1d, cnt("d80.unit.probe03", "k", "value"), "控制字符必须被剔除后再入表");
        assertThrows(IllegalArgumentException.class,
                () -> OpsMetrics.count("d80.unit.probe03x", "odd"),
                "不成对 tag 是编程缺陷，必须显式失败而非静默丢尾");
    }

    @Test
    @DisplayName("OBS2-04 模型环双臂：NOT_RETURNED 只计 absent，AVAILABLE 才计 token（不伪造）")
    void modelRecorderArmsNeverFabricateTokens() {
        // 臂一：默认 usage=NOT_RETURNED（未 observe）
        double calls0 = cnt(OpsMetrics.M_MODEL_CALLS, "status", "SUCCESS", "mode", "SYNC");
        double absent0 = cnt(OpsMetrics.M_MODEL_USAGE_ABSENT, "usageStatus", "NOT_RETURNED");
        double tok0 = cnt(OpsMetrics.M_MODEL_TOKENS, "type", "total", "usageStatus", "AVAILABLE");
        ModelCallRecorder.Call c1 = ModelCallRecorder.start("OBS2-UT", "mock", "m",
                ModelCallRecorder.CallMode.SYNC);
        c1.success();
        assertEquals(1d, cnt(OpsMetrics.M_MODEL_CALLS, "status", "SUCCESS", "mode", "SYNC") - calls0);
        assertEquals(1d, cnt(OpsMetrics.M_MODEL_USAGE_ABSENT, "usageStatus", "NOT_RETURNED") - absent0,
                "无 usage 必须走 absent 声明位");
        assertEquals(0d, cnt(OpsMetrics.M_MODEL_TOKENS, "type", "total", "usageStatus", "AVAILABLE") - tok0,
                "无 usage 时 token 计数增量必须为 0（不伪造）");

        // 臂二：真实 usage（AVAILABLE）
        ChatResponse response = Mockito.mock(ChatResponse.class);
        ChatResponseMetadata metadata = Mockito.mock(ChatResponseMetadata.class);
        Usage usage = Mockito.mock(Usage.class);
        Mockito.when(usage.getPromptTokens()).thenReturn(10);
        Mockito.when(usage.getCompletionTokens()).thenReturn(5);
        Mockito.when(usage.getTotalTokens()).thenReturn(15);
        Mockito.when(metadata.getUsage()).thenReturn(usage);
        Mockito.when(response.getMetadata()).thenReturn(metadata);
        double p0 = cnt(OpsMetrics.M_MODEL_TOKENS, "type", "prompt", "usageStatus", "AVAILABLE");
        double t0 = cnt(OpsMetrics.M_MODEL_TOKENS, "type", "total", "usageStatus", "AVAILABLE");
        double a0 = cnt(OpsMetrics.M_MODEL_USAGE_ABSENT, "usageStatus", "AVAILABLE");
        ModelCallRecorder.Call c2 = ModelCallRecorder.start("OBS2-UT2", "mock", "m",
                ModelCallRecorder.CallMode.STREAM);
        c2.observe(response);
        c2.success();
        assertEquals(10d, cnt(OpsMetrics.M_MODEL_TOKENS, "type", "prompt", "usageStatus", "AVAILABLE") - p0);
        assertEquals(15d, cnt(OpsMetrics.M_MODEL_TOKENS, "type", "total", "usageStatus", "AVAILABLE") - t0);
        assertEquals(0d, cnt(OpsMetrics.M_MODEL_USAGE_ABSENT, "usageStatus", "AVAILABLE") - a0,
                "AVAILABLE 不得进 absent 位");
        assertEquals(ModelTokenUsage.UsageStatus.AVAILABLE,
                ModelTokenUsage.UsageStatus.valueOf("AVAILABLE")); // 词汇锚（状态名漂移即红）

        // 失败路径同样有指标（失败必可观测）
        double e0 = cnt(OpsMetrics.M_MODEL_CALLS, "status", "ERROR", "mode", "SYNC");
        ModelCallRecorder.Call c3 = ModelCallRecorder.start("OBS2-UT3", "mock", "m",
                ModelCallRecorder.CallMode.SYNC);
        c3.failure(new IllegalStateException("boom"));
        assertEquals(1d, cnt(OpsMetrics.M_MODEL_CALLS, "status", "ERROR", "mode", "SYNC") - e0);
    }

    @Test
    @DisplayName("OBS2-05 API 切面双臂：成功 ok、异常 error 且原样抛出")
    void aspectCountsBothOutcomes() throws Throwable {
        AccessLogProperties props = Mockito.mock(AccessLogProperties.class);
        Mockito.when(props.isIncludeMethodArgs()).thenReturn(false);
        LogMaskingUtils masking = Mockito.mock(LogMaskingUtils.class);
        ControllerAccessLogAspect aspect = new ControllerAccessLogAspect(props, masking);

        MethodSignature sig = Mockito.mock(MethodSignature.class);
        Mockito.when(sig.getDeclaringType()).thenReturn(OpsMetricsWiringTest.class);
        Mockito.when(sig.getName()).thenReturn("obs2Arm");
        Mockito.when(sig.getParameterNames()).thenReturn(new String[0]);
        ProceedingJoinPoint pjp = Mockito.mock(ProceedingJoinPoint.class);
        Mockito.when(pjp.getSignature()).thenReturn(sig);

        String controller = "OpsMetricsWiringTest#obs2Arm";
        double ok0 = cnt(OpsMetrics.M_API_CALLS, "controller", controller, "outcome", "ok");
        double okT0 = tmrCount(OpsMetrics.M_API_DURATION, "controller", controller, "outcome", "ok");
        Mockito.when(pjp.proceed()).thenReturn("OK");
        assertEquals("OK", aspect.aroundController(pjp));
        assertEquals(1d, cnt(OpsMetrics.M_API_CALLS, "controller", controller, "outcome", "ok") - ok0);
        assertEquals(1d, tmrCount(OpsMetrics.M_API_DURATION, "controller", controller, "outcome", "ok")
                - okT0);

        double err0 = cnt(OpsMetrics.M_API_CALLS, "controller", controller, "outcome", "error");
        Mockito.when(pjp.proceed()).thenThrow(new IllegalStateException("x"));
        assertThrows(IllegalStateException.class, () -> aspect.aroundController(pjp));
        assertEquals(1d, cnt(OpsMetrics.M_API_CALLS, "controller", controller, "outcome", "error") - err0,
                "异常路径必须计数（失败必可观测）且异常原样上抛");
    }

    @Test
    @DisplayName("OBS2-06 RAG 壳形双臂：NO_HIT 与 RETRIEVAL_FAILED 都进终态计数")
    void ragShellCountsControlledExits() {
        RagRetrievalService retrieval = Mockito.mock(RagRetrievalService.class);
        RagOrchestrator orchestrator = new RagOrchestrator(retrieval,
                Mockito.mock(EvidenceAssessmentService.class),
                Mockito.mock(ContextAssemblyService.class),
                Mockito.mock(GenerationService.class),
                Mockito.mock(PostGenerationValidator.class),
                Mockito.mock(CitationExistenceValidator.class),
                Mockito.mock(EquipmentInformationExtractor.class),
                Mockito.mock(RagProperties.class));
        RagRequest request = Mockito.mock(RagRequest.class);
        Mockito.when(request.query()).thenReturn("设备 E-01 的故障是什么？");

        double noHit0 = cnt(OpsMetrics.M_RAG_ANSWERS, "status", "NO_HIT", "mocked", "false");
        Mockito.when(retrieval.retrieve(Mockito.any())).thenReturn(List.of());
        RagResponse r1 = orchestrator.answer(request);
        assertEquals(RagStatus.NO_HIT, r1.status());
        assertEquals(1d, cnt(OpsMetrics.M_RAG_ANSWERS, "status", "NO_HIT", "mocked", "false") - noHit0);

        double fail0 = cnt(OpsMetrics.M_RAG_ANSWERS, "status", "RETRIEVAL_FAILED", "mocked", "false");
        Mockito.when(retrieval.retrieve(Mockito.any()))
                .thenThrow(new RetrievalException(ResultCode.VECTOR_INDEX_FAILED, "检索后端不可用",
                        "VECTOR_INDEX_FAILED"));
        RagResponse r2 = orchestrator.answer(request);
        assertEquals(RagStatus.RETRIEVAL_FAILED, r2.status());
        assertEquals(1d, cnt(OpsMetrics.M_RAG_ANSWERS, "status", "RETRIEVAL_FAILED", "mocked", "false") - fail0,
                "壳形必须覆盖受控失败出口（异常转终态同样计数）");
    }

    @Test
    @DisplayName("OBS2-07 检索失败臂：reason 细分入 tag 且降级臂计数只认双路执行失败")
    void searchFailureArmFeedsDegradation() {
        SimilarityRetrievalService similarity = Mockito.mock(SimilarityRetrievalService.class);
        HybridSearchService service = new HybridSearchService(similarity,
                Mockito.mock(KeywordSearchService.class),
                Mockito.mock(RrfFusionService.class),
                new HybridProperties(), new RetrievalProperties(),
                Mockito.<ObjectProvider<AccessPolicyService>>mock());
        Mockito.when(similarity.search(Mockito.any(RetrievalQueryRequest.class)))
                .thenThrow(new RetrievalException(ResultCode.VECTOR_INDEX_FAILED,
                        "向量索引不可用", "VECTOR_INDEX_FAILED"));

        double failed0 = cnt(OpsMetrics.M_SEARCH_CALLS, "outcome", "failed", "reason", "VECTOR_INDEX_FAILED");
        double arm0 = cnt(OpsMetrics.M_DEGRADATIONS, "arm", "VECTOR_INDEX_FAILED");
        double ok0 = cnt(OpsMetrics.M_SEARCH_CALLS, "outcome", "ok", "reason", "NONE");
        RetrievalQueryRequest request = new RetrievalQueryRequest("泵体振动上限", 5, null, null, null);
        assertThrows(RetrievalException.class, () -> service.search(request));
        assertEquals(1d, cnt(OpsMetrics.M_SEARCH_CALLS, "outcome", "failed", "reason", "VECTOR_INDEX_FAILED") - failed0);
        assertEquals(1d, cnt(OpsMetrics.M_DEGRADATIONS, "arm", "VECTOR_INDEX_FAILED") - arm0,
                "双路执行失败必须同步降级臂（DegradationCatalog 词汇对齐）");
        assertEquals(0d, cnt(OpsMetrics.M_SEARCH_CALLS, "outcome", "ok", "reason", "NONE") - ok0);
    }

    @Test
    @DisplayName("OBS2-08 工具环活体：夹具真实 invoke 进台账同收口计数")
    void toolInvocationCountedAtLedgerConvergence() {
        ToolSurfaceFixture fixture = ToolSurfaceFixture.of(true);
        ToolSurfaceFixture.signIn(ToolSurfaceFixture.user());
        try {
            double calls0 = cntAgg(OpsMetrics.M_TOOL_CALLS, "status");
            double dur0 = OpsMetrics.registry().find(OpsMetrics.M_TOOL_DURATION).timers()
                    .stream().mapToDouble(t -> t.count()).sum();
            var result = fixture.service().invoke(new ToolInvocationRequest(
                    "get_device_status", fixture.catalog().catalogVersion(),
                    ToolSurfaceFixture.argsFor("get_device_status"), false));
            assertNotNull(result);
            assertEquals(1d, cntAgg(OpsMetrics.M_TOOL_CALLS, "status") - calls0,
                    "台账收口点每调用一次必须计数一次（status 取台账终态）");
            assertTrue(OpsMetrics.registry().find(OpsMetrics.M_TOOL_DURATION)
                            .tag("tool", "get_device_status").timers().size() >= 1,
                    "工具耗时 timer 必须挂在 tool 名下");
            assertTrue(dur0 >= 0);
        } finally {
            ToolSurfaceFixture.signOut();
        }
    }

    @Test
    @DisplayName("OBS2-09 内联挂点源码钉：三处内联全限定挂点与四处 import 挂点在位")
    void inlineHookSitesArePinned() throws Exception {
        assertSourceContains("mcp/EquipmentStatusMcpTool.java", "OpsMetrics.M_MCP_CALLS");
        assertSourceContains("tool/ToolInvokeService.java", "OpsMetrics.M_TOOL_CALLS");
        assertSourceContains("workflow/WorkflowEngine.java", "OpsMetrics.M_WORKFLOW_RUNS");
        assertSourceContains("logging/ControllerAccessLogAspect.java", "OpsMetrics.M_API_CALLS");
        assertSourceContains("rag/service/RagOrchestrator.java", "OpsMetrics.M_RAG_ANSWERS");
        assertSourceContains("hybrid/HybridSearchService.java", "OpsMetrics.M_DEGRADATIONS");
        assertSourceContains("observability/ModelCallRecorder.java", "OpsMetrics.M_MODEL_USAGE_ABSENT");
    }

    private static void assertSourceContains(String relative, String needle) throws Exception {
        java.nio.file.Path path = java.nio.file.Path.of("src/main/java/com/zl/d80",
                relative.split("/"));
        assertTrue(java.nio.file.Files.isRegularFile(path), "挂点件缺失：" + path.toAbsolutePath());
        String text = java.nio.file.Files.readString(path, java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(text.contains(needle), "挂点被剥离：" + relative + " 缺 " + needle);
    }

    @Test
    @DisplayName("OBS2-10 跨线程上下文：虚拟线程恢复 requestId 且用完还原")
    void traceContextSurvivesVirtualThread() throws Exception {
        MDC.put(TraceIdFilter.MDC_REQUEST_ID, "OBS2-CTX-1");
        Runnable wrapped = RequestTraceContext.wrap(() -> {
            // 工作线程内必须看见同一 requestId（TraceId 连贯的执行层判据）
            assertEquals("OBS2-CTX-1", RequestTraceContext.currentRequestId());
        });
        try {
            CompletableFuture<String> child = CompletableFuture.supplyAsync(
                    () -> {
                        wrapped.run();
                        // runWith 的 finally 已还原工作线程 MDC：同线程读回必须为空（防跨请求串号）
                        return MDC.get(TraceIdFilter.MDC_REQUEST_ID);
                    },
                    Thread.ofVirtual()::start);
            assertNull(child.get(5, java.util.concurrent.TimeUnit.SECONDS),
                    "任务结束后工作线程 MDC 必须已还原（防跨请求串号）");
            assertEquals("OBS2-CTX-1", MDC.get(TraceIdFilter.MDC_REQUEST_ID), "主线程不受影响");
        } catch (ExecutionException ex) {
            throw new AssertionError("跨线程 requestId 断链：" + ex.getCause(), ex.getCause());
        } finally {
            MDC.remove(TraceIdFilter.MDC_REQUEST_ID);
        }
        // capture 在无上下文时如实返回空（null 或空 map，随 MDC 适配器实现；绝不合成假 ID）
        Map<String, String> bare = RequestTraceContext.capture();
        assertTrue(bare == null || bare.isEmpty(), "无请求上下文不得出现任何 requestId 键");
        if (bare != null) {
            assertFalse(bare.containsKey(TraceIdFilter.MDC_REQUEST_ID));
        }
    }

    @Test
    @DisplayName("OBS2-11 快照端点：身份参数显式拒绝、payload 含定义册、零写侧映射")
    void metricsEndpointReadOnlyAndIdentityBlind() {
        OpsMetricsController controller = new OpsMetricsController();

        HttpServletRequest forged = Mockito.mock(HttpServletRequest.class);
        Mockito.when(forged.getParameterMap()).thenReturn(Map.of("tenantId", new String[]{"t-victim"}));
        Result<Map<String, Object>> denied = controller.metrics(null, forged);
        assertTrue(String.valueOf(denied.getMsg()).contains(OpsMetricsController.CODE_IDENTITY_FORBIDDEN),
                "自报身份必须显式拒绝且机读码在文案内");

        HttpServletRequest clean = Mockito.mock(HttpServletRequest.class);
        Mockito.when(clean.getParameterMap()).thenReturn(Map.of());
        Result<Map<String, Object>> ok = controller.metrics("d80.model", clean);
        assertEquals(ResultCode.SUCCESS.getCode(), ok.getCode());
        Map<String, Object> payload = ok.getData();
        assertEquals(OpsMetricsController.CHANNEL_ACTUATOR, payload.get("channel"),
                "无 actuator 声明位必须在 payload 自证");
        List<?> definitions = (List<?>) payload.get("definitions");
        assertEquals(17, definitions.size(), "指标定义表随快照原样输出（口径同 OBS2-02；R2 增 tag_rejected）");
        assertNotNull(payload.get("meters"));

        // 只读纪律：反射断言无写侧映射
        List<String> writeMappings = new ArrayList<>();
        for (Method m : OpsMetricsController.class.getDeclaredMethods()) {
            for (java.lang.annotation.Annotation a : m.getAnnotations()) {
                String an = a.annotationType().getName();
                if (an.contains("PostMapping") || an.contains("PutMapping")
                        || an.contains("DeleteMapping") || an.contains("PatchMapping")) {
                    writeMappings.add(m.getName() + "#" + an);
                }
            }
        }
        assertTrue(writeMappings.isEmpty(), "观测通道不得长出写侧：" + writeMappings);
    }

    @Test
    @DisplayName("OBS2-12 Workflow 终局 verdict 入计数（合法全链 8 步）")
    void workflowVerdictCounted() {
        double v0 = cnt(OpsMetrics.M_WORKFLOW_RUNS, "verdict", "ANSWER");
        WorkflowEngine.RunResult r = WorkflowEngine.run("OBS2-WF-1",
                (node, prev, history) -> legal(node));
        assertTrue(r.audited());
        assertEquals(1d, cnt(OpsMetrics.M_WORKFLOW_RUNS, "verdict", "ANSWER") - v0,
                "终局 verdict 必须与引擎收口同步计数");
    }

    /** OBS2-12 桩件：8 节点全链（形制沿 WorkflowEngineTest，EMIT 走 DEFER_TO_HUMAN）。 */
    private static WorkflowEngine.Decision legal(WorkflowNode node) {
        return switch (node) {
            case AUTHZ, CLASSIFY, CONTEXT_LOAD, RETRIEVE, RISK_GATE ->
                    WorkflowEngine.Decision.proceed(WorkflowVerdict.ANSWER, WorkflowStage.TOOL_OK);
            case EMIT -> WorkflowEngine.Decision.proceed(WorkflowVerdict.DEFER_TO_HUMAN,
                    WorkflowStage.PENDING_APPROVAL);
            case APPROVAL -> WorkflowEngine.Decision.proceed(WorkflowVerdict.ANSWER,
                    WorkflowStage.APPROVED);
            case AUDIT -> WorkflowEngine.Decision.proceed(WorkflowVerdict.ANSWER, WorkflowStage.TOOL_OK);
        };
    }
}
