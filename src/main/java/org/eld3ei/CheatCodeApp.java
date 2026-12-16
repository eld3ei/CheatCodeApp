package org.eld3ei;

import com.github.kwhat.jnativehook.GlobalScreen;
import com.github.kwhat.jnativehook.NativeHookException;
import com.github.kwhat.jnativehook.keyboard.NativeKeyEvent;
import com.github.kwhat.jnativehook.keyboard.NativeKeyListener;
import org.eld3ei.config.CheatRule;
import org.eld3ei.config.ConfigManager;
import org.eld3ei.core.ActionExecutor;
import org.eld3ei.core.CheatEngine;
import org.eld3ei.ui.Icons;
import org.eld3ei.ui.MainFrame;
import org.eld3ei.ui.Overlay;
import org.eld3ei.ui.SettingsDialog;
import org.eld3ei.ui.TrayMenuItem;
import org.eld3ei.util.AppLog;
import org.eld3ei.util.AudioUtils;
import org.eld3ei.util.CommonUtils;
import org.eld3ei.util.KeyEventConverter;
import org.eld3ei.util.SingleInstance;
import org.eld3ei.util.SyntheticKeys;

import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPopupMenu;
import javax.swing.JWindow;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;
import java.awt.AWTException;
import java.awt.Desktop;
import java.awt.Frame;
import java.awt.Image;
import java.awt.MouseInfo;
import java.awt.Point;
import java.awt.SystemTray;
import java.awt.TrayIcon;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * CheatCodeApp 入口。
 * <p>
 * 全局监听键盘，连续按两次 ` 进入作弊模式，随后输入的字符若匹配配置中的触发码，
 * 就执行对应动作（粘贴文本 / 执行命令 / 打开文件）。
 */
public final class CheatCodeApp implements NativeKeyListener {

    private static final Logger LOG = Logger.getLogger(CheatCodeApp.class.getName());

    private static final String APP_NAME = "CheatCodeApp";
    /** 触发作弊模式的按键（`）。 */
    private static final int ACTIVATION_KEY = NativeKeyEvent.VC_BACKQUOTE;
    private static final long DOUBLE_PRESS_INTERVAL_MS = 1000L;

    private final CheatEngine engine = new CheatEngine();
    private final ConfigManager config = new ConfigManager(this::onConfigReloaded);
    private final ExecutorService actionWorker = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "cheat-action");
        thread.setDaemon(true);
        return thread;
    });

    private volatile long lastActivationPress;
    private volatile long lastCtrlPress;

    private MainFrame mainFrame;
    private SettingsDialog settingsDialog;
    private TrayIcon trayIcon;
    private JPopupMenu trayMenu;
    private JWindow trayMenuHolder;

    public static void main(String[] args) {
        new CheatCodeApp().launch();
    }

    private void launch() {
        AppLog.init();
        LOG.info("启动 " + APP_NAME + " " + version());

        boolean firstRun = config.ensureInitialized();

        if (!SingleInstance.tryBecomePrimary(message -> SwingUtilities.invokeLater(this::showMainWindow))) {
            if (SingleInstance.notifyExisting()) {
                LOG.info("检测到已在运行的实例，已请求其显示主窗口");
                return;
            }
            LOG.warning("单实例端口被占用且无法连接已有实例，继续独立启动");
        }

        Runtime.getRuntime().addShutdownHook(new Thread(this::shutdown, "shutdown-hook"));

        SwingUtilities.invokeLater(() -> {
            applyLookAndFeel();
            initUi();
            if (!installGlobalHook()) {
                return;
            }
            reloadConfig(true);
            config.startWatching();

            if (firstRun) {
                mainFrame.showWindow();
                Overlay.show("首次运行：已生成配置，按两次 ` 进入作弊模式", 3000);
            } else {
                Overlay.show(APP_NAME + " 已在后台运行，双击托盘图标打开主界面", 2600);
            }
            AudioUtils.playSound("activate.wav");
        });
    }

    private void applyLookAndFeel() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception e) {
            LOG.log(Level.FINE, "系统外观设置失败，使用默认外观", e);
        }
    }

    private void initUi() {
        mainFrame = new MainFrame(this::openSettings, () -> reloadConfig(false),
                this::openConfigFile, this::openConfigFolder);
        installTray();
    }

    private void installTray() {
        if (!SystemTray.isSupported()) {
            LOG.warning("当前系统不支持托盘，主窗口将常驻显示");
            mainFrame.showWindow();
            return;
        }
        Image image = Icons.appImage(32);

        // 不用 AWT 原生 PopupMenu：它的菜单字体不含中文字形，中文会显示成方框。
        // 改用 Swing 菜单，菜单项由 TrayMenuItem 自绘，避免系统外观为勾选列预留左侧空白。
        trayMenu = new JPopupMenu();
        trayMenu.setLightWeightPopupEnabled(false);
        trayMenu.add(createMenuItem("打开主界面", this::showMainWindow));
        trayMenu.add(createMenuItem("设置...", this::openSettings));
        trayMenu.add(createMenuItem("重新加载配置", () -> reloadConfig(false)));
        trayMenu.add(createMenuItem("打开配置文件", this::openConfigFile));
        trayMenu.add(createMenuItem("打开配置目录", this::openConfigFolder));
        trayMenu.addSeparator();
        trayMenu.add(createMenuItem("退出", this::exitApp));
        trayMenu.addPopupMenuListener(new PopupMenuListener() {
            @Override
            public void popupMenuWillBecomeVisible(PopupMenuEvent e) {
                // 无需处理
            }

            @Override
            public void popupMenuWillBecomeInvisible(PopupMenuEvent e) {
                hideTrayMenuHolder();
            }

            @Override
            public void popupMenuCanceled(PopupMenuEvent e) {
                hideTrayMenuHolder();
            }
        });

        trayIcon = new TrayIcon(image, APP_NAME);
        trayIcon.setImageAutoSize(true);
        trayIcon.addActionListener(e -> showMainWindow());
        trayIcon.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                showTrayMenuIfNeeded(e);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                showTrayMenuIfNeeded(e);
            }
        });
        try {
            SystemTray.getSystemTray().add(trayIcon);
        } catch (AWTException e) {
            LOG.log(Level.WARNING, "托盘图标添加失败", e);
            mainFrame.showWindow();
        }
    }

    private JMenuItem createMenuItem(String text, Runnable action) {
        return new TrayMenuItem(text, action);
    }

    private void showTrayMenuIfNeeded(MouseEvent event) {
        if (event.getButton() != MouseEvent.BUTTON3 && !event.isPopupTrigger()) {
            return;
        }
        Runnable show = () -> {
            if (trayMenu == null || trayMenu.isVisible()) {
                return;
            }
            if (trayMenuHolder == null) {
                trayMenuHolder = new JWindow();
                trayMenuHolder.setAlwaysOnTop(true);
            }
            Point pointer = MouseInfo.getPointerInfo() == null
                    ? new Point(0, 0)
                    : MouseInfo.getPointerInfo().getLocation();
            trayMenuHolder.setBounds(pointer.x, pointer.y, 1, 1);
            trayMenuHolder.setVisible(true);
            trayMenu.show(trayMenuHolder.getContentPane(), 1, 1);
        };
        if (SwingUtilities.isEventDispatchThread()) {
            show.run();
        } else {
            SwingUtilities.invokeLater(show);
        }
    }

    private void hideTrayMenuHolder() {
        if (trayMenuHolder != null) {
            trayMenuHolder.setVisible(false);
        }
    }

    private boolean installGlobalHook() {
        Logger nativeLogger = Logger.getLogger("com.github.kwhat.jnativehook");
        nativeLogger.setLevel(Level.OFF);
        nativeLogger.setUseParentHandlers(false);
        try {
            GlobalScreen.registerNativeHook();
            GlobalScreen.addNativeKeyListener(this);
            LOG.info("全局键盘监听已注册");
            return true;
        } catch (NativeHookException e) {
            LOG.log(Level.SEVERE, "全局键盘监听注册失败", e);
            JOptionPane.showMessageDialog(null,
                    "全局键盘监听注册失败：\n" + e.getMessage()
                            + "\n\n请确认程序未被其他实例占用，或尝试以管理员身份运行。",
                    APP_NAME, JOptionPane.ERROR_MESSAGE);
            return false;
        }
    }

    private void reloadConfig(boolean silent) {
        try {
            Map<String, CheatRule> rules = config.load();
            engine.setRules(rules.values());
            if (mainFrame != null) {
                mainFrame.setRules(rules);
            }
            LOG.info("已加载 " + rules.size() + " 条规则");
            if (!silent) {
                Overlay.show("配置已重新加载：" + rules.size() + " 条规则");
            }
        } catch (IOException | RuntimeException e) {
            LOG.log(Level.SEVERE, "读取配置失败", e);
            if (!silent) {
                Overlay.show("配置加载失败：" + e.getMessage(), 3000);
            }
        }
    }

    /**
     * 配置文件变化（设置窗口保存或用户外部编辑）后的回调。
     */
    private void onConfigReloaded(Map<String, CheatRule> rules) {
        engine.setRules(rules.values());
        SwingUtilities.invokeLater(() -> {
            if (mainFrame != null) {
                mainFrame.setRules(rules);
            }
            Overlay.show("配置已更新：" + rules.size() + " 条规则");
        });
    }

    @Override
    public void nativeKeyPressed(NativeKeyEvent event) {
        if (SyntheticKeys.isSuppressed(event)) {
            return;
        }
        long now = System.currentTimeMillis();
        int keyCode = event.getKeyCode();

        if (keyCode == ACTIVATION_KEY) {
            if (engine.isActive()) {
                return;
            }
            if (now - lastActivationPress < DOUBLE_PRESS_INTERVAL_MS) {
                lastActivationPress = 0;
                activateCheatMode();
            } else {
                lastActivationPress = now;
            }
            return;
        }
        if (!engine.isActive()) {
            return;
        }
        if (keyCode == NativeKeyEvent.VC_ESCAPE) {
            deactivateCheatMode();
            return;
        }
        if (keyCode == NativeKeyEvent.VC_CONTROL) {
            if (now - lastCtrlPress < DOUBLE_PRESS_INTERVAL_MS) {
                lastCtrlPress = 0;
                deactivateCheatMode();
            } else {
                lastCtrlPress = now;
            }
            return;
        }

        char typed = KeyEventConverter.toChar(event);
        if (typed == 0) {
            return;
        }
        CheatEngine.Match match = engine.feed(typed);
        if (match != null) {
            executeMatch(match);
        }
    }

    private void activateCheatMode() {
        engine.activate();
        lastCtrlPress = 0;
        AudioUtils.playSound("activate.wav");
        Overlay.show("作弊模式已开启（双击 Ctrl 或 Esc 退出）", 1600);
        if (mainFrame != null) {
            mainFrame.setCheatModeActive(true);
            mainFrame.appendLog("作弊模式开启");
        }
        // 删除触发用的两个 `
        actionWorker.submit(() -> {
            CommonUtils.sleep(20);
            try {
                CommonUtils.simulateBackspace(2);
            } catch (RuntimeException e) {
                LOG.log(Level.WARNING, "清理触发字符失败", e);
            }
        });
    }

    private void deactivateCheatMode() {
        if (!engine.isActive()) {
            return;
        }
        engine.deactivate();
        AudioUtils.playSound("deactivate_no_action.wav");
        Overlay.show("已退出作弊模式");
        if (mainFrame != null) {
            mainFrame.setCheatModeActive(false);
            mainFrame.appendLog("退出作弊模式");
        }
    }

    private void executeMatch(CheatEngine.Match match) {
        CheatRule rule = match.rule();
        int typedLength = match.typedLength();
        if (mainFrame != null) {
            mainFrame.appendLog("命中触发码 " + rule.code() + "（" + rule.type().label() + "）");
        }

        actionWorker.submit(() -> {
            // 等待最后一次按键真正落到目标窗口，再删掉已经输入的触发码
            CommonUtils.sleep(1);
            try {
                CommonUtils.simulateBackspace(typedLength);
            } catch (RuntimeException e) {
                LOG.log(Level.WARNING, "删除触发码失败", e);
            }
            CommonUtils.sleep(1);

            String result = ActionExecutor.execute(rule);
            LOG.info(result);
            if (mainFrame != null) {
                mainFrame.appendLog(result);
            }
            if (result.startsWith("文件不存在") || result.startsWith("执行失败")) {
                Overlay.show(result, 3000);
            } else {
                AudioUtils.playSound("deactivate_with_action.wav");
                Overlay.show("作弊码已执行（作弊模式保持开启）");
            }
        });
    }

    @Override
    public void nativeKeyReleased(NativeKeyEvent event) {
        // 无需处理
    }

    @Override
    public void nativeKeyTyped(NativeKeyEvent event) {
        // 无需处理
    }

    private void openSettings() {
        if (settingsDialog != null && settingsDialog.isDisplayable()) {
            settingsDialog.toFront();
            return;
        }
        settingsDialog = new SettingsDialog(mainFrame, config);
        settingsDialog.setVisible(true);
        reloadConfig(true);
    }

    private void openConfigFile() {
        openPath(config.file().toString(), "配置文件");
    }

    private void openConfigFolder() {
        openPath(config.directory().toString(), "配置目录");
    }

    private void openPath(String path, String label) {
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                Desktop.getDesktop().open(new java.io.File(path));
            } else {
                new ProcessBuilder("explorer.exe", path).start();
            }
        } catch (IOException | RuntimeException e) {
            LOG.log(Level.WARNING, "打开" + label + "失败: " + path, e);
            JOptionPane.showMessageDialog(mainFrame, "无法打开" + label + "：\n" + path,
                    APP_NAME, JOptionPane.ERROR_MESSAGE);
        }
    }

    private void showMainWindow() {
        if (mainFrame != null) {
            mainFrame.showWindow();
            mainFrame.setState(Frame.NORMAL);
        }
    }

    private void exitApp() {
        LOG.info("用户请求退出");
        System.exit(0);
    }

    private void shutdown() {
        // 退出流程必须保证进程真的结束：任何一步卡住都会留下“幽灵实例”，
        // 它继续占用单实例端口，之后启动的实例只会被它接管而看不到窗口。
        SingleInstance.close();
        try {
            config.stopWatching();
        } catch (RuntimeException e) {
            LOG.log(Level.FINE, "停止配置监听失败", e);
        }
        try {
            GlobalScreen.removeNativeKeyListener(this);
        } catch (RuntimeException e) {
            LOG.log(Level.FINE, "移除键盘监听失败", e);
        }
        unregisterNativeHookQuietly();
        if (trayIcon != null && SystemTray.isSupported()) {
            try {
                SystemTray.getSystemTray().remove(trayIcon);
            } catch (RuntimeException e) {
                LOG.log(Level.FINE, "移除托盘图标失败", e);
            }
        }
        actionWorker.shutdownNow();
        LOG.info(APP_NAME + " 已退出");
    }

    /**
     * 注销全局键盘钩子。JNativeHook 的注销在某些情况下会一直阻塞，
     * 放在守护线程里限时等待，避免它拖住 JVM 退出。
     */
    private void unregisterNativeHookQuietly() {
        Thread worker = new Thread(() -> {
            try {
                GlobalScreen.unregisterNativeHook();
            } catch (Exception e) {
                LOG.log(Level.FINE, "注销全局键盘监听失败", e);
            }
        }, "native-hook-unregister");
        worker.setDaemon(true);
        worker.start();
        try {
            worker.join(1500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        if (worker.isAlive()) {
            LOG.warning("注销全局键盘监听超时，跳过等待直接退出");
        }
    }

    private static String version() {
        String version = CheatCodeApp.class.getPackage().getImplementationVersion();
        return version == null ? "dev" : version;
    }
}
