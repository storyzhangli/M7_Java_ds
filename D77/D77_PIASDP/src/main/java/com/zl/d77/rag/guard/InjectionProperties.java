package com.zl.d77.rag.guard;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 注入防护装配位（D77 新增）：四环守卫的唯一关断点。
 *
 * <p>键：{@code app.security.injection.enabled}，<b>默认 true</b>。安全守卫的
 * 缺省必须与生产形态一致（fail-safe：配置缺失＝防护在位），关断仅用于
 * A/B 对照取证与故障隔离演练，形制对齐 D 系列"装配位单一关断"线规。</p>
 *
 * <p>关断语义边界：中和（neutralize）、块隔离（quarantine）、输出阻断（block）
 * 三者随关断停用；输入环"扫描登记日志"与所有服务端权限门禁不受本开关影响——
 * 防护开关永不放大权限。</p>
 */
@Component
public class InjectionProperties {

    private final boolean enabled;

    public InjectionProperties(@Value("${app.security.injection.enabled:true}") boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isEnabled() {
        return enabled;
    }
}
