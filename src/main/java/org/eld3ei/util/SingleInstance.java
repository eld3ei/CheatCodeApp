package org.eld3ei.util;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * 单实例控制：第二次双击启动时不会重复注册全局钩子，
 * 而是通知已运行的实例把主窗口显示出来。
 */
public final class SingleInstance {

    private static final Logger LOG = Logger.getLogger(SingleInstance.class.getName());
    private static final int PORT = 47653;
    private static final String PING = "PING";
    private static final String PONG = "PONG";
    private static final String SHOW = "SHOW";

    private static ServerSocket server;

    private SingleInstance() {
    }

    /**
     * 尝试成为主实例。
     *
     * @param onShowRequest 收到“显示窗口”请求时的回调（在监听线程执行）
     * @return true 表示当前进程是唯一实例
     */
    public static boolean tryBecomePrimary(Consumer<String> onShowRequest) {
        try {
            ServerSocket socket = new ServerSocket();
            socket.setReuseAddress(false);
            socket.bind(new InetSocketAddress(InetAddress.getLoopbackAddress(), PORT));
            server = socket;
        } catch (IOException e) {
            return false;
        }

        Thread listener = new Thread(() -> serve(onShowRequest), "single-instance");
        listener.setDaemon(true);
        listener.start();
        return true;
    }

    private static void serve(Consumer<String> onShowRequest) {
        ServerSocket current = server;
        while (current != null && !current.isClosed()) {
            try (Socket socket = current.accept()) {
                socket.setSoTimeout(1000);
                BufferedReader reader = new BufferedReader(
                        new InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII));
                String line = reader.readLine();
                if (line == null) {
                    continue;
                }
                OutputStream out = socket.getOutputStream();
                out.write((PONG + "\n").getBytes(StandardCharsets.US_ASCII));
                out.flush();
                if (SHOW.equals(line)) {
                    onShowRequest.accept(line);
                }
            } catch (IOException e) {
                if (current.isClosed()) {
                    return;
                }
                LOG.log(Level.FINE, "单实例通信异常", e);
            }
        }
    }

    /**
     * 关闭单实例监听端口。
     * 退出时必须调用，否则进程若因清理步骤卡住没结束，后端口的监听线程会继续应答，
     * 让之后启动的实例误以为已有程序在运行。
     */
    public static void close() {
        ServerSocket current = server;
        server = null;
        if (current != null) {
            try {
                current.close();
            } catch (IOException e) {
                LOG.log(Level.FINE, "关闭单实例端口失败", e);
            }
        }
    }

    /**
     * 通知已在运行的实例显示窗口。
     *
     * @return true 表示确实存在已运行的实例
     */
    public static boolean notifyExisting() {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(InetAddress.getLoopbackAddress(), PORT), 800);
            socket.setSoTimeout(800);
            OutputStream out = socket.getOutputStream();
            out.write((SHOW + "\n").getBytes(StandardCharsets.US_ASCII));
            out.flush();
            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII));
            return PONG.equals(reader.readLine());
        } catch (IOException e) {
            LOG.log(Level.FINE, "无法连接已运行的实例", e);
            return false;
        }
    }
}