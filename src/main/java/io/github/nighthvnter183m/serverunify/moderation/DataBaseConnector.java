package io.github.nighthvnter183m.serverunify.moderation;

import arc.util.serialization.Jval;
import org.sqlite.SQLiteDataSource;

import java.nio.file.Path;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class DataBaseConnector implements AutoCloseable {
    public record Actor(String id, String name) {}
    public record Target(String uuid, String name, String ip) {}
    public record Punishment(long id, String type, String name, String reason, long expiry) {
        public String describe() {
            String duration = expiry == -1 ? "permanent" :
                    Math.max(1, (expiry - System.currentTimeMillis() + 59_999) / 60_000) + " min left";
            return "#" + id + " " + type + " " + name + " (" + duration + ")" +
                    (reason.isBlank() ? "" : " — " + reason);
        }
    }
    public record Event(String id, String payload) {}

    private static final String ACTIVE = "revoked_at IS NULL AND (expiry = -1 OR expiry > ?)";
    private static final String COLUMNS = "rowid, pun_type, target_name, reason, expiry";
    private final Connection conn;
    private final boolean forwardEvents;

    public DataBaseConnector(Path file, boolean forwardEvents) throws SQLException {
        this.forwardEvents = forwardEvents;
        SQLiteDataSource source = new SQLiteDataSource();
        source.setUrl("jdbc:sqlite:" + file.toAbsolutePath());
        conn = source.getConnection();
        try {
            transaction(() -> {
                initialize();
                return null;
            });
        } catch (SQLException e) {
            conn.close();
            throw e;
        }
    }

    private void initialize() throws SQLException {
        try (Statement stmt = conn.createStatement()) {
            // Keep all prototype rows and their rowids when upgrading the v0.1 schema.
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS punishments (
                    id INTEGER PRIMARY KEY,
                    pun_type TEXT NOT NULL, target_uuid TEXT NOT NULL, target_name TEXT NOT NULL,
                    target_ip TEXT NOT NULL, reason TEXT NOT NULL, expiry INTEGER NOT NULL,
                    moderator_uuid TEXT NOT NULL, moderator_name TEXT NOT NULL,
                    revoked_at INTEGER, revoked_by TEXT, revoked_name TEXT
                )
                """);
            boolean legacy;
            try (ResultSet rs = stmt.executeQuery(
                    "SELECT 1 FROM pragma_table_info('punishments') WHERE name='revoked_at'")) {
                legacy = !rs.next();
            }
            if (legacy) {
                stmt.execute("ALTER TABLE punishments ADD COLUMN revoked_at INTEGER");
                stmt.execute("ALTER TABLE punishments ADD COLUMN revoked_by TEXT");
                stmt.execute("ALTER TABLE punishments ADD COLUMN revoked_name TEXT");
                stmt.execute("UPDATE punishments SET expiry = -1 WHERE expiry = " + Long.MAX_VALUE / 4);
            }
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS punishment_edits (
                    case_id INTEGER NOT NULL, edited_at INTEGER NOT NULL,
                    moderator_uuid TEXT NOT NULL, moderator_name TEXT NOT NULL,
                    old_reason TEXT, old_expiry INTEGER NOT NULL,
                    new_reason TEXT NOT NULL, new_expiry INTEGER NOT NULL
                )
                """);
            stmt.execute("CREATE INDEX IF NOT EXISTS by_player ON punishments(target_uuid, pun_type, expiry)");
            stmt.execute("CREATE INDEX IF NOT EXISTS by_ip ON punishments(target_ip, pun_type, expiry)");
            stmt.execute("CREATE TABLE IF NOT EXISTS discord_outbox (id TEXT PRIMARY KEY, payload TEXT NOT NULL)");
        }
    }

    private interface Operation<T> { T run() throws SQLException; }

    private <T> T transaction(Operation<T> operation) throws SQLException {
        conn.setAutoCommit(false);
        try {
            T result = operation.run();
            conn.commit();
            return result;
        } catch (SQLException | RuntimeException e) {
            conn.rollback();
            throw e;
        } finally {
            conn.setAutoCommit(true);
        }
    }

    // Only bans also match on IP. An empty address must never match unrelated players.
    public synchronized Punishment find(String type, String uuid, String ip) throws SQLException {
        boolean match = "ban".equals(type) && ip != null && !ip.isBlank();
        String sql = "SELECT " + COLUMNS + " FROM punishments WHERE pun_type=? AND " + ACTIVE
                + (match ? " AND (target_uuid=? OR target_ip=?)" : " AND target_uuid=?") + " LIMIT 1";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, type);
            stmt.setLong(2, System.currentTimeMillis());
            stmt.setString(3, uuid);
            if (match) stmt.setString(4, ip);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? read(rs) : null;
            }
        }
    }

    public synchronized Punishment apply(String type, Target target, Actor moderator, int minutes, String reason)
            throws SQLException {
        if (!type.equals("ban") && !type.equals("mute")) throw new IllegalArgumentException("Invalid type");
        if (minutes != -1 && minutes <= 0) throw new IllegalArgumentException("Invalid duration");
        long expiry = minutes == -1 ? -1 : System.currentTimeMillis() + minutes * 60_000L;
        return transaction(() -> {
            if (find(type, target.uuid(), target.ip()) != null) return null;
            try (PreparedStatement stmt = conn.prepareStatement("""
                    INSERT INTO punishments(pun_type,target_uuid,target_name,target_ip,reason,expiry,
                        moderator_uuid,moderator_name) VALUES(?,?,?,?,?,?,?,?) RETURNING rowid
                    """)) {
                stmt.setString(1, type);
                stmt.setString(2, target.uuid());
                stmt.setString(3, target.name());
                stmt.setString(4, target.ip());
                stmt.setString(5, reason);
                stmt.setLong(6, expiry);
                stmt.setString(7, moderator.id());
                stmt.setString(8, moderator.name());
                long id;
                try (ResultSet rs = stmt.executeQuery()) {
                    if (!rs.next()) throw new SQLException("No case ID returned");
                    id = rs.getLong(1);
                }
                Punishment punishment = new Punishment(id, type, target.name(), reason, expiry);
                enqueue(type, punishment, moderator);
                return punishment;
            }
        });
    }

    // Compare the snapshot shown to the admin inside the same transaction as the write.
    private boolean current(Punishment expected) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement(
                "SELECT " + COLUMNS + " FROM punishments WHERE rowid=? AND " + ACTIVE)) {
            stmt.setLong(1, expected.id());
            stmt.setLong(2, System.currentTimeMillis());
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() && expected.equals(read(rs));
            }
        }
    }

    public synchronized boolean edit(Punishment expected, String reason, long expiry, Actor moderator)
            throws SQLException {
        if (reason.length() > 200) throw new IllegalArgumentException("Reason is too long.");
        return transaction(() -> {
            if (!current(expected)) return false;
            long now = System.currentTimeMillis();
            if (expiry != -1 && expiry <= now) throw new IllegalArgumentException("Use Revoke to end a case.");
            try (PreparedStatement stmt = conn.prepareStatement(
                    "UPDATE punishments SET reason=?, expiry=? WHERE rowid=? AND " + ACTIVE)) {
                stmt.setString(1, reason);
                stmt.setLong(2, expiry);
                stmt.setLong(3, expected.id());
                stmt.setLong(4, now);
                if (stmt.executeUpdate() != 1) return false;
            }
            try (PreparedStatement stmt = conn.prepareStatement("""
                    INSERT INTO punishment_edits
                    (case_id, edited_at, moderator_uuid, moderator_name, old_reason, old_expiry, new_reason, new_expiry)
                    VALUES(?,?,?,?,?,?,?,?)""")) {
                stmt.setLong(1, expected.id());
                stmt.setLong(2, now);
                stmt.setString(3, moderator.id());
                stmt.setString(4, moderator.name());
                stmt.setString(5, expected.reason());
                stmt.setLong(6, expected.expiry());
                stmt.setString(7, reason);
                stmt.setLong(8, expiry);
                stmt.executeUpdate();
            }
            return true;
        });
    }

    public synchronized Punishment revoke(String type, long id, Actor moderator) throws SQLException {
        return revoke(type, id, moderator, null);
    }

    public synchronized Punishment revoke(Punishment expected, Actor moderator) throws SQLException {
        return revoke(expected.type(), expected.id(), moderator, expected);
    }

    private Punishment revoke(String type, long id, Actor moderator, Punishment expected) throws SQLException {
        return transaction(() -> {
            if (expected != null && !current(expected)) return null;
            String sql = "UPDATE punishments SET revoked_at=?, revoked_by=?, revoked_name=?"
                    + " WHERE rowid=? AND pun_type=? AND " + ACTIVE + " RETURNING " + COLUMNS;
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                long now = System.currentTimeMillis();
                stmt.setLong(1, now);
                stmt.setString(2, moderator.id());
                stmt.setString(3, moderator.name());
                stmt.setLong(4, id);
                stmt.setString(5, type);
                stmt.setLong(6, now);
                Punishment punishment;
                try (ResultSet rs = stmt.executeQuery()) {
                    if (!rs.next()) return null;
                    punishment = read(rs);
                }
                enqueue("un" + type, punishment, moderator);
                return punishment;
            }
        });
    }

    private static Punishment read(ResultSet rs) throws SQLException {
        return new Punishment(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getLong(5));
    }

    public synchronized int activeCount() throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement("SELECT count(*) FROM punishments WHERE " + ACTIVE)) {
            stmt.setLong(1, System.currentTimeMillis());
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    public synchronized List<Punishment> active(int offset, int count) throws SQLException {
        List<Punishment> result = new ArrayList<>();
        try (PreparedStatement stmt = conn.prepareStatement("SELECT " + COLUMNS +
                " FROM punishments WHERE " + ACTIVE + " ORDER BY rowid DESC LIMIT ? OFFSET ?")) {
            stmt.setLong(1, System.currentTimeMillis());
            stmt.setInt(2, count);
            stmt.setInt(3, offset);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) result.add(read(rs));
            }
        }
        return result;
    }

    private void enqueue(String action, Punishment p, Actor actor) throws SQLException {
        if (!forwardEvents) return;
        String id = UUID.randomUUID().toString();
        Jval event = Jval.newObject().put("id", id).put("action", action).put("case", p.id())
                .put("target", p.name()).put("moderator", actor.name()).put("reason", p.reason())
                .put("expiry", p.expiry()).put("time", System.currentTimeMillis());
        try (PreparedStatement stmt = conn.prepareStatement("INSERT INTO discord_outbox VALUES(?,?)")) {
            stmt.setString(1, id);
            stmt.setString(2, event.toString(Jval.Jformat.plain));
            stmt.executeUpdate();
        }
    }

    public synchronized Event nextEvent() throws SQLException {
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT id,payload FROM discord_outbox ORDER BY rowid LIMIT 1")) {
            return rs.next() ? new Event(rs.getString(1), rs.getString(2)) : null;
        }
    }

    public synchronized void acknowledge(String id) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement("DELETE FROM discord_outbox WHERE id=?")) {
            stmt.setString(1, id);
            stmt.executeUpdate();
        }
    }

    @Override
    public synchronized void close() throws SQLException {
        conn.close();
    }
}
