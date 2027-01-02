package com.zl.d80.ratelimit;

import com.zl.d80.config.AiProperties;
import com.zl.d80.service.ChatInvocation;
import com.zl.d80.service.DeepSeekAiChatService;
import com.zl.d80.service.ThinkingSettings;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.ObjectProvider;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * D80 模型并发舱壁挂点单元族（RL-M）：DeepSeekAiChatService 的取位/释放/拒绝三形制。
 *
 * <p>ChatModel 用 Mockito 打桩——本族验证的是<b>闸的占位与归还</b>，不是模型响应；
 * 真实模型链路归 AI_MODE 门控的 boot 族，两账分开。桩体抛错不影响闸语义断言
 * （try-with-resources 的 finally 释放路径正是被测面）。</p>
 */
@DisplayName("RL-M｜模型并发舱壁挂点（Mock ChatModel，验证占位/释放）")
class DeepSeekAiChatServiceSlotTest {

    private AiProperties props() {
        AiProperties p = new AiProperties();
        // 非占位密钥形态：能通过 validateCredential，让执行流真正抵达舱壁取位点
        p.setApiKey("sk-test-not-a-placeholder-0123456789");
        p.setModel("deepseek-chat");
        return p;
    }

    @SuppressWarnings("unchecked")
    private ObjectProvider<BulkheadGuard> providerOf(BulkheadGuard guard) {
        ObjectProvider<BulkheadGuard> provider = Mockito.mock(ObjectProvider.class);
        Mockito.when(provider.getIfAvailable()).thenReturn(guard);
        return provider;
    }

    private DeepSeekAiChatService newService(BulkheadGuard guard) {
        // 桩体抛 RuntimeException：同步路径在占位后失败——finally 必须归还许可
        ChatModel chatModel = Mockito.mock(ChatModel.class);
        Mockito.when(chatModel.call(Mockito.any(org.springframework.ai.chat.prompt.Prompt.class)))
                .thenThrow(new IllegalStateException("stub"));
        return new DeepSeekAiChatService(chatModel, props(), providerOf(guard));
    }

    @Test
    @DisplayName("M1 同步入口占位→异常出口归还：许可恢复初值（无泄漏）")
    void syncAcquireReleaseOnFailure() {
        BulkheadGuard guard = new BulkheadGuard(0);
        guard.registerLayer(RateLimitConfiguration.LAYER_MODEL, 1);
        DeepSeekAiChatService service = newService(guard);

        assertThrows(IllegalStateException.class, () -> service.chat(
                new ChatInvocation(null, "ping", List.of()), ThinkingSettings.legacyDefault()));
        assertEquals(1, guard.available(RateLimitConfiguration.LAYER_MODEL),
                "异常出口后许可必须归还（资源释放轴）");
    }

    @Test
    @DisplayName("M2 占位中二次调用被拒：第二路收到 RateRejectedException（非排队）")
    void rejectWhileHeld() {
        BulkheadGuard guard = new BulkheadGuard(0);
        guard.registerLayer(RateLimitConfiguration.LAYER_MODEL, 1);
        // 手工占住唯一许可，再走 service：取位失败→拒绝异常
        BulkheadGuard.Lease held = guard.tryAcquire(RateLimitConfiguration.LAYER_MODEL);
        DeepSeekAiChatService service = newService(guard);

        RateRejectedException ex = assertThrows(RateRejectedException.class, () -> service.chat(
                new ChatInvocation(null, "ping", List.of()), ThinkingSettings.legacyDefault()));
        assertEquals(RateLimitConfiguration.LAYER_MODEL, ex.layer());
        assertTrue(ex.getMessage().contains(RateLimitConfiguration.LAYER_MODEL));
        assertTrue(ex.getMessage().contains("layer=" + RateLimitConfiguration.LAYER_MODEL), "固定形制");
        assertTrue(!ex.getMessage().contains("sk-test"), "异常消息不得含密钥");
        held.close();
    }

    @Test
    @DisplayName("M3 无闸透传：provider 返回 null（未开闸）时调用直达下游（不再受 D80 影响）")
    void noGuardPassthrough() {
        ObjectProvider<BulkheadGuard> empty = providerOf(null);
        ChatModel chatModel = Mockito.mock(ChatModel.class);
        Mockito.when(chatModel.call(Mockito.any(org.springframework.ai.chat.prompt.Prompt.class)))
                .thenThrow(new IllegalStateException("stub"));
        DeepSeekAiChatService service = new DeepSeekAiChatService(chatModel, props(), empty);
        // 直达桩体：收到的是 stub 的 IllegalStateException，而非限流拒绝
        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> service.chat(
                new ChatInvocation(null, "ping", List.of()), ThinkingSettings.legacyDefault()));
        assertEquals("stub", ex.getMessage());
    }

    @Test
    @DisplayName("M4 流式入口冷态不占位：Flux 未订阅=许可零消耗；取消订阅即归还")
    void streamLazyAcquire() {
        BulkheadGuard guard = new BulkheadGuard(0);
        guard.registerLayer(RateLimitConfiguration.LAYER_MODEL, 1);
        ChatModel chatModel = Mockito.mock(ChatModel.class);
        Mockito.when(chatModel.stream(Mockito.any(org.springframework.ai.chat.prompt.Prompt.class)))
                .thenReturn(reactor.core.publisher.Flux.never());
        DeepSeekAiChatService service = new DeepSeekAiChatService(chatModel, props(), providerOf(guard));

        var flux = service.streamChat(new ChatInvocation(null, "ping", List.of()),
                ThinkingSettings.legacyDefault());
        assertEquals(1, guard.available(RateLimitConfiguration.LAYER_MODEL),
                "cold Flux 不得提前占位（订阅期取位形制）");

        reactor.core.Disposable sub = flux.subscribe();
        // Flux.using 在订阅时刻取位
        assertEquals(0, guard.available(RateLimitConfiguration.LAYER_MODEL),
                "订阅后许可必须被占用");
        sub.dispose();
        // cleanup 由 cancel 触发（Flux.using eager=false：终态后归还）——轮询有界等待，不用不存在的 API
        long deadline = System.currentTimeMillis() + 2_000L;
        while (guard.available(RateLimitConfiguration.LAYER_MODEL) != 1
                && System.currentTimeMillis() < deadline) {
            Thread.onSpinWait();
        }
        assertEquals(1, guard.available(RateLimitConfiguration.LAYER_MODEL),
                "取消订阅后许可归还（三路释放之 cancel 轴）");
    }

    // ------------------------------------------------------------------
    // D80-R2-02：R1 裸露六面补挂统一模型舱壁后的逐面回归（每面一臂）。
    // 断言形态与 M2/M4 同纪律：同步面=满位必拒（非排队）；流式面=冷态不占位、
    // 订阅占位、取消归还；废弃两面另加 @Deprecated 在位锁（"明确限制"的可执行形态）。
    // ------------------------------------------------------------------

    private static void assertDeprecated(java.lang.reflect.Method m, String what) {
        assertTrue(m.isAnnotationPresent(Deprecated.class),
                what + " 必须带 @Deprecated（R2-02 废弃限制的可执行锚点）");
    }

    /** 满位场景公共体：手工占住唯一许可→调用面→必收 RateRejectedException→释放。 */
    private void heldThenRejected(java.util.function.Consumer<DeepSeekAiChatService> call, String face) {
        BulkheadGuard guard = new BulkheadGuard(0);
        guard.registerLayer(RateLimitConfiguration.LAYER_MODEL, 1);
        BulkheadGuard.Lease held = guard.tryAcquire(RateLimitConfiguration.LAYER_MODEL);
        DeepSeekAiChatService service = newService(guard);
        RateRejectedException ex = assertThrows(RateRejectedException.class,
                () -> call.accept(service), face + " 未走舱壁（满位应拒）");
        assertEquals(RateLimitConfiguration.LAYER_MODEL, ex.layer(), face + " 层名");
        held.close();
        // 满位拒绝路径不触模型：桩体若被调用会抛 IllegalStateException，两异常互斥即自证
    }

    @Test
    @DisplayName("M5 chat(String) 保留面：满位必拒 RateRejected（非 IllegalStateException=未触模型）")
    void legacyChatStringRejected() {
        heldThenRejected(s -> s.chat("ping"), "chat(String)");
    }

    @Test
    @DisplayName("M6 chat(ChatInvocation) 保留面：满位必拒+空位异常出口归还（双轴）")
    void legacyChatInvocationGuarded() {
        heldThenRejected(s -> s.chat(new ChatInvocation(null, "ping", List.of())), "chat(invocation)");
        // 空位轴：占位后桩体抛错，许可必须归还
        BulkheadGuard guard = new BulkheadGuard(0);
        guard.registerLayer(RateLimitConfiguration.LAYER_MODEL, 1);
        DeepSeekAiChatService service = newService(guard);
        assertThrows(IllegalStateException.class,
                () -> service.chat(new ChatInvocation(null, "ping", List.of())));
        assertEquals(1, guard.available(RateLimitConfiguration.LAYER_MODEL), "异常出口归还");
    }

    @Test
    @SuppressWarnings("deprecation")
    @DisplayName("M7 chat(String,settings) 废弃面：挂闸核销 ADR-04 豁免+@Deprecated 在位锁")
    void deprecatedChatStringSettings() throws Exception {
        assertDeprecated(DeepSeekAiChatService.class.getMethod(
                "chat", String.class, ThinkingSettings.class), "chat(String,settings)");
        heldThenRejected(s -> s.chat("ping", ThinkingSettings.legacyDefault()), "chat(String,settings)");
    }

    @Test
    @SuppressWarnings("deprecation")
    @DisplayName("M8 streamChat(String,settings) 废弃面：@Deprecated 在位锁+冷态/订阅/取消三轴")
    void deprecatedStreamStringSettings() throws Exception {
        assertDeprecated(DeepSeekAiChatService.class.getMethod(
                "streamChat", String.class, ThinkingSettings.class), "streamChat(String,settings)");
        streamThreeAxis(s -> s.streamChat("ping", ThinkingSettings.legacyDefault()),
                "streamChat(String,settings)");
    }

    @Test
    @DisplayName("M9 streamChat(String) 保留面：冷态不占位→订阅占位→取消归还")
    void legacyStreamStringThreeAxis() {
        streamThreeAxis(s -> s.streamChat("ping"), "streamChat(String)");
    }

    @Test
    @DisplayName("M10 streamChat(ChatInvocation) 保留面：冷态不占位→订阅占位→取消归还")
    void legacyStreamInvocationThreeAxis() {
        streamThreeAxis(s -> s.streamChat(new ChatInvocation(null, "ping", List.of())), "streamChat(invocation)");
    }

    /** 流式三面公共体：Flux.never 桩下验证订阅期取位与 cancel 归还（同 M4 纪律，通配元素类型）。 */
    private void streamThreeAxis(
            java.util.function.Function<DeepSeekAiChatService, reactor.core.publisher.Flux<?>> fluxOf,
            String face) {
        BulkheadGuard guard = new BulkheadGuard(0);
        guard.registerLayer(RateLimitConfiguration.LAYER_MODEL, 1);
        ChatModel chatModel = Mockito.mock(ChatModel.class);
        Mockito.when(chatModel.stream(Mockito.any(org.springframework.ai.chat.prompt.Prompt.class)))
                .thenReturn(reactor.core.publisher.Flux.never());
        DeepSeekAiChatService service = new DeepSeekAiChatService(chatModel, props(), providerOf(guard));

        reactor.core.publisher.Flux<?> flux = fluxOf.apply(service);
        assertEquals(1, guard.available(RateLimitConfiguration.LAYER_MODEL),
                face + "：cold Flux 不得提前占位");
        reactor.core.Disposable sub = flux.subscribe();
        assertEquals(0, guard.available(RateLimitConfiguration.LAYER_MODEL),
                face + "：订阅后许可占用");
        sub.dispose();
        long deadline = System.currentTimeMillis() + 2_000L;
        while (guard.available(RateLimitConfiguration.LAYER_MODEL) != 1
                && System.currentTimeMillis() < deadline) {
            Thread.onSpinWait();
        }
        assertEquals(1, guard.available(RateLimitConfiguration.LAYER_MODEL),
                face + "：取消后归还（cancel 轴）");
    }
}
