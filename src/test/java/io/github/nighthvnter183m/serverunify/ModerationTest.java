package io.github.nighthvnter183m.serverunify;

import arc.files.Fi;
import arc.util.CommandHandler;
import arc.util.serialization.Jval;
import io.github.nighthvnter183m.serverunify.discord.DoctorBridge;
import io.github.nighthvnter183m.serverunify.moderation.BanService;
import io.github.nighthvnter183m.serverunify.moderation.DataBaseConnector;
import io.github.nighthvnter183m.serverunify.moderation.DataBaseConnector.Actor;
import io.github.nighthvnter183m.serverunify.moderation.DataBaseConnector.Target;
import mindustry.gen.Groups;
import mindustry.gen.Player;
import mindustry.net.NetConnection;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.DriverManager;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ModerationTest {
    @TempDir
    Path folder;
    private final Actor mod = new Actor("mod", "Doctor");
    private final Target target = new Target("uuid", "Dagger", "127.0.0.1");

    @Test
    void timedBanPersistsAndCanBeRemoved() throws Exception {
        Path path = folder.resolve("test.db");
        long start = System.currentTimeMillis();
        try (var db = new DataBaseConnector(path, true)) {
            var ban = db.apply("ban", target, mod, 5, "test");
            assertTrue(ban.expiry() >= start + 300000);
            assertTrue(ban.expiry() <= System.currentTimeMillis() + 300000);
            assertNull(db.apply("ban", target, mod, 5, "duplicate"));
            assertEquals(ban, db.find("ban", "other", target.ip()));
            assertEquals(ban, db.find("ban", target.uuid(), "other"));
            assertNull(db.find("ban", "other", ""));
            assertNull(db.revoke("mute", ban.id(), mod));
        }
        try (var db = new DataBaseConnector(path, true)) {
            var ban = db.active(0, 5).get(0);
            assertEquals(ban, db.revoke("ban", ban.id(), mod));
            assertNull(db.revoke("ban", ban.id(), mod));
            assertNull(db.find("ban", target.uuid(), target.ip()));
            var event = db.nextEvent();
            assertFalse(event.payload().contains(target.ip()));
            assertFalse(event.payload().contains(target.uuid()));
            assertEquals("ban", Jval.read(event.payload()).getString("action"));
            db.acknowledge(event.id());
            assertEquals("unban", Jval.read(db.nextEvent().payload()).getString("action"));
            db.acknowledge(db.nextEvent().id());
            assertNull(db.nextEvent());
        }
    }

    @Test
    void migratesOldPermanentBansAndIgnoresExpiredRows() throws Exception {
        Path path = folder.resolve("old.db");
        try (var conn = DriverManager.getConnection("jdbc:sqlite:" + path);
             var stmt = conn.createStatement()) {
            stmt.execute("CREATE TABLE punishments(pun_type,target_uuid,target_name,target_ip,reason," +
                    "expiry INTEGER,moderator_uuid,moderator_name)");
            stmt.execute("INSERT INTO punishments VALUES('ban','old','a','ip1','',60000,'mod','mod')," +
                    "('ban','perm','b','ip2',''," + Long.MAX_VALUE / 4 + ",'mod','mod')");
        }
        try (var db = new DataBaseConnector(path, false)) {
            assertNull(db.find("ban", "old", "ip1"));
            assertEquals(-1, db.find("ban", "perm", "ip2").expiry());
            assertEquals(1, db.active(0, 5).size());
            assertNull(db.nextEvent());
            assertThrows(IllegalArgumentException.class, () -> db.apply("ban", target, mod, 0, ""));
            assertThrows(IllegalArgumentException.class, () -> db.apply("mute", target, mod, -2, ""));
        }
    }

    @Test
    void checksPermissionsAndFiltersMutedPlayers() throws Exception {
        Groups.init();
        Player player = mock(Player.class);
        player.id = 42;
        player.name = target.name();
        player.con = mock(NetConnection.class);
        when(player.uuid()).thenReturn(target.uuid());
        when(player.ip()).thenReturn(target.ip());
        Groups.player.add(player);
        try (var db = new DataBaseConnector(folder.resolve("test.db"), false)) {
            BanService service = new BanService(db);
            service.execute(player, "mute", "42", "2", "");
            verify(player).sendMessage(contains("permissions"));
            assertNull(db.find("mute", target.uuid(), null));
            player.admin = true;
            assertTrue(service.execute(mod, "ban", 42, 1, "").contains("admin"));
            player.admin = false;
            assertTrue(service.execute(mod, "mute", 42, -1, "spam").contains("Applied"));
            assertNull(db.find("mute", "other", target.ip()));
            assertNull(service.filterMessage(player, "hello"));
            assertTrue(service.execute(mod, "unmute", 1, 0, "").contains("Removed"));
            assertEquals("hello", service.filterMessage(player, "hello"));
            service.execute(mod, "ban", 42, -1, "test");
            verify(player).kick(contains("Banned"), eq(0L));
            service.checkBan(player.con, player.uuid());
            verify(player.con).kick(contains("Banned"), eq(0L));
            assertNull(db.nextEvent());
        }
    }

    @Test
    void configIsOptionalAndRejectsPlainHttp() {
        Fi dir = new Fi(folder.toFile());
        assertNull(DoctorBridge.Config.load(dir));
        assertNull(DoctorBridge.Config.load(dir));
        assertTrue(Jval.read(dir.child("DoctorBot.json").readString()).get("enabled").isFalse());
        String config = "{\"enabled\":true,\"url\":\"http://bot.test/serverunify\",\"server\":\"pvp\",\"token\":\""
                + "a".repeat(32) + "\"}";
        dir.child("DoctorBot.json").writeString(config);
        assertThrows(IllegalArgumentException.class, () -> DoctorBridge.Config.load(dir));
        dir.child("DoctorBot.json").writeString(config.replace("http:", "https:"));
        assertEquals("pvp", DoctorBridge.Config.load(dir).server());
    }

    @Test
    void requiresExplicitOptInEvenWithSavedCredentials() {
        Fi dir = new Fi(folder.toFile());
        Fi file = dir.child("DoctorBot.json");
        Jval config = Jval.newObject().put("url", "https://bot.test/serverunify")
                .put("server", "pvp").put("token", "x".repeat(64));
        file.writeString(config.toString());
        assertNull(DoctorBridge.Config.load(dir));
        file.writeString(config.put("enabled", false).toString());
        assertNull(DoctorBridge.Config.load(dir));
        file.writeString(config.put("enabled", "true").toString());
        assertThrows(IllegalArgumentException.class, () -> DoctorBridge.Config.load(dir));
        file.writeString(config.put("enabled", true).toString());
        assertNotNull(DoctorBridge.Config.load(dir));
        file.writeString(config.put("url", "").toString());
        assertThrows(IllegalArgumentException.class, () -> DoctorBridge.Config.load(dir));
    }

    @Test
    void registersClientCommands() {
        CommandHandler handler = new CommandHandler("/");
        new Main().registerClientCommands(handler);
        for (String name : new String[]{"aban", "amute", "aunban", "aunmute", "apunishments"}) {
            assertNotNull(handler.getCommandList().find(c -> c.text.equals(name)));
        }
    }
}
