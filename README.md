# Hygamble

Client-side Fabric mod for Minecraft 26.2 and Hypixel SkyBlock.

- **Real drops become case openings.** Rare drops, pets, your own dyes, fishing catches, rare crops and Archfiend Dice rolls are held back from chat, spun on screen, then revealed. The outcome is always the one Hypixel sent.
- **Custom drops.** Made-up items with your own odds, rolled on kills, blocks, fishing, slayers or dungeons. They exist only in this mod.
- **Casino.** Dice, dyes and slots with play money. No real coins are ever involved.

Press `G` to open the casino, or to skip a running spin.

| Command | Effect |
| --- | --- |
| `/gamble` | Open the casino and settings |
| `/gamble test drop\|pet\|dye\|dice` | Preview a spin |
| `/gamble custom add <source> <oneIn> <name>` | Add a custom drop |
| `/gamble custom list`, `/gamble custom remove <name>` | Manage custom drops |
| `/gamble stats`, `/gamble reload` | Statistics, re-read the config |

`config/hygamble.json` also takes `chatTriggers`: a `regex` (capture group 1 is the item name), a `label` and a `color`.

## Building

Needs JDK 25: `./gradlew build`, then take the jar from `build/libs`.

## Status

The game logic in `core` is unit tested. The `client` package has **not been compiled or run yet**: the build needs
`maven.fabricmc.net`, `piston-meta.mojang.com`, `piston-data.mojang.com`, `libraries.minecraft.net` and, to launch the
game, `resources.download.minecraft.net`. The chat patterns were written from memory and need checking against real
Hypixel messages.
