package io.github.nighthvnter183m.serverunify;

import arc.util.Log;
import io.github.nighthvnter183m.serverunify.units.RulesChanger;
import mindustry.Vars;
import mindustry.core.Version;
import mindustry.mod.Mods.LoadedMod;

///Is shown after initialling
public class Banner {

    private static final String[] LOGO = {
            "&y        .';:cccccccccc:;'.        ",
            "&y     .';:cccccccccccccccc:;'.     ",
            "&y   .;ccccccccccc&lwX&ycccccccccccc;.   ",
            "&y  .:ccccccccccc&lwWWW&ycccccccccccc:.  ",
            "&y .;ccccccccccc&lwWWWWW&ycccccccccccc;. ",
            "&y ;ccccccccccccc&lwMMM&ycccccccccccccc; ",
            "&y ;ccccccccccccc&lwMMM&ycccccccccccccc; ",
            "&y ;ccccccccccccc&lwMMM&ycccccccccccccc; ",
            "&y ;ccc&lwWWWMMMMMMMMMMMMMMMMMMWWW&yccc; ",
            "&y ;c&lwXWWWMMMMMMMMMMMMMMMMMMMMWWWX&yc; ",
            "&y ;ccc&lwWWWMMMMMMMMMMMMMMMMMMWWW&yccc; ",
            "&y ;ccccccccccccc&lwMMM&ycccccccccccccc; ",
            "&y ;ccccccccccccc&lwMMM&ycccccccccccccc; ",
            "&y ;ccccccccccccc&lwMMM&ycccccccccccccc; ",
            "&y .;ccccccccccc&lwWWWWW&ycccccccccccc;. ",
            "&y  .:ccccccccccc&lwWWW&ycccccccccccc:.  ",
            "&y   .;ccccccccccc&lwX&ycccccccccccc;.   ",
            "&y     .';:cccccccccccccccc:;'.     ",
            "&y        .';:cccccccccc:;'.        "
    };

    public static void print(RulesChanger rc){
        LoadedMod mod = Vars.mods.getMod(Main.class);
        String version = mod == null ? "?" : mod.meta.version;

        String status = !rc.configOk ? "&lrFAILED"
                : rc.configCreated ? "&lyCREATED" : "&lgOK";

        String skipCol = rc.skipped == 0 ? "&lg" : "&lr";
        String unkCol  = rc.unknown == 0 ? "&lg" : "&lr";
        String applied = "&lg" + rc.applied + " ok&fr, "
                + skipCol + rc.skipped + " skipped&fr, "
                + unkCol + rc.unknown + " unknown";

        String[] info = {
                "&lwserverunify@mindustry",
                "---------------------",
                "&lbPlugin:&fr ServerUnify v" + version,
                "&lbType:&fr server-side plugin",
                "&lbGame:&fr Mindustry v" + Version.build,
                "&lbJava:&fr" +  Runtime.version(),
                "&lbAuthor:&fr NightHvnter183M",
                "&lbServer:&fr Foundation PvP",
                "&lbLicense:&fr Apache-2.0",
                "&lbConfig:&fr ServerUnify-Units.json",
                "&lbStatus:&fr " + status,
                "&lbUnits:&fr " + rc.totalUnits() + " total, " + rc.modifiedUnits() + " modified",
                "&lbApplied:&fr " + applied,
                "&lbLoad:&fr " + rc.loadTimeMs + " ms",
                "&lbReload:&fr reconfigurations",
                "&lbRepo:&fr github.com/NightHvnter183M/ServerUnify",
                "",
                "&k███&r███&g███&y███&b███&p███&c███&w███",
                "&lk███&lr███&lg███&ly███&lb███&lm███&lc███&lw███"
        };

        for(int i = 0; i < LOGO.length; i++){
            Log.info(LOGO[i] + "    " + info[i]);
        }
    }
}