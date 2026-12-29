package com.zl.d76.prompt;

import com.zl.d76.access.AccessGuard;
import com.zl.d76.common.Result;
import com.zl.d76.prompt.PromptTemplateService;
import com.zl.d76.prompt.PromptTemplateVersionService;
import com.zl.d76.prompt.dto.*;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Prompt 模板管理与角色清单控制器。
 *
 * <p>全部接口沿用统一 {@link Result} 包装与全局异常处理。</p>
 *
 * <p><b>D76 写面门禁（H-1）</b>：本类 javadoc 在 D15 起即标注「管理类写接口不做身份鉴权，
 * 后续接入鉴权后在此统一加拦截」。D60 起系统已有唯一鉴权体系
 * （{@code com.zl.d76.access} 的 {@link AccessGuard} ＋ {@code AuthContextFilter}），
 * 但拦截始终未落到本类，形成「承诺已写、门禁未接」的断轴。本轮按
 * {@code KnowledgeDocumentController} 的既有形制补齐：create／update／changeStatus／delete
 * 四枚写端点在 {@code app.access.enabled=true} 时要求 ADMIN，读端点与角色清单不变
 * （模板正文非租户数据，属全局配置，越权面在写侧）。</p>
 *
 * <p><b>零差异纪律</b>：注入用 {@link ObjectProvider}——{@code app.access.enabled=false}
 * （默认）时 {@code AccessGuard} bean 根本不装配，{@code getIfAvailable()} 返回 null，
 * 行为与改动前逐字一致，既有 107 件测试的装配前提不受影响。</p>
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/ai")
public class PromptTemplateController {

    private final PromptTemplateService promptTemplateService;

    private final PromptTemplateVersionService promptTemplateVersionService;

    private final ObjectProvider<AccessGuard> accessGuardProvider;

    public PromptTemplateController(PromptTemplateService promptTemplateService,
                                    PromptTemplateVersionService promptTemplateVersionService,
                                    ObjectProvider<AccessGuard> accessGuardProvider) {
        this.promptTemplateService = promptTemplateService;
        this.promptTemplateVersionService = promptTemplateVersionService;
        this.accessGuardProvider = accessGuardProvider;
    }

    /**
     * 写面门禁：复用既有 {@link AccessGuard#requireAdmin()}，拒绝通道由
     * {@code RetrievalException(AUTH_FORBIDDEN)} ＋ 全局异常处理器统一包装
     * （不新增 ResultCode、不改异常处理器）。
     *
     * @param action 仅用于日志定位，不参与判定
     */
    private void requireAdminForWrite(String action) {
        AccessGuard guard = accessGuardProvider.getIfAvailable();
        if (guard != null) {
            guard.requireAdmin();
            log.info("模板写面鉴权通过: action={}", action);
        }
    }

    /**
     * 读面身份门禁（D76-R2／DEF-06）。
     *
     * <p><b>资源定性（显式声明，供权限矩阵与后续变更对照）</b>：提示词模板是
     * <b>GLOBAL_CONFIG（全局配置资源）</b>——{@code prompt_template} 表实测无
     * {@code tenant_id}/{@code dept_id} 列（{@code schema-prompt-template.sql} 全链零租户轴），
     * 模板内容对所有租户同值，因此读面<b>不适用</b>租户行级过滤；
     * 但模板正文会进入模型系统提示词，属受控配置，不允许匿名枚举。</p>
     *
     * <p>故读面判定＝身份闸（{@link AccessGuard#require()}）：开启态必须持有服务端可信身份；
     * <b>不引入租户过滤即不是放宽</b>——真正需要租户隔离的写面已由
     * {@link #requireAdminForWrite(String)} 收口为 ADMIN。</p>
     *
     * <p><b>防漂移</b>：一旦 {@code prompt_template} 增加租户轴，本类的 GLOBAL_CONFIG
     * 定性即失效，必须同时改造读面判定；该约束由
     * {@code SecurityDefectRegisterTest} 的 DEF-06 臂（schema 零租户列 ⇔ 读面无租户判据）
     * 双向锁定，任一侧单独变化都会红。</p>
     *
     * @param action 仅用于日志定位，不参与判定
     */
    private void requireIdentityForRead(String action) {
        AccessGuard guard = accessGuardProvider.getIfAvailable();
        if (guard != null) {
            guard.require();
            log.debug("模板读面身份校验通过: action={}", action);
        }
    }

    /**
     * 模板列表，支持按 scene/status 过滤与名称/templateId 关键字模糊查询。
     *
     * <p>资源属性：GLOBAL_CONFIG（DEF-06 显式声明；判定见 {@link #requireIdentityForRead}）。</p>
     */
    @GetMapping("/prompts")
    public Result<List<PromptTemplateSummary>> list(
            @RequestParam(required = false) String scene,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword) {
        requireIdentityForRead("PROMPT_LIST");
        return Result.success(promptTemplateService.list(scene, status, keyword));
    }

    /**
     * 模板详情（含正文与变量声明）。
     *
     * <p>资源属性：GLOBAL_CONFIG（DEF-06）。</p>
     */
    @GetMapping("/prompts/{templateId}")
    public Result<PromptTemplateView> detail(@PathVariable String templateId) {
        requireIdentityForRead("PROMPT_DETAIL");
        return Result.success(promptTemplateService.detail(templateId));
    }

    /**
     * 模板不可变历史快照，最新版本在前；逻辑删除后仍可查询。
     *
     * <p>资源属性：GLOBAL_CONFIG（DEF-06；快照正文同样进入系统提示词，不匿名枚举）。</p>
     */
    @GetMapping("/prompts/{templateId}/versions")
    public Result<List<PromptTemplateVersionView>> versions(@PathVariable String templateId) {
        requireIdentityForRead("PROMPT_VERSIONS");
        return Result.success(promptTemplateVersionService.listVersions(templateId));
    }

    /**
     * 创建模板。
     */
    @PostMapping("/prompts")
    public Result<PromptTemplateView> create(@Valid @RequestBody PromptTemplateUpsertRequest request) {
        requireAdminForWrite("PROMPT_CREATE");
        log.info("收到模板创建请求，templateId={}", request.getTemplateId());
        return Result.success(promptTemplateService.create(request));
    }

    /**
     * 更新模板（版本自增）。
     */
    @PutMapping("/prompts/{templateId}")
    public Result<PromptTemplateView> update(@PathVariable String templateId,
                                             @Valid @RequestBody PromptTemplateUpsertRequest request) {
        requireAdminForWrite("PROMPT_UPDATE");
        log.info("收到模板更新请求，templateId={}", templateId);
        return Result.success(promptTemplateService.update(templateId, request));
    }

    /**
     * 启用/停用模板。
     */
    @PatchMapping("/prompts/{templateId}/status")
    public Result<PromptTemplateView> changeStatus(@PathVariable String templateId,
                                                   @Valid @RequestBody TemplateStatusUpdateRequest request) {
        requireAdminForWrite("PROMPT_STATUS");
        return Result.success(promptTemplateService.changeStatus(templateId, request.getStatus()));
    }

    /**
     * 逻辑删除模板。
     */
    @DeleteMapping("/prompts/{templateId}")
    public Result<Map<String, String>> delete(@PathVariable String templateId) {
        requireAdminForWrite("PROMPT_DELETE");
        promptTemplateService.logicalDelete(templateId);
        return Result.success(Map.of("templateId", templateId, "deleted", "true"));
    }

    /**
     * 当前可对话角色清单（含通用角色与设备客服/技术工程师）。
     *
     * <p>资源属性：GLOBAL_CONFIG（DEF-06；仅暴露启用态摘要，正文不外泄，
     * 但仍需身份闸——清单本身可用于枚举可用攻击面）。</p>
     */
    @GetMapping("/roles")
    public Result<List<PromptTemplateSummary>> roles() {
        requireIdentityForRead("PROMPT_ROLES");
        return Result.success(promptTemplateService.listEnabledRoles());
    }
}
