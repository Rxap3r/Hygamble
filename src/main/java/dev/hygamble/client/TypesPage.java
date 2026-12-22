package dev.hygamble.client;

import java.util.List;
import java.util.function.BooleanSupplier;

/** Which kinds of drops spin. */
final class TypesPage extends MenuPage {
	TypesPage(CasinoScreen menu) {
		super(menu);
	}

	@Override
	void init() {
		int[] y = {CONTENT};
		List<String> levels = List.of("Off", "All", "Very rare +", "Crazy rare +", "Insane +", "RNGesus only");
		row(SettingRow.choice(left + 7, y[0], rowWidth(), "Rare drops", () -> "Which RARE DROP! messages spin. Lower ones just appear in chat.",
				() -> levels.get(config.drops ? config.minDropTier + 1 : 0), d -> {
					int level = Math.floorMod((config.drops ? config.minDropTier + 1 : 0) + d, levels.size());
					config.drops = level > 0;
					if (level > 0) config.minDropTier = level - 1;
				}), y);
		type(y, "Pets", "Pets that drop for you.", () -> config.pets, () -> config.pets = !config.pets);
		type(y, "Dyes", "Dyes you find yourself, not those of other players.", () -> config.dyes, () -> config.dyes = !config.dyes);
		type(y, "Archfiend Dice", "Rolls of your Archfiend and High Class Dice.", () -> config.dice, () -> config.dice = !config.dice);
		type(y, "Fishing treasure", "Good, great and outstanding catches.", () -> config.catches, () -> config.catches = !config.catches);
		type(y, "Rare crops", "RARE CROP! messages while farming.", () -> config.crops, () -> config.crops = !config.crops);
		row(SettingRow.choice(left + 7, y[0], rowWidth(), "Dungeon chests", () -> switch (config.dungeon) {
			case EVERY_RUN -> "Three cards to open, once per run and for great loot.";
			case GREAT_ONLY -> "Three cards to open, only if there is great loot inside.";
			case OFF -> "Reward chests open normally.";
		}, () -> config.dungeon.title, d -> config.dungeon = d > 0 ? config.dungeon.next() : config.dungeon.next().next()), y);
		type(y, "My own drops", "Made-up drops from the My drops page.",
				() -> config.customDropsEnabled, () -> config.customDropsEnabled = !config.customDropsEnabled);
	}

	private void type(int[] y, String label, String help, BooleanSupplier get, Runnable flip) {
		row(SettingRow.toggle(left + 7, y[0], rowWidth(), label, help, get, flip), y);
	}

	@Override
	String help(int mouseX, int mouseY) {
		return "Point at a setting to see what it does.";
	}
}
