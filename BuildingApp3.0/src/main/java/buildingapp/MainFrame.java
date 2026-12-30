package buildingapp;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Toolkit;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.sql.SQLException;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JToggleButton;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

public class MainFrame extends JFrame {

    private final CardLayout cards = new CardLayout();
    private final JPanel content = new JPanel(cards);
    private final JPanel sidebar = new JPanel();
    private final ButtonGroup navGroup = new ButtonGroup();
    private int pageCount = 0;

    public MainFrame() {
        super("Building Management");
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        sidebar.setLayout(new BoxLayout(sidebar, BoxLayout.Y_AXIS));
        sidebar.setBackground(Theme.SIDEBAR);
        sidebar.setBorder(BorderFactory.createEmptyBorder(22, 12, 18, 12));
        sidebar.setPreferredSize(new Dimension(204, 0));
        sidebar.add(brand());
        sidebar.add(Box.createVerticalStrut(26));

        addPage("Apartments", new ApartmentPanel());
        addPage("Residents", new ResidentPanel());
        addPage("Expenses", new ExpensePanel());
        addPage("Payments", new PaymentPanel());
        addPage("Reports", new ReportsPanel());

        sidebar.add(Box.createVerticalGlue());
        sidebar.add(connectionInfo());

        add(sidebar, BorderLayout.WEST);
        add(content, BorderLayout.CENTER);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                Db.close();
            }
        });

        setSize(1280, 780);
        setMinimumSize(new Dimension(1040, 640));
        setLocationRelativeTo(null);
    }

    private <P extends JPanel & Ui.Refreshable> void addPage(String name, P panel) {
        pageCount++;
        int shortcutMask = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        String hint = (shortcutMask == InputEvent.META_DOWN_MASK ? "\u2318" : "Ctrl ") + pageCount;

        NavButton button = new NavButton(name, hint);
        button.addActionListener(e -> {
            cards.show(content, name);
            panel.refresh();
        });
        navGroup.add(button);
        sidebar.add(button);
        sidebar.add(Box.createVerticalStrut(4));
        content.add(panel, name);
        if (pageCount == 1) {
            button.setSelected(true);
        }

        KeyStroke key = KeyStroke.getKeyStroke(KeyEvent.VK_0 + pageCount, shortcutMask);
        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(key, name);
        getRootPane().getActionMap().put(name, new AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                button.doClick();
            }
        });
    }

    private JComponent brand() {
        JComponent plate = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = Ui.smooth(g);
                g2.setColor(Theme.BRASS);
                g2.fillRoundRect(0, 0, 32, 32, 9, 9);
                g2.setColor(Theme.SIDEBAR);
                for (int row = 0; row < 3; row++) {
                    for (int col = 0; col < 2; col++) {
                        g2.fillRoundRect(9 + col * 9, 7 + row * 7, 5, 4, 2, 2);
                    }
                }
            }
        };
        plate.setPreferredSize(new Dimension(32, 32));
        plate.setMaximumSize(new Dimension(32, 32));

        JLabel name = new JLabel("Building");
        name.setFont(Theme.title(17));
        name.setForeground(java.awt.Color.WHITE);
        JLabel sub = new JLabel("Management");
        sub.setFont(Theme.font(12));
        sub.setForeground(Theme.SIDEBAR_TEXT);

        JPanel words = new JPanel();
        words.setLayout(new BoxLayout(words, BoxLayout.Y_AXIS));
        words.setOpaque(false);
        words.add(name);
        words.add(sub);

        JPanel brand = new JPanel();
        brand.setLayout(new BoxLayout(brand, BoxLayout.X_AXIS));
        brand.setOpaque(false);
        brand.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 0));
        brand.setAlignmentX(Component.LEFT_ALIGNMENT);
        brand.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        brand.add(plate);
        brand.add(Box.createHorizontalStrut(11));
        brand.add(words);
        return brand;
    }

    private JComponent connectionInfo() {
        String where = "";
        try {
            where = Db.get().getMetaData().getURL().replace("jdbc:postgresql://", "");
        } catch (SQLException ignored) {
        }
        JLabel status = new JLabel("Connected");
        status.setFont(Theme.bold(12));
        status.setForeground(java.awt.Color.WHITE);
        JLabel address = new JLabel(where);
        address.setFont(Theme.font(11));
        address.setForeground(Theme.SIDEBAR_TEXT);

        JPanel info = new JPanel();
        info.setLayout(new BoxLayout(info, BoxLayout.Y_AXIS));
        info.setOpaque(false);
        info.setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 0));
        info.setAlignmentX(Component.LEFT_ALIGNMENT);
        info.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        info.add(status);
        info.add(address);
        return info;
    }

    private static class NavButton extends JToggleButton {
        private final String hint;

        NavButton(String text, String hint) {
            super(text);
            this.hint = hint;
            setFocusable(false);
            setBorder(null);
            setContentAreaFilled(false);
            setRolloverEnabled(true);
            setAlignmentX(Component.LEFT_ALIGNMENT);
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
            setPreferredSize(new Dimension(188, 40));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = Ui.smooth(g);
            if (isSelected() || getModel().isRollover()) {
                g2.setColor(Theme.SIDEBAR_ACTIVE);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
            }
            if (isSelected()) {
                g2.setColor(Theme.BRASS);
                g2.fillRoundRect(0, 9, 4, getHeight() - 18, 4, 4);
            }
            g2.setFont(isSelected() ? Theme.bold(13.5f) : Theme.font(13.5f));
            g2.setColor(isSelected() ? java.awt.Color.WHITE : Theme.SIDEBAR_TEXT);
            FontMetrics fm = g2.getFontMetrics();
            int baseline = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
            g2.drawString(getText(), 16, baseline);

            g2.setFont(Theme.font(11));
            g2.setColor(new java.awt.Color(0x7F978E));
            fm = g2.getFontMetrics();
            g2.drawString(hint, getWidth() - fm.stringWidth(hint) - 12,
                    (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
        }
    }

    public static void main(String[] args) {
        System.setProperty("apple.awt.application.name", "Building Management");
        Theme.install();
        SwingUtilities.invokeLater(() -> {
            try {
                Db.get();
                Dao.apartments();
            } catch (SQLException ex) {
                Ui.error(null, ex);
                System.exit(1);
            }
            new MainFrame().setVisible(true);
        });
    }
}
