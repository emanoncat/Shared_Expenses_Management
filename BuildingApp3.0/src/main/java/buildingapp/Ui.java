package buildingapp;

import com.formdev.flatlaf.icons.FlatSearchIcon;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.text.DecimalFormat;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JLayeredPane;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRootPane;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.ListSelectionModel;
import javax.swing.RowFilter;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;
import javax.swing.table.TableRowSorter;

public class Ui {

    public interface Refreshable {
        void refresh();
    }

    public interface Action {
        void run() throws Exception;
    }

    private static final DecimalFormat MONEY = new DecimalFormat("#,##0.00");

    public static synchronized String money(BigDecimal amount) {
        return MONEY.format(amount);
    }

    public static String count(int n, String word) {
        if (n == 0) {
            return "No " + word + "s yet";
        }
        return n + " " + word + (n == 1 ? "" : "s");
    }

    public static DefaultTableModel model(String... columns) {
        return new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int col) {
                return false;
            }

            @Override
            public Class<?> getColumnClass(int col) {
                for (int row = 0; row < getRowCount(); row++) {
                    Object value = getValueAt(row, col);
                    if (value != null) {
                        return value.getClass();
                    }
                }
                return Object.class;
            }
        };
    }

    public static JTable table(DefaultTableModel model, String emptyText, String... moneyColumns) {
        JTable table = new JTable(model) {
            @Override
            public boolean getScrollableTracksViewportWidth() {
                return getParent() == null || getPreferredSize().width <= getParent().getWidth();
            }

            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                if (getRowCount() == 0) {
                    boolean filteredOut = getModel().getRowCount() > 0;
                    String text = filteredOut ? "Nothing matches your search."
                            : String.valueOf(getClientProperty("emptyText"));
                    Graphics2D g2 = smooth(g);
                    g2.setFont(Theme.font(13));
                    g2.setColor(Theme.MUTED);
                    FontMetrics fm = g2.getFontMetrics();
                    g2.drawString(text, (getWidth() - fm.stringWidth(text)) / 2, 64);
                }
            }
        };
        table.putClientProperty("emptyText", emptyText);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setRowHeight(38);
        table.setShowGrid(false);
        table.setIntercellSpacing(new Dimension(0, 0));
        table.setFillsViewportHeight(true);
        table.setRowSorter(new TableRowSorter<>(model));
        table.getTableHeader().setReorderingAllowed(false);
        table.getTableHeader().setFont(Theme.bold(12));

        List<String> money = List.of(moneyColumns);
        for (int i = 0; i < table.getColumnCount(); i++) {
            TableColumn column = table.getColumnModel().getColumn(i);
            String name = model.getColumnName(i);
            boolean right = money.contains(name);
            column.setCellRenderer(new Cell(right, name.equals("Status")));
            column.setHeaderRenderer((t, value, selected, focused, row, col) -> {
                Component header = t.getTableHeader().getDefaultRenderer()
                        .getTableCellRendererComponent(t, value, selected, focused, row, col);
                ((JLabel) header).setHorizontalAlignment(right ? SwingConstants.RIGHT : SwingConstants.LEFT);
                return header;
            });
        }
        table.removeColumn(table.getColumnModel().getColumn(0));
        return table;
    }

    private static class Cell extends DefaultTableCellRenderer {
        private final boolean badgeColumn;
        private String badge;

        Cell(boolean rightAligned, boolean badgeColumn) {
            this.badgeColumn = badgeColumn;
            setHorizontalAlignment(rightAligned ? RIGHT : LEFT);
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                                                       boolean focused, int row, int col) {
            super.getTableCellRendererComponent(table, value, selected, false, row, col);
            setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 12));
            if (!selected) {
                setBackground(row % 2 == 0 ? Theme.SURFACE : Theme.STRIPE);
            }
            setForeground(value == null ? Theme.MUTED : Theme.TEXT);
            badge = null;
            if (value == null) {
                setText("\u2014");
            } else if (value instanceof BigDecimal) {
                setText(money((BigDecimal) value));
            } else if (badgeColumn) {
                badge = value.toString();
                setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 30));
            }
            return this;
        }

        @Override
        protected void paintComponent(Graphics g) {
            if (badge == null) {
                super.paintComponent(g);
                return;
            }
            g.setColor(getBackground());
            g.fillRect(0, 0, getWidth(), getHeight());
            Color text = Theme.DANGER;
            Color fill = Theme.DANGER_SOFT;
            if (badge.equals("Paid")) {
                text = Theme.ACCENT;
                fill = Theme.ACCENT_SOFT;
            } else if (badge.equals("Partial")) {
                text = Theme.WARNING;
                fill = Theme.WARNING_SOFT;
            }
            Graphics2D g2 = smooth(g);
            g2.setFont(Theme.bold(12));
            FontMetrics fm = g2.getFontMetrics();
            int w = fm.stringWidth(badge) + 20;
            int h = 22;
            int y = (getHeight() - h) / 2;
            g2.setColor(fill);
            g2.fillRoundRect(12, y, w, h, h, h);
            g2.setColor(text);
            g2.drawString(badge, 22, y + (h - fm.getHeight()) / 2 + fm.getAscent());
        }
    }

    public static void fill(JTable table, List<Object[]> rows) {
        DefaultTableModel model = (DefaultTableModel) table.getModel();
        Integer keep = selectedIdOrNull(table);
        table.putClientProperty("filling", true);
        model.setRowCount(0);
        table.clearSelection();
        table.getSelectionModel().setAnchorSelectionIndex(-1);
        table.getSelectionModel().setLeadSelectionIndex(-1);
        for (Object[] row : rows) {
            model.addRow(row);
        }
        for (int row = 0; keep != null && row < model.getRowCount(); row++) {
            if (keep.equals(model.getValueAt(row, 0))) {
                int viewRow = table.convertRowIndexToView(row);
                if (viewRow >= 0) {
                    table.setRowSelectionInterval(viewRow, viewRow);
                }
            }
        }
        table.putClientProperty("filling", null);
        fitColumns(table);
        Runnable onSelect = (Runnable) table.getClientProperty("onSelect");
        if (onSelect != null) {
            onSelect.run();
        }
        table.repaint();
    }

    private static void fitColumns(JTable table) {
        for (int col = 0; col < table.getColumnCount(); col++) {
            TableColumn column = table.getColumnModel().getColumn(col);
            Component header = column.getHeaderRenderer().getTableCellRendererComponent(
                    table, column.getHeaderValue(), false, false, -1, col);
            int width = header.getPreferredSize().width + 16;
            for (int row = 0; row < table.getRowCount(); row++) {
                Component cell = table.prepareRenderer(table.getCellRenderer(row, col), row, col);
                width = Math.max(width, cell.getPreferredSize().width);
            }
            column.setPreferredWidth(width + 2);
        }
    }

    public static void onSelect(JTable table, Runnable code) {
        table.putClientProperty("onSelect", code);
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && table.getClientProperty("filling") == null) {
                code.run();
            }
        });
    }

    public static int selectedRow(JTable table) {
        int viewRow = table.getSelectedRow();
        return viewRow < 0 ? -1 : table.convertRowIndexToModel(viewRow);
    }

    public static Integer selectedIdOrNull(JTable table) {
        int row = selectedRow(table);
        return row < 0 ? null : (Integer) table.getModel().getValueAt(row, 0);
    }

    public static JComponent search(JTable table, String placeholder) {
        JTextField box = new JTextField();
        box.putClientProperty("JTextField.placeholderText", placeholder);
        box.putClientProperty("JTextField.leadingIcon", new FlatSearchIcon());
        box.putClientProperty("JTextField.showClearButton", true);
        box.setPreferredSize(new Dimension(250, 36));

        java.util.Map<String,Integer> numeric = new java.util.LinkedHashMap<>();
        for (int i = 1; i < table.getModel().getColumnCount(); i++) {
            String col = table.getModel().getColumnName(i);
            if (List.of("Floor","Total","Paid amount","Due","Paid","Remaining").contains(col))
                numeric.put(col, i);
        }
        JComboBox<String> column = new JComboBox<>(numeric.keySet().toArray(new String[0]));
        JComboBox<String> op = new JComboBox<>(new String[]{">",">=","=","<","<=","!="});
        JTextField value = field("Value");
        value.setPreferredSize(new Dimension(100,36));
        value.putClientProperty("JTextField.showClearButton", true);
        value.setToolTipText("Clear to reset the numeric filter");
        Runnable apply = () -> {
            String text = box.getText().trim().toLowerCase();
            String input = value.getText().trim();
            boolean valid = input.isEmpty() || AMOUNT.matcher(input).matches();
            value.putClientProperty("JComponent.outline", valid ? null : "error");
            BigDecimal threshold = valid && !input.isEmpty() ? new BigDecimal(input.replace(",", "")) : null;
            Integer index = numeric.get(column.getSelectedItem());
            String comparison = (String) op.getSelectedItem();
            @SuppressWarnings("unchecked")
            TableRowSorter<DefaultTableModel> sorter = (TableRowSorter<DefaultTableModel>) table.getRowSorter();
            sorter.setRowFilter(text.isEmpty() && input.isEmpty() ? null : new RowFilter<DefaultTableModel, Integer>() {
                @Override
                public boolean include(Entry<? extends DefaultTableModel, ? extends Integer> row) {
                    if (!valid) return false;
                    if (threshold != null && index != null) {
                        int diff = new BigDecimal(row.getValue(index).toString()).compareTo(threshold);
                        boolean keep = switch(comparison) {
                            case ">" -> diff > 0;
                            case ">=" -> diff >= 0;
                            case "<" -> diff < 0;
                            case "<=" -> diff <= 0;
                            case "!=" -> diff != 0;
                            default -> diff == 0;
                        };
                        if (!keep) return false;
                    }
                    if (text.isEmpty()) return true;
                    for (int col = 1; col < row.getValueCount(); col++) {
                        if (matches(row.getValue(col), text)) {
                            return true;
                        }
                    }
                    return false;
                }
            });
            table.repaint();
        };
        onChange(box, apply);
        if (numeric.isEmpty()) return box;
        column.addActionListener(e -> apply.run());
        op.addActionListener(e -> apply.run());
        onChange(value, apply);
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        controls.setOpaque(false);
        controls.add(column);
        controls.add(op);
        controls.add(value);
        box.setPreferredSize(new Dimension(200,36));
        controls.add(box);
        return controls;
    }

    private static boolean matches(Object value, String text) {
        if (value == null) {
            return false;
        }
        return value.toString().toLowerCase().contains(text)
                || value instanceof BigDecimal && money((BigDecimal) value).contains(text);
    }

    public static JPanel filterChips(Consumer<String> onChoose) {
        JPanel chips = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        chips.setOpaque(false);
        ButtonGroup group = new ButtonGroup();
        for (String name : new String[]{"All", "Unpaid", "Partial", "Paid"}) {
            JToggleButton chip = new JToggleButton(name, name.equals("All"));
            chip.putClientProperty("JButton.buttonType", "roundRect");
            chip.putClientProperty("FlatLaf.style", "background: #FFFFFF; selectedBackground: #17332D;"
                    + "selectedForeground: #FFFFFF; margin: 4,14,4,14");
            chip.addActionListener(e -> onChoose.accept(name));
            group.add(chip);
            chips.add(chip);
        }
        return chips;
    }

    public static class Card extends JPanel {
        public Card() {
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = smooth(g);
            g2.setColor(Theme.SURFACE);
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 20, 20);
            g2.setColor(Theme.LINE);
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 20, 20);
        }
    }

    public static void page(JPanel page, String title, JLabel subtitle, JComponent search,
                            JComponent center, JComponent side) {
        JLabel titleLabel = new JLabel(title);
        titleLabel.setFont(Theme.title(24));
        subtitle.setForeground(Theme.MUTED);

        JPanel titles = new JPanel(new GridLayout(0, 1, 0, 2));
        titles.setOpaque(false);
        titles.add(titleLabel);
        titles.add(subtitle);

        JPanel searchHolder = new JPanel(new GridBagLayout());
        searchHolder.setOpaque(false);
        searchHolder.add(search);

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.add(titles, BorderLayout.WEST);
        header.add(searchHolder, BorderLayout.EAST);

        page.setLayout(new BorderLayout(16, 16));
        page.setBorder(BorderFactory.createEmptyBorder(22, 26, 24, 26));
        page.setBackground(Theme.BACKGROUND);
        page.add(header, BorderLayout.NORTH);
        page.add(center, BorderLayout.CENTER);
        page.add(side, BorderLayout.EAST);
    }

    public static JComponent tableCard(JTable table) {
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(Theme.SURFACE);
        Card card = new Card();
        card.setLayout(new BorderLayout());
        card.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        card.add(scroll);
        return card;
    }

    public static JPanel card(JLabel heading, Component... comps) {
        Card card = new Card();
        card.setLayout(new GridBagLayout());
        card.setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = 0;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        card.add(heading, c);
        for (Component comp : comps) {
            c.gridy++;
            c.insets = new Insets(comp instanceof JButton ? 10 : 12, 0, 0, 0);
            card.add(comp, c);
        }
        return card;
    }

    public static JLabel heading(String text) {
        JLabel label = new JLabel(text);
        label.setFont(Theme.title(16));
        return label;
    }

    public static JLabel muted(String text) {
        JLabel label = new JLabel(text);
        label.setForeground(Theme.MUTED);
        return label;
    }

    public static JPanel form(Object... pairs) {
        JPanel p = new JPanel(new GridBagLayout());
        p.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = 0;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        for (int i = 0; i < pairs.length; i += 2) {
            JLabel label = muted((String) pairs[i]);
            label.setFont(Theme.font(12));
            label.setLabelFor((Component) pairs[i + 1]);
            c.insets = new Insets(i == 0 ? 0 : 12, 0, 4, 0);
            p.add(label, c);
            c.gridy++;
            c.insets = new Insets(0, 0, 0, 0);
            p.add((Component) pairs[i + 1], c);
            c.gridy++;
        }
        return p;
    }

    public static JPanel row(Component... comps) {
        JPanel p = new JPanel(new GridLayout(1, 0, 8, 0));
        p.setOpaque(false);
        for (Component comp : comps) {
            p.add(comp);
        }
        return p;
    }

    public static JPanel lines(Component... comps) {
        JPanel p = new JPanel(new GridLayout(0, 1, 0, 4));
        p.setOpaque(false);
        for (Component comp : comps) {
            p.add(comp);
        }
        return p;
    }

    public static JComponent side(Component... cards) {
        JPanel stack = new JPanel(new GridBagLayout());
        stack.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = 0;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        for (Component card : cards) {
            stack.add(card, c);
            c.gridy++;
            c.insets = new Insets(14, 0, 0, 0);
        }
        JPanel column = new FullWidthPanel();
        column.add(stack, BorderLayout.NORTH);

        JScrollPane scroll = new JScrollPane(column,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        scroll.getVerticalScrollBar().putClientProperty("FlatLaf.style", "track: #F2F4F1");
        scroll.setPreferredSize(new Dimension(296, 0));
        return scroll;
    }

    private static class FullWidthPanel extends JPanel implements Scrollable {
        FullWidthPanel() {
            super(new BorderLayout());
            setOpaque(false);
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
            return 16;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
            return visible.height;
        }
    }

    public static JButton primary(String text) {
        JButton b = new JButton(text);
        b.setFont(Theme.bold(13));
        b.putClientProperty("FlatLaf.style", "background: #1F7A63; foreground: #FFFFFF;"
                + "hoverBackground: #1A6B57; pressedBackground: #155A49; focusedBackground: #1F7A63;"
                + "disabledBackground: #D5DDD8; disabledText: #8D9994; borderWidth: 0");
        return b;
    }

    public static JButton plain(String text) {
        return new JButton(text);
    }

    public static JButton danger(String text) {
        JButton b = new JButton(text);
        b.putClientProperty("FlatLaf.style", "foreground: #B23A2E; borderColor: #E3BDB8;"
                + "hoverBackground: #FDF1EF; hoverBorderColor: #B23A2E; pressedBackground: #FADFDB;"
                + "focusedBorderColor: #B23A2E");
        return b;
    }

    public static JTextField field(String hint) {
        JTextField f = new JTextField();
        f.putClientProperty("JTextField.placeholderText", hint);
        onChange(f, () -> f.putClientProperty("JComponent.outline", null));
        return f;
    }

    public static void enterClicks(JButton first, JButton second, JTextField... fields) {
        for (JTextField f : fields) {
            f.addActionListener(e -> (first.isVisible() ? first : second).doClick());
        }
    }

    public static void editMode(boolean editing, JButton addButton, JComponent... editControls) {
        addButton.setVisible(!editing);
        for (JComponent control : editControls) {
            control.setVisible(editing);
        }
    }

    public static void setItems(JComboBox<Item> combo, List<Item> items) {
        Item before = (Item) combo.getSelectedItem();
        combo.removeAllItems();
        for (Item item : items) {
            combo.addItem(item);
            if (before != null && before.id == item.id) {
                combo.setSelectedItem(item);
            }
        }
    }

    private static void onChange(JTextField field, Runnable code) {
        field.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                code.run();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                code.run();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                code.run();
            }
        });
    }

    public static String text(JTextField field, String name) {
        String v = field.getText().trim();
        if (v.isEmpty()) {
            throw invalid(field, name + " is required.");
        }
        return v;
    }

    public static String text(JTextField field, String name, int maxLength) {
        String v = text(field, name);
        if (v.length() > maxLength) {
            throw invalid(field, name + " can have at most " + maxLength + " characters.");
        }
        return v;
    }

    public static int wholeNumber(JTextField field, String name) {
        try {
            int n = Integer.parseInt(text(field, name));
            if (n < 0) {
                throw invalid(field, name + " cannot be negative.");
            }
            return n;
        } catch (NumberFormatException ex) {
            throw invalid(field, name + " must be a whole number, like 3.");
        }
    }

    private static final Pattern AMOUNT = Pattern.compile("(\\d+|\\d{1,3}(,\\d{3})+)(\\.\\d{1,2})?");
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("99999999.99");

    public static BigDecimal amount(JTextField field, String name) {
        BigDecimal amount = amountOrZero(field, name);
        if (amount.signum() == 0) {
            throw invalid(field, name + " must be greater than zero.");
        }
        return amount;
    }

    public static BigDecimal amountOrZero(JTextField field, String name) {
        String v = text(field, name);
        if (v.startsWith("-")) {
            throw invalid(field, name + " cannot be negative.");
        }
        if (!AMOUNT.matcher(v).matches()) {
            throw invalid(field, name + " must look like 250 or 1,250.50 (a dot, then at most two decimals).");
        }
        BigDecimal amount = new BigDecimal(v.replace(",", ""));
        if (amount.compareTo(MAX_AMOUNT) > 0) {
            throw invalid(field, name + " can be at most " + money(MAX_AMOUNT) + ".");
        }
        return amount;
    }

    public static LocalDate date(JTextField field, String name) {
        try {
            return LocalDate.parse(text(field, name));
        } catch (DateTimeParseException ex) {
            throw invalid(field, name + " must look like " + LocalDate.now() + " (year-month-day).");
        }
    }

    static IllegalArgumentException invalid(JTextField field, String message) {
        field.putClientProperty("JComponent.outline", "error");
        field.requestFocusInWindow();
        return new IllegalArgumentException(message);
    }

    public static void run(Component parent, Action action) {
        try {
            action.run();
        } catch (Exception ex) {
            error(parent, ex);
        }
    }

    public static void toast(Component parent, String text) {
        showToast(parent, text, Theme.SIDEBAR, 2600);
    }

    private static void showToast(Component parent, String text, Color background, int millis) {
        JRootPane root = parent == null ? null : SwingUtilities.getRootPane(parent);
        if (root == null) {
            return;
        }
        JLayeredPane layer = root.getLayeredPane();
        Object old = root.getClientProperty("toast");
        if (old != null) {
            layer.remove((Component) old);
        }
        JLabel toast = new JLabel(text) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = smooth(g);
                g2.setColor(background);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 16, 16);
                super.paintComponent(g);
            }
        };
        toast.setForeground(Color.WHITE);
        toast.setFont(Theme.bold(13));
        toast.setBorder(BorderFactory.createEmptyBorder(11, 18, 11, 18));
        Dimension size = toast.getPreferredSize();
        toast.setBounds((layer.getWidth() - size.width) / 2, layer.getHeight() - size.height - 26,
                size.width, size.height);
        layer.add(toast, JLayeredPane.POPUP_LAYER);
        layer.repaint();
        root.putClientProperty("toast", toast);

        Timer timer = new Timer(millis, e -> {
            layer.remove(toast);
            layer.repaint();
        });
        timer.setRepeats(false);
        timer.start();
    }

    public static boolean confirm(Component parent, String question, String detail, String actionText) {
        Object[] options = {actionText, "Cancel"};
        int answer = JOptionPane.showOptionDialog(parent, question + "\n" + detail, actionText,
                JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null, options, options[1]);
        return answer == 0;
    }

    public static void error(Component parent, Exception ex) {
        String msg;
        if (ex instanceof NumberFormatException) {
            msg = "Please enter a valid number.";
        } else if (ex instanceof DateTimeParseException) {
            msg = "Date must look like " + LocalDate.now() + " (year-month-day).";
        } else if (ex instanceof IllegalArgumentException) {
            msg = ex.getMessage();
        } else if (ex instanceof SQLException) {
            String state = String.valueOf(((SQLException) ex).getSQLState());
            if (state.startsWith("08")) {
                msg = "Cannot reach the database. Is PostgreSQL running on port 5432, and are the URL, "
                        + "user and password in Db.java correct?\n\n" + ex.getMessage();
            } else if (state.startsWith("28")) {
                msg = "Login failed. Check USER and PASSWORD in Db.java.\n\n" + ex.getMessage();
            } else if (state.startsWith("57")) {
                msg = "The connection to the database was lost. Please try again.";
            } else if (state.equals("3D000")) {
                msg = "This database does not exist. Check the name at the end of URL in Db.java.\n\n" + ex.getMessage();
            } else if (state.equals("42P01")) {
                msg = "The tables of this app are not in this database. Check the name at the end of URL in Db.java.\n\n"
                        + ex.getMessage();
            } else {
                msg = ruleMessage(state, String.valueOf(ex.getMessage()));
            }
        } else {
            msg = String.valueOf(ex.getMessage());
        }

        boolean inputMistake = ex instanceof IllegalArgumentException || ex instanceof DateTimeParseException;
        if (inputMistake && parent != null && SwingUtilities.getRootPane(parent) != null) {
            showToast(parent, msg, Theme.DANGER, 4200);
        } else {
            JOptionPane.showMessageDialog(parent, msg, "Something went wrong", JOptionPane.ERROR_MESSAGE);
        }
    }

    private static String ruleMessage(String state, String message) {
        if (message.contains("uq_apartment_number")) {
            return "There is already an apartment with this number.";
        } else if (message.contains("uq_payment_apartment_expense")) {
            return "This apartment already has a payment row for this expense. Click that row in the table to update it.";
        } else if (message.contains("fk_payment_apartment")) {
            return "This apartment still has payment rows. Delete them on the Payments screen first.";
        } else if (message.contains("fk_payment_expense")) {
            return "This expense still has payment rows. Delete them on the Payments screen first.";
        }
        switch (state) {
            case "23503": return "This row is still used by other data. Delete the related rows first.";
            case "23505": return "That value already exists.";
            case "23514": return "One of the values is not allowed.";
            case "22001": return "One of the texts is too long.";
            case "22003": return "One of the numbers is too large.";
            default: return message;
        }
    }

    public static Graphics2D smooth(Graphics g) {
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        return g2;
    }
}
