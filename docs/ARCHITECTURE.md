# Architecture

Which file does what, for finding things quickly. Update it when files move.

| File or folder | Purpose |
|---|---|
| `core/` | Pure logic without Minecraft: chat patterns (`DropParser`), saved settings (`Config`), item lists (`Catalog`), odds, and the timing of each animation (`Spin` and its kinds) |
| `core/Dungeon.java` | Recognises dungeon menus and decides which loot is great |
| `pixel/` | The small 3D renderer (`Raster`), what is drawn (`Scenes`, `SlotScene`, `DieScene`), item pictures (`Sprite`) and the animated names (`Caption`, `Letters`) |
| `client/HygambleClient.java` | Entry point: chat messages, key, ticking, saving |
| `client/SpinHud.java` | Queue of drops waiting to spin; releases the chat message after each one |
| `client/SpinView.java` | Draws scenes on a background thread and puts them on screen |
| `core/Revealed.java` | Which dungeon menus have already had their cards |
| `client/DungeonCards.java` | Card game that covers dungeon reward menus |
| `client/CasinoScreen.java` | Frame, tabs and help line of the menu |
| `client/*Page.java` | One file per menu page, all based on `MenuPage`; `SettingRow`, `SubTab` and `ThemedButton` are their parts |
| `client/MoveScreen.java` | Moves and resizes the animation |
| `client/ActivityTracker.java` | Kills, blocks, fishing and runs, for the player's own drops |
| `client/Icons.java`, `client/ItemLooks.java` | Which picture belongs to an item name: the real item, or a similar vanilla one |
| `tools/item_table.py` | Makes `skyblock_items.tsv`, the item model and skin of every item. Run it again when new items are missing |
| `core/DropPlace.java`, `tools/drop_places.py` | Where each item drops (`drop_places.tsv`), for the switches on the Places page. The script makes the list; run it again when items are missing |
| `client/PriceLoader.java`, `core/Prices.java` | Downloads price lists and finds the price of an item |
| `core/CountUp.java` | Timing of the coins that count up below a result |
| `client/HygambleCommand.java` | The `/hygamble` commands |
| `mixin/` | Hides the HUD and menus during an animation, mutes reward jingles. The screen, mouse and keyboard hooks wrap those of item list mods (REI), so they need their high priority |
| `src/main/resources/fabric.mod.json` | Name, description, links and icon shown in mod lists |
| `src/test/` | Unit tests |
| `src/gametest/` | Plays through the mod in a real client and saves screenshots |

`core`, `pixel`, `client` and `mixin` are in `src/main/java/dev/hygamble/`.

## Undocumented parts of the host

| What | Where | If it changes |
|---|---|---|
| Item models and skins, by item name | `skyblock_items.tsv` | A similar vanilla picture |
| Price and prize of the dice, from their description | `DiceKind` | None: the dice profit would be wrong |
| Purse line on the sidebar, for the exact cost of a roll | `PurseWatch`, `PurseMeter` | 666,666 or 6,666,666 is used |
| Price lists of Hypixel and hysky.de, and their item ids | `PriceLoader`, `Prices` | No price is shown; tried again after 3 minutes |
| Chat messages for drops, pets, dyes, dice, fishing and crops | `DropParser` | The message shows up in chat as usual |
| Dungeon chest and Croesus menu titles, "Open Reward Chest" button, "Contents" and "… Coins" lines | `Dungeon`, `DungeonCards` | The menu opens normally, after half a second without the button, 1.5 seconds at most |
| Sidebar title starts with "SKYBLOCK" | `HygambleClient.active` | The mod stays off; "Only on SkyBlock" can be turned off |
| End of a dungeon run is announced by "> EXTRA STATS <" | `ActivityTracker` | Cards also reset when the world changes |

## Cloud environment

`hygamble`: allows the Fabric Maven and Mojang download hosts and installs JDK 25.

## Previews without the game

`Scenes.draw` needs no Minecraft, so a small Java program outside the repository can render an animation frame
by frame, for a picture or a video. The icon was drawn the same way with `Raster`. Item pictures and the font
come from the game's files and must not be committed.

## Building in a cloud session

Java 21 is the default there, so point `JAVA_HOME` at 25. If Maven Central refuses downloads, use Google's copy of it
through an init script outside the repository. Build and in-game test together take about 3 minutes:

```bash
echo "allprojects { repositories { maven { url = 'https://maven-central.storage-download.googleapis.com/maven2/' } } }" > /tmp/mirror.gradle
```

```bash
JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 xvfb-run -a -s "-screen 0 1280x800x24" ./gradlew build runClientGameTest --parallel --continue -I /tmp/mirror.gradle
```
