# ServerUnify

A server-side plugin for [Mindustry](https://github.com/Anuken/Mindustry) that lets you tweak unit stats through a single JSON file, with no code changes or rebuilds.

Built for the **Foundation PvP** server, but usable on any Mindustry server.

## Features

- Automatically generates a config containing every unit in the game with its current values.
- Changes health, armor and speed for selected units.
- Scales damage and attack range (including splash damage, lightning, lasers and frag bullets).
- Applies changes to units that are already on the map.
- Reloads the config with a server console command, no restart needed.

## Requirements

- Mindustry **v160** (`minGameVersion: 160`)
- Java 17

## Installation

1. Download or build the plugin `.jar` (see [Building](#building)).
2. Put it into the server's mods folder (`config/mods/`).
3. Start the server. On the first launch the plugin creates `ServerUnify-Units.json` in the plugin's config folder.

## Configuration

`ServerUnify-Units.json` is a map where the key is the internal unit name (for example, `dagger`) and the value holds its parameters:

```json
{
  "dagger": {
    "name": "dagger",
    "isModified": false,
    "health": 130.0,
    "defenceValue": 0.0,
    "speed": 0.5,
    "damageMultiplier": 1.0,
    "rangeMultiplier": 1.0
  }
}
```

| Field              | Description                                                           |
|--------------------|-----------------------------------------------------------------------|
| `name`             | Internal unit name                                                    |
| `isModified`       | `true` to apply the changes for this unit                             |
| `health`           | Health                                                                |
| `defenceValue`     | Armor                                                                 |
| `speed`            | Movement speed                                                        |
| `damageMultiplier` | Damage multiplier (regular, splash and lightning damage)              |
| `rangeMultiplier`  | Range multiplier (unit, bullets, splash radius and laser length)      |

To modify a unit: edit the values, set `isModified` to `true` and reload the config. Units with `isModified: false` are left untouched.

> `health` and `speed` must be greater than zero, and `defenceValue` must not be negative (zero armor is allowed). If a unit has an invalid value, the plugin prints an error to the console and skips that unit; the other units are still processed.

If the config is corrupted or cannot be read, the plugin reports it in the log with the `[ServerUnify]` prefix.

## Commands

Server console commands:

| Command             | Description                        |
|---------------------|------------------------------------|
| `reconfigurations`  | Reload the config and apply it     |

The config is also loaded automatically when the server starts.

## Building

```bash
gradle jar
```

The resulting `.jar` is placed in `build/libs/`. Mindustry and Arc are declared as `compileOnly` dependencies, so they are not bundled; the server provides them.

The repository includes a Gradle Wrapper configuration (Gradle 9.8.2). The `gradlew` / `gradlew.bat` scripts are listed in `.gitignore`, so generate them with `gradle wrapper` if you need them.

## Roadmap

Functionality from [ATools](https://github.com/NightHvnter183M/Atools), the admin tools plugin for Mindustry, will be migrated into ServerUnify in the future.

## License

Licensed under the [Apache License 2.0](LICENSE).

## Author

[NightHvnter183M](https://github.com/NightHvnter183M)