package com.itxinfei.callcenter.aster.internal.agi.fastagi.support;

import cn.hutool.core.date.DateUtil;
import cn.hutool.core.exceptions.ExceptionUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.io.IoUtil;
import cn.hutool.core.thread.ThreadUtil;
import cn.hutool.core.util.CharUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.extra.spring.SpringUtil;
import lombok.Getter;
import lombok.SneakyThrows;
import lombok.experimental.Accessors;
import lombok.extern.slf4j.Slf4j;
import org.asteriskjava.fastagi.AgiChannel;
import org.asteriskjava.fastagi.AgiRequest;
import com.itxinfei.callcenter.aster.constants.AsrAudioConstants;
import com.itxinfei.callcenter.aster.internal.audio.*;
import com.itxinfei.callcenter.aster.internal.dto.AsrIdle;
import com.itxinfei.callcenter.aster.internal.dto.AsrNoInterrupt;
import com.itxinfei.callcenter.aster.internal.media.AudioSocketConnection;
import com.itxinfei.callcenter.aster.internal.media.AudioSocketProtocol;
import com.itxinfei.callcenter.aster.internal.media.AudioSocketSessionManager;
import com.itxinfei.callcenter.aster.internal.executor.AudioChainExecutors;
import com.itxinfei.callcenter.aster.internal.media.MediaStreamSession;
import com.itxinfei.callcenter.aster.internal.properties.AsteriskMediaProperties;
import com.itxinfei.callcenter.aster.internal.properties.AsteriskProperties;
import com.itxinfei.callcenter.platform.constants.StringPool;
import com.itxinfei.callcenter.platform.util.Fc;

import java.io.*;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * AGI 业务支撑基类
 * <br />
 * 所有音频交互均通过 AudioSocket 实时媒体流完成，全双工传输：
 * <ul>
 *   <li>播放：{@link #playback} 由 TTS 实时合成 PCM 推送到 Asterisk</li>
 *   <li>识别：{@link #radio} 将用户语音实时送入 ASR，支持说话打断播报</li>
 *   <li>收号：{@link #received} 通过媒体流中的 DTMF 帧接收用户按键</li>
 *   <li>裸流：{@link #streamSession} 提供原始音频读写，用于自定义录音、转存、对接第三方实时语音模型等</li>
 * </ul>
 * <br />
 * <b>通道命令副作用：</b>{@link #exec} / {@link #setVariable} / {@link #getVariable} / {@link #hangup}
 * 均需独占 AGI 命令通道，执行前会先行关闭实时媒体流会话（向 Asterisk 发送终止帧使 AudioSocket 应用退出）；
 * 之后如需继续使用媒体流，调用 {@link #streamSession()} 会按新 UUID 自动重建
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Accessors(fluent = true)
public abstract class AgiSupport {

    @Getter
    private final AgiChannel channel;
    @Getter
    private final AgiRequest request;
    @Getter
    private final Thread thread;
    @Getter
    private final AsrClient asrClient;
    @Getter
    private final TtsClient ttsClient;

    /**
     * 是否机器人主动挂断
     * 没有挂断值是null
     */
    @Getter
    private Boolean botHangupInitiated;

    private final AgiHangupEventManager agiHangupEventManager = SpringUtil.getBean(AgiHangupEventManager.class);
    private final AsteriskMediaProperties mediaProperties = SpringUtil.getBean(AsteriskMediaProperties.class);
    private final AsteriskProperties asteriskProperties = SpringUtil.getBean(AsteriskProperties.class);
    private final AudioSocketSessionManager streamSessionManager = SpringUtil.getBean(AudioSocketSessionManager.class);

    /**
     * 实时媒体流会话（懒初始化，同一通话内复用）
     */
    private volatile MediaStreamSession streamSession;

    /**
     * 当前 ASR 识别的音频写入端（向 ASR 管道发送 EOF 即结束投喂）
     */
    private volatile WavStreamWriter asrSink;

    /**
     * 当前 ASR 识别的通道音频投喂监听器
     */
    private volatile Consumer<byte[]> asrFeedListener;

    /**
     * MixMonitor 录音ID通道变量名前缀：i() 回填 Asterisk 分配的录音ID，供 stopMixMonitor 精确停止本次录音
     */
    private static final String MONITOR_ID_VAR_PREFIX = "monitorId";

    /**
     * 单通累积 PCM 上限：16k/16bit 单声道约 32KB/s，8MB 约 4 分钟；超出后丢弃后续数据并告警，避免异常长通话撑爆内存
     */
    private static final int MAX_PCM_BUFFER_BYTES = 8 * 1024 * 1024;

    /**
     * 收号节点单次等待按键的默认时长（毫秒）。收号不能无上限等待：
     * 客户不按键也不挂机时，无超时会一直占着线路（只能等 RTP 超时上限兜底），流程永远走不到下一节点。
     */
    public static final long RECEIVED_DEFAULT_TIMEOUT = 5000L;

    /**
     * 录音文件名形态：字母开头，只含字母数字、下划线、短横线、斜杠（如 queue-busy、ivr/1）。
     * 命中就按 Asterisk sounds 目录里的本地录音播放，不走 TTS —— 没有 TTS 的环境靠这条路放音。
     */
    private static final Pattern SOUND_FILE_PATTERN = Pattern.compile("^[A-Za-z][A-Za-z0-9_\\-/]{0,199}$");

    public AgiSupport(AgiChannel channel, AgiRequest request, Thread thread) {
        this.channel = channel;
        this.request = request;
        this.thread = thread;

        // 补全Bean
        this.asrClient = initAsr();
        this.ttsClient = initTts();

        // 添加监听
        agiHangupEventManager.addAgi(channel.getUniqueId());
    }

    /**
     * 实时数据
     *
     * @param isBot   是否是机器人话语
     * @param pcm     说话内容语音（8kHz 16位线性 PCM），机器人话语为 TTS 合成音频，用户话语为通道采集音频，无语音场景为 null
     * @param content 说话内容
     */
    public abstract void realtimeData(Boolean isBot, byte[] pcm, String content);

    /**
     * 初始化asr
     *
     * @return asrClient
     */
    protected abstract AsrClient initAsr();

    /**
     * 初始化tts
     *
     * @return ttsClient
     */
    protected abstract TtsClient initTts();

    /**
     * 1=呼入 2=呼出
     */
    public String getCallType() {
        return request.getParameter("type");
    }

    public String getPhone() {
        return Fc.toStr(request.getDnid(), request.getCallerIdNumber());
    }

    public String getUniqueId() {
        return channel.getUniqueId();
    }

    public String getName() {
        return channel.getName();
    }

    /**
     * 开始双向录音
     *
     * @param url  上传成功后回调的 URL
     * @return 录音ID
     */
    public String mixMonitor(String url) {
        // 录音ID由 Java 侧生成并作为字面值注入上传命令，不依赖 MixMonitor i() 变量在命令执行时的替换：
        // 通道异常拆除（如 AGI 非零退出）时 ${i变量} 会被解析为空，导致回传 recordId 缺失、上传接口校验失败
        String recordId = IdUtil.objectId();
        // Asterisk 是 Linux 侧，路径分隔符必须固定为 '/'：本服务可能跑在 Windows（File.separator='\\'），
        // 用平台分隔符会拼出 /data/\file\xx.wav 这类非法路径，mkdir/MixMonitor 落到畸形目录、录音丢失
        String file = asteriskProperties.getVoiceRootDir() + "file/" + recordId + ".wav";

        // 直接用 '/' 截取父目录：FileUtil.getParent 走 java.io.File 语义，在 Windows 上会把
        // /data/file 规范化成 D:\data\file（补盘符 + 反斜杠），mkdir 就落到畸形目录名上了
        int lastSlash = file.lastIndexOf('/');
        String dir = lastSlash > 0 ? file.substring(0, lastSlash) : "";
        if (StrUtil.isNotBlank(dir)) {
            exec("System", StrUtil.format("mkdir -p '{}'", dir));
        }

        // i() 仅用于回填 Asterisk 分配的录音ID，供 stopMixMonitor 精确停止本次录音（避免误停同通道的其他录音）
        String command = StrUtil.format("curl -sf -m 120 -F recordId={} -F file=@{} {} && rm -f {}",
                recordId, file, url, file);
        exec("MixMonitor", file, "i(" + MONITOR_ID_VAR_PREFIX + recordId + ")", command);

        return recordId;
    }

    /**
     * 停止录音
     *
     * @param recordId {@link #mixMonitor} 返回的录音ID
     */
    public void stopMixMonitor(String recordId) {
        // 由 recordId 还原 i() 变量名，取回 Asterisk 分配的录音ID后再精确停止对应录音
        String monitorId = getVariable(MONITOR_ID_VAR_PREFIX + recordId);
        if (StrUtil.isBlank(monitorId)) {
            log.warn("停止录音跳过：未取到 Asterisk 录音ID[recordId={}]", recordId);
            return;
        }
        exec("StopMixMonitor", monitorId);
    }

    @SneakyThrows
    public void answer() {
        channel.answer();
    }

    @SneakyThrows
    public void hangup() {
        if (streamSession != null && !streamSession.isClosed()) {
            log.info("先行释放实时流会话[通道={}]", getUniqueId());
            streamSession.close();
        }
        botHangupInitiated = Boolean.TRUE;
        channel.hangup();
    }

    public boolean isHangup() {
        return agiHangupEventManager.isAgiHangup(getUniqueId());
    }

    /**
     * 注册挂机回调：AMI 挂机事件到达即异步触发，取代轮询延迟
     * <br />
     * 若注册时通道已挂断（挂机事件先于注册到达），回调会立即补触发一次
     *
     * @param callback 挂机时执行的动作（内部保证至多触发一次）
     */
    public void registerHangupCallback(Runnable callback) {
        agiHangupEventManager.registerHangupCallback(getUniqueId(), callback);
    }

    @SneakyThrows
    public int exec(String application) {
        if (streamSession != null && !streamSession.isClosed()) {
            log.info("先行释放实时流会话[通道={}]", getUniqueId());
            streamSession.close();
        }
        return channel.exec(application);
    }

    @SneakyThrows
    public int exec(String application, String... options) {
        if (streamSession != null && !streamSession.isClosed()) {
            log.info("先行释放实时流会话[通道={}]", getUniqueId());
            streamSession.close();
        }

        return channel.exec(application, options);
    }

    @SneakyThrows
    public void setVariable(String name, String value) {
        if (streamSession != null && !streamSession.isClosed()) {
            log.info("先行释放实时流会话[通道={}]", getUniqueId());
            streamSession.close();
        }
        channel.setVariable(name, value);
    }

    @SneakyThrows
    public String getVariable(String name) {
        if (streamSession != null && !streamSession.isClosed()) {
            log.info("先行释放实时流会话[通道={}]", getUniqueId());
            streamSession.close();
        }
        return channel.getVariable(name);
    }

    /**
     * 播放语音
     * <br />
     * 可以通过 {@link #stopPlay()} 进行停止
     * <br />
     * 配置值是录音文件名（如 {@code queue-busy}）时直接播 Asterisk 本地录音，不走 TTS；
     * 否则按文本走 TTS 合成，TTS 不可用时明确告警并跳过（客户听不到，但不会卡住流程）。
     *
     * @param say 播放内容，或 Asterisk sounds 目录下的录音文件名
     */
    public void playback(String say) {
        if (isSoundFile(say) && playbackLocalFile(say)) {
            log.info("播放本地录音[通道={}]=={}", getUniqueId(), say);
            return;
        }
        MediaStreamSession session = ensureStreamSession();
        if (session == null) {
            log.error("播放失败，媒体流会话不可用[通道={}]=={}", getUniqueId(), say);
            return;
        }
        log.info("播放内容=={}", say);
        byte[] pcm = playVoice(session, say, true);
        if (pcm == null || pcm.length == 0) {
            log.warn("TTS 没有产出音频[通道={}]：{}。没有 TTS 时请把提示音改成录音文件名（Asterisk sounds 目录里的 wav）", getUniqueId(), say);
            return;
        }
        realtimeData(true, pcm, say);
    }

    /**
     * 配置值是否是录音文件名形态
     */
    public static boolean isSoundFile(String say) {
        return say != null && SOUND_FILE_PATTERN.matcher(say.trim()).matches();
    }

    /**
     * 用 Asterisk 的 playback 应用播 sounds 目录里的本地录音。
     * <br />
     * 注意：playback 应用会独占通道，执行前会释放实时流会话，之后需要重新取会话才能继续推流/收按键。
     *
     * @return 是否播放成功（Asterisk 返回 0）
     */
    private boolean playbackLocalFile(String say) {
        String file = say.trim();
        if (file.toLowerCase().endsWith(".wav")) {
            file = file.substring(0, file.length() - 4);
        }
        int result = exec("playback", file);
        log.info("本地录音播放完成：file={}, result={}", file, result);
        return result == 0;
    }

    /**
     * 停止当前播放
     */
    public void stopPlay() {
        MediaStreamSession session = streamSession;
        if (session != null) {
            session.stopPlay();
        }
    }

    public String received(String say, String end) {
        return received(say, end, RECEIVED_DEFAULT_TIMEOUT);
    }

    /**
     * 收号
     * <br />
     * 播放提示音后，通过媒体流中的 DTMF 帧接收用户按键
     *
     * @param say        播放内容
     * @param end        结束字符
     * @param timeout    超时时间
     * @return 收号内容
     */
    public String received(String say, String end, long timeout) {
        MediaStreamSession session = ensureStreamSession();
        if (session == null) {
            log.error("收号失败，媒体流会话不可用[通道={}]=={}", getUniqueId(), say);
            return null;
        }
        return streamReceived(session, say, end, timeout);
    }

    /**
     * 录音
     *
     * @return 录音内容
     */
    public String radio() {
        return radio(null, null, null);
    }

    public String radio(String say) {
        return radio(say, null, null);
    }


    public String radio(String say, AsrIdle asrIdle) {
        return radio(say, asrIdle, null);
    }

    public String radio(String say, List<AsrNoInterrupt> asrNoInterrupts) {
        return radio(say, null, asrNoInterrupts);
    }

    /**
     * 边播边录音，一旦有录音立马进行打断
     * <br />
     * 锁机制，一个通话只能同时一条,确保线程安全
     * <br />
     * 用户语音经媒体流实时送入 ASR，说话即打断播报，全程全双工传输
     *
     * @param say             播报内容,为空代表不播放
     * @param asrIdle         长时间无ASR
     * @param asrNoInterrupts 识别不打断的内容
     * @return 录音内容
     */
    public synchronized String radio(String say, AsrIdle asrIdle, List<AsrNoInterrupt> asrNoInterrupts) {
        MediaStreamSession session = ensureStreamSession();
        if (session == null) {
            log.error("录音识别失败，媒体流会话不可用[通道={}]", getUniqueId());
            return "";
        }
        return streamRadio(session, say, asrIdle, asrNoInterrupts);
    }

    /**
     * 获取实时媒体流会话（懒建立，同一通话内复用）
     * <br />
     * TTS 播放与 ASR 识别已由本类的 {@link #playback} / {@link #received} / {@link #radio}
     * 统一封装，业务方拿到会话后用于裸音频流操作：
     * <ul>
     *   <li>获取通道音频：{@link MediaStreamSession#addRawAudioListener} / {@link MediaStreamSession#capture}</li>
     *   <li>推送外部音频：{@link MediaStreamSession#createPlayer} / {@link MediaStreamSession#pump}</li>
     * </ul>
     * 典型场景：对接端到端实时语音大模型、自定义录音转存等。
     *
     * @return 会话，建立失败返回 null
     */
    public MediaStreamSession streamSession() {
        return ensureStreamSession();
    }

    /**
     * 懒建立实时媒体流会话（同一通话内复用）
     * <br />
     * 流程：注册 UUID → 异步执行 AudioSocket 应用（占用 AGI 通道直至连接结束）→
     * Asterisk 反向连接本服务 → 按 UUID 精确匹配建立双向音频流。
     * <br />
     * 电话挂断时 Asterisk 会自动关闭 AudioSocket 连接，会话随之失效。
     *
     * @return 会话，建立失败返回 null
     */
    private MediaStreamSession ensureStreamSession() {
        MediaStreamSession session = streamSession;
        if (session != null && !session.isClosed()) {
            return session;
        }
        synchronized (this) {
            session = streamSession;
            if (session != null && !session.isClosed()) {
                return session;
            }
            String uuid = streamSessionManager.register();
            // AudioSocket 应用会阻塞直至连接结束（占住整通电话），必须异步执行；
            // 但不能进有界媒体池：池满时新通话建流会排队超时，收号随即静默收不到按键
            AudioChainExecutors.executeMediaLong(() -> {
                try {
                    exec("AudioSocket", uuid, mediaProperties.getStreamAddress());
                } catch (Throwable e) {
                    log.error("执行 AudioSocket 应用失败[通道={}]==>>{}", getUniqueId(), e.getMessage());
                    streamSessionManager.fail(uuid, e);
                }
            });
            try {
                AudioSocketConnection connection = streamSessionManager.await(uuid, mediaProperties.getStream().getConnectTimeout());
                streamSession = new MediaStreamSession(connection, getUniqueId());
                log.info("实时媒体流已建立[通道={}]", getUniqueId());
                return streamSession;
            } catch (Exception e) {
                streamSessionManager.unregister(uuid);
                log.error("实时媒体流建立失败[通道={}]==>>{}", getUniqueId(), ExceptionUtil.stacktraceToString(e));
                return null;
            }
        }
    }

    /**
     * 通过会话播放 TTS 语音（阻塞方法，直到播放完成或被打断）
     * <br />
     * TTS 在后台线程合成 PCM 写入缓冲，播放线程同步将缓冲推送到通道，
     * 合成完成后即可拿到完整语音数据用于实时反馈。
     *
     * @param session       实时媒体流会话
     * @param say           播放内容
     * @param interruptible 是否允许外部打断
     * @return 合成的语音 PCM（8kHz 16位线性），合成失败返回 null
     */
    private byte[] playVoice(MediaStreamSession session, String say, boolean interruptible) {
        if (ttsClient == null) {
            log.error("TTS 合成失败，TTS 客户端为空不可用[播放内容={}]，请检查TTS初始化程序", say);
            return null;
        }

        // 缓冲不随流关闭而失效，保证合成结果可完整回传
        ByteArrayOutputStream pcmBuffer = new ByteArrayOutputStream();
        PipedInputStream pipeIn = null;
        try {
            PipedOutputStream pipeOut = new PipedOutputStream();
            // 先连接管道再启动合成，避免同步写入的实现撑满默认管道而阻塞
            pipeIn = new PipedInputStream(pipeOut, 1024 * 1024);
            // 合成线程同时写入播放管道与 PCM 缓冲：管道供实时推送（背压控制），缓冲供实时反馈
            // DEC-11：TTS 合成长阻塞，走三方任务池而非 Hutool 无界缓存池
            AudioChainExecutors.executeTask(() -> {
                try {
                    TtsResult result = ttsClient.process(say, new TeeOutputStream(pipeOut, pcmBuffer));
                    if (result != null && result.future() != null) {
                        result.future().join();
                    }
                } catch (Exception e) {
                    log.error("TTS 合成异常[播放内容={}]==>>{}", say, e.getMessage());
                } finally {
                    IoUtil.close(pipeOut);
                }
            });
            session.pump(pipeIn, ttsClient.getSampleRate(), interruptible);
        } catch (IOException e) {
            log.error("播放语音失败[播放内容={}]==>>{}", say, e.getMessage());
            return null;
        } finally {
            IoUtil.close(pipeIn);
        }
        return pcmBuffer.toByteArray();
    }

    /**
     * 通过会话开始 ASR 识别
     * <br />
     * 通道音频经监听器投喂到 WAV 写入端，封装后通过管道送入 ASR 引擎，
     * 数据格式与 WAV 文件一致，AsrClient 实现无需感知音频来源。
     *
     * @param session        实时媒体流会话
     * @param dataReference  打断判定回调句柄，由调用方提前创建并设好回调后传入
     * @return ASR 异步结果句柄
     */
    private AsrResult startRecognize(MediaStreamSession session,
                                     AtomicReference<Function<String, Boolean>> dataReference) throws InterruptedException {
        if (asrClient == null) {
            log.error("ASR 识别失败，ASR 客户端为空不可用，请检查ASR初始化程序");
            return null;
        }
        stopAsr(session);
        PipedOutputStream pipeOut = new PipedOutputStream();
        PipedInputStream pipeIn;
        try {
            pipeIn = new PipedInputStream(pipeOut, 512 * 1024);
        } catch (IOException e) {
            throw new IllegalStateException("创建 ASR 管道失败", e);
        }
        try {
            asrSink = new WavStreamWriter(pipeOut, AudioSocketProtocol.SAMPLE_RATE, 1, 16);
        } catch (IOException e) {
            throw new IllegalStateException("写入 WAV 头失败", e);
        }
        // 通道音频实时投喂 ASR
        Consumer<byte[]> feed = pcm -> {
            WavStreamWriter writer = asrSink;
            if (writer == null) {
                return;
            }
            try {
                writer.write(pcm);
            } catch (IOException e) {
                // ASR 侧已关闭管道（识别结束），停止投喂
                stopAsr(session);
            }
        };
        asrFeedListener = feed;
        session.addRawAudioListener(feed);
        AsrResult result = asrClient.process(pipeIn, dataReference);
        // 识别完成后主动关闭写入端，让 ASR 侧收到 EOF
        result.future().whenComplete((r, t) -> stopAsr(session));
        return result;
    }

    /**
     * 停止 ASR 投喂（向 ASR 侧发送 EOF）并移除通道音频监听
     *
     * @param session 实时媒体流会话
     */
    private void stopAsr(MediaStreamSession session) {
        WavStreamWriter sink = asrSink;
        if (sink != null) {
            asrSink = null;
            IoUtil.close(sink);
        }
        Consumer<byte[]> feed = asrFeedListener;
        if (feed != null) {
            asrFeedListener = null;
            session.removeRawAudioListener(feed);
        }
    }

    /**
     * 实时流收号
     * <br />
     * 播放提示音后，通过媒体流中的 DTMF 帧接收用户按键
     *
     * @param session 实时媒体流会话
     * @param say     播放内容
     * @param end     结束字符
     * @param timeout 超时时间（毫秒），<=0 表示不超时
     * @return 收号内容，未收到返回 null
     */
    private String streamReceived(MediaStreamSession session, String say, String end, long timeout) {
        String content = null;
        try {
            if (isSoundFile(say) && playbackLocalFile(say)) {
                log.info("播放收号（本地录音）=={}", say);
                // playback 应用独占通道会让实时流会话失效，播完必须重建会话才收得到按键
                session = ensureStreamSession();
                if (session == null) {
                    log.error("收号失败：播完录音后媒体流会话不可用[通道={}]", getUniqueId());
                    return null;
                }
            } else {
                log.info("播放收号=={}", say);
                realtimeData(true, playVoice(session, say, false), say);
            }
            LinkedBlockingQueue<Character> digits = new LinkedBlockingQueue<>();
            // 按键是收号唯一的外部输入，落一条日志：出问题时要能分清"客户没按"和"按键没进到流程"
            session.setDtmfListener(digit -> {
                log.info("收到按键[通道={}, digit={}, end={}]", getUniqueId(), digit, end);
                digits.offer(digit);
            });
            try {
                long deadline = timeout > 0 ? System.currentTimeMillis() + timeout : Long.MAX_VALUE;
                StringBuilder sb = new StringBuilder();
                // 结束符为 # 时累积多位数字（对齐 getData 语义），否则首个按键即返回（对齐 getOption 语义）
                boolean accumulate = Fc.equalsValue(end, "#");
                boolean timedOut = false;
                while (!isHangup()) {
                    long remaining = deadline - System.currentTimeMillis();
                    if (remaining <= 0) {
                        timedOut = true;
                        break;
                    }
                    Character digit = digits.poll(Math.min(remaining, 1000L), TimeUnit.MILLISECONDS);
                    if (digit == null) {
                        continue;
                    }
                    if (Fc.equalsValue(end, CharUtil.toString(digit))) {
                        break;
                    }
                    sb.append(digit);
                    if (!accumulate) {
                        break;
                    }
                }
                if (isHangup()) {
                    // 客户挂断：没有结果，也没必要再重播
                    content = null;
                } else if (timedOut) {
                    // 空串专门表示"超时没等到按键"，与按了结束符（null）区分开，
                    // 上一级据此决定重播还是走下一流程（否则收号节点会一直干等到客户自己挂）
                    log.info("收号超时[通道={}]，没等到按键，end={}", getUniqueId(), end);
                    content = "";
                } else {
                    content = !sb.isEmpty() ? sb.toString() : null;
                }
            } finally {
                session.setDtmfListener(null);
            }
        } catch (InterruptedException e) {
            thread.interrupt();
            log.warn("电话挂断了...中断线程");
        }

        realtimeData(false, null, content);
        return content;
    }

    /**
     * 实时流录音识别：全双工音频流，TTS 播报与用户语音接收同时进行，
     * 用户说话立即打断播报（barge-in，纯 Java 侧控制，无需 AMI），全程无磁盘文件中转。
     *
     * @param session         实时媒体流会话
     * @param say             播报内容，为空代表不播放
     * @param asrIdle         长时间无ASR
     * @param asrNoInterrupts 识别不打断的内容
     * @return 识别内容
     */
    private String streamRadio(MediaStreamSession session, String say, AsrIdle asrIdle, List<AsrNoInterrupt> asrNoInterrupts) {
        // 累积用户语音 PCM，识别完成后随结果一并输出（与 ASR 投喂监听器并存）；设总量上限防长通话内存无界增长
        ByteArrayOutputStream pcmBuffer = new ByteArrayOutputStream();
        AtomicBoolean pcmOverflow = new AtomicBoolean(false);
        Consumer<byte[]> pcmListener = pcm -> {
            if (pcmBuffer.size() >= MAX_PCM_BUFFER_BYTES) {
                if (pcmOverflow.compareAndSet(false, true)) {
                    log.warn("用户语音PCM缓冲已达上限{}字节，后续数据丢弃", MAX_PCM_BUFFER_BYTES);
                }
                return;
            }
            pcmBuffer.write(pcm, 0, pcm.length);
        };
        session.addRawAudioListener(pcmListener);
        try {
            // 打断判定回调必须在 ASR 启动之前注入：否则首段语音会因句柄未挂上而按「未配置」处理恒置 RUN，造成误打断
            AtomicBoolean isSayInterrupt = new AtomicBoolean(true);
            AtomicReference<Function<String, Boolean>> dataReference = new AtomicReference<>(null);
            if (Fc.isNotEmpty(asrNoInterrupts)) {
                isSayInterrupt.set(false);
                dataReference.set(message -> {
                    if (Fc.isNotBlank(message)) {
                        // 去掉标点符号
                        String realTimeSay = message.replaceAll("[^\\p{L}\\p{N}]", "");

                        boolean isMatch = asrNoInterrupts.stream().anyMatch(asrNoInterrupt -> {
                            if (asrNoInterrupt.isPrecise()) {
                                return Fc.equalsValue(realTimeSay, asrNoInterrupt.say());
                            } else {
                                return realTimeSay.contains(asrNoInterrupt.say());
                            }
                        });

                        if (isMatch) {
                            // 匹配成功代表这些话不能被打断
                            return false;
                        } else {
                            // 如果都不匹配，代表需要打断
                            isSayInterrupt.set(true);
                            return true;
                        }
                    }
                    return false;
                });
            }

            // 用户语音实时送入 ASR
            AsrResult result = startRecognize(session, dataReference);
            if (result == null) {
                log.error("ASR返回结果为空，请检查ASR初始化程序");
                return StringPool.EMPTY;
            }

            // 标识是否播完了
            AtomicBoolean isVoiceEnd = new AtomicBoolean(false);
            // 记录停止播放时间
            AtomicLong voiceStopTime = new AtomicLong(0);

            if (Fc.notNull(asrIdle)) {
                result.noDataReference().set(ms -> {
                    // 已经播放完了，但是等了规定时间用户还不说话，就提示
                    if (isVoiceEnd.get() && !result.isStarted() && voiceStopTime.get() > 0 && DateUtil.spendMs(voiceStopTime.get()) > asrIdle.idleDuration().toMillis()) {
                        if (Fc.isNotBlank(asrIdle.idleSay())) {
                            realtimeData(true, playVoice(session, asrIdle.idleSay(), true), asrIdle.idleSay());
                        }
                        // 播放一次就不用重复播了
                        result.noDataReference().set(null);
                    }
                });
            }

            // 不播放内容就不需要监控
            if (Fc.isNotBlank(say)) {
                // 后台线程播放（主线程等待识别结果）；DEC-11：走有界池而非 Hutool 无界缓存池
                AudioChainExecutors.executeMedia(() -> {
                    log.info("播放内容=={}", say);
                    realtimeData(true, playVoice(session, say, true), say);
                    isVoiceEnd.set(true);
                    voiceStopTime.set(System.currentTimeMillis());
                });

                // 监控线程：识别到说话立即打断播放（全双工流天然支持，无需 AMI 干预）；DEC-11：走有界池
                AudioChainExecutors.executeMedia(() -> {
                    while (!isHangup() && !result.isDone() && session.isPlaying()) {
                        if (result.isStarted() && isSayInterrupt.get()) {
                            log.info("识别到说话了，进行停止播放==>>{}", channel.getName());
                            session.stopPlay();
                            break;
                        }
                        ThreadUtil.sleep(AsrAudioConstants.INTERRUPT_POLL_INTERVAL_MS);
                    }
                });
            } else {
                isVoiceEnd.set(true);
                voiceStopTime.set(System.currentTimeMillis());
            }

            String str = result.getResult();
            log.info("识别录音={}", str);
            realtimeData(false, pcmBuffer.toByteArray(), str);
            return Fc.notNull(str) ? str : "";
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("线程断了，可能是电话挂断了==>>{}", e.getMessage());
        } catch (ExecutionException e) {
            log.error("实时流识别异常==>>{}", ExceptionUtil.stacktraceToString(e));
        } finally {
            // 释放本次识别占用的会话资源
            stopAsr(session);
            session.removeRawAudioListener(pcmListener);
            session.stopPlay();
        }

        return "";
    }

    public void clear() {
        agiHangupEventManager.removeAgi(getUniqueId());
        agiHangupEventManager.unregisterHangupCallback(getUniqueId());

        // 关闭实时媒体流会话
        if (streamSession != null) {
            streamSession.close();
            streamSession = null;
        }

        if (ttsClient != null) {
            ttsClient.close();
        }
        if (asrClient != null) {
            asrClient.close();
        }
    }

    /**
     * 分流输出流：写入的数据同步分发到两个目标流（播放管道 + PCM 缓冲）
     */
    private static class TeeOutputStream extends OutputStream {

        private final OutputStream playPipe;
        private final OutputStream pcmBuffer;

        private TeeOutputStream(OutputStream playPipe, OutputStream pcmBuffer) {
            this.playPipe = playPipe;
            this.pcmBuffer = pcmBuffer;
        }

        @Override
        public void write(int b) throws IOException {
            playPipe.write(b);
            pcmBuffer.write(b);
        }

        @Override
        public void write(byte[] b, int off, int len) throws IOException {
            playPipe.write(b, off, len);
            pcmBuffer.write(b, off, len);
        }

        @Override
        public void flush() throws IOException {
            playPipe.flush();
            pcmBuffer.flush();
        }

        @Override
        public void close() throws IOException {
            // 仅关闭播放管道触发 EOF，PCM 缓冲保留完整数据供实时反馈
            playPipe.close();
        }
    }

}
