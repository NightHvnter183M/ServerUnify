package main;

///Base constructor for all units and their modifications
public class SerializedUnit {
    //Changed name (Unit -> SerializedUnit)
    public String name;
    public boolean isModified;
    public float health;
    public float defenceValue;
    public float speed;
    public float damageMultiplier;
    public float rangeMultiplier;
    //Constructor of a normal person
    SerializedUnit(String name, boolean isModified, float health, float defenceValue, float speed, float damageMultiplier, float rangeMultiplier) {
        this.name = name;
        this.isModified = isModified;
        this.health = health;
        this.defenceValue = defenceValue;
        this.speed = speed;
        this.damageMultiplier = damageMultiplier;
        this.rangeMultiplier = rangeMultiplier;
    }
    //Constructor of a smoker
    //It has to be, because without it deserialization cannot be made successfully - throws an arc.util.serialization.SerializationException
    public SerializedUnit() {}
}
