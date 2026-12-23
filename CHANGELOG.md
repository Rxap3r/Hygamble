# Changelog

New entries go under **Unreleased** as soon as they are on `dev`, in plain words that say what
the user notices. The Release workflow uses a version's section as the release notes, so keep
the heading format `## [1.2.3] - YYYY-MM-DD`.

## [Unreleased]

- The key that opens the menu can be changed under **Settings → Menu key**, also to a side mouse button.
  G is only the default.
- Dungeon cards are skipped with the chosen key. Before, this was always G.
- The mod has an icon, a clearer description and links to its page.
- The slot machine keeps the secret to the end: its drums stop on covered tiles, which are turned over
  together. Before, the first drum already gave the item away.
- New page **Drops → Unrecognised**: chat lines that look like a drop but aren't known to the mod, with a
  button to copy them. Other players' messages are left out.
- The command is now `/hygamble` instead of `/gamble`. Of the previews, `test common` is now `test reel` and
  `test drop` is now `test slots`.
- The Dyes and Slots games have their roll button again, and both dice can be rolled. The buttons were off the
  screen or covered.
- Items look like they do on SkyBlock, also with your resource pack and the one from Hypixel. The two Archfiend Dice, dyes
  and pets have their real look too.
- Every drop shows what it is worth: the coins count up below the name, with bigger effects the higher they get. Items
  count with their Bazaar price, or their average lowest BIN of the last day. You can turn it off under
  **Settings → Show prices**; the mod then downloads nothing.
- A dice roll shows the coins won or lost, and the thrown dice is the one you rolled.
- A six is celebrated properly: the dice leaps up again, coins pour out and fireworks go off while the win counts up.
- Item lists of other mods, such as Roughly Enough Items, no longer show or react to clicks while the dungeon cards are
  up.
- The dungeon cards also reveal profit, not only great items: the dearest item, if its chest brings in at least 100,000
  coins more than it costs. At Croesus they look through all chests of the run and say which one it is in.
- The cards come only once per chest, and once per run at Croesus, also if you close them early.
- Dungeon chests without a card game open without a dark flash.
- The dots of a six are apart. On the real dice they touch, which looked like two lines.
- A six shows how many rolls it took since the last one, separately for each kind of dice. The current number is under
  **History → Dice profit**.
- Bets in the games can be typed: any amount from 1,000, such as 250k, 1.5m or all. The - and + buttons go in finer
  steps.
- Point at the play coins to see how to get more.
- New page **History → Dice profit**: rolls, what you paid, the price of used up dice, what you won, profit and average
  per roll, for each kind of dice.
- **History** has a **Clear history** button, and a right-click removes a single drop.
- Dungeon cards no longer give away items with a 3D look, such as Master Stars, which stuck out at the back of the card.
- New page **Drops → Dungeons**: the cards can open by themselves, slowly, every second or very fast.
- The result of the dungeon cards stays until you click. This can be turned off on the same page.
- The animation can be resized in steps of 10%, from 10% to 200%.
- Test spins show a random drop each time. Type an item after the command to choose it, such as
  `/hygamble test slots Judgement Core`, or a number for the dice, such as `/hygamble test highclassdice 6`.
- `/hygamble test dungeon` plays the dungeon cards without a dungeon, `/hygamble test dungeon empty` without a prize.
- The dice are no longer cut off by an invisible edge while they roll in.
- Drops from `/hygamble test` no longer show up in the history or the statistics.
- Long texts no longer run into the buttons next to them.
- "Reel" is now called "Quick reel", and every setting and button explains itself when you point at it.
- For a slayer drop, the items that pass by now come from the same boss. Before, they were a random mix.
- New page **Drops → Places**: switch all drops of a place on or off at once, such as each slayer, dungeons, fishing, farming,
  mining or Diana. The Items page shows where each item drops and can be searched by place.

## [0.9.0] - 2026-12-22

- New menu with four tabs: Play, History, Drops and Settings. Switches show green for on and grey for off, and a line at the bottom explains each setting.
- Make and delete your own drops in the menu.
- Items missing from the list can be added on the Items page.
- More items have a fitting picture.

## [0.8.0] - 2026-12-22

- The slot machine and the card reel move much more smoothly.
- The Dark Fantasy slot machine now says FORTUNE.

## [0.7.0] - 2026-12-22

- Small spins in a corner, so you can keep playing.
- The dungeon cards move much more smoothly.

## [0.6.0] - 2026-12-22

- Dungeon reward chests are covered by three cards that you open one by one. The last one is the real result.

## [0.5.0] - 2026-12-22

- Every item can have its own setting: off, card reel or slot machine. New items are added when they drop.

## [0.4.1] - 2026-12-22

- Drops spin from Very Rare on. The lowest level can be chosen in the settings.

## [0.4.0] - 2026-12-22

- Item names flip in letter by letter, with colours and effects that grow with rarity.

## [0.3.1] - 2026-12-22

- Smoother animations that no longer cost frame rate.

## [0.3.0] - 2026-12-22

- During a spin only the animation is visible, and reward sounds stay quiet. The HUD returns at low health.

## [0.2.0] - 2026-12-22

- New look: 3D pixel slot machine, die and card reel, in two designs.
- History of recent drops, and a spin display that can be moved and resized.

## [0.1.0] - 2026-12-22

- First version: rare drops, pets, dyes, fishing catches, rare crops and Archfiend Dice spin before they are revealed.
- Custom drops and a casino with play money.
