package main;


import arc.files.Fi;
import arc.util.CommandHandler;
import mindustry.mod.Plugin;

public class Main extends Plugin {

    private final RulesChanger rulesChanger = new RulesChanger();

    @Override
    public void init() {
        Fi configFolder = getConfigFolder();
        rulesChanger.init(configFolder);
    }

    public void registerClientCommands (CommandHandler handler) {

    }

    public void registerServerCommands (CommandHandler handler) {

    }
}
