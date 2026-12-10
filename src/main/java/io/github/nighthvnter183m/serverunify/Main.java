package io.github.nighthvnter183m.serverunify;


import arc.Core;
import arc.Events;
import arc.files.Fi;
import arc.util.CommandHandler;
import mindustry.game.EventType;
import mindustry.mod.Plugin;

public class Main extends Plugin {

    private final RulesChanger rulesChanger = new RulesChanger();
    private final DataBaseConnect dataBaseConnect = new DataBaseConnect();
    private Fi configFolder;
    @Override
    public void init() {
        configFolder = getConfigFolder();
        Events.on(EventType.ServerLoadEvent.class, event -> {
            Core.app.post(() -> rulesChanger.init(configFolder));
        });
        dataBaseConnect.initDataBase();
    }

    @Override
    public void registerClientCommands (CommandHandler handler) {

    }

    @Override
    public void registerServerCommands (CommandHandler handler) {
        handler.register("reconfigurations", "reload configurations", args -> {
            Core.app.post(() -> rulesChanger.init(configFolder));
        });
    }
}