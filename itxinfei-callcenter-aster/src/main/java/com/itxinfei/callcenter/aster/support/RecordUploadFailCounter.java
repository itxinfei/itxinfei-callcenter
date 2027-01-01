package com.itxinfei.callcenter.aster.support;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RAtomicLong;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Component;
import com.itxinfei.callcenter.platform.util.Fc;

import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * 录音回传失败计数：按天归零，供告警指标 record_upload_fail_rate 取数。
 *
 * <p>为什么用「天」而不是滑动窗口：告警关心的是「今天失败是否在冒头」，
 * 日粒度足够且键会自然过期（TTL 7 天），不引入额外清理任务。
 * 与 {@code CallInfoServiceImpl} 的录音已传标记 TTL 惯例（7 天）保持一致。</p>
 *
 * <p>计数维度两层：{@code record:upload:fail:yyyyMMdd} 为当日总失败数；
 * 带原因后缀的键用于定位是哪一类拒绝（来源/令牌/参数/存储）。
 *  reasons 只影响明细键，总量键始终累加。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RecordUploadFailCounter {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final String KEY_PREFIX = "record:upload:fail:";
    /** 成功计数键：失败率＝失败／（失败＋成功），没有分母的「率」无法算 */
    private static final String KEY_OK_PREFIX = "record:upload:ok:";
    private static final Duration TTL = Duration.ofDays(7);

    private final RedissonClient redissonClient;

    /** 拒绝原因常量：与 RecordController 的拒绝分支一一对应 */
    public static final String REASON_SOURCE_DENIED = "SOURCE_DENIED";
    public static final String REASON_TOKEN_INVALID = "TOKEN_INVALID";
    public static final String REASON_ID_FORMAT = "ID_FORMAT";
    public static final String REASON_FILE_EMPTY = "FILE_EMPTY";
    public static final String REASON_FILE_TOO_LARGE = "FILE_TOO_LARGE";
    public static final String REASON_STORAGE_FAILED = "STORAGE_FAILED";
    /** 补传脚本 exit 3（脚本侧重试仍失败） */
    public static final String REASON_REUPLOAD_FAILED = "REUPLOAD_FAILED";

    /**
     * 记一次失败。Redis 不可用时只记日志，不抛异常——计数是旁路，不能把上传主流程带崩。
     */
    public void increment(String reason) {
        try {
            String day = LocalDate.now().format(DAY);
            RAtomicLong total = redissonClient.getAtomicLong(KEY_PREFIX + day);
            total.incrementAndGet();
            total.expire(TTL);
            if (Fc.isNotBlank(reason)) {
                RAtomicLong detail = redissonClient.getAtomicLong(KEY_PREFIX + day + ":" + reason);
                detail.incrementAndGet();
                detail.expire(TTL);
            }
        } catch (Exception e) {
            log.warn("[Record] 失败计数写入 Redis 异常==>>{}", e.getMessage());
        }
    }

    /** 当日失败总数；Redis 不可用时返回 -1，由调用方按「取不到」处理 */
    public long todayTotal() {
        return read(KEY_PREFIX + LocalDate.now().format(DAY));
    }

    /**
     * 记一次上传成功（含重复上传的幂等分支）。
     * <p>只数「进过上传口的量」，对象存储已存在而直接跳过的也计入——分母要的是
     * 「今天 Asterisk 一共推了多少次录音」，不是「新增落盘多少次」。</p>
     */
    public void markSuccess() {
        try {
            String day = LocalDate.now().format(DAY);
            RAtomicLong ok = redissonClient.getAtomicLong(KEY_OK_PREFIX + day);
            ok.incrementAndGet();
            ok.expire(TTL);
        } catch (Exception e) {
            log.warn("[Record] 成功计数写入 Redis 异常==>>{}", e.getMessage());
        }
    }

    /** 当日成功总数；Redis 不可用时返回 -1 */
    public long todaySuccess() {
        return read(KEY_OK_PREFIX + LocalDate.now().format(DAY));
    }

    /**
     * 当日失败率（0~100，百分比）。分母为 0（当天没有任何上传）时返回 0，避免除零与无意义告警。
     */
    public double todayFailRatePercent() {
        long fail = todayTotal();
        long ok = todaySuccess();
        if (fail < 0 || ok < 0) {
            return -1D;
        }
        long total = fail + ok;
        return total == 0 ? 0D : fail * 100.0 / total;
    }

    /** 当日某原因失败数；Redis 不可用时返回 -1 */
    public long todayByReason(String reason) {
        if (Fc.isBlank(reason)) {
            return 0L;
        }
        return read(KEY_PREFIX + LocalDate.now().format(DAY) + ":" + reason);
    }

    private long read(String key) {
        try {
            RAtomicLong counter = redissonClient.getAtomicLong(key);
            return counter.isExists() ? counter.get() : 0L;
        } catch (Exception e) {
            log.warn("[Record] 失败计数读取 Redis 异常==>>{}", e.getMessage());
            return -1L;
        }
    }
}
