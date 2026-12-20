package io.github.nighthvnter183m.serverunify.moderation;

import arc.util.Log;
import arc.util.Strings;
import io.github.nighthvnter183m.serverunify.moderation.DataBaseConnector.Actor;
import io.github.nighthvnter183m.serverunify.moderation.DataBaseConnector.Punishment;
import io.github.nighthvnter183m.serverunify.moderation.DataBaseConnector.Target;
import mindustry.Vars;
import mindustry.gen.Groups;
import mindustry.gen.Player;
import mindustry.net.NetConnection;

import java.sql.SQLException;
import java.util.List;

public class BanService {
    private final DataBaseConnector dataBaseConnector;
    private static final int pageSize = 5;

    public BanService(DataBaseConnector dataBaseConnector) {
        this.dataBaseConnector = dataBaseConnector;
    }

    public void checkBan(NetConnection connection, String uuid) {
        try {
            Punishment ban = dataBaseConnector.find("ban", uuid, connection.address);
            // A second kick timer in Mindustry would prevent an early unban.
            if (ban != null) connection.kick("Banned: " + ban.describe(), 0L);
        } catch (SQLException e) {
            Log.err("[ServerUnify] Error checking ban", e);
            connection.kick("Cannot check bans. Please try again later.", 0L);
        }
    }

    public String filterMessage(Player player, String message) {
        try {
            Punishment mute = dataBaseConnector.find("mute", player.uuid(), null);
            if (mute == null) return message;
            player.sendMessage("[red]Muted: " + mute.describe());
        } catch (SQLException e) {
            Log.err("[ServerUnify] Error checking mute", e);
            player.sendMessage("[red]Cannot check mutes. Please try again later.");
        }
        return null;
    }

    public void execute(Player moderator, String action, String id, String minutes, String reason) {
        // Menu callbacks can arrive after the player has lost admin permissions.
        if (!moderator.admin) {
            moderator.sendMessage("[red]Not enough permissions!");
            return;
        }
        Actor actor = new Actor(moderator.uuid(), clean(moderator.name));
        try {
            moderator.sendMessage(execute(actor, action, Integer.parseInt(id.trim()),
                    Integer.parseInt(minutes.trim()), reason));
        } catch (NumberFormatException e) {
            moderator.sendMessage("[red]Invalid number. Use minutes or -1 for a permanent punishment.");
        }
    }

    public String execute(Actor moderator, String action, int id, int minutes, String reason) {
        try {
            return switch (action) {
                case "online" -> online(id);
                case "active" -> active(id);
                case "ban", "mute" -> punish(moderator, action, id, minutes, reason);
                case "unban", "unmute" -> revoke(moderator, action.substring(2), id);
                default -> "Unknown action.";
            };
        } catch (SQLException e) {
            Log.err("[ServerUnify] Database error", e);
            return "Database error. Check the server log.";
        }
    }

    private String punish(Actor moderator, String type, int id, int minutes, String reason) throws SQLException {
        Player target = Groups.player.find(p -> p.id == id);
        if (target == null || target.con == null || target.con.kicked) return "Player left.";
        if (target.admin || target.uuid().equals(moderator.id())) return "Cannot punish an admin or yourself.";
        if (minutes != -1 && minutes <= 0) return "Use positive minutes or -1 for permanent.";
        if (reason.length() > 200) return "Reason is too long (max 200 characters).";
        Target player = new Target(target.uuid(), clean(target.name), target.ip());
        Punishment punishment = dataBaseConnector.apply(type, player, moderator, minutes, clean(reason));
        if (punishment == null) return "Already active. Check the active punishments.";
        if (type.equals("ban")) target.kick("Banned: " + punishment.describe(), 0L);
        else target.sendMessage("[red]Muted: " + punishment.describe());
        return "Applied " + punishment.describe();
    }

    private String revoke(Actor moderator, String type, int id) throws SQLException {
        Punishment punishment = dataBaseConnector.revoke(type, id, moderator);
        if (punishment == null) return "No active " + type + " with this case ID.";
        return "Removed " + type + " #" + id + " from " + punishment.name();
    }

    public record CasePage(int number, int pages, List<Punishment> cases) {}

    public CasePage cases(int page) throws SQLException {
        int pages = Math.max(1, (dataBaseConnector.activeCount() + pageSize - 1) / pageSize);
        int number = Math.max(1, Math.min(page, pages));
        return new CasePage(number, pages, dataBaseConnector.active((number - 1) * pageSize, pageSize));
    }

    public boolean edit(Player admin, Punishment original, String reason, long expiry) throws SQLException {
        if (!admin.admin) return false;
        String cleaned = clean(reason);
        if (cleaned.isBlank()) cleaned = "Reason unspecified";
        if (original.reason().equals(cleaned) && original.expiry() == expiry) {
            throw new IllegalArgumentException("Change the reason or duration first.");
        }
        return dataBaseConnector.edit(original, cleaned, expiry, new Actor(admin.uuid(), clean(admin.name)));
    }

    public boolean revoke(Player admin, Punishment original) throws SQLException {
        return admin.admin && dataBaseConnector.revoke(original, new Actor(admin.uuid(), clean(admin.name))) != null;
    }

    private String active(int page) throws SQLException {
        if (page < 1 || page > 1000000) return "Invalid page.";
        var cases = dataBaseConnector.active((page - 1) * pageSize, pageSize + 1);
        if (cases.isEmpty()) return "No active punishments on this page.";
        StringBuilder text = new StringBuilder("Active punishments, page " + page);
        for (int i = 0; i < Math.min(cases.size(), pageSize); i++) {
            text.append("\n").append(cases.get(i).describe());
        }
        if (cases.size() > pageSize) text.append("\nNext page: ").append(page + 1);
        return text.toString();
    }

    private String online(int page) {
        if (page < 1 || page > 1000000) return "Invalid page.";
        int count = Groups.player.size();
        String map = Vars.state == null || Vars.state.isMenu() || Vars.state.map == null
                ? "No map" : clean(Vars.state.map.name());
        StringBuilder text = new StringBuilder(map + " | Online: " + count);
        for (int i = (page - 1) * 15; i < Math.min(count, page * 15); i++) {
            Player p = Groups.player.index(i);
            text.append("\n#").append(p.id).append(" ").append(clean(p.name));
            if (p.admin) text.append(" (admin)");
        }
        if (count > page * 15) text.append("\nNext page: ").append(page + 1);
        return text.toString();
    }

    private String clean(String text) {
        return Strings.stripColors(text).replaceAll("\\p{Cntrl}", " ").replace('[', '(').trim();
    }
}
