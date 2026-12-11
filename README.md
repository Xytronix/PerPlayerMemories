# PerPlayerMemories

Give every player on your Hytale server their own memories progress.

Hytale records memories into one pool for the whole server, so one player filling the statue raises everyone's memories level. PerPlayerMemories keeps the recordings of each player for that player. Their memories level, crafting unlocks, the Memories page, catching memories and the teleporter limit all follow the player who acts.

## Features

- Each player records memories for themselves at a memory statue
- Each player has their own memories level for crafting, the bench and field crafting windows, the memories condition and `/memories level`
- The Memories page shows the viewer's own recorded memories and levels
- A memory another player recorded can still be caught
- Each player has their own teleporter limit per world
- Optional teleporter limits per memories level
- Every recording still goes into Hytale's shared pool, so removing the mod keeps everyone's progress

## Install

Requires Hytale Server 0.8.0 or a later 0.8 release, or 0.9.0-pre.1 or a later 0.9 pre-release. One jar runs on both.

Requires [Hyinit](https://github.com/IroriPowered/hyinit) 0.6.0 or newer, because the mod changes Hytale code while the server starts.

Put `PerPlayerMemories-1.0.0.jar` in your server's `earlyplugins` folder, not in `mods`, and start the server with Hyinit. The mod is on as soon as it is installed.

## Config

`mods/xytronix_PerPlayerMemories/config.json` is written on the first start.

| Key | Default | What it does |
|---|---|---|
| `Migration` | `"SharedAsFloor"` | `SharedAsFloor` gives every player at least as many memories as the shared pool held when the mod first ran on this universe. `Fresh` starts everyone at level 1. |
| `TeleporterLimits` | `[]` | Empty uses the teleporter limit from the assets, which is 2, 2, 3, 4, 6 and 8 by level. Otherwise the limit for level 1, level 2 and so on, and the last value applies to every higher level. |

Hytale never stored who recorded what, so per-player history starts when the mod is first installed.

Teleporters count per world, as in Hytale. A teleporter placed before the mod was installed counts once its chunk has loaded.

The console's `/memories level` and Hytale's `/memories clear`, `setcount` and `unlockall` still use the shared pool.

## Commands

| Command | Permission | What it does |
|---|---|---|
| `/playermemories status [player]` | `hytale.command.perplayermemories.status` | Shows your or a player's recorded memories, counted memories, floor and memories level. Accepts a name or UUID, also for offline players. |
| `/playermemories reset <player>` | `hytale.command.perplayermemories.reset` | Empties a player's own recorded memories. The shared pool stays as it is. |

## Data

| File | Contents |
|---|---|
| `universe/PerPlayerMemories/PlayerMemories.json` | The floor and the recorded memories of each player by UUID |
| `PerPlayerMemories_PlayerPlacements` in each world's resources | The teleporters each player placed in that world |

## Building

```shell
./gradlew build
```

The jar is written to `build/libs`. Add `-PhyinitJar=<path to Hyinit-0.6.0.jar>` to record the Hyinit fingerprints for Hytale 0.8.0 and 0.9.0-pre.1 into the jar.

## Regression test

`scripts/regression/run.py` boots a real Hytale server with Hyinit, Refixes and this mod in `earlyplugins`, runs the regression in the server once the worlds have loaded, writes `regression-result.json`, stops the server and exits with status 1 on any failure.

```shell
python3 scripts/regression/run.py <Refixes jar> --mod-jar build/libs/PerPlayerMemories-1.0.0.jar \
    --hyinit-jar <Hyinit jar> --server-jar <Server-0.8.0.jar> --assets <Assets.zip> \
    --java-home <JDK 25> --output-dir <empty directory>
```

## License

MIT, see [LICENSE](LICENSE).
