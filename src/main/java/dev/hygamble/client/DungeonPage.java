package dev.hygamble.client;

import dev.hygamble.core.DropPlace;

/** When the dungeon cards appear, and how they are played. */
final class DungeonPage extends MenuPage {
	private static final String PLACE_OFF = "No cards at the moment: Dungeons are switched off on the Places page.";

	DungeonPage(CasinoScreen menu) {
		super(menu);
	}

	@Override
	void init() {
		int[] y = {CONTENT};
		row(SettingRow.choice(left + 7, y[0], rowWidth(), "Dungeon chests", () -> !config.placeOn(DropPlace.DUNGEONS) ? PLACE_OFF : switch (config.dungeon) {
			case EVERY_RUN -> "Three cards, once per run and for great or profitable loot.";
			case GREAT_ONLY -> "Three cards to open, only if there is great loot inside.";
			case OFF -> "Reward chests open normally.";
		}, () -> config.dungeon.title, d -> config.dungeon = d > 0 ? config.dungeon.next() : config.dungeon.next().next()), y);
		row(SettingRow.choice(left + 7, y[0], rowWidth(), "Open the cards", () -> switch (config.cardPace) {
			case CLICK -> "You click each card yourself.";
			case SLOW -> "The cards open by themselves, one every 2 seconds.";
			case NORMAL -> "The cards open by themselves, one every second.";
			case FAST -> "The cards open by themselves, almost at once.";
		}, () -> config.cardPace.title, d -> config.cardPace = config.cardPace.step(d)), y);
		row(SettingRow.toggle(left + 7, y[0], rowWidth(), "Click to continue",
				"On: the result stays until you click. Off: it goes away by itself.",
				() -> config.cardsWait, () -> config.cardsWait = !config.cardsWait), y);
	}

	@Override
	String help(int mouseX, int mouseY) {
		return !config.placeOn(DropPlace.DUNGEONS) ? PLACE_OFF : "Point at a setting to see what it does.";
	}
}
