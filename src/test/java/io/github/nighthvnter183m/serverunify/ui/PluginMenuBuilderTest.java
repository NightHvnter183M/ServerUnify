package io.github.nighthvnter183m.serverunify.ui;

import io.github.nighthvnter183m.serverunify.moderation.BanService;
import io.github.nighthvnter183m.serverunify.moderation.DataBaseConnector;
import mindustry.Vars;
import mindustry.gen.*;
import mindustry.net.Net;
import mindustry.net.NetConnection;
import mindustry.ui.Menus;
import mindustry.ui.builder.MenuResult;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PluginMenuBuilderTest {
    private Net previous;
    private DataBaseConnector db;
    private PluginMenuBuilder menu;
    private Player admin, target;
    private MenuBuilderCallPacket screen;
    private MenuBuilderUpdateCallPacket update;

    @BeforeEach
    void setup(@TempDir Path dir) throws SQLException {
        previous = Vars.net;
        Vars.net = mock(Net.class);
        when(Vars.net.server()).thenReturn(true);
        Groups.init();
        db = new DataBaseConnector(dir.resolve("menu.db"), false);
        menu = new PluginMenuBuilder(new BanService(db));
        menu.init();
        admin = player(1, "Admin");
        admin.admin = true;
        target = player(42, "Dagger");
        doAnswer(call -> {
            Object packet = call.getArgument(0);
            if (packet instanceof MenuBuilderCallPacket open) screen = open;
            if (packet instanceof MenuBuilderUpdateCallPacket edit) update = edit;
            return null;
        }).when(admin.con).send(any(), anyBoolean());
    }

    @AfterEach
    void cleanup() throws SQLException {
        Vars.net = previous;
        Groups.player.clear();
        db.close();
    }

    private Player player(int id, String name) {
        Player player = mock(Player.class);
        player.name = name;
        player.id = id;
        player.con = mock(NetConnection.class);
        when(player.uuid()).thenReturn(name);
        when(player.ip()).thenReturn("127.0.0." + id);
        Groups.player.add(player);
        return player;
    }

    private void click(String action) {
        submit(action, "", "");
    }

    private void submit(String action, String period, String reason) {
        var result = new MenuResult(action);
        result.token = screen.token;
        result.values.put("period", period);
        result.values.put("reason", reason);
        Menus.menuBuilderChoose(admin, screen.id, result);
    }

    @Test
    void pickerAndDropdownCreateASingleCase() throws SQLException {
        menu.showMenu(admin, "ban");
        String picker = screen.builder.toString();
        assertTrue(picker.contains("pick:42"));
        assertFalse(picker.contains("pick:1"));
        assertFalse(picker.contains("period"));
        long first = screen.token;
        click("pick:42");
        assertNotEquals(first, screen.token);
        assertFalse(screen.hideOnClick);
        assertTrue(screen.builder.toString().contains("period"));
        click("expand");
        assertEquals("reasons", update.tableId);
        click("reason:GRIEFING");
        click("reason:CHEATING");
        click("reason:SPAM");
        click("reason:CHEATING");
        click("expand");
        assertTrue(update.builder.toString().contains("Griefing, Spam"));
        click("duration:PERMANENT");
        assertEquals("durations", update.tableId);
        submit("apply", "1d nope", "Details");
        assertEquals("error", update.tableId);
        assertTrue(db.active(0, 1).isEmpty());
        long start = System.currentTimeMillis();
        submit("apply", "1d 8h", " Details ");
        click("apply");
        var ban = db.find("ban", target.uuid(), null);
        assertEquals("Griefing, Spam, Details", ban.reason());
        assertTrue(ban.expiry() >= start + 1920 * 60000L);
        assertTrue(ban.expiry() <= System.currentTimeMillis() + 1920 * 60000L);
        verify(target).kick(contains("Griefing, Spam, Details"), eq(0L));
        verify(admin, times(1)).sendMessage(contains("Applied"));
    }

    @Test
    void changingTargetResetsPresetsAndIgnoresStaleReplies() throws SQLException {
        var other = player(88, "Flare");
        menu.showMenu(admin, "mute");
        click("pick:42");
        click("duration:PERMANENT");
        click("expand");
        click("reason:SPAM");
        var stale = new MenuResult("apply");
        stale.token = screen.token;
        click("change");
        click("pick:88");
        Menus.menuBuilderChoose(admin, screen.id, stale);
        assertTrue(db.active(0, 1).isEmpty());
        long start = System.currentTimeMillis();
        click("apply");
        var mute = db.find("mute", other.uuid(), null);
        assertEquals("Reason unspecified", mute.reason());
        assertTrue(mute.expiry() >= start + 4320 * 60000L);
        assertTrue(mute.expiry() <= System.currentTimeMillis() + 4320 * 60000L);
        assertNull(db.find("mute", target.uuid(), null));
    }

    @Test
    void pickerLimitsSelectionToTheVisiblePageAndHonorsCancel() throws SQLException {
        for (int i = 2; i <= 9; i++) player(i, "Player" + i);
        menu.showMenu(admin, "ban");
        long firstPage = screen.token;
        click("pick:9");
        assertEquals(firstPage, screen.token);
        click("next");
        assertTrue(screen.builder.toString().contains("pick:9"));
        click("pick:9");
        click(null);
        click("apply");
        assertTrue(db.active(0, 1).isEmpty());
    }

    @Test
    void presetAloneCanApplyAPermanentMute() throws SQLException {
        menu.showMenu(admin, "mute");
        click("pick:42");
        click("duration:PERMANENT");
        click("expand");
        click("reason:HARASSMENT");
        click("apply");
        var mute = db.find("mute", target.uuid(), null);
        assertEquals(-1, mute.expiry());
        assertEquals("Harassment", mute.reason());
    }

    @Test
    void onlyAnEligibleCurrentSessionCanBePunished() throws SQLException {
        menu.showMenu(admin, "ban");
        click("apply");
        click("pick:42");
        Groups.player.remove(target);
        player(42, "Replacement");
        click("apply");
        assertTrue(screen.builder.toString().contains("no longer available"));
        click("pick:42");
        admin.admin = false;
        click("apply");
        verify(admin).sendMessage(contains("permissions"));
        assertTrue(db.active(0, 1).isEmpty());
    }
}
