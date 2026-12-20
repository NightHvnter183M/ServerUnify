# ServerUnify

A server-side plugin for [Mindustry](https://github.com/Anuken/Mindustry) with configurable unit stats, SQLite moderation and optional DoctorBot integration.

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
3. Start the server. The plugin creates three files in `config/mods/ServerUnify/`.

| File | Purpose |
|------|---------|
| `ServerUnify-Units.json` | Unit stats. Reload with `reconfigurations`. |
| `server-unify.db` | Local SQLite database for moderation and pending logs. |
| `DoctorBot.json` | Optional Discord connection. Restart the server after editing. |

**Standalone mode is the default.** Unit configuration and in-game moderation work without a bot, Discord account or external database. Distribute only the JAR. Keep the database and bot credentials private.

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
| `reconfigurations`  | Reload unit settings only          |

The config is also loaded automatically when the server starts.

### Moderation

In-game commands require Mindustry admin permissions.

| Command | Action |
|---------|--------|
| `/aban`, `/amute` | Choose an online player, set reasons and duration, then apply the ban or mute. |
| `/apunishments [page]` | Browse, edit or revoke active cases, including for offline players. |
| `/aunban <case>`, `/aunmute <case>` | Revoke a case, including when the player is offline. |

Use **Change** (the return arrow on narrow screens) to pick a different player. This resets the form.
Mindustry's **Back** button closes the menu without applying anything.

- Open **Choose reasons** to select one or more presets. Tap a selected reason again to remove it.
  Any custom text is appended to the presets. The combined reason can contain up to 200 characters.
  Leaving both blank records `Reason unspecified`.
- The duration starts at **3d**. The other buttons are **Permanent**, **1mo**, **1w**, **1d**, **12h** and **8h**.
- A custom time overrides the highlighted button. Clear the field to use the button again.
  Combine whole months (30 days), weeks, days, hours and minutes, for example `3mo 7d`, `1d 8h` or `45m`.
  Plain numbers still mean minutes and `-1` means permanent. Invalid entries keep the form open.

The presets live in the [PunishmentForm enums](src/main/java/io/github/nighthvnter183m/serverunify/ui/PunishmentForm.java).

#### Managing active cases

Open `/apunishments` or jump to a page with `/apunishments 2`. Each page shows up to five cases, newest first.
Select a ban or mute to edit the saved reasons and remaining time.

- **Keep** preserves the exact expiry when the time field is empty.
- Select a preset or enter `3d` to set the remaining time from when you save. Use **Permanent** to remove the expiry.
- Enter `+1d 8h` to extend the current expiry or `-8h` to shorten it. Relative adjustments require a timed case.
  For one minute less, use `-1m`. Clear the field before using a preset or **Keep**.
- **Save changes** updates the existing case. **Cases** discards unsaved edits and returns to the list.
  To end a case, choose **Revoke** and then **Confirm revoke**.

If another moderator changes the case or it expires, the list refreshes without applying the stale edit.
SQLite keeps the original case ID and moderator and records edits in `punishment_edits`.
Edits are logged locally. Revocations use the existing DoctorBot event when the bridge is enabled.

Bans match UUID or IP. Players sharing an IP can be affected. Mutes match UUID and cover normal and team chat.
The plugin stores cases in `server-unify.db` under its config folder. Back up this file before upgrading.
Version 0.1 saved durations without a start time. Permanent bans are migrated. Old temporary bans that
have already expired according to their stored value need to be reviewed manually.

### DoctorBot

After the first start, edit `config/mods/ServerUnify/DoctorBot.json` and restart the game server.
The generated file contains `"enabled": false`. Set it to `true` only after setting up your own DoctorBot instance. Use a JSON boolean without quotes.

**Upgrading from 0.2** — files without `enabled` stay offline until you add `"enabled": true`. To disconnect, set it back to `false` and restart. You can keep the other settings. The plugin stops polling and queuing new Discord logs. Previously queued events remain in SQLite and will be sent when the bridge is enabled again. Check the destination before switching bots.

```json
{
  "enabled": true,
  "url": "https://bot.example.com/serverunify",
  "server": "pvp",
  "token": "REPLACE_WITH_UNIQUE_RANDOM_TOKEN"
}
```

Use a different name and secret for each server. Generate the secret with `python -c "import secrets; print(secrets.token_hex(32))"`.
Use 1–32 lowercase letters, digits, underscores or hyphens for the server name. The token must contain 32–128 letters, digits, underscores or hyphens. Never use the Discord bot token here.

Set `SERVERUNIFY_SERVERS=pvp:YOUR_SECRET` and `SERVERUNIFY_GUILD_ID` in DoctorBot's `.env`. Set `SERVERUNIFY_ROLE_ID` to allow a moderator role in addition to Discord administrators. Logs go to `SERVERUNIFY_LOG_CHANNEL_ID` or fall back to `LOG_CHANNEL_ID`. Proxy HTTPS requests under `/serverunify/` to DoctorBot on port 8787, preserving the path and authentication headers. See DoctorBot's README for deployment details.
Pterodactyl only needs outbound HTTPS. No extra port or certificate is needed on the game server.
DoctorBot supports `/su online`, `/su active`, `/su ban`, `/su mute`, `/su unban` and `/su unmute`.
While configured, the plugin queues moderation logs in SQLite until the bot confirms delivery.
Logs include the server name, action, case ID, player and moderator names, reason, timestamp and expiry. Online queries return the map, player names, session IDs and admin status. The bridge omits IP addresses and Mindustry UUIDs.

Verify the connection with `/su online server:pvp`. Use current player IDs for bans and mutes and case IDs from `/su active` to revoke them. If the server appears offline, check the startup log, HTTPS endpoint and matching server name and token. Invalid settings disable the bridge without disabling local moderation.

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

Tests use JUnit 5 and Mockito and cover command registration, config creation and reloads, permissions, SQLite migration, bans, mutes and pending Discord logs.

A GitHub Actions workflow (`.github/workflows/ci.yml`) runs the tests with JDK 17 on every push and pull request to `master`.

## Roadmap

Moderation menus and SQLite storage are available. Further ATools features may be added in future releases.

## License

Licensed under the [Apache License 2.0](LICENSE).

## Author

[NightHvnter183M](https://github.com/NightHvnter183M)
