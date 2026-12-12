package com.itxinfei.callcenter.aster.internal.audio;

import java.io.PipedInputStream;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Function;

public interface AsrClient extends AutoCloseable {

    /**
     * 处理音频流并返回异步结果
     *
     * @param pipedInputStream 音频输入流
     * @param dataReference    识别文本回调（打断判定句柄）。由调用方在启动识别<b>之前</b>创建并设置好回调，
     *                         避免 ASR 已产出首段语音时句柄还没挂上，导致按「未配置」处理而误判可打断；
     *                         同时不再由实现各自持有实例级字段，消除并发会话互相污染
     */
    AsrResult process(PipedInputStream pipedInputStream,
                      AtomicReference<Function<String, Boolean>> dataReference) throws InterruptedException;

    void close();

}
