package buildingapp;

import java.util.Objects;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;

public class ResidentPanel extends JPanel implements Ui.Refreshable {

    private final DefaultTableModel model = Ui.model("ID", "Name", "Phone", "Apartment");
    private final JTable table = Ui.table(model, "No residents yet. Add the first one with the form on the right.");
    private final JLabel countLabel = new JLabel(" ");

    private final JLabel formTitle = Ui.heading("New resident");
    private final JTextField nameField = Ui.field("Full name");
    private final JTextField phoneField = Ui.field("e.g. 0599 123 456");
    private final JComboBox<Item> apartmentCombo = new JComboBox<>();
    private final JButton addBtn = Ui.primary("Add resident");
    private final JButton saveBtn = Ui.primary("Save changes");
    private final JButton deleteBtn = Ui.danger("Delete");
    private final JButton cancelBtn = Ui.plain("Cancel");
    private final JPanel editRow = Ui.row(deleteBtn, cancelBtn);

    private Integer editingId;

    public ResidentPanel() {
        Ui.page(this, "Residents", countLabel, Ui.search(table, "Search residents"),
                Ui.tableCard(table),
                Ui.side(Ui.card(formTitle,
                        Ui.form("Name", nameField, "Phone", phoneField, "Apartment", apartmentCombo),
                        addBtn, saveBtn, editRow)));

        Ui.onSelect(table, this::selectionChanged);
        Ui.enterClicks(addBtn, saveBtn, nameField, phoneField);

        addBtn.addActionListener(e -> Ui.run(this, () -> {
            Dao.addResident(Ui.text(nameField, "Name", 100), Ui.text(phoneField, "Phone", 20), selectedApartmentId());
            clearFields();
            refresh();
            Ui.toast(this, "Resident added");
            nameField.requestFocusInWindow();
        }));

        saveBtn.addActionListener(e -> Ui.run(this, () -> {
            Dao.updateResident(editingId, Ui.text(nameField, "Name", 100), Ui.text(phoneField, "Phone", 20),
                    selectedApartmentId());
            refresh();
            showMode();
            Ui.toast(this, "Changes saved");
        }));

        deleteBtn.addActionListener(e -> Ui.run(this, () -> {
            if (Ui.confirm(this, "Delete " + nameField.getText() + "?",
                    "This cannot be undone.", "Delete resident")) {
                Dao.deleteResident(editingId);
                refresh();
                Ui.toast(this, "Resident deleted");
            }
        }));

        cancelBtn.addActionListener(e -> table.clearSelection());

        showMode();
        refresh();
    }

    private int selectedApartmentId() {
        Item item = (Item) apartmentCombo.getSelectedItem();
        if (item == null) {
            throw new IllegalArgumentException("Create an apartment first, on the Apartments screen.");
        }
        return item.id;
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
            nameField.setText(String.valueOf(model.getValueAt(row, 1)));
            phoneField.setText(String.valueOf(model.getValueAt(row, 2)));
            String apartment = String.valueOf(model.getValueAt(row, 3));
            for (int i = 0; i < apartmentCombo.getItemCount(); i++) {
                if (apartmentCombo.getItemAt(i).label.equals(apartment)) {
                    apartmentCombo.setSelectedIndex(i);
                }
            }
        }
        showMode();
    }

    private void showMode() {
        boolean editing = editingId != null;
        formTitle.setText(editing ? "Edit resident" : "New resident");
        Ui.editMode(editing, addBtn, saveBtn, editRow);
    }

    private void clearFields() {
        nameField.setText("");
        phoneField.setText("");
    }

    @Override
    public void refresh() {
        Ui.run(this, () -> {
            Ui.setItems(apartmentCombo, Dao.apartmentItems());
            Ui.fill(table, Dao.residents());
            countLabel.setText(Ui.count(model.getRowCount(), "resident"));
        });
    }
}
