package io.github.nighthvnter183m.serverunify;

import arc.Core;
import arc.Events;
import arc.files.Fi;
import arc.util.CommandHandler;
import arc.util.Log;
import io.github.nighthvnter183m.serverunify.discord.DoctorBridge;
import io.github.nighthvnter183m.serverunify.moderation.BanService;
import io.github.nighthvnter183m.serverunify.moderation.DataBaseConnector;
import io.github.nighthvnter183m.serverunify.ui.PluginMenuBuilder;
import io.github.nighthvnter183m.serverunify.units.RulesChanger;
import mindustry.Vars;
import mindustry.game.EventType;
import mindustry.gen.Player;
import mindustry.mod.Plugin;

import java.sql.SQLException;

public class Main extends Plugin {
    private final RulesChanger rulesChanger = new RulesChanger();
    private DataBaseConnector dataBaseConnector;
    private BanService banService;
    private PluginMenuBuilder pluginMenuBuilder;
    private DoctorBridge doctorBridge;
    private Fi configFolder;

    @Override
    public void init() {
        configFolder = getConfigFolder();
        Events.on(EventType.ServerLoadEvent.class, event -> Core.app.post(() -> rulesChanger.init(configFolder)));
        DoctorBridge.Config config = null;
        try {
            config = DoctorBridge.Config.load(configFolder);
            if (config == null) Log.info("[ServerUnify] DoctorBot disabled. Running in standalone mode.");
        } catch (RuntimeException e) {
            // Parsing errors can contain the token.
            Log.err("[ServerUnify] Check DoctorBot.json. Discord integration is disabled.");
        }
        try {
            dataBaseConnector = new DataBaseConnector(configFolder.child("server-unify.db").file().toPath(), config != null);
        } catch (SQLException e) {
            Log.err("[ServerUnify] Cannot load database. Moderation is disabled.", e);
            return;
        }
        banService = new BanService(dataBaseConnector);
        pluginMenuBuilder = new PluginMenuBuilder(banService);
        pluginMenuBuilder.init();
        Vars.netServer.admins.addChatFilter(banService::filterMessage);
        Events.on(EventType.ConnectPacketEvent.class, event -> banService.checkBan(event.connection, event.packet.uuid));
        Events.on(EventType.DisposeEvent.class, event -> {
            if (doctorBridge != null) doctorBridge.close();
            try {
                dataBaseConnector.close();
            } catch (SQLException e) {
                Log.err("[ServerUnify] Error closing database", e);
            }
        });
        if (config != null) {
            doctorBridge = new DoctorBridge(config, dataBaseConnector, banService);
            doctorBridge.start();
            Log.info("[ServerUnify] Started @", config);
        }
    }

    @Override
    public void registerClientCommands(CommandHandler handler) {
        for (String action : new String[]{"ban", "mute"}) {
            handler.<Player>register("a" + action, action + " a player", (args, player) -> {
                if (pluginMenuBuilder == null) player.sendMessage("[red]Moderation unavailable.");
                else pluginMenuBuilder.showMenu(player, action);
            });
            handler.<Player>register("aun" + action, "<case>", "remove a " + action, (args, player) -> {
                if (banService == null) player.sendMessage("[red]Moderation unavailable.");
                else banService.execute(player, "un" + action, args[0], "0", "");
            });
        }
        handler.<Player>register("apunishments", "[page]", "show active punishments", (args, player) -> {
            if (banService == null) player.sendMessage("[red]Moderation unavailable.");
            else banService.execute(player, "active", args.length == 0 ? "1" : args[0], "0", "");
        });
    }

    @Override
    public void registerServerCommands(CommandHandler handler) {
        handler.register("reconfigurations", "reload configurations", args ->
                Core.app.post(() -> rulesChanger.init(configFolder)));
    }
}
