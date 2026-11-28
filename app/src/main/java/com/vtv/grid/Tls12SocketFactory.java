package com.vtv.grid;

import java.io.IOException;
import java.net.InetAddress;
import java.net.Socket;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

/**
 * Android 4.1 - 4.4 (API 16-19) có hỗ trợ TLS 1.1/1.2 nhưng KHÔNG bật sẵn cho kết nối đi (client).
 * Máy chủ hiện nay thường chỉ nhận TLS 1.2 nên nếu không bật thì HttpsURLConnection báo lỗi bắt tay (handshake).
 * Lớp này bọc SSLSocketFactory mặc định và bật các giao thức TLS cho từng socket.
 */
final class Tls12SocketFactory extends SSLSocketFactory {

    private final SSLSocketFactory base;

    Tls12SocketFactory() throws Exception {
        SSLContext ctx = SSLContext.getInstance("TLS");
        ctx.init(null, null, null);
        base = ctx.getSocketFactory();
    }

    private static Socket fix(Socket s) {
        if (s instanceof SSLSocket) {
            try {
                ((SSLSocket) s).setEnabledProtocols(new String[]{"TLSv1", "TLSv1.1", "TLSv1.2"});
            } catch (Throwable ignored) {
                // máy không hỗ trợ: giữ cấu hình mặc định
            }
        }
        return s;
    }

    @Override
    public String[] getDefaultCipherSuites() {
        return base.getDefaultCipherSuites();
    }

    @Override
    public String[] getSupportedCipherSuites() {
        return base.getSupportedCipherSuites();
    }

    @Override
    public Socket createSocket(Socket s, String host, int port, boolean autoClose) throws IOException {
        return fix(base.createSocket(s, host, port, autoClose));
    }

    @Override
    public Socket createSocket(String host, int port) throws IOException {
        return fix(base.createSocket(host, port));
    }

    @Override
    public Socket createSocket(String host, int port, InetAddress localHost, int localPort) throws IOException {
        return fix(base.createSocket(host, port, localHost, localPort));
    }

    @Override
    public Socket createSocket(InetAddress host, int port) throws IOException {
        return fix(base.createSocket(host, port));
    }

    @Override
    public Socket createSocket(InetAddress address, int port, InetAddress localAddress, int localPort) throws IOException {
        return fix(base.createSocket(address, port, localAddress, localPort));
    }
}
