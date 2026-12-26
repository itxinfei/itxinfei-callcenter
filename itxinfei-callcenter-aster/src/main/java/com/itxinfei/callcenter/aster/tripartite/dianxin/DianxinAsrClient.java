package com.itxinfei.callcenter.aster.tripartite.dianxin;

import cn.hutool.core.bean.copier.CopyOptions;
import cn.hutool.core.date.DateUtil;
import cn.hutool.core.exceptions.ExceptionUtil;
import cn.hutool.core.thread.ThreadUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.extra.spring.SpringUtil;
import cn.hutool.json.JSONUtil;
import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.itxinfei.callcenter.aster.tripartite.ali.AliAsrClient;
import com.itxinfei.callcenter.aster.tripartite.property.DianxinAsrOption;
import com.itxinfei.callcenter.aster.tripartite.property.DianxinProperty;
import jakarta.websocket.*;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import com.itxinfei.callcenter.aster.constants.AsrAudioConstants;
import com.itxinfei.callcenter.aster.internal.audio.AsrClient;
import com.itxinfei.callcenter.aster.internal.audio.AsrResult;
import com.itxinfei.callcenter.platform.util.BeanUtil;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.platform.util.JsonUtil;
import com.itxinfei.callcenter.platform.util.StringUtil;

import java.io.IOException;
import java.io.PipedInputStream;
import java.net.URI;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * 电信ASR识别
 * <br />
 * <a href="https://www.teleai.com.cn/doc/QVY8etHoYdG4XoW4Nxvz/msHIQauqMGhdwd4iJLR1">对接文档</a>
 */
@Slf4j
public class DianxinAsrClient extends Endpoint implements AsrClient {

    /**
     * 解码器
     */
    public static class MessageDTODecoder implements Decoder.Text<MessageAsrDTO> {

        @Override
        public MessageAsrDTO decode(String text) {
            return JsonUtil.parseObject(text, MessageAsrDTO.class);
        }

        @Override
        public boolean willDecode(String text) {
            return JSONUtil.isTypeJSONObject(text);
        }
    }

    private final DianxinProperty dianxinProperty;

    private volatile Session session;
    private volatile Integer RES_STATUS = 4;
    /** 等待服务端就绪帧的总上限（毫秒），防线路异常时永久空转 */
    private static final long READY_TIMEOUT_MS = 30_000L;
    /** 等待识别结果的总上限（毫秒），超时按出错处理 */
    private static final long RESULT_TIMEOUT_MS = 60_000L;
    private final AtomicReference<Status> statusReference = new AtomicReference<>(Status.NOT_RUN);
    // 收到状态RES_STATUS=2的时间
    private volatile long RES_STATUS_2_TIME = System.currentTimeMillis();
    private final StringBuffer MESSAGE = new StringBuffer();

    AtomicReference<Function<String, Boolean>> dataReference = new AtomicReference<>(null);

    private enum Status {
        /**
         * 未运行
         */
        NOT_RUN,
        /**
         * 开始了
         */
        STARTING,
        /**
         * 运行中
         */
        RUN,
        /**
         * 报错了
         */
        ERROR
    }

    public DianxinAsrClient() {
        this(null);
    }

    @SneakyThrows
    public DianxinAsrClient(DianxinAsrOption asrOption) {
        dianxinProperty = BeanUtil.copyProperties(SpringUtil.getBean(DianxinProperty.class), DianxinProperty.class);
        if (asrOption != null) {
            dianxinProperty.setAsrOption(BeanUtil.copyProperties(SpringUtil.getBean(DianxinProperty.class).getAsrOption(), DianxinProperty.AsrOption.class));
            BeanUtil.copyProperties(asrOption, dianxinProperty, CopyOptions.create().ignoreNullValue()
                    .setPropertiesFilter((field, value) -> !(value instanceof String) || StringUtil.isNotBlank((String) value)));
            BeanUtil.copyProperties(asrOption, dianxinProperty.getAsrOption(), CopyOptions.create().ignoreNullValue()
                    .setPropertiesFilter((field, value) -> !(value instanceof String) || StringUtil.isNotBlank((String) value)));
        }

        // 连接时传入 config 和 endpoint 类
        URI uri = URI.create(dianxinProperty.getAsrUrl());

        WebSocketContainer container = ContainerProvider.getWebSocketContainer();
        // 服务端长时间不回消息时按空闲上限关闭会话，避免 connect 之后无限挂起（<=0 视为不限）
        Integer idleTimeoutSeconds = dianxinProperty.getSessionIdleTimeoutSeconds();
        if (Fc.notNull(idleTimeoutSeconds) && idleTimeoutSeconds > 0) {
            container.setDefaultMaxSessionIdleTimeout(idleTimeoutSeconds * 1000L);
        }
        ClientEndpointConfig config = ClientEndpointConfig.Builder.create()
                .configurator(new HeaderAuthConfigurator(dianxinProperty, uri))
                .decoders(Collections.singletonList(MessageDTODecoder.class))
                .build();

        //noinspection resource
        DianxinWebSocketConnector.connect(container, this, config, uri,
                dianxinProperty.getConnectTimeoutSeconds(), "ASR");
    }

    @SneakyThrows
    @Override
    public void onOpen(Session session, EndpointConfig endpointConfig) {
        // 将最大文本消息缓冲区大小设置为 1MB (单位是字节)
        session.setMaxTextMessageBufferSize(1024 * 1024);
        // 添加消息处理器
        session.addMessageHandler(new StringMessageHandler());
        this.session = session;
    }

    @Override
    public void onClose(Session session, CloseReason closeReason) {
        log.info("[dianxin-asr]连接关闭={}", JSON.toJSONString(closeReason));
        this.session = null;
        RES_STATUS = 4;
    }

    @Override
    public void onError(Session session, Throwable thr) {
        log.error("[dianxin-asr]连接报错={}", ExceptionUtil.stacktraceToString(thr));
    }

    // 自定义消息处理器
    private class StringMessageHandler implements MessageHandler.Whole<MessageAsrDTO> {
        @Override
        public void onMessage(MessageAsrDTO message) {
            if (Fc.equalsValue(message.code(), 10000)){
                RES_STATUS = message.resStatus();
                if (Fc.equalsValue(RES_STATUS, 0)){
                    statusReference.set(Status.STARTING);
                }

                // 这段代码是后续加入的新逻辑，由于目前没有电信的账号无法测试，回头找个账号测试一下效果。
                if (Fc.equalsValue(RES_STATUS, 2) || Fc.equalsValue(RES_STATUS, 3) || Fc.equalsValue(RES_STATUS, 4)) {
                    RES_STATUS_2_TIME = System.currentTimeMillis();
                    // 空结果防御：无结果帧不得裸取 get(0)，否则 IOOBE 在 WS 回调线程炸掉整个会话
                    MessageAsrDTO.Data data = message.data();
                    if (dataReference.get() != null && data != null && data.results() != null && !data.results().isEmpty()) {
                        boolean is = dataReference.get().apply(data.results().get(0).text());
                        if (is) {
                            statusReference.set(Status.RUN);
                        }
                    } else {
                        statusReference.set(Status.RUN);
                    }
                }
                if (Fc.equalsValue(RES_STATUS, 3) || Fc.equalsValue(RES_STATUS, 4)){
                    message.data().results().forEach(result -> {
                        synchronized (MESSAGE) {
                            MESSAGE.append(result.text());
                        }
                    });
                }
            } else {
                log.warn("收到电信ASR解析出错=>>{}", JsonUtil.toJson(message));
                // 标记当前这个请求出错了，取消转换
                RES_STATUS = -1;
                statusReference.set(Status.ERROR);
            }
        }
    }

    @SneakyThrows
    public void sendMessage(String message) {
        if (session != null && session.isOpen()) {
            session.getBasicRemote().sendText(message);
        } else {
            throw new IllegalStateException("WebSocket 会话未打开");
        }
    }

    @Override
    public AsrResult process(PipedInputStream pipedInput,
                              AtomicReference<Function<String, Boolean>> dataReference) throws InterruptedException {
        // 打断判定句柄由调用方在启动前注入并设好回调；回调线程读到的就是本轮的那个
        this.dataReference = dataReference;
        Thread main = Thread.currentThread();
        // 等待服务端就绪帧：正常握手已在构造函数阻塞完成，这里仅作兜底；
        // 无超时会在线路异常时永久空转并刷日志（每 100ms 一条），故加总上限与状态变化才打日志。
        long readyDeadline = System.currentTimeMillis() + READY_TIMEOUT_MS;
        int lastStatus = RES_STATUS;
        while (Fc.notEqualsValue(RES_STATUS, 4)){
            if (main.isInterrupted()){
                throw new InterruptedException();
            }
            if (System.currentTimeMillis() > readyDeadline){
                log.error("电信ASR等待就绪超时({}ms)，当前状态={}", READY_TIMEOUT_MS, RES_STATUS);
                RES_STATUS = -1;
                statusReference.set(Status.ERROR);
                break;
            }
            if (RES_STATUS != lastStatus){
                log.info("当前正在识别==={}", RES_STATUS);
                lastStatus = RES_STATUS;
            }
            ThreadUtil.safeSleep(100);
        }

        statusReference.set(Status.NOT_RUN);

        AtomicBoolean started = new AtomicBoolean(false);
        AtomicReference<Consumer<Long>> noDataReference = new AtomicReference<>(null);

        CompletableFuture<String> future = CompletableFuture.supplyAsync(() -> {
            // 发送开始识别
            synchronized (MESSAGE) {
                MESSAGE.setLength(0);
            }
            JSONObject initSend = new JSONObject();
            initSend.put("req_id", IdUtil.getSnowflakeNextIdStr());
            initSend.put("rec_status", 0);
            initSend.put("option", dianxinProperty.getAsrOption());
            sendMessage(initSend.toJSONString());

            // 发送数据
            CompletableFuture<Void> futureSend = CompletableFuture.runAsync(()->{
                try {
                    byte[] buffer = new byte[AsrAudioConstants.UPLINK_CHUNK_BYTES];
                    int len = 0;

                    while (len >= 0 && session.isOpen()) {
                        if (RES_STATUS == -1) {
                            log.error("当前这个请求出错了，取消发送");
                            break;
                        }
                        if (RES_STATUS >= 4) {
                            // 服务端已关闭会话（4=未连接/关闭）：停止读取并退出，避免空转烧 CPU 和调用线程永久挂起
                            log.info("电信ASR会话已结束，停止发送音频流");
                            break;
                        }
                        if (RES_STATUS < 4){
                            if ((len = pipedInput.read(buffer)) > 0) {
                                JSONObject audioSend = new JSONObject();
                                audioSend.put("rec_status", 1);
                                audioSend.put("audio_stream", Base64.getEncoder().encodeToString(Arrays.copyOfRange(buffer, 0, len)));
                                sendMessage(audioSend.toJSONString());
                            }
                        }
                    }
                } catch (IOException e) {
                    log.error("录音流读取异常==>>{}", e.getMessage());
                }

                log.info("读取流完成,读取线程结束==>>");
            });

            // 监控收到了用户话语
            String str = "";
            long resultDeadline = System.currentTimeMillis() + RESULT_TIMEOUT_MS;
            while (Fc.isBlank(str) && !futureSend.isDone()) {
                if (System.currentTimeMillis() > resultDeadline){
                    log.error("电信ASR等待识别结果超时({}ms)，按出错处理", RESULT_TIMEOUT_MS);
                    RES_STATUS = -1;
                    break;
                }
                if (!started.get()) {
                    if (statusReference.get() == Status.RUN){
                        started.set(true);
                        RES_STATUS_2_TIME = System.currentTimeMillis();
                    }
                }

                if (!MESSAGE.isEmpty()) {

                        JSONObject endSend = new JSONObject();
                        endSend.put("rec_status", 2);
                        sendMessage(endSend.toJSONString());

                        // 停止接受数据
                        futureSend.cancel(true);

                        try {
                            pipedInput.close();
                        } catch (IOException e) {
                            log.error("录音流读取关闭异常==>>{}", ExceptionUtil.stacktraceToString(e));
                        }

                        str = MESSAGE.toString();

                        // 清空取走的内容
                        synchronized (MESSAGE) {
                            MESSAGE.setLength(0);
                        }
//                    }
                } else {
                    if (Fc.notNull(noDataReference.get())) {
                        noDataReference.get().accept(DateUtil.spendMs(RES_STATUS_2_TIME));
                    }
                }
            }

            // 录音流发送完了，但是没有识别出结果，需要手动关闭当前请求
            if (Fc.isBlank(str) && futureSend.isDone()){
                if (RES_STATUS == -1){
                    throw new RuntimeException("电信ASR识别出错了....");
                }
                JSONObject endSend = new JSONObject();
                endSend.put("rec_status", 2);
                sendMessage(endSend.toJSONString());

                synchronized (MESSAGE) {
                    MESSAGE.setLength(0);
                }

                try {
                    pipedInput.close();
                } catch (IOException e) {
                    log.error("录音流读取关闭异常==>>{}", ExceptionUtil.stacktraceToString(e));
                }
            }
            return str;
        });

        return new AsrResult(future, started, dataReference, noDataReference);
    }

    @SneakyThrows
    @Override
    public void close() {
        if (session != null && session.isOpen()) {
            session.close();
        }
    }
}
