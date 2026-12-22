package dev.hygamble.client;

import dev.hygamble.core.Config;
import dev.hygamble.pixel.Color;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** The latest drops as cards. */
final class HistoryPage extends MenuPage {
	HistoryPage(CasinoScreen menu) {
		super(menu);
	}

	@Override
	void init() {
	}

	private int recentColumns() {
		return Math.max(1, (right - left - 12) / 58);
	}

	@Override
	void extract(GuiGraphicsExtractor graphics) {
		if (config.history.isEmpty()) {
			graphics.centeredText(font, "Your drops will show up here.", width / 2, height / 2, 0xFFAAAAAA);
			return;
		}
		int columns = recentColumns();
		int startX = left + (right - left - columns * 58) / 2 + 1;
		long now = System.currentTimeMillis();
		for (int i = scroll * columns; i < config.history.size(); i++) {
			int x = startX + i % columns * 58;
			int y = CONTENT + (i / columns - scroll) * 58;
			if (y + 56 > height - 12) break;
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
		return (config.history.size() + recentColumns() - 1) / recentColumns() - Math.max(1, (height - 77) / 58);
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
