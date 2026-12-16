import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/** Saves a movement and its inventory changes as one database transaction. */
public final class MovementService {
    private MovementService() { }

    public static int externalLocation(String type) throws SQLException {
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(
                     "SELECT id FROM locations WHERE type = ? AND is_external = 1 ORDER BY id LIMIT 1")) {
            ps.setString(1, type);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new SQLException("No " + type + " location is configured.");
                return rs.getInt(1);
            }
        }
    }

    public static String receive(String itemName, String category, int quantity,
                                 int sourceId, int destinationId, String sourceName,
                                 int userId) throws SQLException {
        return save("Inbound", itemName, category, quantity, sourceId,
                destinationId, sourceName, category, userId);
    }

    public static String send(String itemName, int quantity, int sourceId,
                              int destinationId, String purpose, int userId) throws SQLException {
        return save("Outbound", itemName, null, quantity, sourceId,
                destinationId, null, purpose, userId);
    }

    private static String save(String type, String itemName, String category, int quantity,
                               int sourceId, int destinationId, String sourceName,
                               String purpose, int userId) throws SQLException {
        if (quantity <= 0 || itemName == null || itemName.trim().isEmpty()
                || sourceId <= 0 || destinationId <= 0 || userId <= 0
                || sourceId == destinationId) {
            throw new SQLException("Check the item, quantity, signed-in user, and locations.");
        }
        try (Connection con = DBConnection.getConnection()) {
            con.setAutoCommit(false);
            try {
                int itemId = findItem(con, itemName.trim());
                if (itemId == 0 && "Inbound".equals(type)) {
                    itemId = createItem(con, itemName.trim(), category);
                }
                if (itemId == 0) throw new SQLException("Item not found. Receive it first.");
                boolean sourceIsInternal = isInternal(con, sourceId);
                if (sourceIsInternal) {
                    try (PreparedStatement ps = con.prepareStatement(
                            "UPDATE inventory SET quantity = quantity - ? "
                            + "WHERE item_id = ? AND location_id = ? AND quantity >= ?")) {
                        ps.setInt(1, quantity);
                        ps.setInt(2, itemId);
                        ps.setInt(3, sourceId);
                        ps.setInt(4, quantity);
                        if (ps.executeUpdate() != 1) {
                            throw new SQLException("Insufficient stock at the source campus.");
                        }
                    }
                }
                try (PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO inventory (item_id, location_id, quantity) VALUES (?, ?, ?) "
                        + "ON DUPLICATE KEY UPDATE quantity = quantity + VALUES(quantity)")) {
                    ps.setInt(1, itemId);
                    ps.setInt(2, destinationId);
                    ps.setInt(3, quantity);
                    ps.executeUpdate();
                }
                int txId;
                try (PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO transactions (type, item_id, quantity, source_id, "
                        + "destination_id, source_name, purpose, status, created_by) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, 'Delivered', ?)",
                        Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, type);
                    ps.setInt(2, itemId);
                    ps.setInt(3, quantity);
                    ps.setInt(4, sourceId);
                    ps.setInt(5, destinationId);
                    ps.setString(6, sourceName);
                    ps.setString(7, purpose);
                    ps.setInt(8, userId);
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (!keys.next()) throw new SQLException("No transaction ID returned.");
                        txId = keys.getInt(1);
                    }
                }
                String ref = ("Inbound".equals(type) ? "INB" : "OUT")
                        + "-" + String.format("%08d", txId);
                try (PreparedStatement ps = con.prepareStatement(
                        "UPDATE transactions SET ref_no = ? WHERE id = ?")) {
                    ps.setString(1, ref);
                    ps.setInt(2, txId);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO movement_history (transaction_id, action, new_status, remarks, user_id) "
                        + "VALUES (?, ?, 'Delivered', ?, ?)")) {
                    ps.setInt(1, txId);
                    ps.setString(2, type);
                    ps.setString(3, purpose);
                    ps.setInt(4, userId);
                    ps.executeUpdate();
                }
                con.commit();
                return ref;
            } catch (SQLException | RuntimeException error) {
                con.rollback();
                throw error;
            }
        }
    }

    private static int findItem(Connection con, String name) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(
                "SELECT id FROM items WHERE name = ? ORDER BY id LIMIT 1")) {
            ps.setString(1, name);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    private static int createItem(Connection con, String name, String category) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(
                "INSERT INTO items (item_code, name, category, unit) VALUES (?, ?, ?, 'pcs')",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, "ITM" + java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 24));
            ps.setString(2, name);
            ps.setString(3, category);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("No item ID returned.");
                return keys.getInt(1);
            }
        }
    }

    private static boolean isInternal(Connection con, int locationId) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(
                "SELECT is_external FROM locations WHERE id = ?")) {
            ps.setInt(1, locationId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new SQLException("Source location not found.");
                return !rs.getBoolean(1);
            }
        }
    }
}
