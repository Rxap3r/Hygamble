package dev.hygamble.client;

import dev.hygamble.core.DropPlace;
import dev.hygamble.core.ItemMode;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

/** A setting for every known item. */
final class ItemsPage extends MenuPage {
	private String query = "";
	private List<String> shownItems = List.of();
	private final List<Button> itemButtons = new ArrayList<>();

	ItemsPage(CasinoScreen menu) {
		super(menu);
	}

	@Override
	void init() {
		EditBox search = new EditBox(font, left + 8, height - 47, right - left - 16, 18, Component.literal("Search items"));
		search.setHint(Component.literal("Search items or places..."));
		search.setValue(query);
		search.setResponder(text -> {
			if (text.equals(query)) return;
			query = text;
			scroll = 0;
			listItems();
		});
		menu.add(search);
		itemButtons.clear();
		listItems();
	}

	/** Rebuilds only the buttons, so the search box keeps the cursor while typing. */
	private void listItems() {
		itemButtons.forEach(menu::remove);
		itemButtons.clear();
		List<String> items = config.items(query);
		shownItems = items.subList(Math.min(scroll, items.size()), Math.min(scroll + listRows(), items.size()));
		for (int row = 0; row < shownItems.size(); row++) {
			String item = shownItems.get(row);
			itemButtons.add(menu.button(right - 100, CONTENT + row * LIST_ROW, 84, config.mode(item).title, config.mode(item) != ItemMode.AUTO, b -> {
				config.setMode(item, config.mode(item).next());
				HygambleClient.markDirty();
				listItems();
			}));
		}
		if (items.isEmpty()) {
			itemButtons.add(menu.button(width / 2 - 60, CONTENT + 36, 120, "Add this item", false, b -> {
				if (config.see(query)) HygambleClient.markDirty();
				listItems();
			}));
		}
	}

	@Override
	void extract(GuiGraphicsExtractor graphics) {
		for (int row = 0; row < shownItems.size(); row++) {
			String item = shownItems.get(row);
			int y = CONTENT + row * LIST_ROW;
			icon(graphics, item, left + 9, y + 1, 1);
			fitted(graphics, font, item, left + 31, y, right - 104 - left - 31, config.mode(item) == ItemMode.OFF ? 0xFF777780 : 0xFFFFFFFF);
			fitted(graphics, font, DropPlace.describe(item), left + 31, y + 10, right - 104 - left - 31, 0xFFAAAAAA);
		}
		if (shownItems.isEmpty()) {
			graphics.centeredText(font, "Not on the list yet.", width / 2, CONTENT + 20, 0xFFAAAAAA);
		}
		scrollbar(graphics, CONTENT, CONTENT + listRows() * LIST_ROW - 3, listRows(), config.items(query).size());
	}

	@Override
	String help(int mouseX, int mouseY) {
		if (mouseX >= left && mouseX < right && mouseY >= CONTENT) {
			int row = (mouseY - CONTENT) / LIST_ROW;
			if (row < shownItems.size()) {
				return switch (config.mode(shownItems.get(row))) {
					case AUTO -> "Default: spins or not, as chosen on the Types and Places pages.";
					case OFF -> "Off: never spins, just a chat message.";
					case REEL -> "Always spins. " + animationHelp(false);
					case SLOTS -> "Always spins. " + animationHelp(true);
				};
			}
		}
		return "Default follows the Types and Places pages. Click a button to change it.";
	}

	@Override
	int hidden() {
		return config.items(query).size() - listRows();
	}

	@Override
	void scrolled() {
		listItems();
	}
}
