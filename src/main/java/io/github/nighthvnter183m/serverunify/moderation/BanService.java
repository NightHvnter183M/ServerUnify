package io.github.nighthvnter183m.serverunify.moderation;

import mindustry.gen.Player;

public class BanService {

    private final DataBaseConnector dataBaseConnector;

    public void ban(Player moder, Player target, String strPeriod, String reason) {
        if (!moder.admin) return;
        int period;
        try {
            period = Integer.parseInt(strPeriod);
        } catch (NumberFormatException e) {
            moder.sendMessage("[red]Could ban a player: wrong period");
            return;
        }
        dataBaseConnector.ban(moder.name, moder.uuid(), target.name, target.uuid(), target.ip(), period, reason);
        moder.sendMessage(String.format("Banned a player %s for %d minutes", target.name, period));
        target.kick("reason", period);
    }

    public void mute(Player moder) {

    }

    public void unBan(Player moder) {

    }

    public void unMute(Player moder) {

    }

    public BanService (DataBaseConnector dataBaseConnector){
        this.dataBaseConnector = dataBaseConnector;
    }
}
