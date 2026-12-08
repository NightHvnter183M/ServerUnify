package main;

import arc.files.Fi;
import arc.struct.ObjectMap;
import arc.util.Log;
import arc.util.serialization.Json;
import arc.util.serialization.JsonWriter;
import mindustry.Vars;
import mindustry.type.UnitType;

public class RulesChanger {
    String FILE_NAME = "ServerUnify.json";
    public ObjectMap<String, Unit> allUnits = new ObjectMap<>();
    private final Json jason = new Json();
    public void init(Fi configFolder) {
        Fi configFile = configFolder.child(FILE_NAME);
        if (!configFile.exists()) {
            if (createConfig(configFile)) {
                Log.info("[ServerUnify] - Created a " + FILE_NAME + "!");
            } else {
                Log.err("[ServerUnify] - Error creating a " + FILE_NAME);
            }
        } else {
            if (loadConfig(configFile)) {
                Log.info("[ServerUnify] - Loaded a " + FILE_NAME + "!");
                changeRules();
            }
            else {
                Log.err("[ServerUnify] - Error loading a " + FILE_NAME);
            }
        }

    }

    //For now, it returns boolean, but always true. At first there was a block of try/catch, which was used by Genson, but now it isn't needed
    //I guess it will be void function later
    //Nvm, mow it should work well
    private boolean createConfig(Fi configFile){
        allUnits.clear();
        for (UnitType type : Vars.content.units()) {
            Unit unitData = new Unit(type.name, false,
                    type.health, type.armor, type.speed, 1f, 1f);
            allUnits.put(type.name, unitData);
        }
        try {
            //Not using pretty print instantly bcz it ignores setUsePrototype, so the file cannot be read
            String rawJson = jason.toJson(allUnits, ObjectMap.class, Unit.class);
            String formattedJson = jason.prettyPrint(rawJson);
            configFile.writeString(formattedJson);
            return true;
        } catch (Exception e) {
            Log.err("[ServerUnify] Failed to create a config: ", e);
            return false;
        }
    }

    @SuppressWarnings("unchecked")
    private boolean loadConfig(Fi configFile) {
        try {
            allUnits.clear();
            allUnits = jason.fromJson(ObjectMap.class, Unit.class, configFile);
            return true;
        } catch (Exception e) {
            Log.err("[ServerUnify] Failed to load a config:", e);
            return false;
        }
    }

    private void changeRules () {
        Log.info("[ServerUnify] Loading rules...");

    }

    public RulesChanger() {
        jason.setOutputType(JsonWriter.OutputType.json);
        jason.setUsePrototypes(false);
    }
}

