<img src="src/main/resources/assets/hygamble/icon.png" width="96" alt="Hygamble icon">

# Hygamble

Client-side Fabric mod for Minecraft 26.2 and Hypixel SkyBlock.

- **Real drops become case openings.** Rare drops, pets, your own dyes, fishing catches, rare crops and Archfiend Dice rolls are held back from chat, spun on screen, then revealed. The outcome is always the one Hypixel sent.
- **Real 3D in chunky pixels.** The rarest drops, pets and dyes get a slot machine, dice rolls get a rolling die and everything else gets a quick reel. The show grows with rarity, and the item's name flips in letter by letter with matching effects.
- **Two designs.** Dark Fantasy and Neon Vegas, switchable in the settings, with a spin display you can move and resize.
- **On and off by place.** One switch each for the slayers, dungeons, fishing, farming, mining, Diana and more. Items on none of the lists count as "Everything else".
- **Settings per item.** Every known item can follow the general settings, stay off, or always use the reel or slot machine. New items are learned from chat.
- **Unrecognised drops.** Chat lines that look like a drop but are not known yet are collected in the menu, ready to copy into a bug report. Nothing is sent anywhere, other players' messages are left out and your own name is replaced.
- **Dungeon cards.** Once per run, three face-down cards cover the reward chest or the run's page at Croesus before the loot can be seen. Open them one by one by clicking or with Enter. The first two are blanks; the last one holds the great item, or the dearest one if a chest makes a profit. At Croesus the cards look through all chests of the run and say which one it is in. They come only once, also if you close them early.
- **Big or small.** Spins can take over the screen, play over the HUD, or run small in a corner while you keep playing. The drop stays secret until the spin lands either way.
- **Focus mode.** While a spin runs, the rest of the HUD is hidden and reward jingles are muted, so nothing spoils the result. The HUD comes back when your health is low.
- **History.** A page with your latest real drops.
- **Custom drops.** Made-up items with your own odds, rolled on kills, blocks, fishing, slayers or dungeons. They exist only in this mod.
- **Prices.** The worth of each drop counts up below its name. Can be turned off.
- **Dice profit.** Counts your real Archfiend Dice rolls: coins spent and won, the price of used up dice, profit and average per roll.
- **Casino.** Dice, dyes and slots with play money. No real coins are ever involved.

Press `G` to open the menu, or to skip a running animation. `G` is only the default: change it in the mod under
**Settings → Menu key**, or in Minecraft under Options → Controls → Key Binds.

| Command | Effect |
| --- | --- |
| `/hygamble` | Open the casino and settings |
| `/hygamble test slots\|reel\|pet\|dye\|dice\|highclassdice\|dungeon` | Preview a random spin. Add an item to choose it, or a number for the dice |
| `/hygamble custom add <source> <oneIn> <name>` | Add a custom drop |
| `/hygamble item auto\|off\|reel\|slots <item>` | Set the animation of one item |
| `/hygamble custom list`, `/hygamble custom remove <name>` | Manage custom drops |
| `/hygamble custom slots <name>`, `/hygamble custom reel <name>` | Choose the animation of a custom drop |
| `/hygamble stats`, `/hygamble reload` | Statistics, re-read the config |

`config/hygamble.json` also takes `chatTriggers`: a `regex` (capture group 1 is the item name), a `label`, a `color` and `slots` (true for the slot machine).

## Building

Needs JDK 25: `./gradlew build`, then take the jar from `build/libs`.

`./gradlew runClientGameTest` plays through the mod in a real client and saves screenshots.

## Status

Early development. Tested in a local world, not on Hypixel yet, so the chat patterns still need checking against real
messages.

## License

[MIT](LICENSE)

The list of item looks comes from the [NotEnoughUpdates item repository](https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO) (MIT), and where items drop from there and the [SkyHanni data repository](https://github.com/hannibal002/SkyHanni-REPO) (MIT). Skins of heads are loaded by Minecraft itself from Mojang's server, as for any head in the game.

Item prices are public lists from [Hypixel's Bazaar API](https://api.hypixel.net) and [hysky.de](https://hysky.de), the server of the [Skyblocker](https://github.com/SkyblockerMod/Skyblocker) mod. The mod downloads them at most every 20 minutes while you play SkyBlock and sends nothing about you. With **Show prices** off, it downloads nothing.
