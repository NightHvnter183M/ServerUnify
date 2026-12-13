package io.github.nighthvnter183m.serverunify;


import arc.Core;
import arc.Events;
import arc.files.Fi;
import arc.util.CommandHandler;
import io.github.nighthvnter183m.serverunify.moderation.BanService;
import io.github.nighthvnter183m.serverunify.moderation.DataBaseConnector;
import io.github.nighthvnter183m.serverunify.ui.PluginMenuBuilder;
import io.github.nighthvnter183m.serverunify.units.RulesChanger;
import mindustry.game.EventType;
import mindustry.gen.Player;
import mindustry.mod.Plugin;

public class Main extends Plugin {

    private final RulesChanger rulesChanger = new RulesChanger();
    private final DataBaseConnector dataBaseConnector = new DataBaseConnector();
    private final BanService banService = new BanService(dataBaseConnector);
    private final PluginMenuBuilder pluginMenuBuilder = new PluginMenuBuilder(banService);
    private Fi configFolder;
    @Override
    public void init() {
        configFolder = getConfigFolder();
        dataBaseConnector.initDataBase();
        Events.on(EventType.ServerLoadEvent.class, event -> {
            Core.app.post(() -> rulesChanger.init(configFolder));
        });
        Events.on(EventType.PlayerConnect.class, event -> {
            Player p = event.player;
            if (dataBaseConnector.isBanned(p.uuid(), p.con.address)) p.kick("You have been banned!");
        });
    }

    @Override
    public void registerClientCommands (CommandHandler handler) {
        handler.<Player>register("aban", "ban a player", (args, player) -> {
            if (player.admin) {
                pluginMenuBuilder.showBanMenu(player);
            } else {
                player.sendMessage("[red]Not enough permissions!");
            }
        });
    }

    @Override
    public void registerServerCommands (CommandHandler handler) {
        handler.register("reconfigurations", "reload configurations", args -> {
            Core.app.post(() -> rulesChanger.init(configFolder));
        });
    }
}