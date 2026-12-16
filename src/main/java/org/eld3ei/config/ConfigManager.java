package org.eld3ei.config;

import org.eld3ei.util.AppPaths;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.ClosedWatchServiceException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardWatchEventKinds;
import java.nio.file.WatchEvent;
import java.nio.file.WatchKey;
import java.nio.file.WatchService;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * 配置文件管理：外置到用户目录、支持外部编辑后热加载。
 * <p>
 * 之前实现把配置路径写死为 {@code src\main\resources\config\config.properties}，
 * 打包后该路径不存在，且外部修改不会生效，必须重启程序。现在：
 * <ol>
 *     <li>配置固定存放在 {@code %APPDATA%\CheatCodeApp\config.properties}，首次运行自动从内置模板生成；</li>
 *     <li>后台监听文件变化，保存后立刻重新加载，无需重启。</li>
 * </ol>
 */
public final class ConfigManager {

    private static final Logger LOG = Logger.getLogger(ConfigManager.class.getName());
    private static final String DEFAULT_RESOURCE = "/config/config.properties";

    private final Path directory;
    private final Path file;
    private final Consumer<Map<String, CheatRule>> listener;

    private volatile Map<String, CheatRule> rules = Collections.emptyMap();
    private volatile FileTime lastAppliedStamp;
    private volatile boolean watching = true;
    private WatchService watchService;
    private Thread watchThread;

    public ConfigManager(Consumer<Map<String, CheatRule>> listener) {
        this.directory = AppPaths.appDataDir();
        this.file = directory.resolve("config.properties");
        this.listener = listener;
    }

    public Path directory() {
        return directory;
    }

    public Path file() {
        return file;
    }

    public Map<String, CheatRule> rules() {
        return rules;
    }

    /**
     * 确保配置目录与配置文件存在。
     *
     * @return true 表示这是首次运行（刚刚生成了默认配置）
     */
    public boolean ensureInitialized() {
        try {
            Files.createDirectories(directory);
            if (Files.exists(file)) {
                return false;
            }
            try (InputStream in = ConfigManager.class.getResourceAsStream(DEFAULT_RESOURCE)) {
                if (in != null) {
                    Files.copy(in, file);
                } else {
                    Files.writeString(file, "# CheatCodeApp 配置：触发码=动作\n",
                            StandardCharsets.UTF_8);
                }
            }
            LOG.info("已生成默认配置: " + file);
            return true;
        } catch (IOException e) {
            LOG.log(Level.SEVERE, "初始化配置失败: " + file, e);
            return false;
        }
    }

    /** 从磁盘读取配置，解析并缓存。 */
    public synchronized Map<String, CheatRule> load() throws IOException {
        Properties properties = new Properties();
        if (Files.exists(file)) {
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                properties.load(reader);
            }
            lastAppliedStamp = Files.getLastModifiedTime(file);
        }

        List<String> keys = new ArrayList<>(properties.stringPropertyNames());
        keys.sort(String.CASE_INSENSITIVE_ORDER);

        Map<String, CheatRule> parsed = new LinkedHashMap<>();
        for (String key : keys) {
            String code = key.trim();
            if (code.isEmpty()) {
                continue;
            }
            if (code.length() > CheatRule.MAX_CODE_LENGTH) {
                LOG.warning("作弊码过长（超过 " + CheatRule.MAX_CODE_LENGTH + " 字符），已忽略: " + code);
                continue;
            }
            CheatRule rule = CheatRule.parse(code, properties.getProperty(key, ""));
            CheatRule duplicate = parsed.put(rule.actionKey(), rule);
            if (duplicate != null) {
                LOG.warning("作弊码重复（忽略大小写）: " + code);
            }
        }
        rules = Collections.unmodifiableMap(parsed);
        return rules;
    }

    /** 保存并立即生效。 */
    public synchronized void save(Map<String, CheatRule> newRules) throws IOException {
        Properties properties = new Properties();
        TreeMap<String, CheatRule> ordered = new TreeMap<>(newRules);
        ordered.values().forEach(rule -> properties.setProperty(rule.code(), rule.storedValue()));

        Files.createDirectories(directory);
        Path tmp = directory.resolve("config.properties.tmp");
        try (Writer writer = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
            properties.store(writer, "CheatCodeApp 配置 - 触发码=动作（CMD:命令 / file:路径 / 文本）");
        }
        Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);

        rules = Collections.unmodifiableMap(new LinkedHashMap<>(ordered));
        lastAppliedStamp = Files.getLastModifiedTime(file);
        LOG.info("配置已保存，共 " + rules.size() + " 条规则");
        listener.accept(rules);
    }

    /**
     * 新增或替换单条规则：保留文件中的注释与其他规则，只改动目标行，随后立即生效。
     */
    public synchronized void putRule(CheatRule rule) throws IOException {
        List<String> lines = Files.exists(file)
                ? new ArrayList<>(Files.readAllLines(file, StandardCharsets.UTF_8))
                : new ArrayList<>();
        String entry = rule.code() + "=" + escapeValue(rule.storedValue());

        boolean replaced = false;
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            int equals = line.indexOf('=');
            if (equals <= 0) {
                continue;
            }
            String key = line.substring(0, equals).trim();
            if (key.equalsIgnoreCase(rule.code())) {
                lines.set(i, entry);
                replaced = true;
                break;
            }
        }
        if (!replaced) {
            lines.add(insertPosition(lines), entry);
        }

        Files.createDirectories(directory);
        Files.write(file, lines, StandardCharsets.UTF_8);
        Map<String, CheatRule> loaded = load();
        LOG.info("已写入规则 " + rule.code() + "，当前共 " + loaded.size() + " 条");
        listener.accept(loaded);
    }

    /** 新规则插到最后一条规则之后，避免落到文件末尾的注释示例区。 */
    private static int insertPosition(List<String> lines) {
        for (int i = lines.size() - 1; i >= 0; i--) {
            String text = lines.get(i).trim();
            if (!text.isEmpty() && !text.startsWith("#") && !text.startsWith("!") && text.indexOf('=') > 0) {
                return i + 1;
            }
        }
        return lines.size();
    }

    /** 按 properties 规则转义值：反斜杠、换行与行首空格。 */
    private static String escapeValue(String value) {
        StringBuilder escaped = new StringBuilder(value.length() + 8);
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '\\' -> escaped.append("\\\\");
                case '\n' -> escaped.append("\\n");
                case '\r' -> escaped.append("\\r");
                case '\t' -> escaped.append("\\t");
                default -> {
                    if (i == 0 && c == ' ') {
                        escaped.append('\\');
                    }
                    escaped.append(c);
                }
            }
        }
        return escaped.toString();
    }

    /** 启动配置文件监听线程，实现外部修改后的热加载。 */
    public synchronized void startWatching() {
        if (watchThread != null) {
            return;
        }
        try {
            Files.createDirectories(directory);
            // 在调用线程内完成注册，避免“注册完成前发生的修改”被漏掉
            watchService = FileSystems.getDefault().newWatchService();
            directory.register(watchService, StandardWatchEventKinds.ENTRY_CREATE,
                    StandardWatchEventKinds.ENTRY_MODIFY, StandardWatchEventKinds.ENTRY_DELETE);
        } catch (IOException e) {
            LOG.log(Level.WARNING, "启动配置监听失败", e);
            return;
        }
        watchThread = new Thread(() -> watchLoop(watchService), "config-watcher");
        watchThread.setDaemon(true);
        watchThread.start();
    }

    public synchronized void stopWatching() {
        watching = false;
        Thread thread = watchThread;
        watchThread = null;
        if (thread != null) {
            thread.interrupt();
        }
        if (watchService != null) {
            try {
                watchService.close();
            } catch (IOException e) {
                LOG.log(Level.FINE, "关闭配置监听失败", e);
            }
            watchService = null;
        }
    }

    private void watchLoop(WatchService service) {
        while (watching) {
            try {
                // 轮询而非永久阻塞：既能在事件到达时立刻处理，也能在事件丢失时按时间戳兜底
                WatchKey key = service.poll(2, TimeUnit.SECONDS);
                if (key == null) {
                    reloadIfChanged();
                    continue;
                }
                boolean configTouched = false;
                for (WatchEvent<?> event : key.pollEvents()) {
                    Object context = event.context();
                    if (context != null && context.toString().equals(file.getFileName().toString())) {
                        configTouched = true;
                    }
                }
                if (!key.reset()) {
                    return;
                }
                if (configTouched) {
                    // 编辑器保存文件通常伴随多次事件，稍作等待后统一处理
                    Thread.sleep(250);
                    reloadIfChanged();
                }
            } catch (InterruptedException | ClosedWatchServiceException e) {
                return;
            } catch (RuntimeException e) {
                LOG.log(Level.WARNING, "配置监听异常", e);
                return;
            }
        }
    }

    private void reloadIfChanged() {
        try {
            if (!Files.exists(file)) {
                return;
            }
            FileTime stamp = Files.getLastModifiedTime(file);
            if (stamp.equals(lastAppliedStamp)) {
                return;
            }
            Map<String, CheatRule> loaded = load();
            LOG.info("配置已热加载，共 " + loaded.size() + " 条规则");
            listener.accept(loaded);
        } catch (IOException e) {
            LOG.log(Level.WARNING, "重新加载配置失败", e);
        }
    }
}