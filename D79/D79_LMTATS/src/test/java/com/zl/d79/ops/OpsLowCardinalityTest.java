package com.zl.d79.ops;

import io.micrometer.core.instrument.Counter;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * D79-R2 整改④单测族（OBS3｜指标低基数治理）。
 *
 * <p><b>治理模型</b>：写路径唯一闸口 {@code OpsMetrics#toTags}——封闭词表轴命中直放、
 * 越界归 {@code __other__}；无词表轴走机读形状（字母数字下划线点井号连字符，≤64）。
 * 拒收事件本身经 {@code d79.metrics.tag_rejected} 可观测（拒绝不静默），且原事件计数
 * 不丢（以桶值落账，业务量口径不被治理动作破坏）。</p>
 *
 * <p><b>口径</b>：静态注册表跨用例累计，全部断言取 delta；轴名与值一律本族自造
 * （{@code d79r2obs3.*} / {@code obs3-}），不与他族争用。</p>
 */
@DisplayName("OBS3｜R2④低基数治理：词表直放/越界归桶/拒绝可观测")
class OpsLowCardinalityTest {

    /** 只读查询（find 形制，绝不 get-or-create——读侧零副作用）。 */
    private static double cnt(String name, String... tags) {
        Counter c = OpsMetrics.registry().find(name).tags(tags).counter();
        return c == null ? 0d : c.count();
    }

    /** 语义同 cnt；命名保留"基线读取"意图（delta 口径的 before 侧）。 */
    private static double base(String name, String... tags) {
        return cnt(name, tags);
    }

    @Test
    @DisplayName("OBS3-01 词表登记后命中值直放，越界值归 __other__ 并计拒收")
    void vocabularyHitAndMiss() {
        // tool 轴为治理主对象（值源含外部输入）；登记为并集语义，与他族注册互不覆盖。
        OpsMetrics.registerVocabulary("tool", List.of("known_tool_a", "known_tool_b"));
        assertTrue(OpsMetrics.vocabularyAxes().contains("tool"), "登记轴必须可见");

        String metric = "d79r2obs3.calls";
        double hitBefore = base(metric, "tool", "known_tool_a");
        double otherBefore = base(metric, "tool", OpsMetrics.OTHER_BUCKET);
        double rejBefore = base(OpsMetrics.M_TAG_REJECTED, "metric", metric, "axis", "tool");

        OpsMetrics.count(metric, "tool", "known_tool_a");
        assertEquals(hitBefore + 1, cnt(metric, "tool", "known_tool_a"), "词表命中直放");

        // 越界：带空格的自然语言（模拟"把用户问题原文当标签"）
        OpsMetrics.count(metric, "tool", "设备 MX-01 状态查询失败，请联系管理员");
        assertEquals(otherBefore + 1, cnt(metric, "tool", OpsMetrics.OTHER_BUCKET),
                "越界值必须归兜底桶，原文绝不入标签");
        assertEquals(rejBefore + 1, cnt(OpsMetrics.M_TAG_REJECTED, "metric", metric, "axis", "tool"),
                "拒收事件自身可观测（拒绝不静默）");
        // 治理不吞账：原事件计数仍在（桶值形态）
        assertTrue(cnt(metric, "tool", OpsMetrics.OTHER_BUCKET) >= otherBefore + 1);
    }

    @Test
    @DisplayName("OBS3-02 无词表轴机读形状：枚举名放行，换行注入与空白文本归桶")
    void machineReadablePatternForUnregisteredAxes() {
        String metric = "d79r2obs3.shape";
        OpsMetrics.count(metric, "status", "SUCCESS", "outcome", "ok-200.v1_x");
        assertEquals(1d, cnt(metric, "status", "SUCCESS"));
        assertEquals(1d, cnt(metric, "outcome", "ok-200.v1_x"), "机读字符集全放行（存量轴零行为漂移）");

        // 日志注入形态（换行伪造日志行）与首尾空白文本必然越界
        OpsMetrics.count(metric, "status", "SUCCESS\nFAKE LOG LINE");
        assertEquals(1d, base(metric, "status", OpsMetrics.OTHER_BUCKET),
                "换行值归桶——R1 截断不剔换行的缺口由 R2 形状闸收口");
        OpsMetrics.count(metric, "status", "two words here");
        assertEquals(2d, cnt(metric, "status", OpsMetrics.OTHER_BUCKET));
    }

    @Test
    @DisplayName("OBS3-03 存量口径零漂移：R1 各挂点轴值全部机读放行")
    void legacyAxisValuesUntouched() {
        // 逐一回放 R1 写点的真实轴值形态（切面/台账/usage/降级/verdict），
        // 任何一枚被误归桶都说明治理尺子切错口径。
        String metric = "d79r2obs3.legacy";
        String[][] pairs = {
                {"controller", "EquipmentChatController#chat"},
                {"outcome", "error"},
                {"status", "RETRIEVAL_FAILED"},
                {"reason", "UPSTREAM_TIMEOUT"},
                {"mode", "STREAM"},
                {"type", "prompt"},
                {"usageStatus", "NOT_SUPPORTED"},
                {"verdict", "APPROVED_COMPLETED"},
                {"arm", "VECTOR_INDEX_FAILED"},
                {"traceBridged", "yes"},
        };
        for (String[] kv : pairs) {
            OpsMetrics.count(metric, kv[0], kv[1]);
            assertEquals(1d, cnt(metric, kv[0], kv[1]), kv[0] + "=" + kv[1] + " 必须直放");
        }
        assertEquals(0d, cnt(metric, "controller", OpsMetrics.OTHER_BUCKET));
        assertEquals(0d, cnt(metric, "status", OpsMetrics.OTHER_BUCKET));
        assertEquals(0d, cnt(metric, "verdict", OpsMetrics.OTHER_BUCKET));
    }

    @Test
    @DisplayName("OBS3-04 空值与消毒兜底：null/空白→NONE（无词表轴放行，形状自洽）")
    void blankFallbackKeepsShape() {
        String metric = "d79r2obs3.blank";
        OpsMetrics.count(metric, "reason", (String) null);
        assertEquals(1d, cnt(metric, "reason", "NONE"), "空值兜底 NONE 属机读值，不被治理二次归桶");
        OpsMetrics.count(metric, "reason", "  ");
        assertEquals(2d, cnt(metric, "reason", "NONE"));
    }

    @Test
    @DisplayName("OBS3-05 截断口径保留：65 字符机读串截 64 后直放（不膨胀基数）")
    void truncationBeforeGate() {
        String metric = "d79r2obs3.trunc";
        String longVal = "x".repeat(65);
        OpsMetrics.count(metric, "reason", longVal);
        assertEquals(1d, cnt(metric, "reason", "x".repeat(64)),
                "先截断后过闸：同前缀值收敛到同一标签，防高基数");
        assertFalse(cnt(metric, "reason", longVal) > 0, "原始超长值不得直接成键");
    }

    @Test
    @DisplayName("OBS3-06 tag 不成对显式失败语义不动（R1 纪律回归锁）")
    void unbalancedTagsStillFail() {
        assertThrows(IllegalArgumentException.class,
                () -> OpsMetrics.count("d79r2obs3.bad", "tool"),
                "调用方组错必须显式失败（治理改造不得顺手放宽成静默丢尾）");
    }

    @Test
    @DisplayName("OBS3-07 定义册入册：tag_rejected 为第 16 枚且轴说明齐")
    void rejectionMetricRegistered() {
        assertEquals(16, OpsMetrics.METRIC_DEFINITIONS.size());
        OpsMetrics.MetricDef def = OpsMetrics.METRIC_DEFINITIONS.stream()
                .filter(d -> OpsMetrics.M_TAG_REJECTED.equals(d.name()))
                .findFirst().orElseThrow();
        assertEquals("counter", def.kind());
        assertEquals("metric,axis", def.axes());
        assertTrue(def.meaning().contains("__other__"));
    }
}
