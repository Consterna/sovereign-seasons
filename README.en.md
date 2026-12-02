# 🌾 Sovereign Seasons

*[Español](README.md) · English · [简体中文](README.zh-CN.md)*

[![CI Pipeline](https://github.com/Consterna/sovereign-seasons/actions/workflows/ci.yml/badge.svg)](https://github.com/Consterna/sovereign-seasons/actions/workflows/ci.yml)
[![CodeQL Analysis](https://github.com/Consterna/sovereign-seasons/actions/workflows/codeql.yml/badge.svg)](https://github.com/Consterna/sovereign-seasons/actions/workflows/codeql.yml)
[![Secret Scanning](https://github.com/Consterna/sovereign-seasons/actions/workflows/secret-scanning.yml/badge.svg)](https://github.com/Consterna/sovereign-seasons/actions/workflows/secret-scanning.yml)
[![GitHub Release](https://img.shields.io/github/v/release/Consterna/sovereign-seasons?label=Release&color=blue)](https://github.com/Consterna/sovereign-seasons/releases)
[![Packages](https://img.shields.io/badge/Packages-GHCR%20%7C%20Maven-blue.svg)](https://github.com/Consterna/sovereign-seasons/pkgs/container/sovereign-seasons)
[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](LICENSE)
[![Security Policy](https://img.shields.io/badge/Security-Policy-brightgreen.svg)](SECURITY.md)
[![Java](https://img.shields.io/badge/Java-21%20Temurin-orange.svg)](https://adoptium.net/)
[![Platform](https://img.shields.io/badge/Minecraft-Paper%20%7C%20Folia%201.21.x-brightgreen.svg)](https://papermc.io)

A modular ecosystem of climate seasons for Minecraft Paper/Folia servers (1.20.4–1.21.x+), designed for immersive survival and geopolitical communities with living economies and realistic farming.

The season cycle runs strictly on **Minecraft in-game days**, computed from world ticks (`24,000` ticks = 1 day) and decoupled from real time. This gives an organic experience where the passing of days and players sleeping both shape the world's calendar.

For a detailed breakdown of versions and changes, see the [CHANGELOG.md](CHANGELOG.md).

> **Note:** the per-module READMEs linked below are currently available in Spanish only.

### 🎯 Design philosophy: *vanilla+*
Sovereign Seasons adds **difficulty and planning** without turning Minecraft into a different game. It does not try to be a *hardcore* modpack like TerraFirmaCraft or a simulator like Vintage Story. The idea is that players have to think about the seasons: what to plant and where, how to store food and how to keep warm. All of it with solutions that already exist in vanilla, such as glass and fire for greenhouses, underground and ice for cellars, leather against the cold, and shade or water against the heat.
- Nothing kills you by surprise: cold does not hurt by default, and out-of-season crops grow slower but do not die.
- Every mechanic is configurable and can be disabled on its own.

---

## 🏛️ Modular Architecture (5 Modules)

The project is organized as a suite of 5 specialized modules:

| Module | Type | Description | Status |
|---|---|---|---|
| [**`sovereign-seasons-core`**](sovereign-seasons-core/README.md) | Paper/Folia plugin | Core engine: in-game day calendar, winter and greenhouses, seasonal temperature, crops with ideal climate, seasonal rain and fauna, mild cold/heat, HUD and public API. | **v1.1.0 (173 tests / 100%)** |
| [**`sovereign-seasons-pantry`**](sovereign-seasons-pantry/README.md) | Paper/Folia plugin | Food spoilage by temperature and season, cold cellars, fridges, barrels, smoking, rotten-food composting and warnings. | **v1.0.0 (44 tests / 100%)** |
| [**`sovereign-seasons-logistics`**](sovereign-seasons-logistics/README.md) | Paper/Folia plugin | Seasonal snow and mud, roads, blizzards, frozen lakes, bulk crates and carry weight. | **v1.0.0 (30 tests / 100%)** |
| [**`sovereign-seasons-commerce`**](sovereign-seasons-commerce/README.md) | Paper/Folia plugin | Seasonal economy with emeralds and villagers: prices by season, wandering trader fairs, rotten food refused and bulk selling of crates. | **v1.0.0 (20 tests / 100%)** |
| [**`sovereign-seasons-resourcepack`**](sovereign-seasons-resourcepack/README.md) | Paper/Folia plugin + Resource Pack | Seasonal grass and leaf colors, a custom model for crates and season icons; the plugin hosts and sends the packs. | **v1.0.0 (20 tests / 100%)** |

---

## ❄️ Core Winter and Greenhouse Mechanics (`core`)

In **Winter (`WINTER`)**:
1. **Crop pause:** All outdoor crops (`BlockGrowEvent`, `BlockSpreadEvent`, `StructureGrowEvent`) stop growing because of the freeze.
2. **Withering (5–10%):** When an unprotected crop tries to advance its growth stage, there is a configurable chance (default `8%`, range `5–10%`) that it withers into a dead bush (`DEAD_BUSH`).
3. **Bone meal block:** Manual fertilization with bone meal on outdoor crops and tree saplings (including azaleas) is cancelled in winter.
4. **Working greenhouse:**
   - **Vertical glass roof:** A direct upward search (up to `16` blocks) with no solid obstructions in between (including slabs, stairs or walls), detecting regular glass, stained glass or panes.
   - **Lit heat source:** A search in a cubic radius (`4` blocks) for active campfires (not waterlogged), lit furnaces, torches, lava, lanterns or magma blocks.
   - **Ice and snow protection:** Water inside a working greenhouse does not freeze into ice or accumulate snow layers during winter (`prevent-freeze-and-snow: true`).
   - **High-performance LRU spatial cache:** Position checks are stored in a Guava LRU cache with a time-to-live (TTL of `30s`) and reactive invalidation when glass or heat blocks are broken or placed, on explosions, pistons, buckets, lava cauldrons and furnace burning, and when worlds unload (`WorldUnloadEvent`). This avoids memory leaks and lag from redundant scans.

---

## 🌱 Seasonal Nature (`core`)

- **Ideal climate per crop:** Each crop has fertile seasons and ideal temperature bands. Temperature combines biome and season.
  - Potatoes, carrots and beetroots prefer mild cold.
  - Wheat prefers a temperate climate.
  - Melons, cocoa, sugar cane and cactus prefer heat.
  - Outside their season or climate they grow slower, but never die because of it.
  - Greenhouses ignore season and climate, and underground farms ignore season.
- **Seasonal rain:** Summers are drier, and weather changes made by command are never blocked.
- **Fauna:**
  - In spring, breeding animals can produce twins.
  - In winter, in cold areas, *Strays* spawn instead of skeletons.
  - In summer, in hot areas, *Husks* spawn instead of zombies.

## 🌡️ Mild Cold and Heat (`core`)

- **Cold** (Freezing zone, exposed to the open air): visual frost and Slowness, **no damage** by default. You are protected by wearing *one piece of leather*, as with powder snow, or by having fire or torches nearby.
- **Heat** (Hot zone, during the day and in the sun): slightly more hunger. You are protected by shade, water or Fire Resistance.

## 🍲 Food Preservation (`pantry`)

- **Seasonal spoilage:** Perishable foods have a shelf life measured in in-game days that speeds up with heat (Summer, deserts, the Nether) and slows down with cold.
- **Cellars and fridges:** Underground containers with no sky light and containers surrounded by ice preserve food much better.
- **Smoking:** Anything that comes out of a smoker becomes `Smoked` and lasts four times longer.
- **Barrels:** They preserve better than chests (×0.75).
- **Compost:** Rotten flesh can be thrown into the composter.
- **Warnings:** You are warned when food in your inventory is about to spoil.
- **Rot:** Spoiled food causes *Hunger* and, once fully rotten, turns into rotten flesh.
- See [sovereign-seasons-pantry/README.md](sovereign-seasons-pantry/README.md) for the mechanics, commands (`/pantry`) and configuration.

---

## 📦 Transport and Mobility (`logistics`)

- **Snow and mud:** Snow and mud (when it rains in spring or autumn) slow down players and mounts. Leather boots and leather horse armor protect against snow.
- **Roads:** Dirt paths, gravel, cobblestone, bricks, planks or concrete cancel thin snow and mud, and speed up mounts. In winter, deep snow has to be cleared.
- **Blizzards:** Snowing in a Freezing zone under open sky slows you down, without damage. Taking shelter cancels it.
- **Frozen lakes:** In winter, still water freezes and creates ice routes. In spring, only the ice placed by the plugin melts.
- **Bulk crates:** Sneak and right-click the air holding 9 crops to pack them. With Pantry, food inside a crate lasts twice as long.
- **Carry weight** (optional): carrying too much slows you down. Mules, llamas and minecarts do not count.
- See [sovereign-seasons-logistics/README.md](sovereign-seasons-logistics/README.md).

---

## 💰 Seasonal Economy (`commerce`)

- **No economy plugins:** You trade as in vanilla, with emeralds and villagers.
- **Prices by season:** Crops are plentiful in their season and scarce in winter. A farmer who asks for 22 carrots per emerald asks for 28 at harvest and 16 in winter, with the original price struck through. Wool, coal and fish are worth more in winter, and meat is plentiful in autumn. The adjustment disappears when the trade window closes.
- **Wandering trader fairs:** Seeds in spring, ice for cellars in summer, leather against the snow in autumn, and campfires and glass for greenhouses in winter.
- **With Pantry:** Villagers refuse food that is rotting.
- **With Logistics:** While sneaking and holding crates, the villager buys them in bulk (+15%) up to a daily limit.
- See [sovereign-seasons-commerce/README.md](sovereign-seasons-commerce/README.md).

---

## 🎨 Seasonal Resource Pack (`resourcepack`)

- **Colors by season:** Brighter grass and leaves in spring, golden, orange and red in autumn, and muted in winter. Summer uses the normal colors. When the season changes, only that pack is swapped.
- **Logistics crates with their own model** and **season icons** (flower, sun, leaf, snowflake) in the title, the clock and the BossBar, only for players who have the pack loaded.
- **Nothing to configure:** The plugin hosts the packs on its own minimal HTTP server (port 8163) and sends them on join. It is optional for the player, and anyone who declines is not asked again.
- A single pack works from **1.20.4 to 26.3**, checked with the game's real reader.
- See [sovereign-seasons-resourcepack/README.md](sovereign-seasons-resourcepack/README.md).

---

## 🕹️ Commands

- `/season` or `/season info [world]`: Shows the current season, day of the season, percentage progress bar, year and whether the player is protected in a greenhouse (permission `sovereignseasons.command.info`).
- `/season hud`: Toggles a BossBar with the season, day, year and temperature (permission `sovereignseasons.command.hud`). When using a **clock** (right click), the date appears in the action bar.
- `/season greenhouse`: Exhaustive diagnosis of the current block (glass roof validity, distance, heat source and cache state; permission `sovereignseasons.command.greenhouse`).
- `/season set <spring|summer|autumn|winter> [world]`: Immediately changes the world's season (permission `sovereignseasons.admin`).
- `/season setday <day> [world]`: Changes the day of the current season, validating the range `1..daysPerSeason` (permission `sovereignseasons.admin`).
- `/season stats`: Shows live statistics of the spatial cache (hits, misses, size and hit rate).
- `/season reload`: Reloads `config.yml` and empties the greenhouse cache.
- `/pantry`, `/logistics` (alias `/carga`), `/commerce` (alias `/mercado`) and `/seasonpack` (alias `/texturas`): see each module's README.

---

## 🖥️ Server Installation

| Requirement | Detail |
|---|---|
| Software | **Paper 1.20.4 – 26.3** or **Folia**. Verified on a real server: Paper **1.21.11** and **26.1.2** (all in-game tests) and **26.3** (smoke test). |
| Java | 21 or higher for Paper 1.21.x; **25** for Paper 26.x (a Paper requirement, not the plugin's). |
| Plugins | `sovereign-seasons-core-1.1.0.jar` (required). `sovereign-seasons-pantry-1.0.0.jar`, `sovereign-seasons-logistics-1.0.0.jar`, `sovereign-seasons-commerce-1.0.0.jar` and `sovereign-seasons-resourcepack-1.0.0.jar` (optional, independent of each other; they require Core 1.1.0+). Together they complement each other: Logistics crates keep Pantry's freshness, Commerce refuses rotten food and buys crates in bulk, and the resource pack draws the crates and the colors of each season. |
| Optional | [PlaceholderAPI](https://github.com/PlaceholderAPI/PlaceholderAPI) 2.10+ (verified with 2.12.3) for `%sovereignseasons_season%`, `_subseason`, `_day`, `_days_per_season`, `_year`, `_progress`, `_temperature` and `_band`. |

1. Copy the JARs into the server's `plugins/` folder and restart it (do not use `/reload`).
2. Edit `plugins/SovereignSeasons-Core/config.yml`: add your worlds to `calendar.enabled-worlds` and adjust the season length.
3. Edit `plugins/SovereignSeasons-Pantry/config.yml` if you want to change how long food lasts.
4. Apply the changes with `/season reload` and `/pantry reload`. The intervals of periodic tasks need a server restart.

No other dependencies are needed: FoliaLib is bundled and relocated inside each JAR.

---

## 🛠️ Building and Testing

The project uses Java 21 and a self-contained Gradle Wrapper:

```bash
# Run all unit tests (287 automated tests: 173 core + 44 pantry + 30 logistics + 20 commerce + 20 resourcepack)
./gradlew test

# Build the final artifact with relocated dependencies
./gradlew shadowJar
```

There are also **real in-game tests** with a local Paper server and a bot (Mineflayer), with no Docker needed: 103 checks (core, pantry, logistics, commerce, resource pack, natural rain and mob spawning) verified on Paper 1.21.11 and 26.1.2. See [tools/e2e/README.md](tools/e2e/README.md) and, to review visuals with your own client, [tools/e2e/MANUAL_CHECKS.md](tools/e2e/MANUAL_CHECKS.md).

The built artifacts will be generated at:
- `sovereign-seasons-core/build/libs/sovereign-seasons-core-1.1.0.jar`
- `sovereign-seasons-pantry/build/libs/sovereign-seasons-pantry-1.0.0.jar`
- `sovereign-seasons-logistics/build/libs/sovereign-seasons-logistics-1.0.0.jar`
- `sovereign-seasons-commerce/build/libs/sovereign-seasons-commerce-1.0.0.jar`
- `sovereign-seasons-resourcepack/build/libs/sovereign-seasons-resourcepack-1.0.0.jar` (and each pack's zip in `sovereign-seasons-resourcepack/build/packs/`)

---

## 🐳 Docker Deployment and Testing (Paper 1.21.x)

The repository includes full support for deploying a containerized Paper 1.21.x server with the `sovereign-seasons-core` and `sovereign-seasons-pantry` plugins preinstalled and configured with Aikar's optimized JVM flags:

### Quick Start (Multi-Stage Dockerfile)

```bash
# Build the image and start the Paper server in the background
docker compose up -d

# Follow the server console logs
docker compose logs -f

# Attach to the interactive Minecraft server console
docker attach sovereign-seasons-paper
# (To leave the console without stopping the server: press Ctrl + P, then Ctrl + Q)

# Stop the server safely
docker compose down
```

### Prebuilt Image from GitHub Container Registry (GHCR)

You can also run the server directly from the official image published on GitHub Packages, without building locally:

```bash
# Pull and run the public container image
docker run -d --name sovereign-seasons-paper \
  -p 25565:25565 \
  -e EULA=true \
  -v ./docker/data:/server/data \
  ghcr.io/consterna/sovereign-seasons:1.0.0
```

### Alternative Profile with the Community Image (`itzg/minecraft-server`)

If you prefer to use the community image `itzg/minecraft-server:java21`, mounting the JAR you built locally:

```bash
# Build the shaded JAR first
./gradlew shadowJar

# Start the server with the itzg profile
docker compose --profile itzg up -d
```

### Configurable Environment Variables

| Variable | Default | Description |
|---|---|---|
| `EULA` | `true` (in compose) | Acceptance of Mojang's End User License Agreement (EULA). |
| `MEMORY` | `2G` | RAM assigned to the JVM (`-Xms` and `-Xmx`). |
| `MINECRAFT_VERSION` | `1.21.11` | Paper version to download and run automatically. |
| `SERVER_PORT` | `25565` | Exposed port of the Minecraft server. |

World data, plugin configuration and logs persist locally in the `./docker/data` directory.

---

## 📜 Governance, Intellectual Property and Security

- **License:** Distributed under the **GNU General Public License v3.0 (GPL-3.0)**. See [LICENSE](LICENSE) for details.
- **Legal Notice and Copyright:** See [NOTICE](NOTICE) and [COPYRIGHT](COPYRIGHT) for author ownership, the trademark policy, anti-plagiarism requirements and the disclaimer about Mojang AB's trademarks.
- **Contributing Guide:** See [CONTRIBUTING.md](CONTRIBUTING.md) for code standards, tests, the DCO (Developer Certificate of Origin) and the fork/re-branding policy.
- **Security and SAST Analysis:** See [SECURITY.md](SECURITY.md) for the coordinated vulnerability disclosure policy and the continuous CodeQL analysis integration.
- **Support:** See [SUPPORT.md](SUPPORT.md) to find out where to ask for help.
- **Code of Conduct:** See [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md) for the community's rules of conduct.
