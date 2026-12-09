package io.github.nighthvnter183m.serverunify;


import arc.Events;
import arc.files.Fi;
import arc.util.CommandHandler;
import arc.util.Log;
import mindustry.game.EventType;
import mindustry.mod.Plugin;

public class Main extends Plugin {

    private final RulesChanger rulesChanger = new RulesChanger();
    private Fi configFolder;
    @Override
    public void init() {
        configFolder = getConfigFolder();
        Events.on(EventType.ServerLoadEvent.class, event -> {
            rulesChanger.init(configFolder);
        });
    }

    @Override
    public void registerClientCommands (CommandHandler handler) {

    }

    @Override
    public void registerServerCommands (CommandHandler handler) {
        handler.register("reconfigurations", "reload configurations", args -> {
            rulesChanger.init(configFolder);
        });
    }
}