package dev.hygamble.pixel;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.hygamble.core.DiceKind;
import org.junit.jupiter.api.Test;

class DieSceneTest {
	/** On the skin the dots of a six touch. */
	@Test
	void theDotsOfASixAreApart() {
		for (boolean upright : new boolean[] {false, true}) {
			for (DiceKind kind : DiceKind.values()) {
				int[] skin = sixes(upright);
				assertEquals(6, dots(DieScene.side(skin, kind, 6, true)));
				assertEquals(7, dots(DieScene.side(skin, kind, 7, true)));
			}
		}
	}

	/** A skin with two lines on every side. */
	private static int[] sixes(boolean upright) {
		int[] skin = new int[Sprite.SKIN * Sprite.SKIN];
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 64; x++) {
				int along = (upright ? y : x) % 8;
				int across = (upright ? x : y) % 8;
				boolean hole = x >= 32 && along > 0 && along < 7 && (across == 1 || across == 2 || across == 5 || across == 6);
				skin[y * Sprite.SKIN + x] = hole ? 0 : 0xFF112233;
			}
		}
		return skin;
	}

	private static int dots(Raster.Cells cells) {
		boolean[][] seen = new boolean[23][23];
		int dots = 0;
		for (int y = 0; y < 23; y++) for (int x = 0; x < 23; x++) if (fill(cells, seen, x, y)) dots++;
		return dots;
	}

	private static boolean fill(Raster.Cells cells, boolean[][] seen, int x, int y) {
		if (x < 0 || y < 0 || x > 22 || y > 22 || seen[y][x] || cells.at(x, y) != 0) return false;
		seen[y][x] = true;
		fill(cells, seen, x + 1, y);
		fill(cells, seen, x - 1, y);
		fill(cells, seen, x, y + 1);
		fill(cells, seen, x, y - 1);
		return true;
	}
}
