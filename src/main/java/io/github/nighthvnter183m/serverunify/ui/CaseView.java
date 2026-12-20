package io.github.nighthvnter183m.serverunify.ui;

import io.github.nighthvnter183m.serverunify.moderation.BanService.CasePage;
import io.github.nighthvnter183m.serverunify.moderation.DataBaseConnector.Punishment;
import mindustry.gen.Iconc;
import mindustry.ui.builder.UiBuilder.TableBuilder;

import static io.github.nighthvnter183m.serverunify.ui.ModerationView.*;
import static mindustry.ui.builder.UiBuilder.*;

final class CaseView {
    private CaseView() {}

    private static String remaining(Punishment item) {
        if (item.expiry() == -1) return "Permanent";
        long minutes = Math.max(0, (item.expiry() - System.currentTimeMillis() + 59_999) / 60_000);
        if (minutes == 0) return "Expired";
        long days = minutes / 1440, hours = minutes / 60 % 24;
        if (days > 0) return days + "d " + hours + "h";
        if (hours > 0) return hours + "h " + minutes % 60 + "m";
        return minutes + "m";
    }

    private static String kind(Punishment item) {
        return item.type().equals("ban") ? "[salmon]" + Iconc.hammer + " Ban" : "[accent]" + Iconc.volumeOff + " Mute";
    }

    static TableBuilder list(CasePage page, String notice) {
        var list = table();
        if (notice != null) list.add(label(notice).wrap().growX().padBottom(10)).row();
        if (page.cases().isEmpty()) {
            list.add(label(DIM + "No active bans or mutes.").pad(8)).row();
        }
        for (var item : page.cases()) {
            var summary = table()
                    .add(label(kind(item) + "  " + DIM + "#" + item.id()).align("left"))
                    .add(label(SELECTED + remaining(item)).expandX().align("right"));
            var info = table().add(summary.growX()).row()
                    .add(label("[white]" + item.name()).wrap().labelAlign("left").growX().padTop(4));
            list.add(buttonTable().style("grayt").margin(10).clicked("case:" + item.id())
                    .add(info.growX()).add(label("[accent]" + Iconc.rightOpen).padLeft(10))
                    .growX().minWidth(0).padBottom(5)).row();
        }
        addPaging(list, page.number() - 1, page.pages());
        return panel(Iconc.list + "  Active cases", list);
    }

    static TableBuilder editor(Punishment item, PunishmentForm form) {
        var header = table().background("pane-solid").margin(10)
                .add(label("[white]" + item.name()).wrap().growX().labelAlign("left"))
                .add(button(SELECTED + Iconc.list + "  Cases").style("grayt").clicked("list").width(106).height(38));
        var content = table()
                .add(header.growX().padBottom(12)).row()
                .add(reasons(form).id("reasons").growX()).row()
                .add(reasonField(form.detail)).row()
                .add(timing(item, form).id("timing").growX().padTop(12)).row()
                .add(table().growX().padTop(6)
                        .add(label(DIM + "Set or adjust time").expandX().align("left").condition(WIDE))
                        .add(label(DIM + "Custom").expandX().align("left").condition(COMPACT))
                        .add(field("").id("period").hint(item.expiry() == -1 ? "1d 8h" : "3d, +1d, -8h")
                                .maxLength(48).width(166).height(42))).row()
                .add(label(DIM + "Custom time overrides the selection.").wrap().labelAlign("left").growX().padTop(6)).row()
                .add(table().id("error").growX()).row()
                .add(button(SELECTED + Iconc.ok + "  Save changes").clicked("save").growX().height(50).padTop(12)).row()
                .add(revoke(item, false).id("revoke").growX().padTop(6));
        return panel(Iconc.pencil + "  Edit " + item.type() + " #" + item.id(), content);
    }

    static TableBuilder timing(Punishment item, PunishmentForm form) {
        String current = remaining(item) + (item.expiry() == -1 ? "" : " left");
        return table().add(table().growX().padBottom(6)
                        .add(label("[accent]" + Iconc.waves + "  " + current).expandX().align("left"))
                        .add(button(form.duration == null ? SELECTED + Iconc.ok + " Keep" : "Keep")
                                .clicked("keep").style("grayt").width(104).height(40))).row()
                .add(durations(form).growX());
    }

    static TableBuilder revoke(Punishment item, boolean confirm) {
        if (!confirm) {
            return table().add(button("[salmon]" + Iconc.cancel + "  Revoke " + item.type())
                    .clicked("revoke").style("grayt").growX().height(44));
        }
        return table().add(button("Cancel").style("grayt").clicked("cancel-revoke").height(44).growX())
                .add(button("[salmon]Confirm revoke").style("grayt").clicked("confirm-revoke").height(44).growX().padLeft(4));
    }
}
