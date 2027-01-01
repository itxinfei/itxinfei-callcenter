package com.itxinfei.callcenter.aster.service.guard;

import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 建连限流（N2）：进程内固定窗口计数器。
 * <p>单实例口径：多个 boot 实例各自计数，总发起量会放大。若哪天多实例部署，
 * 把这里换成 Redisson 的 RRatelimiter（项目已引入 Redisson），判定接口不用动。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Component
public class FixedWindowRateLimiter {

    private final AtomicReference<Window> current = new AtomicReference<>(new Window(Instant.EPOCH, 0));

    /**
     * 尝试取一个额度。
     *
     * @param maxPerWindow 窗口内允许的最大次数
     * @param windowSize   窗口长度
     * @return true=放行；false=超限
     */
    public boolean tryAcquire(int maxPerWindow, Duration windowSize) {
        Instant now = Instant.now();
        while (true) {
            Window w = current.get();
            if (Duration.between(w.start, now).compareTo(windowSize) >= 0) {
                Window fresh = new Window(now, 1);
                if (current.compareAndSet(w, fresh)) {
                    return true;
                }
                continue;
            }
            if (w.count >= maxPerWindow) {
                return false;
            }
            Window next = new Window(w.start, w.count + 1);
            if (current.compareAndSet(w, next)) {
                return true;
            }
        }
    }

    private record Window(Instant start, long count) {
    }
}
