# PerPlayerMemories

Give every player on your Hytale server their own memories progress.

Hytale records memories into one pool for the whole server, so one player filling the statue raises everyone's memories level. PerPlayerMemories keeps the recordings of each player for that player.

Download it on [CurseForge](https://www.curseforge.com/hytale/bootstrap/perplayermemory).

## Features

- Each player records memories for themselves at a memory statue
- Each player has their own memories level for crafting, the bench and field crafting windows, the memories condition and `/memories level`
- The Memories page shows the viewer's own recorded memories and levels
- Players can catch a memory that another player recorded
- Each player has their own teleporter limit per world
- Every recording also goes into Hytale's shared pool, so removing the mod keeps everyone's progress

## Install

Requires Hytale Server 0.8.0 or a later 0.8 release, or 0.9.0-pre.1 or any later 0.9 version. One jar runs on both.

Requires [Hyinit](https://github.com/IroriPowered/hyinit) 0.6.0 or newer, because the mod changes Hytale code while the server starts.

Put `PerPlayerMemories-1.0.0.jar` in your server's `earlyplugins` folder, not in `mods`, and start the server with Hyinit.

## Config

`mods/xytronix_PerPlayerMemories/config.json` is written on the first start. Restart the server after editing it.

| Key | Default | What it does |
|---|---|---|
| `Migration` | `"SharedAsFloor"` | `SharedAsFloor` gives every player at least as many memories as the shared pool held when the mod first ran on this universe. `Fresh` gives no floor, so each player counts only their own recordings. Any other value logs a warning and uses `SharedAsFloor`. |
| `TeleporterLimits` | `[]` | Empty uses the teleporter limit from the assets, which is 2, 3, 4, 6, 8 and 8 for levels 1 to 6. Otherwise the limit for level 1, level 2 and so on, and the last value applies to every higher level. A negative value stops the server from starting. |
| `PerPlayerTeleporterLimit` | `true` | `true` counts the teleporters each player placed in a world against that player's own memories level. A teleporter placed before the mod was installed counts once its chunk has loaded. `false` counts every teleporter in the world against the shared memories level, as Hytale does. |

Hytale never stored who recorded what, so per-player history starts when the mod is first installed.

A mod that replaces teleporter placement, such as Extended Teleporters, takes over the teleporter limit. The server log then names that mod, and `PerPlayerTeleporterLimit` and `TeleporterLimits` have no effect.

The console's `/memories level` and Hytale's `/memories clear`, `setcount` and `unlockall` use the shared pool.

## Commands

| Command | Permission | What it does |
|---|---|---|
| `/playermemories status [player]` | `hytale.command.perplayermemories.status` | Shows your or a player's recorded memories, counted memories, floor and memories level. |
| `/playermemories reset <player>` | `hytale.command.perplayermemories.reset` | Empties a player's own recorded memories. The shared pool stays as it is. |

Both commands take an online player's name, or the UUID of any player.

## Data

| File | Contents |
|---|---|
| `universe/PerPlayerMemories/PlayerMemories.json` | The floor and the recorded memories of each player by UUID |
| `PerPlayerMemories_PlayerPlacements` in each world's resources | The teleporters each player placed in that world |

## Building

```shell
./gradlew build -PhyinitJar=<path-to-Hyinit.jar>
```

The jar is written to `build/libs`. Gradle resolves the latest release and pre-release from Hytale Maven and records both in `META-INF/MANIFEST.MF` as `Hytale-Release` and `Hytale-Pre-Release`. To reproduce a build, pass `-PhytaleVersion=<release> -PhytalePreVersion=<pre-release>`. For local server JARs, use `-PhytaleServerJar=<path> -PhytaleServerJarPre=<path>` instead. Hyinit writes Mixin fingerprints for both server JARs.

## License

[MIT](LICENSE).
