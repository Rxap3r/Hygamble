package dev.hygamble.client;

import dev.hygamble.core.DropPlace;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Switches off all drops of a place at once. */
final class PlacesPage extends MenuPage {
	PlacesPage(CasinoScreen menu) {
		super(menu);
	}

	private int shown() {
		return Math.max(1, (height - 28 - CONTENT) / ROW);
	}

	@Override
	void init() {
		DropPlace[] places = DropPlace.values();
		// The window may have grown since the page was scrolled.
		scroll = Math.clamp(scroll, 0, Math.max(0, hidden()));
		int[] y = {CONTENT};
		for (int i = scroll; i < Math.min(places.length, scroll + shown()); i++) {
			DropPlace place = places[i];
			row(SettingRow.toggle(left + 7, y[0], rowWidth() - (hidden() > 0 ? 5 : 0), place.title, place.help,
					() -> config.placeOn(place), () -> config.setPlace(place, !config.placeOn(place))), y);
		}
	}

	@Override
	void extract(GuiGraphicsExtractor graphics) {
		scrollbar(graphics, CONTENT, CONTENT + shown() * ROW - 1, shown(), DropPlace.values().length);
	}

	@Override
	String help(int mouseX, int mouseY) {
		return "Off: drops from there just appear in chat, unless an item is set on the Items page.";
	}

	@Override
	int hidden() {
		return DropPlace.values().length - shown();
	}

	@Override
	void scrolled() {
		menu.refresh();
	}
}
