package io.github.nighthvnter183m.serverunify;

import arc.files.Fi;
import arc.struct.ObjectMap;
import arc.struct.ObjectSet;
import arc.util.Log;
import arc.util.serialization.Json;
import arc.util.serialization.JsonWriter;
import mindustry.Vars;
import mindustry.entities.bullet.BulletType;
import mindustry.entities.bullet.ContinuousLaserBulletType;
import mindustry.entities.bullet.LaserBulletType;
import mindustry.gen.Groups;
import mindustry.type.UnitType;
import mindustry.type.Weapon;

public class RulesChanger {
    private final String fileName = "ServerUnify-Units.json";
    //Yes, now class Units is SerializedUnits
    private ObjectMap<String, SerializedUnit> allUnits = new ObjectMap<>();
    private final Json jason = new Json();
    public void init(Fi configFolder) {
        Fi configFile = configFolder.child(fileName);
        if (!configFile.exists()) {
            if (createConfig(configFile)) {
                Log.info("[ServerUnify] - Created a " + fileName + "!");
            } else {
                Log.err("[ServerUnify] - Error creating a " + fileName);
            }
        } else {
            if (loadConfig(configFile)) {
                Log.info("[ServerUnify] - Loaded a " + fileName + "!");
                checkChangedUnits();
            }
            else {
                Log.err("[ServerUnify] - Error loading a " + fileName);
            }
        }

    }

    private boolean createConfig(Fi configFile){
        allUnits.clear();
        for (UnitType type : Vars.content.units()) {
            SerializedUnit serializedUnitData = new SerializedUnit(type.name, false,
                    type.health, type.armor, type.speed, 1f, 1f);
            allUnits.put(type.name, serializedUnitData);
        }
        try {
            //Not using pretty print instantly bcz it ignores setUsePrototype, so the file cannot be read
            String rawJson = jason.toJson(allUnits, ObjectMap.class, SerializedUnit.class);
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
            allUnits = jason.fromJson(ObjectMap.class, SerializedUnit.class, configFile);
            if (allUnits != null) return true;
            else {
                Log.err("[ServerUnify] Config is null, which shouldn't be. Check if the config is valid");
                return false;
            }
        } catch (Exception e) {
            Log.err("[ServerUnify] Failed to load a config:", e);
            return false;
        }
    }

    private void checkChangedUnits() {
        ObjectMap<UnitType, SerializedUnit> changedUnits = new ObjectMap<>();
        for (ObjectMap.Entry<String, SerializedUnit> entry : allUnits.entries()) {
            UnitType unitType = Vars.content.unit(entry.key);
            SerializedUnit serializedUnit = entry.value;
            if (serializedUnit != null &&  serializedUnit.isModified) {
                if (unitType != null) changedUnits.put(unitType, serializedUnit);
                else Log.err("[ServerUnify] - unit not found - " + entry.key);
            }
        }
        changeUnits(changedUnits);
    }

    private void changeUnits(ObjectMap<UnitType, SerializedUnit> changedUnits) {
        Log.info("[ServerUnify] Loading rules...");
        ObjectSet<BulletType> modifiedBullets = new ObjectSet<>();
        for (ObjectMap.Entry<UnitType, SerializedUnit> entry : changedUnits.entries()) {
            UnitType unitType = entry.key;
            SerializedUnit serializedUnit = entry.value;
            if (serializedUnit.health <= 0) {
                Log.err("[ServerUnify] Invalid value of health of " + serializedUnit.name + "!");
                continue;
            }
            if (serializedUnit.defenceValue < 0) {
                Log.err("[ServerUnify] Invalid value of armor of " + serializedUnit.name + "!");
                continue;
            }
            if (serializedUnit.speed <= 0) {
                Log.err("[ServerUnify] Invalid value of speed of " + serializedUnit.name + "!");
                continue;
            }
            unitType.health = serializedUnit.health;
            unitType.armor = serializedUnit.defenceValue;
            unitType.speed = serializedUnit.speed;
            if (serializedUnit.rangeMultiplier != 1) {
                unitType.range *= serializedUnit.rangeMultiplier;
                unitType.maxRange *= serializedUnit.rangeMultiplier;
            }
            //Applies changes for already existing units
            Groups.unit.each(u -> {
                if (u.type == unitType) {
                    u.health = (u.health / u.maxHealth) * unitType.health;
                    u.maxHealth = unitType.health;
                    u.armor = unitType.armor;
                }
            });
            unitType.init();
            Log.info("[ServerUnify] Successfully loaded " + serializedUnit.name);
            for (Weapon weapon : unitType.weapons) if (weapon.bullet != null) modifyBullets(weapon.bullet, serializedUnit.damageMultiplier,
                    serializedUnit.rangeMultiplier, modifiedBullets);
        }
    }

    //Modifying bullets to define damage and range
    private void modifyBullets (BulletType bullet, float damageMultiplier, float rangeMultiplier, ObjectSet<BulletType> modified) {
        if (bullet == null || !modified.add(bullet)) return;
        if (damageMultiplier != 1f) {
            bullet.damage *= damageMultiplier;
            bullet.splashDamage *= damageMultiplier;
            bullet.lightningDamage *= damageMultiplier;
            bullet.shieldDamageMultiplier = damageMultiplier;
        }
        if (rangeMultiplier != 1f) {
            bullet.lifetime *= rangeMultiplier;
            bullet.splashDamageRadius *= rangeMultiplier;
            if (bullet instanceof LaserBulletType laser) laser.length *= rangeMultiplier;
            else if (bullet instanceof ContinuousLaserBulletType contLaser) contLaser.length *= rangeMultiplier;
        }
        if (bullet.fragBullet != null) modifyBullets(bullet.fragBullet, damageMultiplier, rangeMultiplier, modified);
    }

    public RulesChanger() {
        jason.setOutputType(JsonWriter.OutputType.json);
        jason.setUsePrototypes(false);
    }
}