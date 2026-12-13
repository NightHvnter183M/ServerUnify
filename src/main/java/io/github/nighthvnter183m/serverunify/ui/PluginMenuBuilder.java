package io.github.nighthvnter183m.serverunify.ui;

import io.github.nighthvnter183m.serverunify.moderation.BanService;
import mindustry.gen.Call;
import mindustry.gen.Groups;
import mindustry.gen.Player;
import mindustry.ui.Menus;
import mindustry.ui.builder.MenuBuilder;
import mindustry.ui.builder.UiBuilder;

import static mindustry.ui.builder.UiBuilder.*;

public class PluginMenuBuilder {

    public void init() {
        banMenuId = Menus.registerMenuBuilder((player, result) -> {
            if (result.result != null && result.result.startsWith("ban:")) {
                String reason = result.getString("reason", "");
                String period = result.getString("period", "");
                String targetUuid = result.result.substring(4);
                Player target = Groups.player.find(p -> p.uuid().equals(targetUuid));
                if (target != null) banService.ban(player, target, period, reason);
                Call.hideMenuBuilder(player.con, banMenuId);
            }
        });
    }
    private int banMenuId;
    private final BanService banService;

    public void showBanMenu(Player player) {
        UiBuilder.TableBuilder playerList = table().add(defaults().pad(4).growX().height(45));
        Groups.player.each(target -> !target.admin, target -> {
            playerList
                    .add(button(target.coloredName())
                    .clicked("ban:" + target.uuid()))
                    .row();
        });

        UiBuilder.TableBuilder banBuilder = table()
                .add(defaults().pad(4))
                .add(label("Ban a player"))
                .row()
                .add(field("").id("reason").hint("Reason...").growX())
                .row()
                .add(field("").id("period").hint("Period...").growX())
                .row()
                .add(pane().add(playerList).maxHeight(350).growX());
        MenuBuilder.of(banBuilder)
                .id(banMenuId)
                .title("Ban a player")
                .hideOnClick(false)
                .show(player);
    }

    public PluginMenuBuilder(BanService banService) {
        this.banService = banService;
    }
}