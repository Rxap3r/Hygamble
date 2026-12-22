package dev.hygamble.pixel;

import dev.hygamble.core.CountUp;
import dev.hygamble.core.Theme;
import java.util.List;

/**
 * The name of a drop in chunky raised letters, which flip in one after another.
 *
 * @param coins what it is worth, counted up below the name, or 0; negative for a loss
 * @param note small line below the coins, or null
 * @param effects whether the amount may be celebrated
 * @param rainbow whether the highest level may leave the drop's own colour behind; off for dyes
 */
public record Caption(Letters letters, String text, boolean rainbow, long coins, String note, boolean effects) {
	private static final int DARK = 0x0B0810;
	/** How far the letters stick out, in pixels. */
	private static final int DEPTH = 2;
	private static final double LETTER_DELAY = 0.035;
	/** Long names flip faster, so the last letter never starts later than this. */
	private static final double LONGEST_WAIT = 0.4;
	private static final double FLIP = 0.38;
	private static final double NOTE_DELAY = 1;

	/** @param t seconds since the result was revealed */
	void draw(Raster r, int cx, int top, int limit, Theme theme, int color, int level, double t, double exit) {
		int cell = 2;
		List<String> lines = letters.wrap(text, limit / cell);
		if (lines.size() > 2 || lines.stream().anyMatch(l -> letters.width(l) > limit / 2)) {
			cell = 1;
			lines = letters.wrap(text, limit);
		}

		int index = 0;
		for (int row = 0; row < Math.min(2, lines.size()); row++) {
			String line = lines.get(row);
			int y = top + row * (Letters.HEIGHT * cell + DEPTH + 1);
			// Three passes, so no letter covers the face of its neighbour.
			for (int pass = 0; pass < 3; pass++) {
				int x = cx - letters.width(line) * cell / 2;
				for (int i = 0; i < line.length(); i++) {
					char c = line.charAt(i);
					letter(r, c, x, y, cell, pass, index + i, theme, color, level, t, exit);
					x += (letters.width(c) + 1) * cell;
				}
			}
			index += line.length();
		}

		int below = top + Math.min(2, lines.size()) * (Letters.HEIGHT * cell + DEPTH + 1) + 1;
		if (coins != 0 && exit < 0.5) amount(r, cx, below, limit, t);
		if (note != null && exit < 0.5 && t > NOTE_DELAY) {
			flat(r, note, cx - letters.width(note) / 2, below + (coins == 0 ? 0 : Letters.HEIGHT * 2 + 4), 1, 0xFFFFFF);
		}
		if (level >= 2) glitter(r, cx, top, letters.width(lines.getFirst()) * cell, Letters.HEIGHT * cell * Math.min(2, lines.size()), level, t, exit);
	}

	private static final int[] AMOUNT_COLORS = {0xE8E4F0, 0x55FF55, 0x55FFFF, 0xFFC83C, 0xFF6CF0};

	/** The coins, counting up. Colour and movement grow with the amount reached so far. */
	private void amount(Raster r, int cx, int y, int limit, double t) {
		if (!CountUp.started(t)) return;
		long shown = CountUp.shown(coins, t);
		String line = String.format(java.util.Locale.ROOT, "%s%,d coins", coins > 0 ? "+" : "-", Math.abs(shown));
		int cell = letters.width(line) * 2 <= limit ? 2 : 1;
		int size = CountUp.size(shown);
		int color = coins < 0 ? 0xFF5555 : AMOUNT_COLORS[size];
		double done = CountUp.finished(coins, t);
		double step = CountUp.sinceStep(coins, t);
		int dx = 0;
		int dy = 0;
		if (effects && coins > 0) {
			// Hops and flashes with every size it reaches, trembles when large, and flashes once more at the end.
			if (step >= 0 && step < 0.22) dy = -(int) Math.round(Math.sin(step / 0.22 * Math.PI) * 4);
			if (done < 0 && size >= 3) dx = (int) Math.round(Math.sin(t * 70) * (size - 2));
			double flash = Math.max(step < 0 ? 0 : 0.9 - step * 4, done < 0 ? 0 : 1 - done * 2.5);
			color = Color.mix(color, 0xFFFFFF, Math.clamp(flash, 0, 1));
			if (done > 0.4 && size >= 3) color = Color.mix(color, 0xFFFFFF, 0.25 + 0.25 * Math.sin(t * 6));
		}
		int left = cx - letters.width(line) * cell / 2 + dx;
		flat(r, line, left, y + dy, cell, color);
	}

	/** Plain letters with a dark edge. */
	private void flat(Raster r, String line, int left, int y, int cell, int color) {
		for (int pass = 0; pass < 3; pass++) {
			int x = left;
			for (char c : line.toCharArray()) {
				for (int py = 0; py < Letters.HEIGHT * cell; py++) {
					for (int px = 0; px < letters.width(c) * cell; px++) {
						if (!letters.at(c, px / cell, py / cell)) continue;
						if (pass == 0) {
							for (int oy = -1; oy <= 2; oy++) for (int ox = -1; ox <= 1; ox++) r.paint(x + px + ox, y + py + oy, DARK);
						} else {
							r.paint(x + px, y + py + 2 - pass, pass == 1 ? Color.scale(color, 0.45) : color);
						}
					}
				}
				x += (letters.width(c) + 1) * cell;
			}
		}
	}

	private void letter(Raster r, char c, int x, int y, int cell, int pass, int index, Theme theme, int color,
			int level, double t, double exit) {
		double age = t - index * Math.min(LETTER_DELAY, LONGEST_WAIT / text.length());
		if (age <= 0) return;
		double in = Math.min(1, age / FLIP);
		// Turns around its own axis while dropping into place, and turns away again at the end.
		double left = 1 - in;
		double turn = Math.cos(left * left * Math.PI * 1.5) * (1 - exit * exit);
		int width = letters.width(c) * cell;
		int shown = (int) Math.round(width * Math.abs(turn));
		if (shown == 0) return;
		int startX = x + (width - shown) / 2;

		double bounce = 1 + 2.7 * Math.pow(in - 1, 3) + 1.7 * Math.pow(in - 1, 2);
		double bob = level >= 2 && in >= 1 ? Math.sin(age * 4.5 - index * 0.55) * (level == 3 ? 1.6 : 1) * Math.min(1, (age - FLIP) * 3) : 0;
		int startY = y + (int) Math.round((bounce - 1) * 14 + bob);

		int height = Letters.HEIGHT * cell;
		for (int py = 0; py < height; py++) {
			for (int px = 0; px < shown; px++) {
				int column = Math.min(letters.width(c) - 1, (int) ((px + 0.5) / shown * letters.width(c)));
				if (!letters.at(c, column, py / cell)) continue;
				int sx = startX + px;
				int sy = startY + py;
				if (pass == 0) {
					for (int dy = -1; dy <= DEPTH + 1; dy++) {
						for (int dx = -1; dx <= 1; dx++) r.paint(sx + dx, sy + dy, DARK);
					}
				} else {
					int face = face(sx, py / (double) height, theme, color, level, age, t, in);
					if (pass == 1) {
						for (int dy = 1; dy <= DEPTH; dy++) r.paint(sx, sy + dy, Color.scale(face, 0.42));
					} else {
						// Lit upper edge of each stroke.
						boolean edge = cell > 1 && py % cell == 0 && !letters.at(c, column, py / cell - 1);
						r.paint(sx, sy, edge ? Color.mix(face, 0xFFFFFF, 0.22) : face);
					}
				}
			}
		}
	}

	private int face(int x, double down, Theme theme, int color, int level, double age, double t, double in) {
		int base = readable(color);
		int result;
		if (level == 3 && rainbow) {
			result = theme == Theme.NEON ? hue(x * 0.006 - t * 0.55) : flow(theme.particles, x * 0.022 - t * 1.6);
			result = readable(result);
		} else if (level >= 1) {
			// The colour swells to a brighter tone in waves.
			double wave = 0.5 + 0.5 * Math.sin(x * 0.07 - t * (3 + level));
			result = Color.mix(Color.scale(base, 0.85), Color.mix(base, 0xFFFFFF, 0.4), wave * (0.4 + level * 0.2));
		} else {
			result = base;
		}
		result = Color.mix(result, Color.scale(result, 0.8), down);

		// A band of light runs across the name, again and again for better drops.
		double cycle = level == 0 ? t : t % (1.9 - level * 0.25);
		double band = Math.abs(x + down * 10 - (cycle - 0.55) * 330);
		if (band < 9) result = Color.mix(result, 0xFFFFFF, 0.85 * (1 - band / 9));
		// Letters flash white as they land.
		double flash = in < 1 ? 0.8 : Math.max(0, 0.8 - (age - FLIP) * 5);
		return Color.mix(result, 0xFFFFFF, flash);
	}

	private static void glitter(Raster r, int cx, int top, int width, int height, int level, double t, double exit) {
		for (int i = 0; i < level * 6; i++) {
			double life = t * 1.3 + Color.noise(i, 21);
			int round = (int) life;
			double phase = life - round;
			if (t < 0.7 || exit > 0) return;
			int x = cx - width / 2 - 6 + (int) (Color.noise(i, 40 + round) * (width + 12));
			int y = top - 3 + (int) (Color.noise(i, 90 + round) * (height + 6));
			// Four-pointed star that opens and closes.
			int arm = (int) Math.round(Math.sin(phase * Math.PI) * 2.4);
			for (int d = -arm; d <= arm; d++) {
				int shade = d == 0 ? 0xFFFFFF : 0xFFF3C0;
				r.paint(x + d, y, shade);
				r.paint(x, y + d, shade);
			}
		}
	}

	/** Lightens dark colours until they stand out on any background. */
	private static int readable(int color) {
		int result = color;
		for (int i = 0; i < 8; i++) {
			double light = (result >> 16 & 255) * 0.3 + (result >> 8 & 255) * 0.59 + (result & 255) * 0.11;
			if (light >= 95) break;
			result = Color.mix(result, 0xFFFFFF, 0.14);
		}
		return result;
	}

	private static int hue(double h) {
		double position = (h - Math.floor(h)) * 3;
		int[] corners = {0xFF4060, 0x40FF70, 0x50A0FF, 0xFF4060};
		int mixed = Color.mix(corners[(int) position], corners[(int) position + 1], position % 1);
		// Mixing dulls the colours in between, so stretch them back to full brightness.
		int peak = Math.max(mixed >> 16 & 255, Math.max(mixed >> 8 & 255, mixed & 255));
		return Color.scale(mixed, 255.0 / peak);
	}

	private static int flow(int[] colors, double position) {
		int i = (int) Math.floor(position);
		return Color.mix(colors[Math.floorMod(i, colors.length)], colors[Math.floorMod(i + 1, colors.length)], position - i);
	}
}
