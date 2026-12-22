package dev.hygamble.client;

import dev.hygamble.core.DiceGame;
import dev.hygamble.core.Entry;
import dev.hygamble.core.ReelSpin;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

final class SpinRenderer {
	static final int TILE_WIDTH = 72;
	static final int TILE_HEIGHT = 44;
	private static final int MARKER = 0xFFFFD700;

	private SpinRenderer() {
	}

	static void reel(GuiGraphicsExtractor graphics, Font font, ReelSpin spin, int cx, int top, int width, long now) {
		int left = cx - width / 2;
		int right = left + width;
		double position = spin.position(now);
		boolean landed = spin.landed(now);

		graphics.fill(left - 2, top - 2, right + 2, top + TILE_HEIGHT + 2, 0xE0101018);
		graphics.enableScissor(left, top, right, top + TILE_HEIGHT);
		for (int i = 0; i < spin.tiles().size(); i++) {
			int x = cx + (int) Math.round((i - position) * TILE_WIDTH);
			if (x + TILE_WIDTH <= left || x >= right) continue;
			tile(graphics, font, spin.tiles().get(i), x, top, landed && i != ReelSpin.WINNER);
		}
		graphics.disableScissor();
		// Only notches above and below, so the marker never covers a name.
		graphics.fill(cx - 1, top - 6, cx + 1, top + 12, MARKER);
		graphics.fill(cx - 1, top + TILE_HEIGHT - 4, cx + 1, top + TILE_HEIGHT + 6, MARKER);
	}

	static void tile(GuiGraphicsExtractor graphics, Font font, Entry entry, int x, int y, boolean dimmed) {
		int right = x + TILE_WIDTH - 2;
		int bottom = y + TILE_HEIGHT;
		graphics.fill(x, y, right, bottom, 0xFF24242E);
		graphics.fill(x, y, right, y + 12, 0xFF000000 | entry.color());
		graphics.fill(x, bottom - 2, right, bottom, 0xFF000000 | entry.color());

		List<FormattedCharSequence> lines = font.split(Component.literal(entry.label()), TILE_WIDTH - 8);
		int count = Math.min(lines.size(), 3);
		int textY = y + 27 - count * 9 / 2;
		for (int i = 0; i < count; i++) {
			graphics.centeredText(font, lines.get(i), x + TILE_WIDTH / 2 - 1, textY + i * 9, 0xFFFFFFFF);
		}
		if (dimmed) graphics.fill(x, y, right, bottom, 0xA0000000);
	}

	static void die(GuiGraphicsExtractor graphics, Font font, int face, int x, int y, int size) {
		int color = 0xFF000000 | DiceGame.faceColor(face);
		graphics.fill(x, y, x + size, y + size, color);
		graphics.fill(x + 2, y + 2, x + size - 2, y + size - 2, 0xFF7A0C1E);

		// Pips on a 3x3 grid, bit 0 is the top left.
		int pips = switch (face) {
			case 1 -> 0b000_010_000;
			case 2 -> 0b100_000_001;
			case 3 -> 0b100_010_001;
			case 4 -> 0b101_000_101;
			case 5 -> 0b101_010_101;
			case 6 -> 0b101_101_101;
			default -> 0b101_111_101;
		};
		int pip = size / 6;
		for (int i = 0; i < 9; i++) {
			if ((pips >> i & 1) == 0) continue;
			int px = x + size * (i % 3 + 1) / 4 - pip / 2;
			int py = y + size * (i / 3 + 1) / 4 - pip / 2;
			graphics.fill(px, py, px + pip, py + pip, 0xFFFFFFFF);
		}
	}
}
