package com.itxinfei.callcenter.aster.internal.media;

import cn.hutool.core.io.IoUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.SmartLifecycle;
import com.itxinfei.callcenter.aster.internal.properties.AsteriskMediaProperties;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * AudioSocket 服务端
 * <br />
 * 监听 TCP 端口，接收 Asterisk 执行 {@code AudioSocket(uuid, host:port)} 应用后的反向连接：
 * <ol>
 *   <li>读取握手消息（0x01 + UUID）</li>
 *   <li>按 UUID 匹配到等待中的 AGI 通话</li>
 *   <li>移交给 {@link MediaStreamSession} 进行双向音频流处理</li>
 * </ol>
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@RequiredArgsConstructor
public class AudioSocketServer implements SmartLifecycle {

    private final AsteriskMediaProperties properties;
    private final AudioSocketSessionManager sessionManager;

    private volatile ServerSocket serverSocket;
    private volatile boolean running = false;

    /**
     * accept 循环线程：常驻单线程，只负责收连接，不做握手与音频读写。
     */
    private final ExecutorService acceptor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "audio-socket-acceptor");
        t.setDaemon(true);
        return t;
    });

    /**
     * 每连接握手/读写的 worker 池：有界（core 8 / max 32 / queue 64），队列满时由 accept 线程自己执行（CallerRunsPolicy）形成背压，
     * 不再使用 Hutool ThreadUtil 的无界缓存线程池——呼入风暴下无界池会持续建线程直至 OOM。
     */
    private final ThreadPoolExecutor workers = new ThreadPoolExecutor(
            8, 32, 60L, TimeUnit.SECONDS,
            new LinkedBlockingQueue<>(64),
            r -> {
                Thread t = new Thread(r, "audio-socket-worker");
                t.setDaemon(true);
                return t;
            },
            new ThreadPoolExecutor.CallerRunsPolicy());

    @Override
    public void start() {
        AsteriskMediaProperties.Stream stream = properties.getStream();
        try {
            serverSocket = new ServerSocket(stream.getListenPort(), 128, InetAddress.getByName(stream.getBindAddress()));
        } catch (IOException e) {
            log.error("AudioSocket 实时媒体流服务启动失败，端口[{}]被占用或地址无效==>>{}", stream.getListenPort(), e.getMessage());
            return;
        }
        running = true;
        acceptor.execute(this::acceptLoop);
        log.info("AudioSocket 实时媒体流服务已启动，监听[{}:{}]，向 Asterisk 声明地址[{}]",
                stream.getBindAddress(), stream.getListenPort(), properties.getStreamAddress());
    }

    private void acceptLoop() {
        while (running) {
            try {
                Socket socket = serverSocket.accept();
                workers.execute(() -> handle(socket));
            } catch (IOException e) {
                if (running) {
                    log.error("AudioSocket 接受连接异常==>>{}", e.getMessage());
                }
            }
        }
    }

    private void handle(Socket socket) {
        String uuid = null;
        try {
            // 低延迟关键：禁用 Nagle 算法，避免小音频帧被攒包
            socket.setTcpNoDelay(true);
            DataInputStream in = new DataInputStream(new BufferedInputStream(socket.getInputStream()));

            // 第一条消息必须是握手消息（0x01 + UUID）
            int kind = in.read();
            if (kind != AudioSocketProtocol.KIND_UUID) {
                log.warn("AudioSocket 首包不是握手消息[kind={}]，关闭连接", kind);
                return;
            }
            int len = in.readUnsignedShort();
            byte[] payload = new byte[len];
            in.readFully(payload);
            uuid = AudioSocketProtocol.parseUuid(payload);

            AudioSocketConnection connection = new AudioSocketConnection(socket, uuid, in);
            if (sessionManager.accept(uuid, connection)) {
                connection.startReader();
            } else {
                connection.close();
            }
        } catch (IOException e) {
            log.warn("AudioSocket 握手失败[uuid={}]==>>{}", uuid, e.getMessage());
            IoUtil.close(socket);
        }
    }

    @Override
    public void stop() {
        running = false;
        IoUtil.close(serverSocket);
        // 先停 accept，再中断在跑的 worker（readLoop 的阻塞读会被打断）
        acceptor.shutdownNow();
        workers.shutdownNow();
        log.info("AudioSocket 实时媒体流服务已停止");
    }

    @Override
    public boolean isRunning() {
        return running;
    }

}
