package buildingapp;

import java.awt.BorderLayout;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;

public class ExpensePanel extends JPanel implements Ui.Refreshable {

    private final DefaultTableModel model = 
            Ui.model("ID", "Expense", "Total", "Paid amount", "Status", "Date", "Description");
    private final JTable table = Ui.table(model,
            "", "Total", "Paid amount");
    private final JLabel countLabel = new JLabel(" ");
    private final CollectedBar collectedBar = new CollectedBar();
    private BigDecimal[] summary = {BigDecimal.ZERO, BigDecimal.ZERO};
    private String filter = "All";

    private final JLabel formTitle = Ui.heading("New shared expense");
    private final JTextField nameField = Ui.field("e.g. Elevator maintenance");
    private final JTextField totalField = Ui.field("e.g. 1200.00");
    private final JTextField dateField = Ui.field("year-month-day");
    private final JTextField descField = Ui.field("Optional");
    private final JButton addBtn = Ui.primary("Add expense");
    private final JButton saveBtn = Ui.primary("Save changes");
    private final JButton splitBtn = Ui.plain("Split between apartments");
    private final JButton deleteBtn = Ui.danger("Delete");
    private final JButton cancelBtn = Ui.plain("Cancel");
    private final JPanel editRow = Ui.row(deleteBtn, cancelBtn);

    private Integer editingId;

    public ExpensePanel() {
        splitBtn.setToolTipText("Creates one payment row per apartment, each for an equal share");

        Ui.Card bar = new Ui.Card();
        bar.setLayout(new BorderLayout());
        bar.setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));
        bar.add(collectedBar);

        JPanel top = new JPanel(new BorderLayout(0, 14));
        top.setOpaque(false);
        top.add(bar, BorderLayout.NORTH);
        top.add(Ui.filterChips(name -> {
            filter = name;
            refresh();
        }), BorderLayout.SOUTH);

        JPanel center = new JPanel(new BorderLayout(0, 10));
        center.setOpaque(false);
        center.add(top, BorderLayout.NORTH);
        center.add(Ui.tableCard(table), BorderLayout.CENTER);

        Ui.page(this, "Shared expenses", countLabel, Ui.search(table, "Search expenses"),
                center,
                Ui.side(Ui.card(formTitle,
                        Ui.form("Name", nameField, "Total amount", totalField,
                                "Date", dateField, "Description", descField),
                        addBtn, saveBtn, splitBtn, editRow)));

        Ui.onSelect(table, this::selectionChanged);
        Ui.enterClicks(addBtn, saveBtn, nameField, totalField, dateField, descField);

        addBtn.addActionListener(e -> Ui.run(this, () -> {
            Dao.addExpense(Ui.text(nameField, "Name", 100), Ui.amount(totalField, "Total amount"),
                    Ui.date(dateField, "Date"), description());
            clearFields();
            refresh();
            Ui.toast(this, "Expense added");
            nameField.requestFocusInWindow();
        }));

        saveBtn.addActionListener(e -> Ui.run(this, () -> {
            if (save()) {
                refresh();
                Ui.toast(this, "Changes saved");
            }
        }));

        splitBtn.addActionListener(e -> Ui.run(this, () -> {
            if (hasUnsavedChanges()) {
                throw new IllegalArgumentException("Save your changes first, then split the expense.");
            }
            if (Ui.confirm(this, "Split \"" + nameField.getText() + "\" equally between all apartments?",
                    "This creates one payment row per apartment.", "Split expense")) {
                int n = Dao.generatePayments(editingId);
                Ui.toast(this, "Created " + n + " payment rows. Open Payments to see them.");
            }
        }));

        deleteBtn.addActionListener(e -> Ui.run(this, () -> {
            if (Ui.confirm(this, "Delete \"" + nameField.getText() + "\"?",
                    "This cannot be undone.", "Delete expense")) {
                Dao.deleteExpense(editingId);
                refresh();
                Ui.toast(this, "Expense deleted");
            }
        }));

        cancelBtn.addActionListener(e -> table.clearSelection());

        clearFields();
        showMode();
        refresh();
    }

    private boolean save() throws Exception {
        String name = Ui.text(nameField, "Name", 100);
        BigDecimal total = Ui.amount(totalField, "Total amount");
        LocalDate date = Ui.date(dateField, "Date");
        String description = description();

        BigDecimal oldTotal = (BigDecimal) model.getValueAt(Ui.selectedRow(table), 2);
        BigDecimal paid = (BigDecimal) model.getValueAt(Ui.selectedRow(table), 3);
        if (total.compareTo(paid) < 0) {
            throw Ui.invalid(totalField, "The total cannot be less than the " + Ui.money(paid) + " already paid.");
        }
        int rows = Dao.paymentCount(editingId);
        if (rows > 0 && total.compareTo(oldTotal) != 0) {
            String question = "Change the total from " + Ui.money(oldTotal) + " to " + Ui.money(total) + "?";
            if (Dao.billedTotal(editingId).compareTo(oldTotal) == 0) {
                if (!Ui.confirm(this, question, "The new total is shared equally between the " + rows
                        + " existing payment rows.\nMoney already received is kept.", "Update expense and payments")) {
                    return false;
                }
                Dao.updateExpenseAndPayments(editingId, name, total, date, description);
                return true;
            }
            if (!Ui.confirm(this, question, "The payment rows of this expense do not add up to its total,\n"
                    + "so they will NOT be changed. Check them on the Payments screen.", "Change only the expense")) {
                return false;
            }
        }
        Dao.updateExpense(editingId, name, total, date, description);
        return true;
    }

    private boolean hasUnsavedChanges() {
        int row = Ui.selectedRow(table);
        return !nameField.getText().trim().equals(model.getValueAt(row, 1))
                || Ui.amount(totalField, "Total amount").compareTo((BigDecimal) model.getValueAt(row, 2)) != 0
                || !dateField.getText().trim().equals(String.valueOf(model.getValueAt(row, 5)))
                || !Objects.equals(description(), model.getValueAt(row, 6));
    }

    private String description() {
        String d = descField.getText().trim();
        if (d.length() > 255) {
            throw Ui.invalid(descField, "Description can have at most 255 characters.");
        }
        return d.isEmpty() ? null : d;
    }

    private void selectionChanged() {
        updateBar();
        Integer id = Ui.selectedIdOrNull(table);
        if (Objects.equals(id, editingId)) {
            return;
        }
        editingId = id;
        if (id == null) {
            clearFields();
        } else {
            int row = Ui.selectedRow(table);
            nameField.setText(String.valueOf(model.getValueAt(row, 1)));
            totalField.setText(String.valueOf(model.getValueAt(row, 2)));
            dateField.setText(String.valueOf(model.getValueAt(row, 5)));
            Object d = model.getValueAt(row, 6);
            descField.setText(d == null ? "" : d.toString());
        }
        showMode();
    }

    private void updateBar() {
        int row = Ui.selectedRow(table);
        if (row < 0) {
            collectedBar.show("all expenses", summary[0], summary[1]);
        } else {
            collectedBar.show(String.valueOf(model.getValueAt(row, 1)),
                    (BigDecimal) model.getValueAt(row, 2), (BigDecimal) model.getValueAt(row, 3));
        }
    }

    private void showMode() {
        boolean editing = editingId != null;
        formTitle.setText(editing ? "Edit expense" : "New shared expense");
        Ui.editMode(editing, addBtn, saveBtn, splitBtn, editRow);
    }

    private void clearFields() {
        nameField.setText("");
        totalField.setText("");
        dateField.setText(LocalDate.now().toString());
        descField.setText("");
    }

    @Override
    public void refresh() {
        Ui.run(this, () -> {
            summary = Dao.expenseSummary();
            table.putClientProperty("emptyText", filter.equals("All")
                    ? "No shared expenses yet. Add the first one with the form on the right."
                    : "No " + filter.toLowerCase() + " expenses.");
            Ui.fill(table, Dao.expenses(filter));
            countLabel.setText(filter.equals("All") ? Ui.count(model.getRowCount(), "expense")
                    : model.getRowCount() + " " + filter.toLowerCase());
        });
    }
}
