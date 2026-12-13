package io.github.nighthvnter183m.serverunify.moderation;

import arc.util.Log;
import org.sqlite.SQLiteDataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;

public class DataBaseConnector {

    private Connection conn;

    ///Called to create or to connect a database
    public void initDataBase() {
        SQLiteDataSource dataSource = new SQLiteDataSource();
        dataSource.setUrl("jdbc:sqlite:config/mods/ServerUnify/server-unify.db");
        try {
            this.conn = dataSource.getConnection();
            try (Statement stmt = this.conn.createStatement()) {
                stmt.execute("""
                CREATE TABLE IF NOT EXISTS punishments (
                    pun_type TEXT NOT NULL,
                    target_uuid TEXT NOT NULL,
                    target_name TEXT NOT NULL,
                    target_ip TEXT NOT NULL,
                    reason TEXT NOT NULL,
                    expiry INTEGER,
                    moderator_uuid TEXT NOT NULL,
                    moderator_name TEXT NOT NULL
                );
                """);
            }
            Log.info("[ServerUnify]: Successfully loaded database");
        } catch (SQLException e) {
            Log.err("[ServerUnify] Error initialling database! ", e);
        }
    }

    public void ban(String modNickName, String modUuid, String targetNickName, String targetUuid, String targetIp, int period,  String reason) {
        String sql = "INSERT INTO punishments(pun_type, target_uuid, target_name, target_ip, reason, expiry, moderator_uuid, moderator_name) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        long expiryTime = (period == -1) ?  -1 : System.currentTimeMillis() + ((long) period * 60 * 1000);
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, "ban");
            stmt.setString(2, targetUuid);
            stmt.setString(3, targetNickName);
            stmt.setString(4, targetIp);
            stmt.setString(5, reason);
            stmt.setLong(6, expiryTime);
            stmt.setString(7, modUuid);
            stmt.setString(8, modNickName);

            stmt.executeUpdate();
        } catch (SQLException e) {
            Log.err("[ServerUnify] Error saving ban to database", e);
        }
    }

    public void unban(String uuid) {

    }

    public void mute(String modNickName, String modUuid, String targetNickName, String targetUuid, String targetIp, int period, String... reason) {

    }

    public void unmute(String uuid) {

    }

    public boolean isBanned() {
        return false;
    }

    public boolean isMuted() {
        return false;
    }
}
