package buildingapp;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Dao {

    static List<Object[]> query(String sql, Object... params) throws SQLException {
        try (PreparedStatement ps = Db.get().prepareStatement(sql)) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                int cols = rs.getMetaData().getColumnCount();
                List<Object[]> rows = new ArrayList<>();
                while (rs.next()) {
                    Object[] row = new Object[cols];
                    for (int i = 0; i < cols; i++) {
                        row[i] = rs.getObject(i + 1);
                    }
                    rows.add(row);
                }
                return rows;
            }
        }
    }

    static int update(String sql, Object... params) throws SQLException {
        try (PreparedStatement ps = Db.get().prepareStatement(sql)) {
            bind(ps, params);
            return ps.executeUpdate();
        }
    }

    private static void bind(PreparedStatement ps, Object[] params) throws SQLException {
        for (int i = 0; i < params.length; i++) {
            ps.setObject(i + 1, params[i]);
        }
    }

    static int nextId(String table, String idColumn) throws SQLException {
        Object v = query("SELECT COALESCE(MAX(" + idColumn + "), 0) + 1 FROM " + table).get(0)[0];
        return ((Number) v).intValue();
    }

    private interface Work<T> {
        T run() throws SQLException;
    }

    private static <T> T transaction(Work<T> work) throws SQLException {
        Connection c = Db.get();
        boolean oldAutoCommit = c.getAutoCommit();
        c.setAutoCommit(false);
        try {
            // Serialize short billing writes, including MAX+1 payment IDs and split batches.
            // Readers can still run. Always acquire this lock before reading balances.
            try (var st = c.createStatement()) {
                st.execute("LOCK TABLE payment IN SHARE ROW EXCLUSIVE MODE");
            }
            T result = work.run();
            c.commit();
            return result;
        } catch (SQLException | RuntimeException ex) {
            c.rollback();
            throw ex;
        } finally {
            c.setAutoCommit(oldAutoCommit);
        }
    }

    public static List<Object[]> apartments() throws SQLException {
        return query("SELECT apartment_id, apartment_number, floor_number FROM apartment ORDER BY apartment_number");
    }

    public static void addApartment(String number, int floor) throws SQLException {
        update("INSERT INTO apartment (apartment_id, apartment_number, floor_number) VALUES (?, ?, ?)",
                nextId("apartment", "apartment_id"), number, floor);
    }

    public static void updateApartment(int id, String number, int floor) throws SQLException {
        update("UPDATE apartment SET apartment_number = ?, floor_number = ? WHERE apartment_id = ?", number, floor, id);
    }

    public static void deleteApartment(int id) throws SQLException {
        update("DELETE FROM apartment WHERE apartment_id = ?", id);
    }

    public static List<Item> apartmentItems() throws SQLException {
        List<Item> items = new ArrayList<>();
        for (Object[] r : apartments()) {
            items.add(new Item((Integer) r[0], (String) r[1]));
        }
        return items;
    }

    public static List<String> residentNames(int apartmentId) throws SQLException {
        List<String> names = new ArrayList<>();
        for (Object[] r : query("SELECT resident_name FROM resident WHERE apartment_id = ? ORDER BY resident_name",
                apartmentId)) {
            names.add((String) r[0]);
        }
        return names;
    }

    public static List<Object[]> residents() throws SQLException {
        return query("SELECT r.resident_id, r.resident_name, r.phone_number, a.apartment_number "
                + "FROM resident r JOIN apartment a ON a.apartment_id = r.apartment_id "
                + "ORDER BY r.resident_name");
    }

    private static void checkPhone(String phone) {
        if (phone == null || phone.length() > 20
                || !phone.matches("\\+?(?:[0-9]|\\([0-9]+\\))(?:[ -]?(?:[0-9]|\\([0-9]+\\)))*")
                || !phone.replaceAll("[^0-9]", "").matches("[0-9]{7,15}")) {
            throw new IllegalArgumentException("Enter 7 to 15 digits. Spaces, hyphens, parentheses and a leading + are allowed.");
        }
    }

    public static void addResident(String name, String phone, int apartmentId) throws SQLException {
        checkPhone(phone);
        update("INSERT INTO resident (resident_id, resident_name, phone_number, apartment_id) VALUES (?, ?, ?, ?)",
                nextId("resident", "resident_id"), name, phone, apartmentId);
    }

    public static void updateResident(int id, String name, String phone, int apartmentId) throws SQLException {
        checkPhone(phone);
        update("UPDATE resident SET resident_name = ?, phone_number = ?, apartment_id = ? WHERE resident_id = ?",
                name, phone, apartmentId, id);
    }

    public static void deleteResident(int id) throws SQLException {
        update("DELETE FROM resident WHERE resident_id = ?", id);
    }

    public static List<Object[]> expenses(String status) throws SQLException {
        List<Object[]> rows = query("SELECT expense_id, expense_name, total_amount, paid_amount, "
                + "CASE WHEN paid_amount >= total_amount THEN 'Paid' WHEN paid_amount > 0 THEN 'Partial' "
                + "ELSE 'Unpaid' END AS status, expense_date, description "
                + "FROM (SELECT e.*, (SELECT COALESCE(SUM(p.amount_paid), 0) FROM payment p "
                + "WHERE p.expense_id = e.expense_id) AS paid_amount FROM shared_expense e) AS x "
                + "ORDER BY expense_date DESC, expense_id DESC");
        if (!"All".equals(status)) {
            rows.removeIf(row -> !status.equals(row[4]));
        }
        return rows;
    }

    public static BigDecimal[] expenseSummary() throws SQLException {
        Object[] r = query("SELECT (SELECT COALESCE(SUM(total_amount), 0) FROM shared_expense), "
                + "(SELECT COALESCE(SUM(amount_paid), 0) FROM payment)").get(0);
        return new BigDecimal[]{(BigDecimal) r[0], (BigDecimal) r[1]};
    }

    private static BigDecimal expenseRemaining(int expenseId) throws SQLException {
        List<Object[]> r = query("SELECT e.total_amount - (SELECT COALESCE(SUM(p.amount_paid), 0) FROM payment p "
                + "WHERE p.expense_id = e.expense_id) FROM shared_expense e WHERE e.expense_id = ?", expenseId);
        if (r.isEmpty()) {
            throw new SQLException("Expense not found.");
        }
        return (BigDecimal) r.get(0)[0];
    }

    public static void addExpense(String name, BigDecimal total, LocalDate date, String description) throws SQLException {
        update("INSERT INTO shared_expense (expense_id, expense_name, total_amount, expense_date, description) "
                + "VALUES (?, ?, ?, ?, ?)",
                nextId("shared_expense", "expense_id"), name, total, date, description);
    }

    public static void updateExpense(int id, String name, BigDecimal total, LocalDate date, String description) throws SQLException {
        transaction(() -> {
            if (total.compareTo(billedTotal(id)) < 0)
                throw new SQLException("The new total is below the charges already assigned. Review the payment rows first.");
            writeExpense(id, name, total, date, description);
            return null;
        });
    }

    private static void writeExpense(int id, String name, BigDecimal total, LocalDate date, String description) throws SQLException {
        update("UPDATE shared_expense SET expense_name = ?, total_amount = ?, expense_date = ?, description = ? "
                + "WHERE expense_id = ?", name, total, date, description, id);
    }

    public static void deleteExpense(int id) throws SQLException {
        update("DELETE FROM shared_expense WHERE expense_id = ?", id);
    }

    public static List<Item> openExpenseItems() throws SQLException {
        List<Item> items = new ArrayList<>();
        for (Object[] r : query("SELECT e.expense_id, e.expense_name, e.expense_date FROM shared_expense e "
                + "LEFT JOIN payment p ON p.expense_id=e.expense_id GROUP BY e.expense_id "
                + "HAVING COALESCE(SUM(p.amount_due),0) < e.total_amount ORDER BY e.expense_date DESC, e.expense_id DESC")) {
            items.add(new Item((Integer) r[0], r[1] + " (" + r[2] + ")"));
        }
        return items;
    }

    public static int generatePayments(int expenseId) throws SQLException {
        return transaction(() -> {
            List<Object[]> exp = query("SELECT total_amount FROM shared_expense WHERE expense_id = ?", expenseId);
            if (exp.isEmpty()) {
                throw new SQLException("Expense not found.");
            }
            if (paymentCount(expenseId) > 0) {
                throw new SQLException("Payments were already generated for this expense.");
            }

            List<Object[]> apartments = query("SELECT apartment_id FROM apartment ORDER BY apartment_id");
            if (apartments.isEmpty()) {
                throw new SQLException("There are no apartments to charge.");
            }

            List<BigDecimal> shares = equalShares((BigDecimal) exp.get(0)[0], apartments.size());
            int firstId = nextId("payment", "payment_id");
            for (int i = 0; i < shares.size(); i++) {
                update("INSERT INTO payment (payment_id, apartment_id, expense_id, amount_due) VALUES (?, ?, ?, ?)",
                        firstId + i, apartments.get(i)[0], expenseId, shares.get(i));
            }
            return shares.size();
        });
    }

    public static void updateExpenseAndPayments(int id, String name, BigDecimal total, LocalDate date,
                                                String description) throws SQLException {
        transaction(() -> {
            BigDecimal previous = expenseTotal(id);
            if (previous.compareTo(billedTotal(id)) != 0)
                throw new SQLException("Charges changed. Refresh before recalculating the shares.");
            writeExpense(id, name, total, date, description);
            List<Object[]> rows = query("SELECT p.payment_id, p.amount_paid, a.apartment_number "
                    + "FROM payment p JOIN apartment a ON a.apartment_id = p.apartment_id "
                    + "WHERE p.expense_id = ? ORDER BY a.apartment_id", id);
            List<BigDecimal> shares = equalShares(total, rows.size());
            for (int i = 0; i < shares.size(); i++) {
                BigDecimal due = shares.get(i);
                BigDecimal paid = (BigDecimal) rows.get(i)[1];
                if (paid.compareTo(due) > 0) {
                    throw new SQLException("Apartment " + rows.get(i)[2] + " has already paid " + paid
                            + ", more than its new share of " + due + ". Nothing was changed.");
                }
                update("UPDATE payment SET amount_due = ?, payment_status = ? WHERE payment_id = ?",
                        due, status(due, paid), rows.get(i)[0]);
            }
            return null;
        });
    }

    public static int paymentCount(int expenseId) throws SQLException {
        return ((Number) query("SELECT COUNT(*) FROM payment WHERE expense_id = ?", expenseId).get(0)[0]).intValue();
    }

    public static BigDecimal billedTotal(int expenseId) throws SQLException {
        return (BigDecimal) query("SELECT COALESCE(SUM(amount_due), 0) FROM payment WHERE expense_id = ?",
                expenseId).get(0)[0];
    }

    private static List<BigDecimal> equalShares(BigDecimal total, int n) throws SQLException {
        BigDecimal share = total.divide(BigDecimal.valueOf(n), 2, RoundingMode.DOWN);
        if (share.signum() <= 0) {
            throw new SQLException("The total of " + total + " is too small to split between " + n + " apartments.");
        }
        List<BigDecimal> shares = new ArrayList<>(Collections.nCopies(n, share));
        int cents = total.subtract(share.multiply(BigDecimal.valueOf(n))).movePointRight(2).intValueExact();
        for (int i = 0; i < cents; i++) shares.set(i, share.add(BigDecimal.valueOf(1, 2)));
        return shares;
    }

    public static List<Object[]> payments(String status, Integer apartmentId) throws SQLException {
        String sql = "SELECT p.payment_id, a.apartment_number, e.expense_name, p.amount_due, p.amount_paid, "
                + "p.amount_due - p.amount_paid AS remaining, p.payment_date, p.payment_status "
                + "FROM payment p "
                + "JOIN apartment a ON a.apartment_id = p.apartment_id "
                + "JOIN shared_expense e ON e.expense_id = p.expense_id ";
        List<String> conditions = new ArrayList<>();
        List<Object> values = new ArrayList<>();
        if (!"All".equals(status)) {
            conditions.add("p.payment_status = ?");
            values.add(status);
        }
        if (apartmentId != null) {
            conditions.add("p.apartment_id = ?");
            values.add(apartmentId);
        }
        if (!conditions.isEmpty()) {
            sql += "WHERE " + String.join(" AND ", conditions) + " ";
        }
        return query(sql + "ORDER BY e.expense_date DESC, a.apartment_number", values.toArray());
    }

    public static BigDecimal[] paymentSummary(Integer apartmentId) throws SQLException {
        String sql = "SELECT COALESCE(SUM(amount_due), 0), COALESCE(SUM(amount_paid), 0) FROM payment";
        Object[] r = (apartmentId == null ? query(sql) : query(sql + " WHERE apartment_id = ?", apartmentId)).get(0);
        return new BigDecimal[]{(BigDecimal) r[0], (BigDecimal) r[1]};
    }

    private static BigDecimal expenseTotal(int id) throws SQLException {
        var rows = query("SELECT total_amount FROM shared_expense WHERE expense_id = ? FOR UPDATE", id);
        if (rows.isEmpty()) throw new SQLException("Expense not found.");
        return (BigDecimal) rows.get(0)[0];
    }

    private static void checkCharge(int expenseId, BigDecimal due, BigDecimal previous) throws SQLException {
        BigDecimal limit = expenseTotal(expenseId).subtract(billedTotal(expenseId)).add(previous);
        if (due.signum() <= 0 || due.scale() > 2) throw new SQLException("Enter a positive charge in whole cents.");
        if (due.compareTo(limit) > 0)
            throw new SQLException("This charge would exceed the expense total. Maximum for this row is "
                    + limit.max(BigDecimal.ZERO) + ".");
    }

    public static void addPayment(int apartmentId, int expenseId, BigDecimal due) throws SQLException {
        transaction(() -> {
            checkCharge(expenseId, due, BigDecimal.ZERO);
            update("INSERT INTO payment (payment_id, apartment_id, expense_id, amount_due) VALUES (?, ?, ?, ?)",
                    nextId("payment", "payment_id"), apartmentId, expenseId, due);
            return null;
        });
    }

    public static void recordPayment(int id, BigDecimal amount) throws SQLException {
        if (amount.signum() <= 0 || amount.scale() > 2)
            throw new SQLException("Enter a positive payment in whole cents.");
        transaction(() -> {
            var rows = query("SELECT amount_due - amount_paid, expense_id FROM payment WHERE payment_id = ?", id);
            if (rows.isEmpty()) throw new SQLException("Payment not found. Refresh the table.");
            BigDecimal limit = ((BigDecimal) rows.get(0)[0]).min(expenseRemaining((Integer) rows.get(0)[1]));
            if (amount.compareTo(limit) > 0)
                throw new SQLException("Only " + limit.max(BigDecimal.ZERO) + " remains payable.");
            update("UPDATE payment SET amount_paid=amount_paid+?, payment_date=CURRENT_DATE, "
                    + "payment_status=CASE WHEN amount_paid+?=amount_due THEN 'Paid' ELSE 'Partial' END WHERE payment_id=?",
                    amount, amount, id);
            return null;
        });
    }

    private static String status(BigDecimal due, BigDecimal paid) {
        return paid.signum() == 0 ? "Unpaid" : paid.compareTo(due) == 0 ? "Paid" : "Partial";
    }

    // Check the original values shown in the form before replacing or deleting a row.
    private static Object[] current(int id, List<Object> expected) throws SQLException {
        var rows = query("SELECT payment_id,amount_due,amount_paid,payment_date,expense_id FROM payment WHERE payment_id=?", id);
        if (rows.isEmpty() || expected == null
                || !java.util.Arrays.asList(rows.get(0)).subList(0, 4).equals(expected))
            throw new SQLException("The payment changed. Reopen Payments to review the latest values.");
        return rows.get(0);
    }

    public static void updatePayment(int id, BigDecimal due, BigDecimal paid, LocalDate date, List<Object> expected)
            throws SQLException {
        transaction(() -> {
            Object[] row = current(id, expected);
            checkCharge((Integer)row[4], due, (BigDecimal)row[1]);
            if (paid.scale() > 2 || paid.signum() < 0 || paid.compareTo(due) > 0)
                throw new SQLException("Paid amount must be between zero and the charge, in whole cents.");
            LocalDate paidOn = paid.signum() == 0 ? null : date == null ? LocalDate.now() : date;
            update("UPDATE payment SET amount_due=?, amount_paid=?, payment_date=?, payment_status=? WHERE payment_id=?",
                    due, paid, paidOn, status(due, paid), id);
            return null;
        });
    }

    public static void deletePayment(int id, List<Object> expected) throws SQLException {
        transaction(() -> {
            current(id, expected);
            update("DELETE FROM payment WHERE payment_id=?", id);
            return null;
        });
    }
}
