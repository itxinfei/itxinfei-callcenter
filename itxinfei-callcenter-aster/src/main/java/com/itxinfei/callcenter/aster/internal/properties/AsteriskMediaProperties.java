package com.itxinfei.callcenter.aster.internal.properties;

import cn.hutool.core.net.NetUtil;
import cn.hutool.core.text.StrPool;
import cn.hutool.core.util.StrUtil;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Asterisk 媒体配置
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@ConfigurationProperties(prefix = "asterisk.media")
public class AsteriskMediaProperties {

    /**
     * 实时媒体流配置
     */
    private Stream stream = new Stream();

    @Data
    public static class Stream {
        /**
         * 向 Asterisk 声明的 AudioSocket 服务地址（Asterisk 服务器必须能访问到该地址），
         * 为空时自动获取本机IP；Asterisk 与应用不在同一台机器时必须显式配置
         */
        private String host;
        /**
         * AudioSocket 服务监听地址
         */
        private String bindAddress = "0.0.0.0";
        /**
         * AudioSocket 服务监听端口（实例 0 的基端口）
         */
        private int port = 8091;
        /**
         * 监听端口偏移量：同机多实例部署时按实例序号错开（实例 N 用 port + N*portOffset）。
         * <p>默认 0 = 单实例；Asterisk 侧 AudioSocket 地址也要同步改成对应的 host:listenPort，否则媒体流连不进来。</p>
         */
        private int portOffset = 0;

        /**
         * 实际监听端口 = {@code port + portOffset}；Asterisk 侧 AudioSocket 地址必须与此一致。
         */
        public int getListenPort() {
            return port + portOffset;
        }

        /**
         * 执行 AudioSocket 应用后，等待 Asterisk 反向连接建立会话的超时时间（毫秒）
         */
        private long connectTimeout = 5000;

        /**
         * 回声消除开关：对消“本机下行播放被话机回采”的回声。
         * 默认关闭——软件 AEC 需真机试音后再开，避免未标定链路下影响通话
         */
        private boolean aecEnabled = false;
        /** AEC 基准回波时延（ms），运行期单讲时会自动校准 */
        private int aecDelayMs = 40;
        /** AEC 自适应滤波器抽头数（8kHz 下 256 = 32ms 时域窗） */
        private int aecTaps = 256;
        /** AEC 归一化步长，越小越稳、收敛越慢 */
        private float aecStep = 0.05f;
    }

    /**
     * 获取向 Asterisk 声明的服务地址（host:port）
     */
    public String getStreamAddress() {
        String host = StrUtil.isBlank(stream.getHost()) ? NetUtil.getLocalhostStr() : stream.getHost();
        return host + StrPool.COLON + stream.getListenPort();
    }

}
