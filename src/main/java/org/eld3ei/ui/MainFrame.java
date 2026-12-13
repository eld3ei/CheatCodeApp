package org.eld3ei.ui;

import org.eld3ei.config.CheatRule;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JToolBar;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;
import javax.swing.table.DefaultTableModel;
import javax.swing.text.BadLocationException;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;

/**
 * 主窗口：展示已配置的作弊码、运行日志与当前状态。
 */
public final class MainFrame extends JFrame {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final int MAX_LOG_LINES = 300;

    private final DefaultTableModel ruleModel;
    private final JTextArea logArea = new JTextArea();
    private final JLabel statusLabel = new JLabel();
    private final JLabel countLabel = new JLabel("共 0 条规则");

    public MainFrame(Runnable onSettings, Runnable onReload,
                     Runnable onOpenConfigFile, Runnable onOpenConfigFolder) {
        super("CheatCodeApp");

        setIconImage(Icons.appImage(64));
        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        setMinimumSize(new Dimension(640, 420));
        setSize(760, 520);
        setLocationRelativeTo(null);

        ruleModel = new DefaultTableModel(new Object[]{"触发码", "类型", "动作内容"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        JTable ruleTable = new JTable(ruleModel);
        ruleTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        ruleTable.setRowHeight(24);
        ruleTable.getTableHeader().setReorderingAllowed(false);
        ruleTable.getColumnModel().getColumn(0).setPreferredWidth(120);
        ruleTable.getColumnModel().getColumn(1).setPreferredWidth(90);
        ruleTable.getColumnModel().getColumn(2).setPreferredWidth(420);

        JScrollPane ruleScroll = new JScrollPane(ruleTable);
        ruleScroll.setBorder(BorderFactory.createTitledBorder("已配置的作弊码"));

        logArea.setEditable(false);
        logArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        JScrollPane logScroll = new JScrollPane(logArea);
        logScroll.setBorder(BorderFactory.createTitledBorder("运行日志"));

        JSplitPane splitPane = new JSplitPane(JSplitPane.VERTICAL_SPLIT, ruleScroll, logScroll);
        splitPane.setResizeWeight(0.65);
        splitPane.setBorder(null);

        JToolBar toolBar = new JToolBar();
        toolBar.setFloatable(false);
        toolBar.add(createButton("设置...", onSettings));
        toolBar.add(createButton("重新加载配置", onReload));
        toolBar.add(createButton("打开配置文件", onOpenConfigFile));
        toolBar.add(createButton("打开配置目录", onOpenConfigFolder));
        toolBar.add(createButton("清空日志", this::clearLog));

        JPanel statusBar = new JPanel(new BorderLayout());
        statusBar.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
        statusLabel.setFont(statusLabel.getFont().deriveFont(Font.BOLD));
        statusBar.add(statusLabel, BorderLayout.WEST);
        statusBar.add(countLabel, BorderLayout.EAST);

        setLayout(new BorderLayout());
        add(toolBar, BorderLayout.NORTH);
        add(splitPane, BorderLayout.CENTER);
        add(statusBar, BorderLayout.SOUTH);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                setVisible(false);
                Overlay.show("CheatCodeApp 已隐藏到系统托盘");
            }
        });

        setCheatModeActive(false);
    }

    private JButton createButton(String text, Runnable action) {
        JButton button = new JButton(text);
        button.addActionListener(e -> action.run());
        return button;
    }

    public void setRules(Map<String, CheatRule> rules) {
        ruleModel.setRowCount(0);
        rules.values().forEach(rule ->
                ruleModel.addRow(new Object[]{rule.code(), rule.type().label(), rule.preview()}));
        countLabel.setText("共 " + rules.size() + " 条规则");
    }

    public void setCheatModeActive(boolean active) {
        if (active) {
            statusLabel.setText("状态：作弊模式已激活（再次双击 Ctrl 或按 Esc 退出）");
            statusLabel.setForeground(new Color(0x16, 0xA3, 0x4A));
        } else {
            statusLabel.setText("状态：监听中（连续按两次 ` 进入作弊模式）");
            statusLabel.setForeground(new Color(0x37, 0x41, 0x51));
        }
    }

    public void appendLog(String message) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> appendLog(message));
            return;
        }
        logArea.append("[" + LocalTime.now().format(TIME_FORMAT) + "] " + message + System.lineSeparator());
        if (logArea.getLineCount() > MAX_LOG_LINES) {
            try {
                int cut = logArea.getLineStartOffset(logArea.getLineCount() - MAX_LOG_LINES);
                logArea.replaceRange("", 0, cut);
            } catch (BadLocationException e) {
                logArea.setText("");
            }
        }
        logArea.setCaretPosition(logArea.getDocument().getLength());
    }

    public void clearLog() {
        logArea.setText("");
    }

    public void showWindow() {
        SwingUtilities.invokeLater(() -> {
            if (!isVisible()) {
                setVisible(true);
            }
            setState(JFrame.NORMAL);
            toFront();
            requestFocus();
        });
    }
}