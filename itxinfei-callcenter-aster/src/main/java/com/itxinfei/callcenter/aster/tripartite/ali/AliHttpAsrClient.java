package com.itxinfei.callcenter.aster.tripartite.ali;

import cn.hutool.core.exceptions.ExceptionUtil;
import cn.hutool.http.HttpRequest;
import com.alibaba.fastjson.JSONPath;
import com.itxinfei.callcenter.aster.tripartite.property.AliProperty;
import lombok.extern.slf4j.Slf4j;
import com.itxinfei.callcenter.aster.internal.audio.AsrClient;
import com.itxinfei.callcenter.aster.internal.audio.AsrResult;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PipedInputStream;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Function;

@Slf4j
public class AliHttpAsrClient extends AliToken implements AsrClient {

    /**
     * ASR 识别执行器：I/O 密集（上传录音 + 等待识别），采用 JDK 21 虚拟线程「每任务一线程」，
     * 不使用公共 ForkJoinPool，避免阻塞任务占满 commonPool 影响其他并行流任务。
     */
    private static final ExecutorService ASR_EXECUTOR = Executors.newVirtualThreadPerTaskExecutor();

    /** 建连超时（毫秒） */
    private static final int CONNECT_TIMEOUT_MS = 10_000;

    /** 识别读取超时（毫秒）：长录音识别较慢，但绝不允许无限等待挂死呼叫流程线程 */
    private static final int READ_TIMEOUT_MS = 120_000;

    /** 单次识别音频上限：8k/16bit 单声道约 16KB/s，8MB 约 8 分钟；超出后停止累积并告警，防止异常长流传满内存 */
    private static final int MAX_AUDIO_BYTES = 8 * 1024 * 1024;

    protected AliHttpAsrClient(AliProperty aliProperty) {
        super(aliProperty);
    }

    @Override
    public AsrResult process(PipedInputStream pipedInput,
                              AtomicReference<Function<String, Boolean>> dataReference) {
        Thread main = Thread.currentThread();

        CompletableFuture<String> future = CompletableFuture.supplyAsync(() -> {
            String url = "https://nls-gateway-cn-shanghai.aliyuncs.com/stream/v1/asr";
            url = url + "?appkey=" + aliProperty.getAppKey();
            url = url + "&format=wav";
            url = url + "&sample_rate=8000";
//        if (downloads){
//            url = url + "&audio_address="+FILE_URL+filename;
//        }

            HttpRequest request = HttpRequest.post(url).contentType("application/octet-stream")
                    .header("X-NLS-Token", getToken())
                    .setConnectionTimeout(CONNECT_TIMEOUT_MS).setReadTimeout(READ_TIMEOUT_MS);
            // 读取流：只写入本次实际读到的字节，并设总量上限，避免全量音频无限制占用内存
            try (ByteArrayOutputStream outputStream = new ByteArrayOutputStream()){
                byte[] buffer = new byte[1024];
                int total = 0;
                int len;
                boolean overflow = false;
                while (!main.isInterrupted() && (len = pipedInput.read(buffer)) > 0) {
                    if (total + len > MAX_AUDIO_BYTES) {
                        overflow = true;
                        break;
                    }
                    outputStream.write(buffer, 0, len);
                    total += len;
                }
                if (overflow) {
                    log.warn("录音流长度超过上限{}字节，仅以前{}字节参与识别", MAX_AUDIO_BYTES, total);
                }
                outputStream.flush();

                request.body(outputStream.toByteArray());
            } catch (IOException e) {
                log.error("录音流读取异常==>>{}", ExceptionUtil.stacktraceToString(e));
            }

            String result = request.execute().body();
            log.info("识别结果={}", result);
            String str = JSONPath.read(result, "result").toString();
            if (dataReference.get() != null){
                dataReference.get().apply(str);
            }
            return str;
        }, ASR_EXECUTOR);
        return new AsrResult(future, new AtomicBoolean(false), dataReference, new AtomicReference<>(null));
    }

    @Override
    public void close() {

    }

}
