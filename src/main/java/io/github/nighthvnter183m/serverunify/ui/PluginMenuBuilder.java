package io.github.nighthvnter183m.serverunify.ui;

import arc.Events;
import io.github.nighthvnter183m.serverunify.moderation.BanService;
import mindustry.game.EventType.PlayerLeave;
import mindustry.gen.Call;
import mindustry.gen.Groups;
import mindustry.gen.Player;
import mindustry.ui.Menus;
import mindustry.ui.builder.MenuBuilder;
import mindustry.ui.builder.MenuResult;
import mindustry.ui.builder.UiBuilder.TableBuilder;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;

import static io.github.nighthvnter183m.serverunify.ui.PunishmentForm.*;
import static mindustry.ui.builder.UiBuilder.*;

public class PluginMenuBuilder {
    private static final int PAGE_SIZE = 8;
    private final BanService banService;
    private final Map<Player, Session> sessions = new IdentityHashMap<>();
    private int menuId;
    private long nextToken;

    private static final class Session {
        final String action;
        final Map<String, Player> choices = new HashMap<>();
        long token;
        int page;
        Player target;
        PunishmentForm form;

        Session(String action) {
            this.action = action;
        }
    }

    public PluginMenuBuilder(BanService banService) {
        this.banService = banService;
    }

    public void init() {
        menuId = Menus.registerMenuBuilder(this::handle);
        Events.on(PlayerLeave.class, event -> sessions.remove(event.player));
    }

    public void showMenu(Player player, String action) {
        if (!player.admin) {
            player.sendMessage("[red]Not enough permissions!");
            return;
        }
        var session = new Session(action);
        sessions.put(player, session);
        showPlayers(player, session, null);
    }

    private void showPlayers(Player admin, Session session, String notice) {
        var eligible = new ArrayList<Player>();
        Groups.player.each(this::eligible, eligible::add);
        int pages = Math.max(1, (eligible.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        session.page = Math.max(0, Math.min(session.page, pages - 1));
        int start = session.page * PAGE_SIZE;
        var visible = eligible.subList(start, Math.min(start + PAGE_SIZE, eligible.size()));
        session.choices.clear();
        for (Player player : visible) session.choices.put("pick:" + player.id, player);
        session.target = null;
        session.form = null;
        show(admin, session, ModerationView.picker(session.action, visible, session.page, pages, notice));
    }

    private boolean eligible(Player player) {
        return !player.admin && player.con != null && !player.con.kicked;
    }

    private void show(Player admin, Session session, TableBuilder view) {
        // Replacing a dialog can send a late cancel from the previous screen.
        session.token = ++nextToken;
        MenuBuilder.of(view).id(menuId).token(session.token).hideOnClick(false).show(admin);
    }

    private void handle(Player admin, MenuResult result) {
        Session session = sessions.get(admin);
        if (session == null || result == null || result.token != session.token) return;
        if (result.wasCancelled()) {
            sessions.remove(admin);
            return;
        }
        if (!admin.admin) {
            close(admin);
            admin.sendMessage("[red]Not enough permissions!");
            return;
        }
        boolean picking = session.target == null;
        if (picking) {
            if (result.is("previous") || result.is("next")) {
                session.page += result.is("next") ? 1 : -1;
                showPlayers(admin, session, null);
                return;
            }
            session.target = session.choices.get(result.result);
            if (session.target == null) return;
            session.form = new PunishmentForm();
        }
        Player target = session.target;
        if (result.is("change")) {
            showPlayers(admin, session, null);
        } else if (!eligible(target) || !Groups.player.contains(p -> p == target)) {
            showPlayers(admin, session, "Player no longer available.");
        } else if (picking) {
            session.choices.clear();
            show(admin, session, ModerationView.editor(session.action, target, session.form));
        } else if (result.is("apply")) {
            apply(admin, session, result);
        } else {
            select(admin, session.form, result);
        }
    }

    // Update only the affected table. Both fields stay in the original submit context.
    private void select(Player admin, PunishmentForm form, MenuResult result) {
        if (result.is("expand")) {
            form.expanded = !form.expanded;
            update(admin, "reasons", ModerationView.reasons(form));
        } else if (form.expanded && result.result.startsWith("reason:")) {
            for (Reason reason : Reason.values()) {
                if (!result.is("reason:" + reason)) continue;
                if (!form.reasons.add(reason)) form.reasons.remove(reason);
                update(admin, "reasons", ModerationView.reasons(form));
                return;
            }
        } else {
            for (Duration preset : Duration.values()) {
                if (!result.is("duration:" + preset)) continue;
                form.duration = preset;
                update(admin, "durations", ModerationView.durations(form));
                return;
            }
        }
    }

    private void update(Player admin, String section, TableBuilder view) {
        MenuBuilder.of(view).id(menuId).update(admin, section);
    }

    private void apply(Player admin, Session session, MenuResult result) {
        int minutes;
        String reason;
        try {
            minutes = session.form.minutes(result.getString("period", ""));
            reason = session.form.reason(result.getString("reason", ""));
        } catch (IllegalArgumentException e) {
            update(admin, "error", table().add(label("[salmon]" + e.getMessage()).wrap().growX().padTop(10)));
            return;
        }
        close(admin);
        banService.execute(admin, session.action, Integer.toString(session.target.id), Integer.toString(minutes), reason);
    }

    private void close(Player admin) {
        sessions.remove(admin);
        Call.hideMenuBuilder(admin.con, menuId);
    }
}
