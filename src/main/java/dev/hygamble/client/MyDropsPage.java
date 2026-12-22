package dev.hygamble.client;

import dev.hygamble.core.CustomDrop;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** The player's own made-up drops. */
final class MyDropsPage extends MenuPage {
	/** Asked to be deleted once; a second click does it. */
	private CustomDrop doomed;

	MyDropsPage(CasinoScreen menu) {
		super(menu);
	}

	@Override
	void init() {
		for (int row = 0; row < customRows(); row++) {
			CustomDrop drop = config.customDrops.get(row + scroll);
			int y = CONTENT + row * LIST_ROW;
			menu.button(right - 172, y, 110, "Shows: " + animationName(drop.slots), false, b -> {
				drop.slots = !drop.slots;
				HygambleClient.markDirty();
				menu.refresh();
			}).help(animationHelp(drop.slots) + " Click to change.");
			menu.button(right - 60, y, 44, drop == doomed ? "Sure?" : "Delete", drop == doomed, b -> {
				if (drop == doomed) {
					config.customDrops.remove(drop);
					scroll = Math.max(0, Math.min(scroll, config.customDrops.size() - listRows()));
					HygambleClient.markDirty();
				}
				doomed = drop == doomed ? null : drop;
				menu.refresh();
			}).help(drop == doomed ? "Click again to delete this drop for good." : "Removes this drop. You are asked once more.");
		}
		menu.button(width / 2 - 60, height - 48, 120, "New drop...", false, b -> menu.open(CasinoScreen.Page.NEW_DROP))
				.help("Make up a drop: its name, how to get it and how rare it is.");
	}

	private int customRows() {
		return Math.max(0, Math.min(config.customDrops.size() - scroll, listRows()));
	}

	@Override
	void extract(GuiGraphicsExtractor graphics) {
		for (int row = 0; row < customRows(); row++) {
			CustomDrop drop = config.customDrops.get(row + scroll);
			int y = CONTENT + row * LIST_ROW;
			icon(graphics, Icons.get(drop.name), left + 9, y + 1, 1);
			int space = right - 176 - left - 31;
			fitted(graphics, font, drop.name, left + 31, y, space, 0xFF000000 | drop.color);
			fitted(graphics, font, String.format("%s, 1 in %,d, found %,d", sourceName(drop.source), drop.oneIn, drop.found),
					left + 31, y + 10, space, 0xFFAAAAAA);
		}
		if (config.customDrops.isEmpty()) {
			graphics.centeredText(font, "You have no drops of your own yet.", width / 2, CONTENT + 40, 0xFFAAAAAA);
		}
		scrollbar(graphics, CONTENT, CONTENT + listRows() * LIST_ROW - 3, listRows(), config.customDrops.size());
	}

	@Override
	String help(int mouseX, int mouseY) {
		return "Made-up drops, just for fun. They exist only in this mod.";
	}

	@Override
	int hidden() {
		return config.customDrops.size() - listRows();
	}

	@Override
	void scrolled() {
		menu.refresh();
	}
}
