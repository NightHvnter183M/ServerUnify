package io.github.nighthvnter183m.serverunify.ui;

import arc.Events;
import arc.util.Log;
import io.github.nighthvnter183m.serverunify.moderation.BanService;
import io.github.nighthvnter183m.serverunify.moderation.BanService.CasePage;
import io.github.nighthvnter183m.serverunify.moderation.DataBaseConnector.Punishment;
import mindustry.game.EventType.PlayerLeave;
import mindustry.gen.Call;
import mindustry.gen.Groups;
import mindustry.gen.Player;
import mindustry.ui.Menus;
import mindustry.ui.builder.MenuBuilder;
import mindustry.ui.builder.MenuResult;
import mindustry.ui.builder.UiBuilder.TableBuilder;

import java.sql.SQLException;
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

    private abstract static class Session {
        long token;
        PunishmentForm form;
    }

    private static final class Cases extends Session {
        CasePage page;
        Punishment selected;
        boolean confirming;
    }

    private static final class Create extends Session {
        final String action;
        final Map<String, Player> choices = new HashMap<>();
        int page;
        Player target;

        Create(String action) {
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
        var session = new Create(action);
        sessions.put(player, session);
        showPlayers(player, session, null);
    }

    private void showPlayers(Player admin, Create session, String notice) {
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
        if (session instanceof Cases cases) {
            try {
                handleCases(admin, cases, result);
            } catch (SQLException e) {
                databaseError(admin, e);
            } catch (IllegalArgumentException e) {
                error(admin, e.getMessage());
            }
        } else if (session instanceof Create create) {
            handleCreate(admin, create, result);
        }
    }

    private void handleCreate(Player admin, Create session, MenuResult result) {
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
            select(admin, session, result);
        }
    }

    // Update only the affected table. Both fields stay in the original submit context.
    private void select(Player admin, Session session, MenuResult result) {
        PunishmentForm form = session.form;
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
                if (session instanceof Cases cases) update(admin, "timing", CaseView.timing(cases.selected, form));
                else update(admin, "durations", ModerationView.durations(form));
                return;
            }
        }
    }

    private void update(Player admin, String section, TableBuilder view) {
        MenuBuilder.of(view).id(menuId).update(admin, section);
    }

    private void apply(Player admin, Create session, MenuResult result) {
        int minutes;
        String reason;
        try {
            minutes = session.form.minutes(result.getString("period", ""));
            reason = session.form.reason(result.getString("reason", ""));
        } catch (IllegalArgumentException e) {
            error(admin, e.getMessage());
            return;
        }
        close(admin);
        banService.execute(admin, session.action, Integer.toString(session.target.id), Integer.toString(minutes), reason);
    }

    public void showCases(Player admin, String argument) {
        if (!admin.admin) {
            admin.sendMessage("[red]Not enough permissions!");
            return;
        }
        try {
            int page = Integer.parseInt(argument);
            if (page < 1 || page > 1_000_000) throw new NumberFormatException();
            var session = new Cases();
            sessions.put(admin, session);
            list(admin, session, page, null);
        } catch (NumberFormatException e) {
            admin.sendMessage("[red]Invalid page. Try /apunishments 1.");
        } catch (SQLException e) {
            databaseError(admin, e);
        }
    }

    private void list(Player admin, Cases session, int page, String notice) throws SQLException {
        session.page = banService.cases(page);
        session.selected = null;
        session.confirming = false;
        show(admin, session, CaseView.list(session.page, notice));
    }

    private void handleCases(Player admin, Cases session, MenuResult result) throws SQLException {
        int page = session.page.number();
        if (session.selected == null) {
            if (result.is("previous") || result.is("next")) {
                list(admin, session, page + (result.is("next") ? 1 : -1), null);
                return;
            }
            for (var item : session.page.cases()) {
                if (!result.is("case:" + item.id())) continue;
                session.selected = item;
                session.form = PunishmentForm.existing(item.reason());
                show(admin, session, CaseView.editor(item, session.form));
                return;
            }
            return;
        }

        Punishment item = session.selected;
        if (result.is("list")) {
            list(admin, session, page, null);
        } else if (result.is("revoke") || result.is("cancel-revoke")) {
            session.confirming = result.is("revoke");
            update(admin, "revoke", CaseView.revoke(item, session.confirming));
        } else if (result.is("confirm-revoke") && session.confirming) {
            boolean changed = banService.revoke(admin, item);
            list(admin, session, page, outcome(item, changed, "revoked"));
        } else if (result.is("save")) {
            var form = session.form;
            long expiry = form.editedExpiry(item.expiry(), result.getString("period", ""), System.currentTimeMillis());
            String reason = form.reason(result.getString("reason", form.detail));
            boolean changed = banService.edit(admin, item, reason, expiry);
            list(admin, session, page, outcome(item, changed, "updated"));
        } else if (result.is("keep")) {
            session.form.duration = null;
            update(admin, "timing", CaseView.timing(item, session.form));
        } else {
            select(admin, session, result);
        }
    }

    private String outcome(Punishment item, boolean changed, String action) {
        return changed ? ModerationView.SELECTED + "Case #" + item.id() + " " + action + "."
                : "[salmon]Case changed or expired. List refreshed.";
    }

    private void error(Player admin, String message) {
        update(admin, "error", table().add(label("[salmon]" + message).wrap().growX().padTop(10)));
    }

    private void databaseError(Player admin, SQLException e) {
        Log.err("[ServerUnify] Case menu database error", e);
        close(admin);
        admin.sendMessage("[red]Database error. Check the server log.");
    }

    private void close(Player admin) {
        sessions.remove(admin);
        Call.hideMenuBuilder(admin.con, menuId);
    }
}
