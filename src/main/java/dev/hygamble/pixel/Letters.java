package dev.hygamble.pixel;

import java.util.ArrayList;
import java.util.List;

/** A pixel font taken from a 16x16 sheet of 8x8 letters in ASCII order, like Minecraft's own. */
public final class Letters {
	public static final int HEIGHT = 8;
	private static final int SPACE = 4;

	/** One bit per pixel, bit 0 is the left column. */
	private final int[][] rows = new int[128][HEIGHT];
	private final int[] widths = new int[128];

	/** @param sheet 128x128 pixels, 0xAARRGGBB */
	public Letters(int[] sheet) {
		for (int c = 33; c < 127; c++) {
			for (int y = 0; y < HEIGHT; y++) {
				for (int x = 0; x < 8; x++) {
					if (sheet[(c / 16 * 8 + y) * 128 + c % 16 * 8 + x] >>> 24 < 128) continue;
					rows[c][y] |= 1 << x;
					widths[c] = Math.max(widths[c], x + 1);
				}
			}
		}
	}

	public boolean at(char c, int x, int y) {
		return c < 128 && x >= 0 && x < 8 && y >= 0 && y < HEIGHT && (rows[c][y] >> x & 1) != 0;
	}

	/** Width without the gap to the next letter. Characters the sheet lacks count as a space. */
	public int width(char c) {
		return c < 128 && widths[c] > 0 ? widths[c] : SPACE - 1;
	}

	public int width(String text) {
		int width = -1;
		for (char c : text.toCharArray()) width += width(c) + 1;
		return Math.max(0, width);
	}

	/** Splits at spaces into lines no wider than the limit; a single longer word stays whole. */
	public List<String> wrap(String text, int limit) {
		List<String> lines = new ArrayList<>();
		String line = "";
		for (String word : text.strip().split("\\s+")) {
			String longer = line.isEmpty() ? word : line + " " + word;
			if (!line.isEmpty() && width(longer) > limit) {
				lines.add(line);
				line = word;
			} else {
				line = longer;
			}
		}
		lines.add(line);
		return lines;
	}
}
