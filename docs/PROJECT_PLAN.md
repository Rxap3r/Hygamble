# Project plan

## Goal

Make rare drops on Hypixel SkyBlock feel like a jackpot: the drop is held back, an animation builds up
to it, then it is revealed. It is not real gambling, doesn't change any odds, and never plays for the
player.

Stack: Java 25, Fabric Loader and Fabric API for Minecraft 26.2, Gradle with Loom, JUnit. The 3D
animations use a small renderer of our own, so they keep the retro pixel look.

## Decisions (settled, don't reopen)

| Date | Decision | Why |
|---|---|---|
| 2026-12-22 | The result always comes from the server's message | The mod must never invent or hide a real drop |
| 2026-12-22 | Casino with play money only | No real gambling |
| 2026-12-22 | Two designs, Dark Fantasy and Neon Vegas | Both were wanted, so it is a setting |
| 2026-12-22 | Animation depends on the drop: slot machine, card reel, die, dungeon cards | Each kind of drop feels different |
| 2026-12-22 | The show grows with rarity | Common drops must not get tiring |
| 2026-12-22 | Dice keep the chunky pixels, everything else is drawn finely | The smooth version was preferred, except for the dice |
| 2026-12-22 | Plain rare drops don't spin by default | Most of them are nothing special |
| 2026-12-22 | Dungeon cards play once per run, and again only for great loot; the last card is the real one | Exciting without slowing every chest down |
| 2026-12-22 | Kuudra chests open normally | Only dungeons were wanted |

## Stages

Each stage ends in a working, tested state before the next one starts.

- [x] Stage 1: drops from chat spin and are revealed, in a local world
- [x] Stage 2: designs, dungeon cards, item settings and the menu
- [ ] Stage 3: everything checked on Hypixel and corrected
- [ ] Stage 4: first public release

## Ideas

Unsorted wishes from the owner. Don't build these without asking.

- Show the rarity above the name ("INSANE DROP!") and Magic Find below it.
- Trophy fish, mining finds and other messages the mod doesn't know yet.
- The same 3D letters for results in the casino.
