package io.github.nighthvnter183m.serverunify.ui;

import io.github.nighthvnter183m.serverunify.moderation.BanService;
import mindustry.gen.Groups;
import mindustry.gen.Player;
import mindustry.ui.Menus;
import mindustry.ui.builder.MenuBuilder;
import mindustry.ui.builder.UiBuilder;

import static mindustry.ui.builder.UiBuilder.*;

public class PluginMenuBuilder {
    private int menuId;
    private final BanService banService;

    public PluginMenuBuilder(BanService banService) {
        this.banService = banService;
    }

    public void init() {
        menuId = Menus.registerMenuBuilder((player, result) -> {
            if (result == null || result.wasCancelled()) return;
            String[] action = result.result.split(":", 2);
            if (action.length != 2 || !(action[0].equals("ban") || action[0].equals("mute"))) return;
            banService.execute(player, action[0], action[1], result.getString("period", ""),
                    result.getString("reason", ""));
        });
    }

    public void showMenu(Player player, String action) {
        if (!player.admin) {
            player.sendMessage("[red]Not enough permissions!");
            return;
        }
        UiBuilder.TableBuilder playerList = table().add(defaults().pad(4).growX().height(45));
        Groups.player.each(target -> !target.admin, target -> {
            playerList.add(button("#" + target.id + " " + target.coloredName())
                    .clicked(action + ":" + target.id)).row();
        });
        UiBuilder.TableBuilder builder = table()
                .add(defaults().pad(4))
                .add(field("").id("reason").hint("Reason...").growX())
                .row()
                .add(field("").id("period").hint("Minutes (-1 = permanent)").growX())
                .row()
                .add(pane().add(playerList).maxHeight(350).growX());
        MenuBuilder.of(builder)
                .id(menuId)
                .title(action.equals("ban") ? "Ban a player" : "Mute a player")
                .show(player);
    }
}
