package dev.hygamble.client;

import dev.hygamble.core.CustomDrop;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

/** Makes a new drop of the player's own. */
final class NewDropPage extends MenuPage {
	private static final int[] ODDS = {10, 50, 100, 250, 500, 1000, 2500, 5000, 10_000, 25_000, 50_000, 100_000, 1_000_000};
	private static final int[] COLORS = {0xFF55FF, 0xFFAA00, 0x55FFFF, 0x55FF55, 0xFF5555, 0xFFFF55, 0x5555FF, 0xFFFFFF};
	private static final String[] COLOR_NAMES = {"Pink", "Gold", "Aqua", "Green", "Red", "Yellow", "Blue", "White"};

	private final CustomDrop draft = new CustomDrop();

	NewDropPage(CasinoScreen menu) {
		super(menu);
		draft.source = CustomDrop.Source.KILL;
	}

	@Override
	void init() {
		EditBox name = new EditBox(font, left + 8, CONTENT, right - left - 16, 18, Component.literal("Name"));
		name.setHint(Component.literal("Name of your drop..."));
		name.setMaxLength(40);
		name.setValue(draft.name);
		menu.add(name);
		int[] y = {CONTENT + 23};
		row(SettingRow.choice(left + 7, y[0], rowWidth(), "Comes from", () -> "What you have to do for a chance to get it.",
				() -> sourceName(draft.source), d -> {
					CustomDrop.Source[] all = CustomDrop.Source.values();
					draft.source = all[Math.floorMod(draft.source.ordinal() + d, all.length)];
				}), y);
		row(SettingRow.choice(left + 7, y[0], rowWidth(), "Chance", () -> "How rare it is, each time you do that.",
				() -> String.format("1 in %,d", draft.oneIn), d -> draft.oneIn = step(ODDS, draft.oneIn, d)), y);
		row(SettingRow.choice(left + 7, y[0], rowWidth(), "Colour", () -> "Colour of its name and the light behind it.",
				() -> COLOR_NAMES[indexOf(COLORS, draft.color)], d -> draft.color = step(COLORS, draft.color, d)), y);
		row(SettingRow.choice(left + 7, y[0], rowWidth(), "Animation", () -> "The quick card reel or the big slot machine.",
				() -> draft.slots ? "Slot machine" : "Reel", d -> draft.slots = !draft.slots), y);

		Button create = menu.button(width / 2 - 102, height - 48, 100, "Create", false, b -> {
			draft.name = draft.name.strip();
			config.customDrops.add(draft);
			HygambleClient.markDirty();
			menu.open(CasinoScreen.Page.MINE);
			menu.scrollToEnd();
		});
		create.active = !draft.name.isBlank();
		name.setResponder(text -> {
			draft.name = text;
			create.active = !text.isBlank();
		});
		menu.button(width / 2 + 2, height - 48, 100, "Cancel", false, b -> menu.open(CasinoScreen.Page.MINE));
	}

	@Override
	String help(int mouseX, int mouseY) {
		return "Give it a name, then choose how to get it.";
	}

	private static int step(int[] values, int current, int direction) {
		return values[Math.floorMod(indexOf(values, current) + direction, values.length)];
	}

	private static int indexOf(int[] values, int value) {
		for (int i = 0; i < values.length; i++) if (values[i] == value) return i;
		return 0;
	}
}
