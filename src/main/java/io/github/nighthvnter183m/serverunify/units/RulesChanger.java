package io.github.nighthvnter183m.serverunify.units;

import arc.Core;
import arc.files.Fi;
import arc.struct.ObjectMap;
import arc.struct.ObjectSet;
import arc.util.Log;
import arc.util.serialization.Json;
import arc.util.serialization.JsonWriter;
import io.github.nighthvnter183m.serverunify.Banner;
import mindustry.Vars;
import mindustry.entities.bullet.BulletType;
import mindustry.entities.bullet.ContinuousLaserBulletType;
import mindustry.entities.bullet.LaserBulletType;
import mindustry.gen.Groups;
import mindustry.type.UnitType;
import mindustry.type.Weapon;

public class RulesChanger {
    private final String fileName = "ServerUnify-Units.json";
    private ObjectMap<String, SerializedUnit> allUnits = new ObjectMap<>();
    private final Json json = new Json();
    private record UnitBase (float health, float armor, float speed, float range, float maxRange) {}
    private record BulletBase (float damage, float splashDamage, float lightningDamage, float lifetime, float splashDamageRadius, float length) {}
    private final ObjectMap<UnitType, UnitBase> unitBases = new ObjectMap<>();
    private final ObjectMap<BulletType, BulletBase> bulletBases = new ObjectMap<>();
    public boolean configOk, configCreated;
    public int applied, skipped, unknown;
    public long loadTimeMs;

    public int totalUnits(){
        return allUnits == null ? 0 : allUnits.size;
    }

    public int modifiedUnits(){
        if(allUnits == null) return 0;
        int n = 0;
        for(SerializedUnit u : allUnits.values()) if(u != null && u.isModified) n++;
        return n;
    }

    public void init(Fi configFolder) {
        long start = System.currentTimeMillis();
        applied = skipped = unknown = 0;
        configCreated = false;
        Fi configFile = configFolder.child(fileName);
        if (!configFile.exists()) {
            restoreDefaults();
            configOk = createConfig(configFile);
            configCreated = configOk;
            if (configOk) Log.info("[ServerUnify] Created a " + fileName + "!");
            else Log.err("[ServerUnify] Error creating a " + fileName);
        } else {
            configOk = loadConfig(configFile);
            if (configOk) {
                Log.info("[ServerUnify] Loaded a " + fileName + "!");
                checkChangedUnits();
            } else {
                Log.err("[ServerUnify] Error loading a " + fileName);
                restoreDefaults(); //if config couldn't be loaded, plugin sets default values units
            }
        }
        loadTimeMs = System.currentTimeMillis() - start;
        Banner.print(this);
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
            String rawJson = json.toJson(allUnits, ObjectMap.class, SerializedUnit.class);
            String formattedJson = json.prettyPrint(rawJson);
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
            ObjectMap<String, SerializedUnit> loaded = json.fromJson(ObjectMap.class, SerializedUnit.class, configFile);
            if (loaded == null) {
                Log.err("[ServerUnify] Config is null. Check if the config is valid");
                return false;
            }
            allUnits = loaded;
            return true;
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
                else {
                    Log.err("[ServerUnify] Unit not found - " + entry.key);
                    unknown++;
                }
            }
        }
        changeUnits(changedUnits);
    }

    private void changeUnits(ObjectMap<UnitType, SerializedUnit> changedUnits) {
        restoreDefaults();
        Log.info("[ServerUnify] Loading rules...");
        ObjectSet<BulletType> modifiedBullets = new ObjectSet<>();
        for (ObjectMap.Entry<UnitType, SerializedUnit> entry : changedUnits.entries()) {
            UnitType unitType = entry.key;
            SerializedUnit serializedUnit = entry.value;
            rememberUnit(unitType);
            if (serializedUnit.health <= 0 || !Float.isFinite(serializedUnit.health)) {
                Log.err("[ServerUnify] Invalid value of health of " + serializedUnit.name + "!");
                skipped++;
                continue;
            }
            if (serializedUnit.defenceValue < 0 || !Float.isFinite(serializedUnit.defenceValue)) {
                Log.err("[ServerUnify] Invalid value of armor of " + serializedUnit.name + "!");
                skipped++;
                continue;
            }
            if (serializedUnit.speed <= 0 || !Float.isFinite(serializedUnit.speed)) {
                Log.err("[ServerUnify] Invalid value of speed of " + serializedUnit.name + "!");
                skipped++;
                continue;
            }
            if (serializedUnit.damageMultiplier <= 0 || !Float.isFinite(serializedUnit.damageMultiplier)) {
                Log.err("[ServerUnify] Invalid value of damage multiplier of " + serializedUnit.name + "!");
                skipped++;
                continue;
            }
            if (serializedUnit.rangeMultiplier <= 0 || !Float.isFinite(serializedUnit.rangeMultiplier)) {
                Log.err("[ServerUnify] Invalid value of range multiplier of " + serializedUnit.name + "!");
                skipped++;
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
            Core.app.post(() -> Groups.unit.each(u -> {
                if (u.type == unitType) {
                    u.health = (u.health / u.maxHealth) * unitType.health;
                    u.maxHealth = unitType.health;
                    u.armor = unitType.armor;
                }
            }));
            applied++;
            Log.debug("[ServerUnify] Successfully loaded " + serializedUnit.name);
            for (Weapon weapon : unitType.weapons) if (weapon.bullet != null) modifyBullets(weapon.bullet, serializedUnit.damageMultiplier,
                    serializedUnit.rangeMultiplier, modifiedBullets);
        }
    }

    //Modifying bullets to define damage and range
    private void modifyBullets (BulletType bullet, float damageMultiplier, float rangeMultiplier, ObjectSet<BulletType> modified) {
        if (bullet == null || !modified.add(bullet)) return;
        rememberBullet(bullet);
        if (damageMultiplier != 1f) {
            bullet.damage *= damageMultiplier;
            bullet.splashDamage *= damageMultiplier;
            bullet.lightningDamage *= damageMultiplier;
        }
        if (rangeMultiplier != 1f) {
            bullet.lifetime *= rangeMultiplier;
            bullet.splashDamageRadius *= rangeMultiplier;
            if (bullet instanceof LaserBulletType laser) laser.length *= rangeMultiplier;
            else if (bullet instanceof ContinuousLaserBulletType contLaser) contLaser.length *= rangeMultiplier;
        }
        if (bullet.fragBullet != null) modifyBullets(bullet.fragBullet, damageMultiplier, rangeMultiplier, modified);
    }

    private void rememberUnit(UnitType u) {
        if (unitBases.containsKey(u)) return;
        unitBases.put(u, new UnitBase(u.health, u.armor, u.speed, u.range, u.maxRange));
    }

    private void rememberBullet(BulletType b) {
        if (b == null || bulletBases.containsKey(b)) return;
        float length = b instanceof LaserBulletType l ? l.length
                : b instanceof ContinuousLaserBulletType c ? c.length : 0f;
        bulletBases.put(b, new BulletBase(b.damage, b.splashDamage, b.lightningDamage, b.lifetime, b.splashDamageRadius, length));
        rememberBullet(b.fragBullet);
    }

    private void restoreDefaults() {
        for (ObjectMap.Entry<UnitType, UnitBase> e : unitBases.entries()) {
            UnitType u = e.key; UnitBase b = e.value;
            u.health = b.health(); u.armor = b.armor(); u.speed = b.speed();
            u.range = b.range(); u.maxRange = b.maxRange();
            Core.app.post(() -> Groups.unit.each(un -> {
                if (un.type == u) {
                    un.health = (un.health / un.maxHealth) * b.health;
                    un.maxHealth = b.health;
                    un.armor = b.armor;
                }
            }));
        }
        for (ObjectMap.Entry<BulletType, BulletBase> e : bulletBases.entries()) {
            BulletType t = e.key; BulletBase b = e.value;
            t.damage = b.damage(); t.splashDamage = b.splashDamage();
            t.lightningDamage = b.lightningDamage();
            t.lifetime = b.lifetime(); t.splashDamageRadius = b.splashDamageRadius();
            if (t instanceof LaserBulletType l) l.length = b.length();
            else if (t instanceof ContinuousLaserBulletType c) c.length = b.length();
        }
    }


    public RulesChanger() {
        json.setOutputType(JsonWriter.OutputType.json);
        json.setUsePrototypes(false);
    }
}
