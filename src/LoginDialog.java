import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

class LoginDialog extends JDialog {
    private final BufferedImage bgImage;
    private final List<String> allPlayers;
    private final DefaultListModel<String> listModel = new DefaultListModel<>();
    private final JList<String> suggestionList;
    private final JScrollPane suggestionScroll;
    private final JTextField nameField;
    private String enteredName = null;
    private boolean updatingField = false;

    public LoginDialog(Window owner, BufferedImage bgImage, String defaultName, List<String> existingPlayers) {
        super(owner, "玩家登入 / 切換存檔", ModalityType.APPLICATION_MODAL);
        this.bgImage = bgImage;
        this.allPlayers = (existingPlayers != null) ? new ArrayList<>(existingPlayers) : new ArrayList<>();

        setSize(680, 390);
        setLocationRelativeTo(owner);
        setResizable(false);

        JPanel root = new JPanel(null) {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                if (bgImage != null) {
                    g2.drawImage(bgImage, 0, 0, getWidth(), getHeight(), null);
                    g2.setColor(new Color(8, 16, 32, 165));
                    g2.fillRect(0, 0, getWidth(), getHeight());
                } else {
                    g2.setColor(new Color(18, 28, 46));
                    g2.fillRect(0, 0, getWidth(), getHeight());
                }
                g2.dispose();
            }
        };
        setContentPane(root);

        JLabel titleLabel = new JLabel("請輸入玩家名稱（不同名稱將使用各自獨立的存檔）：");
        titleLabel.setForeground(Color.WHITE);
        titleLabel.setFont(new Font("微軟正黑體", Font.BOLD, 17));
        titleLabel.setBounds(34, 34, 610, 28);
        root.add(titleLabel);

        String summary = buildSummaryText(this.allPlayers);
        JLabel hintLabel = new JLabel(summary);
        hintLabel.setForeground(new Color(175, 225, 255));
        hintLabel.setFont(new Font("微軟正黑體", Font.PLAIN, 14));
        hintLabel.setBounds(34, 66, 610, 24);
        root.add(hintLabel);

        nameField = new JTextField(defaultName != null ? defaultName : "");
        nameField.setFont(new Font("SansSerif", Font.PLAIN, 18));
        nameField.setBounds(34, 98, 610, 36);
        root.add(nameField);

        suggestionList = new JList<>(listModel);
        suggestionList.setFont(new Font("SansSerif", Font.PLAIN, 15));
        suggestionList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        suggestionList.setBackground(new Color(15, 25, 45));
        suggestionList.setForeground(new Color(230, 245, 255));
        suggestionList.setSelectionBackground(new Color(45, 130, 215));
        suggestionList.setSelectionForeground(Color.WHITE);
        suggestionList.setFixedCellHeight(28);

        suggestionScroll = new JScrollPane(suggestionList);
        suggestionScroll.setBounds(34, 136, 610, 126);
        suggestionScroll.setBorder(BorderFactory.createLineBorder(new Color(95, 195, 255), 1));
        suggestionScroll.getVerticalScrollBar().setUnitIncrement(16);
        root.add(suggestionScroll);

        JButton okBtn = new JButton("確定");
        okBtn.setFont(new Font("微軟正黑體", Font.BOLD, 15));
        okBtn.setBounds(444, 284, 96, 38);
        root.add(okBtn);

        JButton cancelBtn = new JButton("取消");
        cancelBtn.setFont(new Font("微軟正黑體", Font.BOLD, 15));
        cancelBtn.setBounds(548, 284, 96, 38);
        root.add(cancelBtn);

        refreshSuggestions("");
        suggestionScroll.setVisible(!allPlayers.isEmpty());

        nameField.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { onFilterChanged(); }
            @Override public void removeUpdate(DocumentEvent e) { onFilterChanged(); }
            @Override public void changedUpdate(DocumentEvent e) { onFilterChanged(); }
        });

        nameField.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                int code = e.getKeyCode();
                if (code == KeyEvent.VK_DOWN && listModel.getSize() > 0) {
                    int idx = Math.min(listModel.getSize() - 1, suggestionList.getSelectedIndex() + 1);
                    suggestionList.setSelectedIndex(Math.max(0, idx));
                    suggestionList.ensureIndexIsVisible(suggestionList.getSelectedIndex());
                    e.consume();
                } else if (code == KeyEvent.VK_UP && listModel.getSize() > 0) {
                    int idx = Math.max(0, suggestionList.getSelectedIndex() - 1);
                    suggestionList.setSelectedIndex(idx);
                    suggestionList.ensureIndexIsVisible(idx);
                    e.consume();
                } else if (code == KeyEvent.VK_ENTER) {
                    confirmSelection();
                }
            }
        });

        suggestionList.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                String picked = suggestionList.getSelectedValue();
                if (picked == null) return;
                updatingField = true;
                nameField.setText(picked);
                updatingField = false;
                if (e.getClickCount() >= 2) {
                    confirmSelection();
                }
            }
        });

        okBtn.addActionListener(e -> confirmSelection());
        cancelBtn.addActionListener(e -> {
            enteredName = null;
            dispose();
        });

        getRootPane().setDefaultButton(okBtn);
    }

    private void onFilterChanged() {
        if (updatingField) return;
        String query = nameField.getText().trim();
        refreshSuggestions(query);
        // 有存檔時維持下方捲軸清單可見；若打字後無任何符合項目則收合避免空白框
        suggestionScroll.setVisible(listModel.getSize() > 0);
        repaint();
    }

    private void refreshSuggestions(String query) {
        String q = query.toLowerCase();
        listModel.clear();
        for (String name : allPlayers) {
            if (q.isEmpty() || name.toLowerCase().contains(q)) {
                listModel.addElement(name);
            }
        }
        if (listModel.getSize() > 0) {
            suggestionList.setSelectedIndex(0);
        }
    }

    private void confirmSelection() {
        String text = nameField.getText().trim();
        if (text.isEmpty() && suggestionList.getSelectedValue() != null) {
            text = suggestionList.getSelectedValue();
        }
        enteredName = text.isEmpty() ? null : text;
        dispose();
    }

    private String buildSummaryText(List<String> players) {
        if (players.isEmpty()) {
            return "已有存檔玩家：（尚無存檔，輸入新名稱即可建立）";
        }
        int showCount = Math.min(players.size(), 5);
        List<String> head = players.subList(0, showCount);
        String suffix = (players.size() > showCount) ? "…（共 " + players.size() + " 筆，下方可捲動點選）" : "";
        return "已有存檔玩家：" + String.join("、", head) + suffix;
    }

    public String getEnteredName() {
        return enteredName;
    }
}