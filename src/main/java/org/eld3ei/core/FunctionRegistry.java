package org.eld3ei.core;

import com.sun.jna.platform.win32.WinDef;
import org.eld3ei.config.ConfigManager;
import org.eld3ei.ui.AddCheatDialog;
import org.eld3ei.ui.MainFrame;
import org.eld3ei.util.OpenFileWithFocus.WindowUtils;

import javax.swing.SwingUtilities;
import java.awt.Window;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/**
 * 可被 {@code func:函数名} 作弊码调用的 Java 函数注册表。
 * <p>所有函数集中在这里注册：新增函数时在 {@link #init} 中加一行即可，
 * 配置文件里用 {@code 触发码=func:函数名} 引用。</p>
 */
public final class FunctionRegistry {

    /** 一个可被作弊码调用的函数。 */
    @FunctionalInterface
    public interface CheatFunction {
        void run();
    }

    private static final Map<String, CheatFunction> FUNCTIONS = new LinkedHashMap<>();

    private FunctionRegistry() {
    }

    /**
     * 注册全部内置函数，应用启动时调用一次。
     *
     * @param config        配置管理器，供函数读写规则
     * @param ownerSupplier 主窗口提供者，可能返回 {@code null}
     */
    public static void init(ConfigManager config, Supplier<Window> ownerSupplier) {
        FUNCTIONS.clear();
        FUNCTIONS.put("addcheat", () -> AddCheatDialog.open(config, ownerSupplier.get()));
        FUNCTIONS.put("openmain", () -> {
            Window owner = ownerSupplier.get();
            if (owner instanceof MainFrame frame) {
                SwingUtilities.invokeLater(frame::showWindow);
            }
        });
        FUNCTIONS.put("opentraechat", FunctionRegistry::openTraeChat);
    }

    /**
     * 打开 TRAE 的 Agent 窗口：已存在则切到前台，否则用 {@code --mode agent} 启动。
     */
    private static void openTraeChat() {
        WinDef.HWND existing = WindowUtils.findWindowByExactTitle("TRAE CN");
        if (existing != null) {
            WindowUtils.focusWindow(existing);
            return;
        }
        Path exe = traeExecutable();
        if (!Files.isRegularFile(exe)) {
            throw new IllegalStateException("未找到 TRAE 安装路径：" + exe);
        }
        try {
            new ProcessBuilder(exe.toString(), "--mode", "agent").start();
        } catch (IOException e) {
            throw new IllegalStateException("启动 TRAE Agent 失败", e);
        }
    }

    /** TRAE 默认安装在 %LOCALAPPDATA%\\Programs\\Trae CN，取不到环境变量时退回用户目录。 */
    private static Path traeExecutable() {
        String localAppData = System.getenv("LOCALAPPDATA");
        Path programs = localAppData != null
                ? Paths.get(localAppData, "Programs")
                : Paths.get(System.getProperty("user.home"), "AppData", "Local", "Programs");
        return programs.resolve("Trae CN").resolve("Trae CN.exe");
    }

    public static void invoke(String name) {
        String key = name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
        CheatFunction function = FUNCTIONS.get(key);
        if (function == null) {
            throw new IllegalArgumentException("未注册的函数：" + name);
        }
        function.run();
    }

    public static Set<String> names() {
        return Set.copyOf(FUNCTIONS.keySet());
    }
}
