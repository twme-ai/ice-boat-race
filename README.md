# IceBoatRace

IceBoatRace is a PaperMC ice boat racing minigame plugin with track setup tools, checkpoints, jump pads, boosters, and race powerups. It uses Adventure MiniMessage for every player-facing message and switches message bundles from the player's Minecraft locale.

## Requirements

- Paper compatible with the configured Paper API line
- Java 25
- Maven 3.9+

The plugin currently builds against `paper-api` version `26.1.2.build.74-stable`.

## Features

- Ice boat race queues and countdown starts
- Per-track start location and ordered checkpoints
- Editor wand for in-game track setup
- Jump pads and boosters placed as track points
- Powerup spawn points
- Firework Attack powerup
- Position Swapper powerup
- Frost Shield defensive powerup
- English and Traditional Chinese locale bundles
- All chat, action bar, and item text rendered through MiniMessage

PacketEvents is not bundled because the current gameplay mechanics use Paper server APIs directly and do not require packet-only behavior.

## Build

```bash
mvn clean package
```

The plugin jar is written to:

```text
target/ice-boat-race-0.1.0.jar
```

## Installation

1. Build the jar.
2. Copy `target/ice-boat-race-0.1.0.jar` into your Paper server's `plugins/` directory.
3. Start or restart the server.
4. Edit generated files in `plugins/IceBoatRace/` if needed.

## Commands

Main command aliases:

```text
/iceboatrace
/ibr
```

Player commands:

```text
/ibr list
/ibr join <track>
/ibr leave
/ibr start <track>
```

Admin commands require `iceboatrace.admin`:

```text
/ibr create <track>
/ibr delete <track>
/ibr setstart <track>
/ibr checkpoint <track>
/ibr jumppad <track>
/ibr booster <track>
/ibr powerup <track>
/ibr tool <track> [start|checkpoint|jump_pad|booster|powerup]
/ibr save
/ibr reload
```

## Track Setup

1. Run `/ibr create <track>`.
2. Run `/ibr tool <track>` to receive the editor wand.
3. Left-click with the wand to cycle modes.
4. Right-click with the wand to place the selected point at the clicked location.
5. Set one start point and at least one checkpoint.
6. Add jump pads, boosters, and powerup spawns where desired.
7. Run `/ibr save`.

Direct setup commands also work from your current location:

```text
/ibr setstart <track>
/ibr checkpoint <track>
/ibr jumppad <track>
/ibr booster <track>
/ibr powerup <track>
```

## Permissions

```text
iceboatrace.play
iceboatrace.admin
```

## Localization

Locale files are stored in:

```text
plugins/IceBoatRace/lang/
```

Bundled locales:

```text
en_us
zh_tw
```

Messages are MiniMessage templates. Placeholders use MiniMessage placeholder syntax such as `<track>`, `<player>`, and `<time>`.
