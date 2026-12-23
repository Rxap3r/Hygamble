# Status

Where the project stands, for the next session. Keep it under one page and replace old text.

**Don't write "released" or "in a pull request" here.** That is out of date the moment the owner
merges. Look it up instead:

```bash
git ls-remote --tags origin
```

```bash
git log --oneline origin/main..origin/dev
```

## In progress

- Version 0.10. Everything under **Unreleased** in `CHANGELOG.md` is built and passes the unit and in-game
  tests.
- Test build 28 (commit `81e1e80`) contains all of it. Feedback from Hypixel comes bit by bit. Waiting for results on:
  - the Places page: a switched-off place stays in chat, and items show the right place
  - Croesus: one card game per run, with the best item of all its chests and the name of that chest
  - cards coming only once per run or chest, also when closed early
  - the Roughly Enough Items list hidden during the cards, and no dark flash on chests without cards
  - the six side of both dice, and the count of rolls since the last six
- Nothing has been released yet. The version in `gradle.properties` stays 0.9.0 until the first release.

## Next

- Crystal Nucleus loot is not recognised. Needs the exact chat text of the loot list from a real run.
- If the cards say "Nothing this time" although a chest makes a profit: get the description of that chest and fix how
  `Dungeon.cost` and `Dungeon.contents` read it.
- Correct the patterns in `DropParser` with the results: the copied list from Drops → Unrecognised, drops
  with a wrong name, dungeon chests that open without the cards. Add each real line to the tests.
- Then follow the roadmap in `docs/PROJECT_PLAN.md`.

## Not tested on a real device or service

- Hypixel: all chat messages, menu titles and item names. Dungeon menu titles come from another
  open-source mod and work, everything else was written from memory.
- Whether the "Unrecognised" list catches the right lines: its hints and the filter for other players
  were written from memory too.
- The menu key on a side mouse button, and G together with Minecraft's Quick Actions on a server.
- Icon and description inside a mod list such as Mod Menu.
- The "Add this item" button on the Items page.
- The Release workflow. It only runs from `main`.
- Sound, and muting reward jingles. A jingle that arrives before the chat message can't be muted.
- Smoothness on a normal gaming PC. If drawing is too slow, the detail halves from the next spin on.
- Which items belong to which slayer boss (lists in `Catalog`), written from memory. Pets and fishing
  treasure still show a mix from different sources.
- Items with Hypixel's own models (its resource pack is needed), skins downloaded by the game itself, resource
  packs made for SkyBlock.
- Dice: whether the purse is read from the real sidebar to measure a roll (666,666 and 6,666,666 until then), and a seven.
- The dungeon cards work in a real reward chest. Not tried there yet: cards opening by themselves, waiting for a
  click, and hiding the real Roughly Enough Items list (tested with a stand-in that hooks in the same way).
- Prices were downloaded inside the game, but not yet shown for a real drop. Items nobody sells or buys have none.
- Dungeon cards for profit: reading the cost of a chest ("2,000,000 Coins") and "opened" at Croesus on the real server.
- Custom drops from fishing, slayers and dungeons.
- Places page: which place an item belongs to comes from public lists. Items missing there count as "Everything else".

## Known bugs and open questions

- With small spins, a new item can be seen in the inventory before the spin is over.
- Which chests already had their cards is forgotten when the game restarts, so they can play once more.
- A chest opened inside the dungeon is recognised at Croesus by its contents. If Hypixel writes them differently there,
  the run plays again.
- The supported Minecraft version is in `gradle.properties` and also in `fabric.mod.json`; change both.
- `Raster.java` is just over 400 lines.
