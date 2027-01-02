package com.zl.d80.access;

import com.zl.d80.access.AccessConfiguration;
import com.zl.d80.access.AccessGuard;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.context.EnvironmentAware;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

import java.util.ArrayList;
import java.util.List;

/**
 * 鉴权装配启动闸（R2／DEF-01 新增；不受 {@code app.access.enabled} 条件约束）。
 *
 * <p><b>要解决的问题</b>：{@link AccessConfiguration} 是
 * {@code @ConditionalOnProperty(havingValue = "true")} 且无 {@code matchIfMissing}，
 * 因此「鉴权没开」与「鉴权开但组件装配失败」在启动期表现完全相同——容器照常起来、
 * {@code AuthContextHolder} 恒为 null、下游 {@code guard == null} 分支退化为放行。
 * 生产形态下这是把 fail-open 伪装成正常启动，必须在启动期显形。</p>
 *
 * <p><b>判定（在册形制对齐 {@code SyncAdminBoundaryConfiguration} 的
 * {@code SmartInitializingSingleton} 断言，不另造启动钩子）</b>：</p>
 * <ol>
 *     <li>R2-01：命中 {@code app.access.required-profiles}（默认 {@code prod}，支持 {@code *}）
 *     而 {@code app.access.enabled} 非 true → 抛 {@link IllegalStateException} 拒绝启动；</li>
 *     <li>R2-02：required 档命中且 {@code app.ai.history.dev-user-enabled=true}
 *     （{@code X-Dev-User} 开发身份入口，DEF-03）→ 拒绝启动；</li>
 *     <li>R2-03：{@code app.access.enabled=true} 但 {@link AccessGuard} bean 缺席
 *     （条件装配被打断／配置中心覆盖）→ 拒绝启动；</li>
 *     <li>R2-04：非 required 档且鉴权关闭 → 仅 WARN 留痕，不阻断
 *     （既有 12 件显式 {@code app.access.enabled=false} 的 boot 回归件因此零外溢）。</li>
 * </ol>
 *
 * <p><b>读值口径</b>：{@code enabled} 一律以「键缺失＝false」判定，与
 * {@link AccessConfiguration} 的条件注解语义逐字一致，杜绝「属性类兜底 true
 * 而装配条件 false」的自相矛盾。</p>
 */
@Configuration
public class AccessAssemblyGuard implements EnvironmentAware {

    private static final Logger log = LoggerFactory.getLogger(AccessAssemblyGuard.class);

    /** 在册键：总开关（缺失即视为未装配）。 */
    public static final String ENABLED_KEY = "app.access.enabled";

    /** 在册键：必须启用鉴权的环境档名。 */
    public static final String REQUIRED_PROFILES_KEY = "app.access.required-profiles";

    /** 在册键：{@code X-Dev-User} 开发身份入口开关（DEF-03）。 */
    public static final String DEV_USER_ENABLED_KEY = "app.ai.history.dev-user-enabled";

    /** 在册默认档名册：无配置时仅 prod 视为强制启用档。 */
    public static final String DEFAULT_REQUIRED_PROFILES = "prod";

    /** 通配值：任意激活档均视为强制启用。 */
    public static final String WILDCARD_PROFILE = "*";

    private Environment environment;

    @Override
    public void setEnvironment(Environment environment) {
        this.environment = environment;
    }

    @Bean
    public SmartInitializingSingleton accessAssemblyCheck(ObjectProvider<AccessGuard> accessGuardProvider) {
        return () -> verify(environment, accessGuardProvider.getIfAvailable() != null);
    }

    /**
     * 纯函数判定入口（单元面可直接以 {@code MockEnvironment} 驱动，不需容器与数据库）。
     *
     * @param env         环境（读 active profiles 与两枚开关）
     * @param guardAssembled {@code AccessGuard} bean 是否在场
     * @return 拒绝启动的原因列表；空＝放行（可能附带 WARN 由调用方留痕）
     * @throws IllegalStateException 原因为致命项（R2-01／R2-02／R2-03）时抛出
     */
    public static List<String> verify(Environment env, boolean guardAssembled) {
        boolean enabled = env.getProperty(ENABLED_KEY, Boolean.class, Boolean.FALSE);
        boolean devUserEnabled = env.getProperty(DEV_USER_ENABLED_KEY, Boolean.class, Boolean.FALSE);
        List<String> required = readRequiredProfiles(env);
        List<String> active = activeProfiles(env);
        boolean forced = matches(required, active);

        List<String> findings = new ArrayList<>();
        if (forced && !enabled) {
            findings.add("R2-01 生产档鉴权未启用：active=" + active + " 命中 required-profiles=" + required
                    + "，但 " + ENABLED_KEY + " 非 true（缺失或 false 一律视为未装配）。"
                    + "生产形态禁止「鉴权关闭＝默认放行」");
        }
        if (forced && enabled && devUserEnabled) {
            findings.add("R2-02 生产档仍开启 X-Dev-User 开发身份入口：" + DEV_USER_ENABLED_KEY
                    + "=true，命中 required-profiles=" + required + "；开发身份头只允许非生产档显式开启");
        }
        if (enabled && !guardAssembled) {
            findings.add("R2-03 鉴权组件未装配：" + ENABLED_KEY + "=true 但 AccessGuard bean 缺席"
                    + "（AccessConfiguration 条件被打断，或存在配置覆盖）");
        }
        if (findings.isEmpty() && !enabled) {
            log.warn("鉴权体系未装配（active={}，required-profiles={}）：/api/v1/** 无服务端可信身份，"
                            + "会话归属退化为开发身份头模式；仅限开发与回归档使用，生产禁止",
                    active, required);
        }
        if (!findings.isEmpty()) {
            throw new IllegalStateException("R2／DEF-01 鉴权装配启动闸拒绝启动："
                    + String.join("；", findings));
        }
        return findings;
    }

    /** 解析 required-profiles：支持逗号串与 {@code key[0]} 列表两种绑定形态。 */
    static List<String> readRequiredProfiles(Environment env) {
        List<String> names = new ArrayList<>();
        String inline = env.getProperty(REQUIRED_PROFILES_KEY);
        if (inline != null && !inline.isBlank()) {
            for (String part : inline.split(",")) {
                String v = part.trim();
                if (!v.isEmpty()) {
                    names.add(v);
                }
            }
        }
        for (int i = 0; i < 16; i++) {
            String indexed = env.getProperty(REQUIRED_PROFILES_KEY + "[" + i + "]");
            if (indexed == null || indexed.isBlank()) {
                break;
            }
            names.add(indexed.trim());
        }
        if (names.isEmpty()) {
            names.add(DEFAULT_REQUIRED_PROFILES);
        }
        return names;
    }

    /** 实测激活档；无显式激活时回落到 {@code default}（与 Spring 口径一致）。 */
    static List<String> activeProfiles(Environment env) {
        List<String> active = new ArrayList<>();
        for (String profile : env.getActiveProfiles()) {
            active.add(profile);
        }
        if (active.isEmpty()) {
            active.add("default");
        }
        return active;
    }

    private static boolean matches(List<String> required, List<String> active) {
        if (required.contains(WILDCARD_PROFILE)) {
            return true;
        }
        for (String profile : active) {
            if (required.contains(profile)) {
                return true;
            }
        }
        return false;
    }
}
