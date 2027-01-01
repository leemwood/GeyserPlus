# GeyserPlus

GeyserPlus adds Java menus, combat sounds, and personal skin and cape settings for Bedrock players on Java servers running [GeyserMC](https://geysermc.org).

**Official documentation:** [中文文档](https://lemwood.miawa.cn/docs/category/geyserplus) · [English](https://lemwood.miawa.cn/en/docs/category/geyserplus)

> **[v2.2.1](https://github.com/leemwood/GeyserPlus/releases/tag/v2.2.1)** introduces an experimental fix for Bedrock coordinate precision at long distances. It is **off by default** and requires **Paper 26.4.1 with Geyser-Spigot 2.13.0**. For Geyser 2.12.1 / Minecraft Java 26.3, use [v2.2.0](https://github.com/leemwood/GeyserPlus/releases/tag/v2.2.0).

[![GitHub release](https://img.shields.io/github/v/release/leemwood/GeyserPlus?logo=github)](https://github.com/leemwood/GeyserPlus/releases)
[![Modrinth](https://img.shields.io/modrinth/v/geyserplus?logo=modrinth)](https://modrinth.com/plugin/geyserplus)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](https://github.com/leemwood/GeyserPlus/blob/master/LICENSE)

**Supported platforms:** Spigot · Paper · Purpur · BungeeCord · Waterfall · Velocity · Geyser Standalone (extension)

## Experimental Bedrock coordinate precision fix

GeyserPlus projects distant positions into small local regions before converting coordinates to Bedrock floats. A real Bedrock client at server position `20000094, 320, -19999992` saw local coordinates `11614, 320, -11512`. Outside the central region, the bundled HUD pack shows the server position below the local one when coordinates are allowed and visible. **Use server coordinates in commands.**

Back up your world and configuration first. On an isolated **Paper 26.4.1** server with **Geyser-Spigot 2.13.0** and its integrated pack enabled, install `GeyserPlus-Spigot.jar`, edit `plugins/GeyserPlus/spigot.yml` and restart:

```yaml
experimental-bedrock-regions: true
bedrock-region-half-width: 16384
```

The half-width must be a multiple of 16 from 16 to 65536. The central region `1-1` spans `[-half, half)` on X and Z. Crossing northeast into `2-2` puts the Bedrock client at the southwest side of the new region. The client briefly switches dimensions to reload its view. Java coordinates, dimensions and world data stay unchanged.

For a short walking test, use half-width `16`: at server X/Z `16, -17` the client should show `-16, 15`. Test your HUD packs, vehicles and multiplayer interactions before deployment. Large render distances can make view refreshes expensive. Set `experimental-bedrock-regions` back to `false` and restart to disable it. Proxy and standalone installations do not support regions.

## Download & Install

| File | Where it goes |
|---|---|
| `GeyserPlus-Spigot.jar` | `plugins/` on Spigot / Paper / Purpur |
| `GeyserPlus-Velocity.jar` | `plugins/` on Velocity |
| `GeyserPlus-BungeeCord.jar` | `plugins/` on BungeeCord / Waterfall |
| `GeyserPlus-Extension.jar` | `extensions/` next to Geyser Standalone |

Get the latest release on [GitHub Releases](https://github.com/leemwood/GeyserPlus/releases) or [Modrinth](https://modrinth.com/plugin/geyserplus).

### Requirements

- **Geyser 2.13.0** on the same server/proxy. Tested with build 1358, which supports Bedrock 26.40–26.45, 26.50–26.52, 26.60–26.66 and 26.70–26.71.
- **Minecraft Java 26.4.1** works directly. For a **26.4** backend, install ViaVersion with 26.4.1 support (tested with 5.13.2 on Paper). Geyser uses protocol 779, while 26.4 uses 778.
- Java **21+** (note: Minecraft 26.x servers themselves require Java 25)
- Velocity users: **Velocity 4.0.0+** (older Velocity ships an incompatible adventure version)
- [Floodgate](https://geysermc.org/download#floodgate) is recommended for linked Java skins and capes. Without Floodgate, GeyserPlus sends menus directly through Geyser.

### Upgrading from GeyserExtras

GeyserPlus keeps the original plugin id (`geyserextras`), commands (`/geyserextras`, `/ge`) and extension id, so existing setups keep working. Note that on Bukkit platforms the config folder follows the plugin name, so it becomes `plugins/GeyserPlus/` — copy your old `plugins/GeyserExtras/` contents over if you want to keep your settings.

## Features

### Combat
- ~~Changes the Attack Cooldown to look like Java Editions~~ This feature has been added into the GeyserIntegratedPack
- Adds the Java Edition combat sounds

### Parity
- Sends emote chat to Java players (can be muted by `/muteemotechat`)
- Ports some Java Edition only menus to Bedrock Forms
- Experimental Block Display Entity support using FMBE

### Utility
- Allows rebinding of certain actions to Java Actions (e.g. swap offhand)
- Allows players to load resource packs from the `GeyserExtras/optionalpacks` folder as they please
- Allows saving player skin, geometry and animation data to `GeyserExtras/skins`
- Accessible menu by double tapping Inventory or typing `/ge`

### Skin and cape preferences

Open `/ge` → Settings → **Skin and Cape**. Linked players can select their Java account's official skin or their Bedrock appearance, and choose the cape source independently. Choices are saved per Bedrock account; `use-linked-java-skin` supplies the default for players without a saved choice. Memory and disk caches preserve validated appearance data across reconnects and server restarts.

Bedrock viewers receive the selected skin, cape and compatible custom geometry, animation and persona data. If the client sends only a cape ID, 21 known mappings (including Aurora) can supply the official texture; submitted cape pixels take priority. This table does not cover every cape. Reconnect after changing your dressing-room skin.

Java viewers use Floodgate's signed skin conversion, which requires the conversion service and local Floodgate event integration. Vanilla Java cannot reproduce Bedrock-only models, persona pieces or animations, and uses the cape bundled in the signed profile rather than arbitrary cross-source combinations. Conversion/download failures may delay Java-side updates.

See [the changelog](https://github.com/leemwood/GeyserPlus/blob/master/CHANGELOG.md) for release notes and compatibility details.

### Experimental Bedrock spear combat (server owners)

On a **Paper 26.3, 26.4 or 26.4.1 backend** (or compatible fork), set this option in `plugins/GeyserPlus/spigot.yml` and restart. The combat rules do not replace the protocol compatibility requirements above.

```yaml
experimental-bedrock-spear-behavior: true
```

The default is `false`. Enabling it applies the same rules to Java and Bedrock players on that backend: Bedrock jab base damage (+1 compared with Java), a shared jab cooldown across all seven spear tiers, a 2–4.5 block attack ray (7.5 in creative) with a 0.25 block hitbox margin, and the tier-specific charge delays, speed thresholds, damage multipliers and effect durations. A charge contact only starts its target's 10-tick cooldown after an effect succeeds; stationary contacts no longer prevent a subsequent moving charge from hitting. Switching spears or restarting a charge cannot bypass the target cooldown. Solid blocks still obstruct attacks.

Damage goes through the native Java spear attack pipeline, including armor, enchantments, durability, Lunge and plugin events. This is a server combat experiment: client animations, the Java client's local input/UI cooldown, mob AI and Bedrock-specific enchantment calculations remain native. Java offhand spears remain usable. It does not claim to fix every Java spear issue. Disable the option and restart to return to native combat; items are never rewritten. Unsupported server internals leave native combat active and log the reason. Proxy and standalone installations cannot enable this backend feature.

Rules are based on [Mojang's vanilla Bedrock spear definitions](https://github.com/Mojang/bedrock-samples/tree/main/behavior_pack/items), the [kinetic weapon documentation](https://learn.microsoft.com/en-us/minecraft/creator/reference/content/itemreference/examples/itemcomponents/minecraft_kinetic_weapon), and the [documented Java contact cooldown issue](https://minecraft.wiki/w/Spear#Charge_attack).

### Bedrock freezing progress bar

Set `show-freezing-progress-bar: true` in `plugins/GeyserPlus/spigot.yml` and restart the Spigot/Paper backend. The bar shows how frozen a Bedrock player is. A full bar means fully frozen, not that the effect has ended. While the Freezing status effect is active, the title also shows its remaining time. The bar shrinks as the player thaws and disappears at zero freeze ticks. This option is off by default and does not affect Java players or change freezing damage.

## Building

Run the Gradle 8.12 wrapper with JDK 21. Use Java 25 to run the Minecraft 26.x server.

```bash
./gradlew build
```

Requires a JDK 21 toolchain. Artifacts land in each module's `build/libs/` (`GeyserPlus*.jar`).
The shared `geyser_version` property in `gradle.properties` controls the Geyser dependency for all modules.

## Community

- QQ group (964498276): [join link](https://qun.qq.com/universal-share/share?ac=1&authKey=DhxH11nrAz5U%2FQPPj9FstiqHebFfwmRefoLi5GIzlU43NhxE%2BvBuFisM3OU%2B03ZO&busi_data=eyJncm91cENvZGUiOiI5NjQ0OTgyNzYiLCJ0b2tlbiI6IlNFU1ZXbExBZXp0b3dSbWZNTDhDK3pBNkdHMlNkMHYxOWdMbmFHQm9OVENRaFlTYThwN0ZHNm1YOUtzeDV4K2ciLCJ1aW4iOiIzNDM2NDY0MTgxIn0%3D&data=rWc0I9kOJlc5G-zkAOo4JsrMCQKsWUh9oM77ZfJMu5cJbnn8QUQ0xI3nyHfkO4is8IOy3mQbV6feCVowE0AQRQ&svctype=4&tempid=h5_group_info)
- Issues: [GitHub Issues](https://github.com/leemwood/GeyserPlus/issues)

## Credits

GeyserPlus is a community continuation of [GeyserExtras](https://github.com/GeyserExtras/GeyserExtras), originally created by LetsGoAway (MIT License) and archived on 2026-06-19.

- Maintainer: [leemwood](https://github.com/leemwood)
- Thanks to the GeyserMC team, the community and all original contributors and translators. See `/ge` → Settings → Credits for the full acknowledgements.

## Other parity plugins that work great with GeyserPlus

### Legacy Console features
- [MapXYZ](https://modrinth.com/plugin/mapxyz) - Shows coordinates on maps instead of in the debug menu or on the hud if you are on bedrock.

### Bedrock features
- [Bedrock Armorstands](https://modrinth.com/plugin/armorstand) - Adds arms to armor stands for both Bedrock and Java

### Java features
- [Geyser Recipe Fix](https://modrinth.com/plugin/geyser-recipe-fix) - Fixes smithing table recipes to work properly on Bedrock
