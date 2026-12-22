package dev.hygamble.client;

import dev.hygamble.core.Config;
import dev.hygamble.core.CustomDrop;
import dev.hygamble.core.ItemMode;
import dev.hygamble.pixel.Sprite;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;

/** One page of the menu. It is made anew whenever the menu is opened or another page is chosen. */
abstract class MenuPage {
	/** Where the content starts on pages below a second row of tabs. */
	static final int CONTENT = 65;
	static final int ROW = 18;
	static final int LIST_ROW = 21;

	final CasinoScreen menu;
	final Config config = HygambleClient.config();
	final Font font = Minecraft.getInstance().font;
	final List<SettingRow> rows = new ArrayList<>();
	/** Left and right edge of the panel, and the size of the whole screen. */
	int left;
	int right;
	int width;
	int height;
	int scroll;

	MenuPage(CasinoScreen menu) {
		this.menu = menu;
	}

	/** Called on opening and whenever the window changes, before {@link #init}. */
	final void place(int left, int right, int width, int height) {
		this.left = left;
		this.right = right;
		this.width = width;
		this.height = height;
		rows.clear();
	}

	/** Adds the buttons. */
	abstract void init();

	void extract(GuiGraphicsExtractor graphics) {
	}

	void tick() {
	}

	/** Gets every key press first. Returns true to keep it from doing anything else. */
	boolean keyPressed(KeyEvent event) {
		return false;
	}

	/** Gets every mouse click first. Returns true to keep it from doing anything else. */
	boolean mouseClicked(MouseButtonEvent event) {
		return false;
	}

	/** The line at the bottom while the mouse is not on a setting, or null for no line at all. */
	String help(int mouseX, int mouseY) {
		return null;
	}

	/** Number of steps the page can be scrolled down. */
	int hidden() {
		return 0;
	}

	void scrolled() {
	}

	int listRows() {
		return Math.max(1, (height - 50 - CONTENT) / LIST_ROW);
	}

	int rowWidth() {
		return right - left - 14;
	}

	void row(SettingRow row, int[] y) {
		rows.add(menu.add(row));
		y[0] += ROW;
	}

	/** Shows how far a list is scrolled, if it does not fit. */
	void scrollbar(GuiGraphicsExtractor graphics, int top, int bottom, int shown, int total) {
		if (total <= shown) return;
		int length = Math.max(8, (bottom - top) * shown / total);
		int y = top + (bottom - top - length) * scroll / (total - shown);
		graphics.fill(right - 10, top, right - 7, bottom, menu.line());
		graphics.fill(right - 10, y, right - 7, y + length, 0xFF000000 | config.theme.trim);
	}

	/** Text that is shrunk if it is too long for its space, so it never runs into what is next to it. */
	static void fitted(GuiGraphicsExtractor graphics, Font font, String text, int x, int y, int space, int color) {
		float size = Math.min(1, space / (float) Math.max(1, font.width(text)));
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y + 4 * (1 - size));
		graphics.pose().scale(size, size);
		graphics.text(font, text, 0, 0, color);
		graphics.pose().popMatrix();
	}

	static String animationName(boolean slots) {
		return (slots ? ItemMode.SLOTS : ItemMode.REEL).title;
	}

	static String animationHelp(boolean slots) {
		return slots ? "Slot machine: the big show with three drums." : "Quick reel: items slide past and stop at your drop.";
	}

	/** Draws the real item where it is known, and otherwise the picture the spins use, with a drop shadow. */
	static void icon(GuiGraphicsExtractor graphics, String name, int x, int y, float size) {
		ItemStack stack = ItemLooks.stack(name).orElse(null);
		// Until its skin is there, the game would show a head as a random player.
		if (stack != null && (!stack.has(DataComponents.PROFILE) || Icons.get(name).skin() != null)) {
			graphics.pose().pushMatrix();
			graphics.pose().translate(x, y);
			graphics.pose().scale(size, size);
			graphics.item(stack, 0, 0);
			graphics.pose().popMatrix();
			return;
		}
		Sprite sprite = Icons.get(name);
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		graphics.pose().scale(size, size);
		for (int pass = 0; pass < 2; pass++) {
			for (int i = 0; i < Sprite.SIZE * Sprite.SIZE; i++) {
				int px = i % Sprite.SIZE;
				int py = i / Sprite.SIZE;
				int color = sprite.at(px, py);
				if (color == 0) continue;
				if (pass == 0) graphics.fill(px + 1, py + 1, px + 2, py + 2, 0xFF0B0810);
				else graphics.fill(px, py, px + 1, py + 1, color);
			}
		}
		graphics.pose().popMatrix();
	}

	static String sourceName(CustomDrop.Source source) {
		return switch (source) {
			case ANY -> "Anything";
			case KILL -> "Kills";
			case BLOCK -> "Breaking blocks";
			case FISH -> "Fishing";
			case SLAYER -> "Slayer bosses";
			case DUNGEON -> "Dungeon runs";
		};
	}
}
