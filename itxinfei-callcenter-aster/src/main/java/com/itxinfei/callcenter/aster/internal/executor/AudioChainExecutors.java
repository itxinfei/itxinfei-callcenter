package com.itxinfei.callcenter.aster.internal.executor;

import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 音频链路专用有界线程池（DEC-11 收口）。
 * <br />
 * 背景：{@code cn.hutool.core.thread.ThreadUtil#execute}/{@code #execAsync} 底层是 Hutool 全局共享的
 * 「每任务一线程」缓存池（无上限），呼入风暴或三方接口变慢时会持续建线程直至 OOM。
 * 主链路 {@code AudioSocketServer} 已换有界池，这里把音频链路其余调用点一并收口。
 * <p>
 * 拆两个池而非一个，沿用 {@code RecordExecutorConfig}「按任务时长分池」的做法：
 * <ul>
 *   <li>{@link #MEDIA}：媒体读写循环与 AGI 异步命令，单任务短（一次协议帧 / 一条 AMI 命令），
 *       参数与主链路 workers 对齐（core 8 / max 32 / queue 64）；</li>
 *   <li>{@link #TASK}：三方阻塞调用（TTS 合成 / ASR 异常处理 / 知识库检索 / 技能动作 / 自动质检），
 *       单任务秒级，线程数按并发通话量给（core 16 / max 64 / queue 200）。</li>
 * </ul>
 * 两池队列满时都退回调用线程执行（CallerRunsPolicy）：宁可让调用方慢一下，也不静默丢任务；
 * 相比无界池只是把「无限建线程」换成「有界排队 + 背压」，不会新增丢任务路径。
 * <p>
 * 为什么是静态持有者而不是 Spring Bean：这些调用点所在的类（{@code AudioSocketConnection}、
 * {@code MediaStreamPlayer}、{@code AgiSupport}、{@code RealtimeCallSession}、各 handler）都是
 * 运行时 {@code new} 出来的，不是 Spring 托管对象，注入 Bean 需要改构造器链路，代价远大于收益。
 * 线程全部 daemon，JVM 退出不受阻；{@link #shutdown()} 供容器关闭与测试收尾使用。
 *
 * @author itxinfei（心飞为你飞）
 */
public final class AudioChainExecutors {

    /**
     * 媒体 IO / AGI 异步命令池。
     * <p>参数与 {@code AudioSocketServer} 的 workers 池一致，保持主链路口径统一。</p>
     */
    private static final ThreadPoolExecutor MEDIA = new ThreadPoolExecutor(
            8, 32, 60L, TimeUnit.SECONDS,
            new LinkedBlockingQueue<>(64),
            namedDaemon("audio-link-media-"),
            new ThreadPoolExecutor.CallerRunsPolicy());

    /**
     * 三方阻塞调用池：TTS / ASR / 知识库检索 / 技能动作 / 自动质检。
     * <p>长任务独立成池，避免占满媒体池导致音频读写循环排不上队。</p>
     */
    private static final ThreadPoolExecutor TASK = new ThreadPoolExecutor(
            16, 64, 60L, TimeUnit.SECONDS,
            new LinkedBlockingQueue<>(200),
            namedDaemon("audio-link-task-"),
            new ThreadPoolExecutor.CallerRunsPolicy());

    private AudioChainExecutors() {
    }

    /** 提交到媒体 IO / AGI 异步命令池 */
    public static void executeMedia(Runnable task) {
        MEDIA.execute(task);
    }

    /**
     * 提交「会占住整通电话」的阻塞 AGI 命令（如 {@code AudioSocket} 应用，要一直跑到通话结束）。
     * <p>
     * 这类任务的生命周期等于一通电话，不能进固定大小的 {@link #MEDIA} 池：
     * 32 个线程被在途通话占满后，新通话的执行任务只能排队，而建流等待只有几秒，
     * 一超时就退回"没有媒体流"，业务侧表现为收号收不到、按键全丢（静默降级）。
     * 按 JDK 25 惯用法给每个任务一条虚拟线程：阻塞 IO 时让出平台线程，不产生无界平台线程。
     *
     * @param task 阻塞任务
     */
    public static void executeMediaLong(Runnable task) {
        Thread.ofVirtual().name("audio-link-agi-", 0).start(task);
    }

    /** 提交到三方阻塞调用池 */
    public static void executeTask(Runnable task) {
        TASK.execute(task);
    }

    /**
     * 停止接收新任务并中断在途任务（容器关闭 / 测试收尾用）。
     * <p>不等待在途任务完成：链路任务均受各自的 socket / HTTP 超时约束。</p>
     */
    public static void shutdown() {
        MEDIA.shutdownNow();
        TASK.shutdownNow();
    }

    /** 生成带名字、daemon 的线程工厂；序号池内独立，便于排查时区分两个池 */
    private static ThreadFactory namedDaemon(String prefix) {
        AtomicInteger seq = new AtomicInteger();
        return runnable -> {
            Thread thread = new Thread(runnable, prefix + seq.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        };
    }
}
