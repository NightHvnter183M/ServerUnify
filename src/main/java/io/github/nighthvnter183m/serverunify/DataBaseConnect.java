package io.github.nighthvnter183m.serverunify;

import arc.util.Log;
import mindustry.gen.Player;
import org.sqlite.SQLiteDataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

public class DataBaseConnect {

    ///Called to create or to connect a database
    public void initDataBase() {
        SQLiteDataSource dataSource = new SQLiteDataSource();
        dataSource.setUrl("jdbc:sqlite:config/mods/ServerUnify/server-unify.db");
        try (Connection conn = dataSource.getConnection();) {
            Statement stmt = conn.createStatement();
            String Sql = """
                    CREATE TABLE IF NOT EXISTS punishments (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        target_uuid TEXT NOT NULL,
                        target_nickname TEXT NOT NULL,
                        type TEXT NOT NULL,
                        reason TEXT,
                        moderator_uuid TEXT NOT NULL,
                        moderator_nickname TEXT NOT NULL,
                        created_at INTEGER NOT NULL,
                        period INTEGER NOT NULL,
                        active INTEGER NOT NULL DEFAULT 1
                    );
                    
                    CREATE INDEX IF NOT EXISTS idx_punishments_lookup
                    ON punishments (target_uuid, type, active);
                    """;
            Log.info("[ServerUnify]: Successfully loaded database");
        } catch (SQLException e) {
            Log.err("[ServerUnify] Error initialling database! ", e);
        }
    }

    //These methods are empty now - they will be done as soon as it's possible
    public void ban(Player mod, Player target, int period,  String... reason) {

    }

    public void unban(Player target) {

    }

    public void mute(Player mod, Player target, int period, String... reason) {

    }

    public void unmute(Player target) {

    }

    public String getBanned() {
        return null;
    }

    public String getMuted() {
        return null;
    }
}
