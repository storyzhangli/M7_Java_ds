package com.zl.d76.rag.controller;

import com.zl.d76.access.AccessGuard;
import com.zl.d76.common.Result;
import com.zl.d76.rag.dto.RagRequest;
import com.zl.d76.rag.model.RagResponse;
import com.zl.d76.rag.service.RagOrchestrator;
import jakarta.validation.Valid;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * RAG 最小闭环 HTTP 入口。
 *
 * <p>HTTP 层恒返回 200，链路状态由 {@link RagResponse#status()} 五态承载；
 * 入参经 {@link Valid} 触发 Bean Validation 校验；请求级参数错误（空请求/空查询）
 * 抛 {@code RetrievalException}，走全局统一处理。</p>
 *
 * <p><b>D76-R2／DEF-05（入口显式授权补齐）</b>：本端点检索的是租户级知识内容
 * （向量轨按 {@code PermissionScope} 下推过滤），但入口层此前无任何显式授权语句，
 * 属「下游有判据、入口无声明」的职责缺位。现补入口级 {@link AccessGuard#require()}：
 * 关闭态（guard bean 缺席）零差异；开启态无服务端可信身份即
 * {@code AUTH_CONTEXT_MISSING} 拒绝。<b>下游检索授权检查原样保留</b>
 * （{@code RagOrchestrator} → {@code SimilarityRetrievalService} 的 vectorFilter 下推），
 * 入口闸只负责「有没有身份」，不负责「能看到哪些行」。</p>
 */
@RestController
@RequestMapping("/api/v1/rag")
public class RagController {

    private final RagOrchestrator orchestrator;

    private final ObjectProvider<AccessGuard> accessGuardProvider;

    public RagController(RagOrchestrator orchestrator,
                         ObjectProvider<AccessGuard> accessGuardProvider) {
        this.orchestrator = orchestrator;
        this.accessGuardProvider = accessGuardProvider;
    }

    /**
     * 一次 RAG 问答：返回回答内容 + 来源列表 + 检索/生成状态。
     *
     * <p>资源属性：TENANT_SCOPED（读取租户内知识片段）。</p>
     */
    @PostMapping("/answer")
    public Result<RagResponse> answer(@Valid @RequestBody RagRequest request) {
        AccessGuard guard = accessGuardProvider.getIfAvailable();
        if (guard != null) {
            guard.require();
        }
        return Result.success(orchestrator.answer(request));
    }
}

