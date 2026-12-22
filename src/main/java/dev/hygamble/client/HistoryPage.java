package dev.hygamble.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hygamble.core.Config;
import dev.hygamble.pixel.Color;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** The latest drops as cards. */
final class HistoryPage extends MenuPage {
	private static final int CARD = 58;
	/** Clearing everything needs a second click. */
	private boolean sure;

	HistoryPage(CasinoScreen menu) {
		super(menu);
	}

	@Override
	void init() {
		if (config.history.isEmpty()) return;
		menu.button(width / 2 - 60, height - 48, 120, sure ? "Sure?" : "Clear history", sure, b -> {
			if (sure) {
				config.history.clear();
				scroll = 0;
				HygambleClient.markDirty();
			}
			sure = !sure;
			menu.refresh();
		}).help(sure ? "Click again to remove all drops from this list." : "Removes all drops from this list. You are asked once more.");
	}

	private int recentRows() {
		return Math.max(1, (height - 50 - CONTENT) / CARD);
	}

	private int startX() {
		return left + (right - left - recentColumns() * CARD) / 2 + 1;
	}

	/** Place in the history of the card at this point, or -1. */
	private int cardAt(double x, double y) {
		double column = (x - startX()) / CARD;
		double row = (y - CONTENT) / CARD;
		if (column < 0 || column >= recentColumns() || row < 0 || row >= recentRows()) return -1;
		int index = ((int) row + scroll) * recentColumns() + (int) column;
		return index < config.history.size() ? index : -1;
	}

	@Override
	boolean mouseClicked(MouseButtonEvent event) {
		int card = event.button() == InputConstants.MOUSE_BUTTON_RIGHT ? cardAt(event.x(), event.y()) : -1;
		if (card < 0) return false;
		config.history.remove(card);
		scroll = Math.clamp(scroll, 0, Math.max(0, hidden()));
		HygambleClient.markDirty();
		menu.refresh();
		return true;
	}

	@Override
	String help(int mouseX, int mouseY) {
		return config.history.isEmpty() ? null : "Right-click a drop to remove only that one.";
	}

	private int recentColumns() {
		return Math.max(1, (right - left - 12) / CARD);
	}

	@Override
	void extract(GuiGraphicsExtractor graphics) {
		if (config.history.isEmpty()) {
			graphics.centeredText(font, "Your drops will show up here.", width / 2, height / 2, 0xFFAAAAAA);
			return;
		}
		int columns = recentColumns();
		int startX = startX();
		int end = Math.min(config.history.size(), (scroll + recentRows()) * columns);
		long now = System.currentTimeMillis();
		for (int i = scroll * columns; i < end; i++) {
			int x = startX + i % columns * CARD;
			int y = CONTENT + (i / columns - scroll) * CARD;
			Config.Drop drop = config.history.get(i);
			ThemedButton.slab(graphics, x, y, 56, 52, 3, Color.mix(config.theme.panel, drop.color, 0.22), drop.color);
			icon(graphics, drop.picture == null ? drop.name : drop.picture, x + 16, y + 4, 1.5F);
			var lines = font.split(Component.literal(drop.name), 104);
			small(graphics, lines.getFirst(), x + 28, y + 32, 0xFFFFFFFF);
			if (lines.size() > 1) small(graphics, lines.get(1), x + 28, y + 37, 0xFFFFFFFF);
			small(graphics, Component.literal(ago(now - drop.time)).getVisualOrderText(), x + 28, y + 43, 0xFFAAAAAA);
		}
	}

	@Override
	int hidden() {
		return (config.history.size() + recentColumns() - 1) / recentColumns() - recentRows();
	}

	/** Half-size text, centred. */
	private void small(GuiGraphicsExtractor graphics, FormattedCharSequence text, int x, int y, int color) {
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		graphics.pose().scale(0.5F, 0.5F);
		graphics.text(font, text, -font.width(text) / 2, 0, color);
		graphics.pose().popMatrix();
	}

	private static String ago(long millis) {
		long minutes = Math.max(0, millis / 60_000);
		if (minutes < 1) return "just now";
		if (minutes < 60) return minutes + "m ago";
		return minutes < 1440 ? minutes / 60 + "h ago" : minutes / 1440 + "d ago";
	}
}
