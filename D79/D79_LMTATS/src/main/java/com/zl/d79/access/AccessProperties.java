package com.zl.d79.access;

import com.zl.d79.access.AccessAssemblyGuard;
import com.zl.d79.access.AccessConfiguration;
import com.zl.d79.access.AccessGuard;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * app.access 配置。
 *
 * <p><b>R2／DEF-01 修订（H2 语义重述）</b>：本类字段兜底值 {@code enabled = false}
 * 与 {@link AccessConfiguration} 的
 * {@code @ConditionalOnProperty(name = "app.access.enabled", havingValue = "true")}
 * （无 {@code matchIfMissing}）保持<b>同一语义</b>——「键缺失 = 鉴权组件不装配」，
 * 因此字段兜底刻意维持 fail-closed 的 false，不表示生产可用状态。
 * 真正的「默认启用」落在配置层：{@code application.yml} 的
 * {@code app.access.enabled=${APP_ACCESS_ENABLED:true}}。</p>
 *
 * <p>三态口径（详见 {@code docs/../access-enablement-policy.md}）：</p>
 * <ol>
 *     <li>键缺失／显式 false（仅限非 required 档）→ 不装配，{@link AccessAssemblyGuard} 打 WARN；</li>
 *     <li>命中 {@link #requiredProfiles} 任一档（默认 {@code prod}）→ 必须 true，
 *     否则 {@link AccessAssemblyGuard} 直接拒绝启动；</li>
 *     <li>true 但 {@link AccessGuard} bean 缺席 → 拒绝启动（禁止「鉴权关闭＝默认放行」）。</li>
 * </ol>
 */
@Data
@ConfigurationProperties(prefix = "app.access")
public class AccessProperties {

    /**
     * 权限体系总开关。false（字段兜底）＝过滤器／策略 Bean 不装配，等价于骨架基线行为；
     * 配置层默认已置 true（R2／DEF-01），生产档缺失即拒绝启动。
     */
    private boolean enabled = false;

    /** 受保护路径（Ant 样式）。默认全部业务 API——统一 fail-closed 面。 */
    private String[] protectedPathPatterns = {"/api/v1/*"};

    /**
     * 必须启用鉴权的环境档名（R2／DEF-01 新增，默认 {@code prod}）。
     *
     * <p>判据取 {@code spring.profiles.active} 实测值；支持通配 {@code *} 表示
     * 「无论激活何档都必须启用」，供无独立 prod 档的部署形态使用。
     * 本仓不新建 {@code application-prod.yml}（{@code ConfigLayeringTest} 的
     * profile 档名册为 test 侧封闭集），生产启用由部署侧
     * {@code SPRING_PROFILES_ACTIVE=prod} ＋ {@code APP_ACCESS_ENABLED=true} 双证达成。</p>
     */
    private String[] requiredProfiles = {"prod"};
}
