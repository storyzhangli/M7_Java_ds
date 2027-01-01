package com.zl.d79.tool.web;

import com.zl.d79.common.Result;
import com.zl.d79.common.ResultCode;
import com.zl.d79.tool.ToolCatalogService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 目录只读端点（交付物 1 的 HTTP 面；无写端点，KP7/H3）。
 *
 * <p>app.tool.enabled=false 时 ToolCatalogService Bean 缺席→本控制器不注册
 * （404，主链路零差异）。/api/v1/* 路径在 access.enabled=true 时由
 * AuthContextFilter 统一鉴权（F16），本类零额外身份逻辑。</p>
 *
 * <p><b>R2／DEF-06（资源属性显式化）</b>：两枚读端点定性为
 * <b>GLOBAL_CAPABILITY（全局能力元数据）</b>——目录摘要与单工具 JSON Schema
 * 描述的是「本实例注册了哪些工具及其入参形状」，{@code ToolCatalogService} 的
 * 数据源是注册表本身，<b>不含任何租户行</b>，故不适用租户级过滤；
 * 但它等价于「能力清单＋参数规格」，匿名可得即等于向未认证方公开攻击面目录。
 * 现补入口显式身份闸 {@code AccessGuard#require()}（开启态必需可信身份；
 * 关闭态 guard bean 缺席＝零差异），把原先只依赖过滤器隐式覆盖的关系写成代码级声明，
 * 满足「入口级授权可见」的矩阵口径。跨租户读写工具的实际数据隔离仍由
 * 各适配器内的 {@code PermissionScope} 判定负责，本类不替代。</p>
 */
@RestController
@RequestMapping("/api/v1/tools")
@ConditionalOnBean(ToolCatalogService.class)
public class ToolCatalogController {

    private final ToolCatalogService catalogService;

    private final org.springframework.beans.factory.ObjectProvider<com.zl.d79.access.AccessGuard> accessGuardProvider;

    public ToolCatalogController(ToolCatalogService catalogService,
                                 org.springframework.beans.factory.ObjectProvider<com.zl.d79.access.AccessGuard>
                                         accessGuardProvider) {
        this.catalogService = catalogService;
        this.accessGuardProvider = accessGuardProvider;
    }

    /** 身份闸（DEF-06）：GLOBAL_CAPABILITY 读面不允许匿名枚举。 */
    private void requireIdentity(String action) {
        com.zl.d79.access.AccessGuard guard = accessGuardProvider.getIfAvailable();
        if (guard != null) {
            guard.require();
        }
    }

    /**
     * 目录摘要（含逐件 SHA256，KP10 可核验）。
     *
     * <p>资源属性：GLOBAL_CAPABILITY。</p>
     */
    @GetMapping("/catalog")
    public Result<Map<String, Object>> catalog() {
        requireIdentity("TOOL_CATALOG");
        return Result.success(catalogService.describe());
    }

    /**
     * 单工具 JSON Schema（未注册→4001+TOOL_UNKNOWN）。
     *
     * <p>资源属性：GLOBAL_CAPABILITY；{@code name} 仅作目录键查找，不参与身份判定。</p>
     */
    @GetMapping("/{name}/schema")
    public Result<Object> schema(@PathVariable("name") String name) {
        requireIdentity("TOOL_SCHEMA");
        var schema = catalogService.schema(name);
        if (schema == null) {
            return Result.fail(ResultCode.PARAM_INVALID.getCode(), "TOOL_UNKNOWN: 未注册工具 " + name);
        }
        return Result.success(schema);
    }
}
