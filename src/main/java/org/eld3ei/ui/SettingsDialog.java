package org.eld3ei.ui;

import org.eld3ei.config.CheatRule;
import org.eld3ei.config.ConfigManager;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.WindowConstants;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * 作弊码设置窗口：可视化增删改，保存后立即生效（无需重启）。
 */
public final class SettingsDialog extends JDialog {

    private static final Logger LOG = Logger.getLogger(SettingsDialog.class.getName());

    private final ConfigManager config;
    private final Map<String, CheatRule> workingRules = new LinkedHashMap<>();

    private final DefaultTableModel tableModel;
    private final JTable table;
    private final JComboBox<CheatRule.ActionType> typeCombo = new JComboBox<>(CheatRule.ActionType.values());
    private final JTextField codeField = new JTextField();
    private final JTextArea contentArea = new JTextArea(4, 40);
    private final JLabel hintLabel = new JLabel();

    private String editingKey;

    public SettingsDialog(Window owner, ConfigManager config) {
        super(owner, "作弊码设置", ModalityType.APPLICATION_MODAL);
        this.config = config;
        workingRules.putAll(config.rules());

        setIconImage(Icons.appImage(64));
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        setMinimumSize(new Dimension(680, 460));
        setSize(760, 520);
        setLocationRelativeTo(owner);

        tableModel = new DefaultTableModel(new Object[]{"触发码", "类型", "动作内容"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        table = new JTable(tableModel);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setRowHeight(24);
        table.getColumnModel().getColumn(0).setPreferredWidth(110);
        table.getColumnModel().getColumn(1).setPreferredWidth(80);
        table.getColumnModel().getColumn(2).setPreferredWidth(420);
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && table.getSelectedRow() >= 0) {
                loadSelectedRule();
            }
        });

        typeCombo.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean isSelected, boolean cellHasFocus) {
                Object shown = value instanceof CheatRule.ActionType type ? type.label() : value;
                return super.getListCellRendererComponent(list, shown, index, isSelected, cellHasFocus);
            }
        });

        hintLabel.setText("<html>触发码不区分大小写；文本动作支持 <b>$END$</b> 标记粘贴后的光标位置。</html>");
        hintLabel.setForeground(new java.awt.Color(0x4B, 0x55, 0x63));

        JSplitPane splitPane = new JSplitPane(JSplitPane.VERTICAL_SPLIT,
                new JScrollPane(table), buildEditorPanel());
        splitPane.setResizeWeight(0.45);
        splitPane.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        JPanel footer = new JPanel(new BorderLayout());
        footer.setBorder(BorderFactory.createEmptyBorder(0, 8, 8, 8));
        JButton closeButton = new JButton("关闭");
        closeButton.addActionListener(e -> dispose());
        footer.add(closeButton, BorderLayout.EAST);

        setLayout(new BorderLayout());
        add(splitPane, BorderLayout.CENTER);
        add(footer, BorderLayout.SOUTH);
        refreshTable();
    }

    private JPanel buildEditorPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(BorderFactory.createTitledBorder("编辑规则"));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 6, 4, 6);
        gbc.anchor = GridBagConstraints.WEST;
        gbc.fill = GridBagConstraints.HORIZONTAL;

        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.weightx = 0;
        panel.add(new JLabel("触发码："), gbc);
        gbc.gridx = 1;
        gbc.weightx = 1;
        panel.add(codeField, gbc);

        gbc.gridx = 0;
        gbc.gridy = 1;
        gbc.weightx = 0;
        panel.add(new JLabel("动作类型："), gbc);
        gbc.gridx = 1;
        gbc.weightx = 0;
        panel.add(typeCombo, gbc);

        gbc.gridx = 0;
        gbc.gridy = 2;
        gbc.weightx = 0;
        gbc.anchor = GridBagConstraints.NORTHWEST;
        panel.add(new JLabel("动作内容："), gbc);
        gbc.gridx = 1;
        gbc.weightx = 1;
        gbc.weighty = 1;
        gbc.fill = GridBagConstraints.BOTH;
        panel.add(new JScrollPane(contentArea), gbc);

        gbc.gridx = 1;
        gbc.gridy = 3;
        gbc.weighty = 0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        panel.add(hintLabel, gbc);

        JPanel buttons = new JPanel();
        JButton saveButton = new JButton("保存");
        saveButton.addActionListener(e -> saveCurrentRule());
        JButton newButton = new JButton("新增");
        newButton.addActionListener(e -> clearForm());
        JButton deleteButton = new JButton("删除所选");
        deleteButton.addActionListener(e -> deleteSelectedRule());
        buttons.add(saveButton);
        buttons.add(newButton);
        buttons.add(deleteButton);

        gbc.gridx = 0;
        gbc.gridy = 4;
        gbc.gridwidth = 2;
        panel.add(buttons, gbc);
        return panel;
    }

    private void refreshTable() {
        tableModel.setRowCount(0);
        workingRules.values().forEach(rule ->
                tableModel.addRow(new Object[]{rule.code(), rule.type().label(), rule.preview()}));
    }

    private void loadSelectedRule() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= workingRules.size()) {
            return;
        }
        CheatRule rule = workingRules.values().stream().skip(row).findFirst().orElse(null);
        if (rule == null) {
            return;
        }
        editingKey = rule.actionKey();
        codeField.setText(rule.code());
        typeCombo.setSelectedItem(rule.type());
        contentArea.setText(rule.payload());
        contentArea.setCaretPosition(0);
    }

    private void clearForm() {
        editingKey = null;
        table.clearSelection();
        codeField.setText("");
        contentArea.setText("");
        typeCombo.setSelectedItem(CheatRule.ActionType.TEXT);
        codeField.requestFocusInWindow();
    }

    private void saveCurrentRule() {
        String code = codeField.getText().trim();
        String content = contentArea.getText();
        if (code.isEmpty()) {
            JOptionPane.showMessageDialog(this, "请输入触发码。", "提示", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (code.length() > CheatRule.MAX_CODE_LENGTH) {
            JOptionPane.showMessageDialog(this,
                    "触发码长度不能超过 " + CheatRule.MAX_CODE_LENGTH + " 个字符。",
                    "提示", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (content == null || content.isBlank()) {
            JOptionPane.showMessageDialog(this, "请输入动作内容。", "提示", JOptionPane.WARNING_MESSAGE);
            return;
        }

        CheatRule.ActionType type = (CheatRule.ActionType) typeCombo.getSelectedItem();
        String payload = type == CheatRule.ActionType.TEXT ? content : content.trim();
        CheatRule rule = new CheatRule(code, type, payload);

        if (editingKey != null) {
            workingRules.remove(editingKey);
        }
        CheatRule replaced = workingRules.put(rule.actionKey(), rule);
        try {
            persist();
        } catch (IOException e) {
            // 回滚内存中的修改，保持与磁盘一致
            workingRules.remove(rule.actionKey());
            if (replaced != null) {
                workingRules.put(replaced.actionKey(), replaced);
            }
            LOG.log(Level.SEVERE, "保存配置失败", e);
            JOptionPane.showMessageDialog(this, "保存失败：" + e.getMessage(), "错误",
                    JOptionPane.ERROR_MESSAGE);
            return;
        }
        editingKey = rule.actionKey();
        refreshTable();
        table.setRowSelectionInterval(indexOf(rule), indexOf(rule));
        Overlay.show("已保存：" + rule.code());
    }

    private void deleteSelectedRule() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= workingRules.size()) {
            JOptionPane.showMessageDialog(this, "请先选择要删除的规则。", "提示", JOptionPane.WARNING_MESSAGE);
            return;
        }
        CheatRule rule = workingRules.values().stream().skip(row).findFirst().orElse(null);
        if (rule == null) {
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(this,
                "确定删除触发码 “" + rule.code() + "” 吗？", "确认删除", JOptionPane.YES_NO_OPTION);
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }
        workingRules.remove(rule.actionKey());
        try {
            persist();
        } catch (IOException e) {
            workingRules.put(rule.actionKey(), rule);
            LOG.log(Level.SEVERE, "删除规则失败", e);
            JOptionPane.showMessageDialog(this, "保存失败：" + e.getMessage(), "错误",
                    JOptionPane.ERROR_MESSAGE);
            return;
        }
        clearForm();
        refreshTable();
        Overlay.show("已删除：" + rule.code());
    }

    private int indexOf(CheatRule rule) {
        int index = 0;
        for (CheatRule item : workingRules.values()) {
            if (item == rule) {
                return index;
            }
            index++;
        }
        return Math.max(index - 1, 0);
    }

    private void persist() throws IOException {
        config.save(workingRules);
    }
}