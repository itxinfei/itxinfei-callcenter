package com.itxinfei.callcenter.aster.support;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.redisson.api.RAtomicLong;
import org.redisson.api.RedissonClient;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 录音回传失败计数口径：总量键与原因明细键分离、Redis 故障降级为旁路、读取缺省为 0。
 *
 * @author itxinfei
 */
@ExtendWith(MockitoExtension.class)
class RecordUploadFailCounterTest {

    @Mock
    private RedissonClient redissonClient;

    @Mock
    private RAtomicLong totalCounter;

    @Mock
    private RAtomicLong detailCounter;

    private RecordUploadFailCounter newCounter() {
        return new RecordUploadFailCounter(redissonClient);
    }

    private void bindKeys() {
        when(redissonClient.getAtomicLong(anyString())).thenAnswer(invocation -> {
            String key = invocation.getArgument(0);
            return key.contains(":SOURCE_DENIED") ? detailCounter : totalCounter;
        });
    }

    @Test
    void incrementsTotalAndDetailKeySeparately() {
        bindKeys();

        newCounter().increment(RecordUploadFailCounter.REASON_SOURCE_DENIED);

        verify(totalCounter, times(1)).incrementAndGet();
        verify(detailCounter, times(1)).incrementAndGet();
        verify(totalCounter, times(1)).expire(Duration.ofDays(7));
        verify(detailCounter, times(1)).expire(Duration.ofDays(7));
    }

    @Test
    void blankReasonOnlyTouchesTotalKey() {
        when(redissonClient.getAtomicLong(anyString())).thenReturn(totalCounter);

        newCounter().increment(" ");

        verify(totalCounter, times(1)).incrementAndGet();
        verifyNoInteractions(detailCounter);
    }

    @Test
    void redisFailureIsSwallowedNotThrown() {
        when(redissonClient.getAtomicLong(anyString())).thenThrow(new IllegalStateException("redis down"));

        assertDoesNotThrow(() -> newCounter().increment(RecordUploadFailCounter.REASON_STORAGE_FAILED));
    }

    @Test
    void todayTotalReadsExistingValue() {
        when(redissonClient.getAtomicLong(anyString())).thenReturn(totalCounter);
        when(totalCounter.isExists()).thenReturn(true);
        when(totalCounter.get()).thenReturn(7L);

        assertEquals(7L, newCounter().todayTotal());
    }

    @Test
    void todayTotalReturnsZeroWhenKeyMissing() {
        when(redissonClient.getAtomicLong(anyString())).thenReturn(totalCounter);
        when(totalCounter.isExists()).thenReturn(false);

        assertEquals(0L, newCounter().todayTotal());
    }

    @Test
    void todayTotalReturnsMinusOneOnRedisFailure() {
        when(redissonClient.getAtomicLong(anyString())).thenReturn(totalCounter);
        when(totalCounter.isExists()).thenThrow(new IllegalStateException("redis down"));

        assertEquals(-1L, newCounter().todayTotal());
    }

    @Test
    void todayByReasonReturnsZeroForBlankReasonWithoutTouchingRedis() {
        assertEquals(0L, newCounter().todayByReason(" "));

        verifyNoInteractions(redissonClient);
    }
}
