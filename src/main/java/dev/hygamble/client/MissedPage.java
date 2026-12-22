package dev.hygamble.client;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Chat lines that look like a drop but did not spin, to be copied and passed on. */
final class MissedPage extends MenuPage {
	private Button copy;
	private Button clear;
	/** Clearing needs a second click. */
	private boolean sure;

	MissedPage(CasinoScreen menu) {
		super(menu);
	}

	@Override
	void init() {
		copy = menu.button(width / 2 - 104, height - 48, 100, "Copy all", false, b -> {
			Minecraft.getInstance().keyboardHandler.setClipboard(String.join("\n", config.unrecognised));
			b.setMessage(Component.literal("Copied"));
		}).help("Copies every line on this list, to paste it somewhere else.");
		clear = menu.button(width / 2 + 4, height - 48, 100, sure ? "Sure?" : "Clear list", sure, b -> {
			if (sure) {
				config.unrecognised.clear();
				scroll = 0;
				HygambleClient.markDirty();
			}
			sure = !sure;
			menu.refresh();
		}).help(sure ? "Click again to empty the list for good." : "Empties this list. You are asked once more.");
		tick();
	}

	@Override
	void tick() {
		copy.active = clear.active = !config.unrecognised.isEmpty();
	}

	@Override
	void extract(GuiGraphicsExtractor graphics) {
		List<String> lines = config.unrecognised;
		if (lines.isEmpty()) {
			graphics.centeredText(font, "Nothing here yet.", width / 2, CONTENT + 34, 0xFFFFFFFF);
			graphics.centeredText(font, "Chat lines that look like a drop but", width / 2, CONTENT + 50, 0xFFAAAAAA);
			graphics.centeredText(font, "are not known to the mod show up here.", width / 2, CONTENT + 60, 0xFFAAAAAA);
			return;
		}
		for (int row = 0; row < listRows() && row + scroll < lines.size(); row++) {
			int y = CONTENT + row * LIST_ROW;
			List<FormattedCharSequence> parts = font.split(Component.literal(lines.get(row + scroll)), right - left - 28);
			graphics.text(font, parts.getFirst(), left + 9, y + (parts.size() > 1 ? 0 : 5), 0xFFFFFFFF);
			if (parts.size() > 1) graphics.text(font, parts.get(1), left + 9, y + 9, 0xFFBBBBBB);
			graphics.fill(left + 9, y + 19, right - 14, y + 20, menu.line());
		}
		scrollbar(graphics, CONTENT, CONTENT + listRows() * LIST_ROW - 3, listRows(), lines.size());
	}

	@Override
	String help(int mouseX, int mouseY) {
		return "Copy the list and send it in, so these drops can be added.";
	}

	@Override
	int hidden() {
		return config.unrecognised.size() - listRows();
	}
}
