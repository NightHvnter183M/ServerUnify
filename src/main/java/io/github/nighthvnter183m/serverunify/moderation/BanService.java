 package io.github.nighthvnter183m.serverunify.moderation;

import mindustry.gen.Player;

public class BanService {

    private final DataBaseConnector dataBaseConnector;

    public void ban(Player moder, Player target, String strPeriod, String reason) {
        if (target == null) {
            moder.sendMessage("[red]Player left");
            return;
        }
        if (!moder.admin) {
            moder.sendMessage("[red]Error banning an admin");
            return;
        }
        if (moder == target) {
            moder.sendMessage("Banning yourself: aborted");
            return;
        }
        int period;
        try {
            period = Integer.parseInt(strPeriod);
        } catch (NumberFormatException e) {
            moder.sendMessage("[red]Could ban a player: wrong period");
            return;
        }
        if (!dataBaseConnector.ban(moder.name, moder.uuid(), target.name, target.uuid(), target.ip(), period, reason)) moder.sendMessage("[red]Error saving ban. SQL error");
        else {
            moder.sendMessage(String.format("Banned a player %s for %d minutes", target.name, period));
            target.kick(reason.isBlank() ? "Banned" : reason, period == -1 ? Long.MAX_VALUE / 4 : period * 60_000L);
        }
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
