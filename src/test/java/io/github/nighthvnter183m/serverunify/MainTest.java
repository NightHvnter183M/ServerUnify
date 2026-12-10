package io.github.nighthvnter183m.serverunify;

import arc.util.CommandHandler;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;

public class MainTest {
    @Test
    void registerServerCommands() {
        CommandHandler handler = new CommandHandler("");
        Main plugin = new Main();
        plugin.registerServerCommands(handler);
        assertNotNull(handler.getCommandList().find(c -> c.text.equals("reconfigurations")));
    }
}