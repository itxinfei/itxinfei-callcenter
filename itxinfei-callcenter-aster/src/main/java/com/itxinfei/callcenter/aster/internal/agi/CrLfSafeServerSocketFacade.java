package com.itxinfei.callcenter.aster.internal.agi;

import org.asteriskjava.util.ServerSocketFacade;
import org.asteriskjava.util.SocketConnectionFacade;

import java.io.IOException;
import java.net.InetAddress;

/**
 * AGI 服务端套接字包装：修正 asterisk-java 3.42.2 的行分隔缺陷。
 * <p>
 * asterisk-java 的 {@code SocketConnectionFacadeImpl(Socket, int)} 硬编码使用
 * {@code NL_PATTERN}（只按 {@code \n} 切行），而 Asterisk 的 FastAGI 请求头是 CRLF：
 * 行尾残留 {@code \r}，空行被读成 {@code "\r"}（长度为 1），导致
 * {@code FastAgiReader.readRequest()} 的结束条件 {@code length() == 0} 永不满足，
 * 请求线程一直阻塞，Asterisk 在 MAX_AGI_CONNECT(2000ms) 后判定 FastAGI 失败并挂断，
 * 表现为呼入 603 Decline、应用侧无任何 AGI 日志。
 * <p>
 * 这里把 accept 出来的连接包一层，{@code readLine()} 去掉行尾多余的 {@code \r}；
 * 对只发 LF 的客户端同样安全（无 {@code \r} 时原样返回）。
 *
 * @author itxinfei（心飞为你飞）
 */
final class CrLfSafeServerSocketFacade implements ServerSocketFacade {

    private final ServerSocketFacade delegate;

    CrLfSafeServerSocketFacade(ServerSocketFacade delegate) {
        this.delegate = delegate;
    }

    @Override
    public SocketConnectionFacade accept() throws IOException {
        return new CrLfSafeSocketConnectionFacade(delegate.accept());
    }

    @Override
    public void close() throws IOException {
        delegate.close();
    }

    @Override
    public void setSocketReadTimeout(int timeout) {
        delegate.setSocketReadTimeout(timeout);
    }

    private static final class CrLfSafeSocketConnectionFacade implements SocketConnectionFacade {

        private final SocketConnectionFacade delegate;

        private CrLfSafeSocketConnectionFacade(SocketConnectionFacade delegate) {
            this.delegate = delegate;
        }

        @Override
        public String readLine() throws IOException {
            String line = delegate.readLine();
            if (line != null && line.endsWith("\r")) {
                return line.substring(0, line.length() - 1);
            }
            return line;
        }

        @Override
        public void write(String line) throws IOException {
            delegate.write(line);
        }

        @Override
        public void flush() throws IOException {
            delegate.flush();
        }

        @Override
        public void close() throws IOException {
            delegate.close();
        }

        @Override
        public boolean isConnected() {
            return delegate.isConnected();
        }

        @Override
        public InetAddress getLocalAddress() {
            return delegate.getLocalAddress();
        }

        @Override
        public int getLocalPort() {
            return delegate.getLocalPort();
        }

        @Override
        public InetAddress getRemoteAddress() {
            return delegate.getRemoteAddress();
        }

        @Override
        public int getRemotePort() {
            return delegate.getRemotePort();
        }
    }
}
