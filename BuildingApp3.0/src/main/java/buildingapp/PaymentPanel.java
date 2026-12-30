package buildingapp;

import java.awt.BorderLayout;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;

public class PaymentPanel extends JPanel implements Ui.Refreshable {

    private final DefaultTableModel model =
            Ui.model("ID", "Apartment", "Expense", "Due", "Paid", "Remaining", "Last paid", "Status");
    private final JTable table = Ui.table(model, "", "Due", "Paid", "Remaining");
    private final JLabel countLabel = new JLabel(" ");
    private final CollectedBar collectedBar = new CollectedBar();
    private String filter = "All";

    private static final Item ALL_APARTMENTS = new Item(Integer.MIN_VALUE, "All apartments");
    private final JComboBox<Item> apartmentFilter = new JComboBox<>();
    private boolean loading;

    private final JLabel selectedTitle = new JLabel();
    private final JLabel selectedExpense = Ui.muted(" ");
    private final JLabel selectedOwed = new JLabel(" ");
    private final JTextField receivedField = Ui.field("Amount received");
    private final JButton fullBtn = Ui.plain("Fill in the full amount");
    private final JButton recordBtn = Ui.primary("Record payment");
    private final JButton deleteBtn = Ui.danger("Delete this row");

    private final JComboBox<Item> apartmentCombo = new JComboBox<>();
    private final JComboBox<Item> expenseCombo = new JComboBox<>();
    private final JTextField dueField = Ui.field("e.g. 200.00");
    private final JButton addBtn = Ui.plain("Add payment row");
    private final JLabel formTitle = Ui.heading("New payment row");
    private final JPanel newForm = Ui.form("Apartment", apartmentCombo, "Expense", expenseCombo, "Amount due", dueField);

    private final JTextField editDueField = Ui.field("e.g. 200.00");
    private final JTextField editPaidField = Ui.field("e.g. 150.00");
    private final JTextField editDateField = Ui.field("year-month-day, empty = today");
    private final JButton saveBtn = Ui.primary("Save changes");
    private final JButton cancelBtn = Ui.plain("Cancel");
    private final JPanel editForm = Ui.form("Amount due", editDueField, "Amount paid", editPaidField,
            "Last paid", editDateField);
    private List<Object> loadedValues;

    private Integer selectedId;

    public PaymentPanel() {
        Ui.Card bar = new Ui.Card();
        bar.setLayout(new BorderLayout());
        bar.setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));
        bar.add(collectedBar);

        apartmentFilter.setToolTipText("Show the payments of one apartment");
        apartmentFilter.addActionListener(e -> {
            if (!loading) {
                refresh();
            }
        });
        JPanel filters = new JPanel(new BorderLayout(8, 0));
        filters.setOpaque(false);
        filters.add(Ui.filterChips(name -> {
            filter = name;
            refresh();
        }), BorderLayout.WEST);
        filters.add(apartmentFilter, BorderLayout.EAST);

        JPanel top = new JPanel(new BorderLayout(0, 14));
        top.setOpaque(false);
        top.add(bar, BorderLayout.NORTH);
        top.add(filters, BorderLayout.SOUTH);

        JPanel center = new JPanel(new BorderLayout(0, 10));
        center.setOpaque(false);
        center.add(top, BorderLayout.NORTH);
        center.add(Ui.tableCard(table), BorderLayout.CENTER);

        selectedTitle.setFont(Theme.bold(14));
        selectedOwed.setFont(Theme.bold(13));
        Ui.page(this, "Payments", countLabel, Ui.search(table, "Search payments"), center,
                Ui.side(
                        Ui.card(Ui.heading("Money received"),
                                Ui.lines(selectedTitle, selectedExpense, selectedOwed),
                                receivedField, fullBtn, recordBtn, deleteBtn),
                        Ui.card(formTitle, newForm, editForm, addBtn, saveBtn, cancelBtn)));

        Ui.onSelect(table, this::selectionChanged);
        receivedField.addActionListener(e -> recordBtn.doClick());
        dueField.addActionListener(e -> addBtn.doClick());
        Ui.enterClicks(addBtn, saveBtn, editDueField, editPaidField, editDateField);
        cancelBtn.addActionListener(e -> table.clearSelection());

        saveBtn.addActionListener(e -> Ui.run(this, () -> {
            BigDecimal due = Ui.amount(editDueField, "Amount due");
            BigDecimal paid = Ui.amountOrZero(editPaidField, "Amount paid");
            if (paid.compareTo(due) > 0) {
                throw Ui.invalid(editPaidField, "Amount paid cannot be more than the amount due.");
            }
            LocalDate date = editDateField.getText().trim().isEmpty() ? null : Ui.date(editDateField, "Last paid");
            Dao.updatePayment(selectedId, due, paid, date, loadedValues);
            refresh();
            Ui.toast(this, "Payment updated");
        }));

        fullBtn.addActionListener(e -> {
            receivedField.setText(remaining().toPlainString());
            receivedField.requestFocusInWindow();
        });

        recordBtn.addActionListener(e -> Ui.run(this, () -> {
            BigDecimal amount = Ui.amount(receivedField, "Amount received");
            Dao.recordPayment(selectedId, amount);
            receivedField.setText("");
            refresh();
            Ui.toast(this, "Recorded " + Ui.money(amount));
        }));

        deleteBtn.addActionListener(e -> Ui.run(this, () -> {
            if (Ui.confirm(this, "Delete this payment row?",
                    selectedTitle.getText() + ", " + selectedExpense.getText() + ".\n" + paidWarning()
                            + "This cannot be undone.",
                    "Delete row")) {
                Dao.deletePayment(selectedId, loadedValues);
                refresh();
                Ui.toast(this, "Payment row deleted");
            }
        }));

        addBtn.addActionListener(e -> Ui.run(this, () -> {
            Item apt = (Item) apartmentCombo.getSelectedItem();
            Item exp = (Item) expenseCombo.getSelectedItem();
            if (apt == null) {
                throw new IllegalArgumentException("Create an apartment first, on the Apartments screen.");
            }
            if (exp == null) {
                throw new IllegalArgumentException("No unassigned charges remain. Select an existing payment row to record money received.");
            }
            Dao.addPayment(apt.id, exp.id, Ui.amount(dueField, "Amount due"));
            dueField.setText("");
            refresh();
            Ui.toast(this, "Payment row added");
        }));

        refresh();
    }

    private void loadEditForm() {
        boolean editing = selectedId != null;
        formTitle.setText(editing ? "Update payment" : "New payment row");
        newForm.setVisible(!editing);
        Ui.editMode(editing, addBtn, editForm, saveBtn, cancelBtn);
        if (!editing) {
            loadedValues = null;
            return;
        }
        int row = Ui.selectedRow(table);
        List<Object> values = Arrays.asList(selectedId, model.getValueAt(row, 3), model.getValueAt(row, 4),
                model.getValueAt(row, 6));
        if (!values.equals(loadedValues)) {
            loadedValues = values;
            editDueField.setText(String.valueOf(values.get(1)));
            editPaidField.setText(String.valueOf(values.get(2)));
            editDateField.setText(values.get(3) == null ? "" : values.get(3).toString());
        }
    }

    private String paidWarning() {
        BigDecimal paid = (BigDecimal) model.getValueAt(Ui.selectedRow(table), 4);
        return paid.signum() == 0 ? ""
                : "The paid amount of the expense goes down by " + Ui.money(paid) + ".\n";
    }

    private BigDecimal remaining() {
        return (BigDecimal) model.getValueAt(Ui.selectedRow(table), 5);
    }

    private void selectionChanged() {
        Integer id = Ui.selectedIdOrNull(table);
        if (!Objects.equals(id, selectedId)) {
            receivedField.setText("");
        }
        selectedId = id;

        boolean selected = id != null;
        boolean owes = selected && remaining().signum() > 0;
        if (!selected) {
            selectedTitle.setText("No row selected");
            selectedExpense.setText("Click a row in the table first.");
        } else {
            int row = Ui.selectedRow(table);
            selectedTitle.setText("Apartment " + model.getValueAt(row, 1));
            selectedExpense.setText(String.valueOf(model.getValueAt(row, 2)));
            selectedOwed.setText(owes ? Ui.money(remaining()) + " still owed" : "Fully paid");
            selectedOwed.setForeground(owes ? Theme.DANGER : Theme.ACCENT);
        }
        selectedTitle.setForeground(selected ? Theme.TEXT : Theme.MUTED);
        selectedOwed.setVisible(selected);
        receivedField.setEnabled(owes);
        recordBtn.setEnabled(owes);
        fullBtn.setVisible(owes);
        deleteBtn.setVisible(selected);
        loadEditForm();
    }

    @Override
    public void refresh() {
        Ui.run(this, () -> {
            List<Object[]> apartments = Dao.apartments();
            List<Item> filterItems = new ArrayList<>();
            filterItems.add(ALL_APARTMENTS);
            for (Object[] a : apartments) {
                filterItems.add(new Item((Integer) a[0], a[1] + " (ID " + a[0] + ")"));
            }
            loading = true;
            try {
                Ui.setItems(apartmentFilter, filterItems);
            } finally {
                loading = false;
            }
            Item chosen = (Item) apartmentFilter.getSelectedItem();
            Integer apartmentId = chosen.id == ALL_APARTMENTS.id ? null : chosen.id;

            Ui.setItems(apartmentCombo, Dao.apartmentItems());
            Ui.setItems(expenseCombo, Dao.openExpenseItems());

            table.putClientProperty("emptyText", apartmentId != null
                    ? "No " + (filter.equals("All") ? "" : filter.toLowerCase() + " ") + "payments for this apartment."
                    : filter.equals("All")
                    ? "No payment rows yet. Split an expense on the Expenses screen, or add a row on the right."
                    : "No " + filter.toLowerCase() + " payments.");
            BigDecimal[] s = Dao.paymentSummary(apartmentId);
            collectedBar.show(apartmentId == null ? "all apartments" : "apartment " + chosen.label, s[0], s[1]);
            Ui.fill(table, Dao.payments(filter, apartmentId));
            countLabel.setText(filter.equals("All") ? Ui.count(model.getRowCount(), "payment row")
                    : model.getRowCount() + " " + filter.toLowerCase());
        });
    }
}
