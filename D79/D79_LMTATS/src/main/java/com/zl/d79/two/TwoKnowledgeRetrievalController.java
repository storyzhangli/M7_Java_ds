package com.zl.d79.two;

import com.zl.d79.access.AccessGuard;
import com.zl.d79.common.Result;
import com.zl.d79.knowledge.retrieval.dto.RetrievalQueryRequest;
import com.zl.d79.knowledge.retrieval.dto.RetrievalResponse;
import com.zl.d79.knowledge.vectorindex.dto.VectorIndexResultView;
import com.zl.d79.two.TwoCorpusIndexService;
import com.zl.d79.two.TwoSpaceComponents;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * two_ 隔离链路 HTTP 入口：与本地 {@code KnowledgeRetrievalController} 平行的新端点。
 *
 * <p>路径前缀 /api/v1/two/…，请求/响应 DTO 与本地链路完全一致（同契约对比），
 * 但底层指向 two_ 向量空间（BAILIAN / qwen3.7-text-embedding / 1024 维 /
 * two_vector_store + two_ MySQL 状态表）。本地端点零改动。</p>
 *
 * <p>检索相似度阈值沿用 app.retrieval.similarity-threshold（默认 0.0）：
 * 百炼分数分布与本地哈希模型不同，禁止照搬本地 0.15 经验阈值下结论。</p>
 */
@Slf4j
@RestController
@ConditionalOnProperty(name = "app.vectorstore.two-pgvector.enabled", havingValue = "true",
        matchIfMissing = false)
public class TwoKnowledgeRetrievalController {

    private final TwoSpaceComponents components;

    private final org.springframework.beans.factory.ObjectProvider<AccessGuard> accessGuardProvider;

    public TwoKnowledgeRetrievalController(TwoSpaceComponents components,
                                           org.springframework.beans.factory.ObjectProvider<AccessGuard> accessGuardProvider) {
        this.components = components;
        this.accessGuardProvider = accessGuardProvider;
    }

    /**
     * two_ 语料入库（幂等）：重复调用命中幂等短路，0 次远程 Embedding 调用。
     * ADMIN_ONLY（写操作收口；关闭态 guard bean 缺席=零差异）。
     */
    @PostMapping("/api/v1/two/knowledge/retrieval/corpus/index")
    public Result<List<VectorIndexResultView>> indexCorpus(
            @RequestParam(name = "version", defaultValue = TwoCorpusIndexService.DEFAULT_CORPUS_VERSION)
            String version,
            @RequestParam(name = "strategy", required = false) String strategy) {
        AccessGuard guard = accessGuardProvider.getIfAvailable();
        if (guard != null) {
            guard.requireAdmin();
        }
        return Result.success(components.corpusIndexService().indexCorpus(version, strategy));
    }

    /**
     * two_ Top-K 相似度检索：查询向量化与入库向量同属 two_ 空间。
     * FILTER_REQUIRED——two_ 检索服务在 TwoPgVectorConfiguration 已接入权限策略
     * （同一 vectorFilter 谓词下推），关闭态不过滤。
     *
     * <p><b>DEF-05 补齐</b>：本端点此前只有下游过滤、入口层零声明。现补入口显式
     * {@link AccessGuard#require()}（资源属性 TENANT_SCOPED），下游 vectorFilter
     * 下推原样保留——入口判「有无身份」，下推算「能看哪些行」，两层职责不互相替代。</p>
     */
    @PostMapping("/api/v1/two/knowledge/retrieval/search")
    public Result<RetrievalResponse> search(@RequestBody RetrievalQueryRequest request) {
        AccessGuard guard = accessGuardProvider.getIfAvailable();
        if (guard != null) {
            guard.require();
        }
        return Result.success(components.retrievalService().search(request));
    }
}