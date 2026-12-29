package com.zl.d76.knowledge.embedding;

import com.zl.d76.access.AccessGuard;
import com.zl.d76.common.Result;
import com.zl.d76.knowledge.chunking.ChunkStrategy;
import com.zl.d76.knowledge.chunking.KnowledgeDocumentChunkingService;
import com.zl.d76.knowledge.document.KnowledgeDocumentService;
import com.zl.d76.knowledge.embedding.ChunkEmbeddingService;
import com.zl.d76.knowledge.embedding.EmbeddingBatchResult;
import com.zl.d76.knowledge.embedding.EmbeddingModelDescriptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Read-only embedding preview endpoints.
 *
 * <p>embedDocument（会触发真实 embedding 消耗且回显向量内容）=文档级范围校验；
 * model=OUT_OF_SCOPE 不变。关闭态 guard bean 缺席=零差异。</p>
 */
@RestController
public class EmbeddingController {

    private final ChunkEmbeddingService embeddingService;

    private final KnowledgeDocumentChunkingService chunkingService;

    private final KnowledgeDocumentService documentService;

    private final ObjectProvider<AccessGuard> accessGuardProvider;

    public EmbeddingController(ChunkEmbeddingService embeddingService,
                               KnowledgeDocumentChunkingService chunkingService,
                               KnowledgeDocumentService documentService,
                               ObjectProvider<AccessGuard> accessGuardProvider) {
        this.embeddingService = embeddingService;
        this.chunkingService = chunkingService;
        this.documentService = documentService;
        this.accessGuardProvider = accessGuardProvider;
    }

    /**
     * Embedding 模型描述符（模型标识、维度、批大小等运维元信息）。
     *
     * <p><b>D76-R2／DEF-06 资源定性</b>：GLOBAL_OPS_METADATA（全局运维元数据）——
     * {@code EmbeddingModelDescriptor} 由装配期确定，字段为模型名／维度／批次等，
     * <b>不含租户轴、不含凭据</b>（该事实由 {@code SecurityDefectRegisterTest} 的
     * DEF-06 臂逐字段锁定，出现凭据类字段或租户字段即红）。</p>
     *
     * <p>OUT_OF_SCOPE 的历史结论不变（不做租户级行过滤），但「不做租户过滤」
     * 不等于「可匿名读」：现补入口身份闸，开启态无可信身份即拒
     * （稳定码 {@code AUTH_CONTEXT_MISSING}）；关闭态 guard 缺席＝零差异。</p>
     */
    @GetMapping("/api/v1/embeddings/model")
    public Result<EmbeddingModelDescriptor> model() {
        AccessGuard guard = accessGuardProvider.getIfAvailable();
        if (guard != null) {
            guard.require();
        }
        return Result.success(embeddingService.descriptor());
    }

    @GetMapping("/api/v1/knowledge/documents/{documentId}/embeddings")
    public Result<EmbeddingBatchResult> embedDocument(
            @PathVariable String documentId,
            @RequestParam(defaultValue = "STRUCTURE_AWARE") ChunkStrategy strategy) {
        AccessGuard guard = accessGuardProvider.getIfAvailable();
        if (guard != null) {
            var document = documentService.documentForScope(documentId);
            guard.requireDocumentVisible(document.getTenantId(),
                    document.getDeptId(), document.getDeviceId());
        }
        return Result.success(embeddingService.embed(
                chunkingService.preview(documentId, strategy)));
    }
}
