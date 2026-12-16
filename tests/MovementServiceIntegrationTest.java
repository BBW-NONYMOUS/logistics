import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import javax.swing.table.DefaultTableModel;

/** Run against a disposable copy of logistics_db using LOGISTICS_DB_URL. */
public final class MovementServiceIntegrationTest {
    public static void main(String[] args) throws Exception {
        try (Connection con = DBConnection.getConnection()) {
            if (!con.getCatalog().endsWith("_test")) {
                throw new IllegalStateException("This test requires a database name ending in _test.");
            }
        }
        String item = "Integration Test Supply " + System.currentTimeMillis();
        int accessBefore = stock("A4 Bond Paper", 1);
        int historyBefore = count("SELECT COUNT(*) FROM movement_history WHERE action IN ('Inbound','Outbound')");
        String received = MovementService.receive(item, "Office Supplies", 6, 6, 1,
                "Supplier: Test", 1);
        if (stock(item, 1) != 6 || !received.startsWith("INB-")) {
            throw new AssertionError("Inbound did not update inventory or reference.");
        }
        String sent = MovementService.send(item, 2, 1, 2, "Integration test", 1);
        if (stock(item, 1) != 4 || stock(item, 2) != 2 || !sent.startsWith("OUT-")) {
            throw new AssertionError("Outbound did not move stock.");
        }
        int countBefore = count("SELECT COUNT(*) FROM transactions");
        try {
            MovementService.send(item, 5, 1, 2, "Must fail", 1);
            throw new AssertionError("Insufficient stock was accepted.");
        } catch (java.sql.SQLException expected) {
            if (!expected.getMessage().contains("Insufficient stock")) throw expected;
        }
        if (count("SELECT COUNT(*) FROM transactions") != countBefore
                || stock(item, 1) != 4 || stock(item, 2) != 2
                || count("SELECT COUNT(*) FROM movement_history WHERE action IN ('Inbound','Outbound')") != historyBefore + 2
                || stock("A4 Bond Paper", 1) != accessBefore) {
            throw new AssertionError("Movement rollback or history failed.");
        }
        DefaultTableModel reportRows = new DefaultTableModel(
                new Object[][]{{"17/12/2026", sent, item, 2, "To: Isulan Campus", "AccessAdmin"}},
                new String[]{"Date", "Reference", "Item", "Quantity", "From / To", "Processed By"});
        Path pdf = Files.createTempFile("logistics-report-test-", ".pdf");
        try {
            TransactionPdfReport.save(pdf, true, "Outbound", "December 2026",
                    "Access Campus", reportRows);
            if (!new String(Files.readAllBytes(pdf), 0, 8,
                    java.nio.charset.StandardCharsets.US_ASCII).startsWith("%PDF-1.4")) {
                throw new AssertionError("Report is not a PDF.");
            }
        } finally {
            Files.deleteIfExists(pdf);
        }
        System.out.println("Movement, rollback, history, and PDF checks passed.");
    }

    private static int stock(String item, int location) throws Exception {
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(
                     "SELECT v.quantity FROM inventory v JOIN items i ON i.id = v.item_id "
                     + "WHERE i.name = ? AND v.location_id = ?")) {
            ps.setString(1, item);
            ps.setInt(2, location);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    private static int count(String sql) throws Exception {
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getInt(1);
        }
    }
}
