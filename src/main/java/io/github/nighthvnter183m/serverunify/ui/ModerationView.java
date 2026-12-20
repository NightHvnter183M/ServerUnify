package io.github.nighthvnter183m.serverunify.ui;

import arc.util.Scaling;
import arc.util.Strings;
import mindustry.gen.Iconc;
import mindustry.gen.Player;
import mindustry.ui.builder.UiBuilder.*;

import java.util.List;
import java.util.StringJoiner;

import static io.github.nighthvnter183m.serverunify.ui.PunishmentForm.*;
import static mindustry.ui.builder.UiBuilder.*;

final class ModerationView {
    private static final String GOLD = "ffd37f", TEAL = "65e3ce", MUTED = "a8b1be";
    static final String DIM = "[#" + MUTED + "]", SELECTED = "[#" + TEAL + "]";

    static final String WIDE = "width >= 530", COMPACT = "width < 530";

    private ModerationView() {}

    private static ImageBuilder line(String color) {
        return image("whiteui").color(color).height(3).growX();
    }

    private static String actionTitle(String action) {
        return action.equals("ban") ? Iconc.hammer + "  Ban player" : Iconc.volumeOff + "  Mute player";
    }

    static TableBuilder panel(String title, TableBuilder content) {
        var heading = table()
                .add(label("[accent]" + title))
                .add(space().growX())
                .add(label(DIM + "ServerUnify").condition(WIDE));
        var card = table().background("pane").margin(16)
                .add(heading.growX()).row()
                .add(line(GOLD).padTop(10).padBottom(12)).row()
                .add(content.growX());
        var bg = image("whiteui").color("222932f5");
        return table().add(pane().style("smallPane").maxHeight(680)
                .add(stack().condition(WIDE).add(bg).add(card).width(500))
                .add(stack().condition(COMPACT).add(bg).add(card).width(316)));
    }

    private static TableBuilder identity(Player player) {
        var unit = player.unit();
        String icon = unit == null || unit.type == null ? "players" : "unit-" + unit.type.name + "-ui";
        String name = Strings.stripColors(player.name).replace('[', '(').replaceAll("\\p{Cntrl}", " ").strip();
        return table()
                .add(image(icon).placeholder("players").scaling(Scaling.fit).size(34).padRight(12))
                .add(label("[white]" + name).wrap().labelAlign("left").growX())
                .add(label(DIM + "#" + player.id).padLeft(8));
    }

    static TableBuilder picker(String action, List<Player> players, int page, int pages, String notice) {
        var list = table();
        if (notice != null) list.add(label("[salmon]" + notice).wrap().growX().padBottom(10)).row();
        if (players.isEmpty()) {
            list.add(label(DIM + "No eligible players online.").wrap().growX().pad(16)).row();
        } else {
            list.add(label("Select a player").align("left").padBottom(8)).row();
            for (Player player : players) {
                list.add(buttonTable().style("grayt").margin(10).clicked("pick:" + player.id)
                        .add(identity(player).growX())
                        .add(label("[accent]" + Iconc.rightOpen).padLeft(16))
                        .growX().minWidth(0).minHeight(54).padBottom(4)).row();
            }
        }
        addPaging(list, page, pages);
        return panel(actionTitle(action), list);
    }

    static void addPaging(TableBuilder list, int page, int pages) {
        if (pages > 1) {
            list.add(table().growX().padTop(8)
                    .add(button("" + Iconc.leftOpen).style("grayt").clicked("previous").disabled(page == 0).size(44))
                    .add(label((page + 1) + "  /  " + pages).expandX())
                    .add(button("" + Iconc.rightOpen).style("grayt").clicked("next").disabled(page + 1 == pages).size(44)));
        }
    }

    static TableBuilder editor(String action, Player target, PunishmentForm form) {
        var player = table().background("pane-solid").margin(10)
                .add(identity(target).growX())
                .add(button(SELECTED + "Change").style("grayt").clicked("change").width(94).height(36).padLeft(16).condition(WIDE))
                .add(button(SELECTED + Iconc.undo).style("grayt").clicked("change").size(38).padLeft(8).condition(COMPACT));
        var content = table()
                .add(player.growX().padBottom(14)).row()
                .add(reasons(form).id("reasons").growX()).row()
                .add(reasonField("")).row()
                .add(line("424852").height(2).padTop(14).padBottom(12)).row()
                .add(label("[accent]" + Iconc.waves + "  Duration").align("left").padBottom(8)).row()
                .add(durations(form).id("durations").growX()).row()
                .add(table().growX().padTop(6)
                        .add(label(DIM + "Custom time overrides preset").align("left").expandX().condition(WIDE))
                        .add(label(DIM + "Override time").align("left").expandX().condition(COMPACT))
                        .add(field("").id("period").hint("1d 8h").maxLength(48).width(126).height(42))).row()
                .add(table().id("error").growX()).row()
                .add(button(action.equals("ban") ? "[salmon]" + Iconc.hammer + "  Apply ban" :
                        "[accent]" + Iconc.volumeOff + "  Apply mute").clicked("apply").growX().height(52).padTop(14));
        return panel(actionTitle(action), content);
    }

    static TableBuilder reasonField(String detail) {
        return table().growX().padTop(6)
                .add(label(DIM + Iconc.pencil + "  Custom reason").align("left").expandX().condition(WIDE))
                .add(field(detail).id("reason").hint("Optional details").maxLength(200).width(250).height(42).condition(WIDE))
                .add(field(detail).id("reason").hint("Custom reason (optional)").maxLength(200).width(276).height(42).condition(COMPACT));
    }

    static TableBuilder reasons(PunishmentForm form) {
        StringJoiner names = new StringJoiner(", ");
        for (Reason reason : form.reasons) names.add(reason.label);
        String title = form.expanded ? "Select reasons" : names.length() == 0 ? "Choose reasons" : SELECTED + names;
        var section = table().add(buttonTable().style("grayt").margin(12).clicked("expand").growX().minWidth(0)
                .add(label("[accent]" + Iconc.tags).padRight(12))
                .add(label(title).wrap().growX().labelAlign("left"))
                .add(label("[accent]" + (form.expanded ? Iconc.upOpen : Iconc.downOpen)).padLeft(10)));
        if (form.expanded) {
            var options = table();
            var column = table();
            int count = 0;
            for (Reason reason : Reason.values()) {
                boolean selected = form.reasons.contains(reason);
                var choice = buttonTable().style("flatt").margin(8).clicked("reason:" + reason)
                        .add(label(selected ? SELECTED + Iconc.ok : DIM + Iconc.add).width(24))
                        .add(label((selected ? SELECTED : "[white]") + reason.label).labelAlign("left").wrap().minWidth(0).growX())
                        .growX().uniformX().minWidth(0).minHeight(42).pad(1);
                options.add(choice);
                column.add(choice).row();
                if (++count % 2 == 0) options.row();
            }
            section.row().add(options.growX().condition(WIDE)).add(column.growX().condition(COMPACT));
        }
        return section;
    }

    static ButtonTableBuilder option(String label, String action, boolean selected) {
        return buttonTable().style("grayt").margin(0).clicked(action)
                .add(label((selected ? SELECTED : "[white]") + label).pad(6).expand()).row()
                .add(line(selected ? TEAL : "393d44")).height(46).growX().pad(1);
    }

    static TableBuilder durations(PunishmentForm form) {
        var buttons = table();
        var longTimes = table();
        var shortTimes = table();
        for (Duration preset : Duration.values()) {
            boolean selected = preset == form.duration;
            var option = option(preset.label, "duration:" + preset, selected);
            buttons.add(option);
            (preset.ordinal() < 3 ? longTimes : shortTimes).add(option);
        }
        return table().add(buttons.growX().condition(WIDE))
                .add(table().add(longTimes.growX()).row().add(shortTimes.growX()).growX().condition(COMPACT));
    }
}
