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
| 2026-12-22 | At Croesus one card game covers all chests of a run and shows the best of them; profit of 100,000 coins counts too | An empty Bedrock chest hid the profit in the Obsidian one |
| 2026-12-22 | A chest counts as revealed once its cards are dealt, not at the end | Closing it early started the cards over each time |
| 2026-12-22 | Dungeon cards are opened one by one, by click or key | The player should reveal them, not just watch |
| 2026-12-22 | Real drops stop on covered tiles in the slot machine; casino slots stay open | Three equal drums gave the item away early; in the casino, watching for a match is the game |
| 2026-12-22 | The Dark Fantasy machine says FORTUNE | It stands for every drop, not only Archfiend Dice |
| 2026-12-22 | The menu key can be changed; G is only the default, and texts say so | G may be taken by something else |
| 2026-12-22 | Unknown chat lines are only collected and copied by hand | Nothing leaves the computer by itself |
| 2026-12-22 | The command is `/hygamble`; previews are named after what they show (`reel`, `slots`) | `/gamble` was too generic, "common" was unclear |
| 2026-12-22 | Items passing by come from the same source as the drop | Items that can't drop there are confusing |
| 2026-12-22 | Test spins never count in the history or statistics | They are not real drops |
| 2026-12-22 | Item looks come from a built-in list and are drawn by the game | Follows resource packs; most items are paper with an item model |
| 2026-12-22 | Dice profit counts only at the reveal, and also without an animation | Must not spoil a roll, but no roll may be missed |
| 2026-12-22 | Prices are the average lowest BIN of one day, not the current one | On 2,261 items above 1M the current one was off by up to 30% below and 86% above for the middle 96% |
| 2026-12-22 | Auction prices come from hysky.de | Works and has daily averages; moulberry.codes was down |
| 2026-12-22 | The mod may download public price lists | Prices were asked for; nothing about the player is sent |
| 2026-12-22 | The cost of a dice roll is measured with the purse | The description is rounded and other mods disagree |
| 2026-12-22 | The result of the dungeon cards waits for a click by default | It was asked for; a big drop should not vanish by itself |
| 2026-12-23 | Drops can be switched off by place; a setting for a single item still wins | Whole categories were wanted, with exceptions possible |
| 2026-12-23 | An item from several places spins while one of them is on; dyes and dice have only their own setting | The message doesn't say where a drop came from |
| 2026-12-22 | MIT license | Free to use, change and share |
| 2026-12-22 | Test builds come from a "Build and test" run started by hand | They can be downloaded without a release |

## Roadmap

Each version ends in a working, tested state before the next one starts. Stages 1 and 2 (animations,
designs, dungeon cards, item settings, menu) are done. From 1.1 on, everything is a proposal until the
owner picks it. Size: S = small, M = medium, L = large.

### 0.10: right on Hypixel

- [ ] Correct every chat message, menu title and item name that turns out wrong. (M)
- [x] "Unrecognised" list in the menu: chat lines that look like a drop but didn't spin, with a copy
      button. Stays on the player's computer and leaves out other players' lines. (S)
- [ ] Hold spins back while a boss fight is going on, then play them. Needs a reliable sign for a
      fight; the drop message must never get lost. (M)

### 1.0: first public release

- [x] Suspense in the slot machine: drums stop covered and are turned over together at the end. (M)
- [ ] Volume slider instead of sounds on or off. (S)
- [ ] "Reduced flashing" setting: no white flashes, screen glow or shaking. (S)
- [ ] First start: a short welcome with the design choice and a test spin. (S)
- [x] Mod icon and description. (S)
- [x] MIT license file, also inside the jar. (S)
- [ ] Screenshots and a short clip for the download page. (S)

### 1.1: bigger reveals

- [ ] Rarity above the name ("INSANE DROP!") and Magic Find below it. (S)
- [ ] The same 3D letters for results in the casino. (S)
- [ ] Watch a drop again from the history. (S)
- [ ] An own finale for the very rarest drops, different in each design. (M)
- [ ] Own sounds: drums, lever, cards, and a jingle per rarity. Self-made or freely licensed. (M)

### 1.2: more of the game

- [ ] Trophy fish, mining finds and other messages the mod doesn't know yet. Collected with the
      "Unrecognised" list. (M)
- [x] The item's real look, from a built-in list of item models and skins. (L)
- [x] Price of the dice themselves in the dice profit. (S)

- [ ] Crystal Nucleus loot: one case opening per run with the best item, the whole list held back until
      then. Needs the exact chat text. (M)

### 1.3: your luck

- [ ] Collection page: every item ever dropped, how often and when first. (M)
- [ ] Dry streak: time and kills since the last big drop. (S)
- [ ] Summary of a play session: number of drops, best drop, longest wait. (S)
- [ ] Save a drop as a picture to share. Never posted automatically. (M)

### Later, needs a decision first

- [ ] Spin by value ("only above 5 million coins"). The prices are there now. (M)
- [ ] A third design. (L)
- [ ] Share designs and own drops as a text code. (M)

### Not planned

- Bets between players, real coins, or anything that plays, clicks or writes in chat for the player.
- Kuudra chests (see Decisions).

## Ideas

Unsorted wishes from the owner. Don't build these without asking.

- (all moved into the roadmap)
