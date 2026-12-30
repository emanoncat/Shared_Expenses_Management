package buildingapp;

import java.util.List;
import java.util.Objects;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;

public class ApartmentPanel extends JPanel implements Ui.Refreshable {

    private final DefaultTableModel model = Ui.model("ID", "Apartment", "Floor");
    private final JTable table = Ui.table(model, "No apartments yet. Add the first one with the form on the right.");
    private final JLabel countLabel = new JLabel(" ");

    private final JLabel formTitle = Ui.heading("New apartment");
    private final JTextField numberField = Ui.field("e.g. 101");
    private final JTextField floorField = Ui.field("e.g. 1");
    private final JButton addBtn = Ui.primary("Add apartment");
    private final JButton saveBtn = Ui.primary("Save changes");
    private final JButton deleteBtn = Ui.danger("Delete");
    private final JButton cancelBtn = Ui.plain("Cancel");
    private final JPanel editRow = Ui.row(deleteBtn, cancelBtn);

    private Integer editingId;

    public ApartmentPanel() {
        Ui.page(this, "Apartments", countLabel, Ui.search(table, "Search apartments"),
                Ui.tableCard(table),
                Ui.side(Ui.card(formTitle,
                        Ui.form("Apartment number", numberField, "Floor", floorField),
                        addBtn, saveBtn, editRow)));

        Ui.onSelect(table, this::selectionChanged);
        Ui.enterClicks(addBtn, saveBtn, numberField, floorField);

        addBtn.addActionListener(e -> Ui.run(this, () -> {
            Dao.addApartment(Ui.text(numberField, "Apartment number", 10), Ui.wholeNumber(floorField, "Floor"));
            clearFields();
            refresh();
            Ui.toast(this, "Apartment added");
            numberField.requestFocusInWindow();
        }));

        saveBtn.addActionListener(e -> Ui.run(this, () -> {
            Dao.updateApartment(editingId, Ui.text(numberField, "Apartment number", 10),
                    Ui.wholeNumber(floorField, "Floor"));
            refresh();
            showMode();
            Ui.toast(this, "Changes saved");
        }));

        deleteBtn.addActionListener(e -> Ui.run(this, () -> {
            List<String> residents = Dao.residentNames(editingId);
            String warning = residents.isEmpty() ? ""
                    : "This also deletes " + (residents.size() == 1 ? "its resident" : "its " + residents.size()
                    + " residents") + ": " + String.join(", ", residents) + ".\n";
            if (Ui.confirm(this, "Delete apartment " + model.getValueAt(Ui.selectedRow(table), 1) + "?",
                    warning + "This cannot be undone.", "Delete apartment")) {
                Dao.deleteApartment(editingId);
                refresh();
                Ui.toast(this, "Apartment deleted");
            }
        }));

        cancelBtn.addActionListener(e -> table.clearSelection());

        showMode();
        refresh();
    }

    private void selectionChanged() {
        Integer id = Ui.selectedIdOrNull(table);
        if (Objects.equals(id, editingId)) {
            return;
        }
        editingId = id;
        if (id == null) {
            clearFields();
        } else {
            int row = Ui.selectedRow(table);
            numberField.setText(String.valueOf(model.getValueAt(row, 1)));
            floorField.setText(String.valueOf(model.getValueAt(row, 2)));
        }
        showMode();
    }

    private void showMode() {
        boolean editing = editingId != null;
        formTitle.setText(editing ? "Edit apartment " + numberField.getText() : "New apartment");
        Ui.editMode(editing, addBtn, saveBtn, editRow);
    }

    private void clearFields() {
        numberField.setText("");
        floorField.setText("");
    }

    @Override
    public void refresh() {
        Ui.run(this, () -> {
            Ui.fill(table, Dao.apartments());
            countLabel.setText(Ui.count(model.getRowCount(), "apartment"));
        });
    }
}
