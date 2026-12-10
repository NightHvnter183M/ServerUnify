# ServerUnify

A server-side plugin for [Mindustry](https://github.com/Anuken/Mindustry) that lets you tweak unit stats through a single JSON file, with no code changes or rebuilds.

Built for the **Foundation PvP** server, but usable on any Mindustry server.

## Features

- Automatically generates a config containing every unit in the game with its current values.
- Changes health, armor and speed for selected units.
- Scales damage and attack range (including splash damage, lightning, lasers and frag bullets).
- Applies changes to units that are already on the map, keeping their current health ratio.
- Reloads the config with a server console command, no restart needed. Reloading is idempotent: multipliers are always applied to the original game values, so repeated reloads do not stack.
- Reverts units to their original stats on reload when you set `isModified` back to `false` or remove a change.
- Prints a startup banner with the config status and a summary of applied, skipped and unknown units.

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

To modify a unit: edit the values, set `isModified` to `true` and reload the config. Units with `isModified: false` keep their original stats.

> **Validation.** `health`, `speed`, `damageMultiplier` and `rangeMultiplier` must be greater than zero, `defenceValue` must not be negative (zero armor is allowed), and all values must be finite numbers. If a unit has an invalid value, the plugin prints an error to the console and skips that unit; the other units are still processed.

If a unit name in the config does not exist in the game, it is reported as unknown. If the config is corrupted or cannot be read, the plugin reports it in the log with the `[ServerUnify]` prefix.

### Startup banner

After the config is loaded (on server start and on every reload) the plugin prints a banner with the plugin and game versions, the config status (`OK`, `CREATED` or `FAILED`), the number of total and modified units, how many changes were applied, skipped or unknown, and the load time.

## Commands

Server console commands:

| Command             | Description                        |
|---------------------|------------------------------------|
| `reconfigurations`  | Reload the config and apply it     |

The config is also loaded automatically when the server starts.

## Building

```bash
./gradlew jar
```

On Windows use `gradlew.bat jar`. The resulting `.jar` is placed in `build/libs/`. Mindustry and Arc are declared as `compileOnly` dependencies, so they are not bundled; the server provides them.

The repository includes the Gradle Wrapper (Gradle 9.8.2), so no separate Gradle installation is needed.

## Testing

```bash
./gradlew test
```

Tests use JUnit 5 and Mockito and cover command registration, config creation, applying changes (including repeated reloads) and skipping invalid values.

A GitHub Actions workflow (`.github/workflows/ci.yml`) runs the tests with JDK 17 on every push and pull request to `master`.

## Roadmap

Functionality from [ATools](https://github.com/NightHvnter183M/Atools), the admin tools plugin for Mindustry, will be migrated into ServerUnify in the future.

## License

Licensed under the [Apache License 2.0](LICENSE).

## Author

[NightHvnter183M](https://github.com/NightHvnter183M)