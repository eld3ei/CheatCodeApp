package org.eld3ei.ui;

import org.eld3ei.config.CheatRule;
import org.eld3ei.config.ConfigManager;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.io.IOException;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * 快速新增作弊码窗口，由 {@code func:addCheat} 触发。
 * <p>弹出后光标定位在触发码输入框，填完回车保存，配置立即热加载。</p>
 */
public final class AddCheatDialog extends JDialog {

    private static final Logger LOG = Logger.getLogger(AddCheatDialog.class.getName());

    private final ConfigManager config;
    private final JTextField codeField = new JTextField(24);
    private final JTextArea effectArea = new JTextArea(3, 40);

    public static void open(ConfigManager config, Window owner) {
        SwingUtilities.invokeLater(() -> new AddCheatDialog(config, owner).showDialog());
    }

    private AddCheatDialog(ConfigManager config, Window owner) {
        super(owner, "新增作弊码", ModalityType.APPLICATION_MODAL);
        this.config = config;

        setIconImage(Icons.appImage(32));
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        setResizable(false);

        effectArea.setLineWrap(true);
        effectArea.setWrapStyleWord(true);

        JLabel hint = new JLabel("<html>触发码不区分大小写、不能含空格；效果以 "
                + "<b>CMD:</b> / <b>url:</b> / <b>func:</b> 开头时按对应类型执行，"
                + "其余按文本粘贴（支持 <b>$END$</b>）。</html>");
        hint.setForeground(new java.awt.Color(0x4B, 0x55, 0x63));

        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(BorderFactory.createEmptyBorder(12, 12, 6, 12));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.anchor = GridBagConstraints.WEST;
        gbc.fill = GridBagConstraints.HORIZONTAL;

        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.weightx = 0;
        form.add(new JLabel("触发码："), gbc);
        gbc.gridx = 1;
        gbc.weightx = 1;
        form.add(codeField, gbc);

        gbc.gridx = 0;
        gbc.gridy = 1;
        gbc.weightx = 0;
        gbc.anchor = GridBagConstraints.NORTHWEST;
        form.add(new JLabel("作弊效果："), gbc);
        gbc.gridx = 1;
        gbc.weightx = 1;
        form.add(new JScrollPane(effectArea), gbc);

        gbc.gridx = 1;
        gbc.gridy = 2;
        form.add(hint, gbc);

        JPanel buttons = new JPanel();
        JButton cancelButton = new JButton("取消");
        cancelButton.addActionListener(e -> dispose());
        JButton saveButton = new JButton("保存");
        saveButton.addActionListener(e -> saveRule());
        buttons.add(cancelButton);
        buttons.add(saveButton);
        getRootPane().setDefaultButton(saveButton);

        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "close");
        getRootPane().getActionMap().put("close", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                dispose();
            }
        });

        setLayout(new BorderLayout());
        add(form, BorderLayout.CENTER);
        add(buttons, BorderLayout.SOUTH);
        setMinimumSize(new Dimension(460, 210));
        pack();
        setLocationRelativeTo(owner);
    }

    private void showDialog() {
        setVisible(true);
        codeField.requestFocusInWindow();
    }

    private void saveRule() {
        String code = codeField.getText().trim();
        String effect = effectArea.getText();

        if (code.isEmpty()) {
            warn("请输入触发码。");
            codeField.requestFocusInWindow();
            return;
        }
        if (code.length() > CheatRule.MAX_CODE_LENGTH) {
            warn("触发码长度不能超过 " + CheatRule.MAX_CODE_LENGTH + " 个字符。");
            return;
        }
        if (!code.matches("[^\\s=:]+")) {
            warn("触发码不能包含空格、= 或 :。");
            return;
        }
        if (effect.isBlank()) {
            warn("请输入作弊效果。");
            effectArea.requestFocusInWindow();
            return;
        }
        if (config.rules().containsKey(code.toLowerCase(Locale.ROOT))) {
            warn("触发码已存在：" + code);
            return;
        }

        try {
            config.putRule(CheatRule.parse(code, effect));
        } catch (IOException e) {
            LOG.log(Level.SEVERE, "新增作弊码失败: " + code, e);
            JOptionPane.showMessageDialog(this, "保存失败：" + e.getMessage(), "错误",
                    JOptionPane.ERROR_MESSAGE);
            return;
        }
        Overlay.show("已新增作弊码：" + code, 2200);
        dispose();
    }

    private void warn(String message) {
        JOptionPane.showMessageDialog(this, message, "提示", JOptionPane.WARNING_MESSAGE);
    }
}
