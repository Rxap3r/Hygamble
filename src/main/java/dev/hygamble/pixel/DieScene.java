package dev.hygamble.pixel;

import dev.hygamble.core.DiceKind;
import dev.hygamble.core.DiceSpin;
import dev.hygamble.core.Entry;
import dev.hygamble.core.Theme;
import java.util.function.Function;

/** The thrown die. It wears the skin of the real item, or a drawn one in the colours of the theme until that is loaded. */
final class DieScene {
	/** Pips on a 3x3 grid, bit 0 is the top left. */
	private static final int[] PIPS = {0, 0b000_010_000, 0b100_000_001, 0b100_010_001, 0b101_000_101,
			0b101_010_101, 0b101_101_101, 0b101_111_101};

	/** Top left corner on the skin of the sides, in the order of {@link DiceKind#side}. */
	private static final int[][] SKIN_SIDES = {{8, 8}, {24, 8}, {8, 0}, {16, 0}, {0, 8}, {16, 8}};

	/** Seconds a six stays in the air after it has been rolled. */
	private static final double LEAP = 0.75;

	private DieScene() {
	}

	/** Fractions of the throw at which the die touches down. */
	private static final double[] BOUNCES = {0, 0.3, 0.54, 0.7, 0.8};
	private static final double[] BOUNCE_HEIGHTS = {35, 24, 12, 4};

	static Runnable draw(Raster r, DiceSpin spin, Theme theme, Function<Entry, Sprite> icons, double size, long now,
			double won) {
		double progress = spin.progress(now);
		double height = 0;
		for (int i = 0; i < BOUNCE_HEIGHTS.length; i++) {
			if (progress >= BOUNCES[i] && progress < BOUNCES[i + 1]) {
				double x = (progress - BOUNCES[i]) / (BOUNCES[i + 1] - BOUNCES[i]);
				height = 4 * x * (1 - x) * BOUNCE_HEIGHTS[i];
			}
		}

		// A six leaps up once more, turning in the air, and slams down.
		double leap = won < 0 || spin.result() < 6 ? 1 : Math.min(1, won / LEAP);
		if (leap < 1) height = 4 * leap * (1 - leap) * 38;
		double twist = leap >= 1 ? 0 : (1 - Math.pow(1 - leap, 2)) * Math.PI * 4;

		// Rolls to the right and comes to rest just before the spin counts as landed.
		double left = Math.pow(1 - Math.min(1, progress / 0.94), 2);
		double h = 16;
		double closer = won < 0 ? 0 : 0.18 * (1 - Math.pow(1 - Math.min(1, won), 3));
		Transform camera = Transform.IDENTITY.move(0, 18, 0).rotX(-0.72).rotY(-0.3 + closer).scale((1.4 + closer) * size);
		Transform spun = Transform.IDENTITY.rotY(left * 3).rotZ(-left * 11).rotX(left * 7);

		// Lift the die so its lowest corner always rests on the ground.
		double lowest = 0;
		for (int corner = 0; corner < 8; corner++) {
			lowest = Math.max(lowest, spun.apply(1, (corner & 1) * 2 - 1, (corner >> 1 & 1) * 2 - 1, (corner >> 2) * 2 - 1, 0));
		}
		double x = -left * 78;
		Transform t = camera.move(x, 8 - lowest * (h - 1.5) - height, left * 30).rotY(left * 3 + twist).rotZ(-left * 11).rotX(left * 7);

		// Opposite faces add up to seven and the result is on top. A rolled 7 replaces the top face.
		int top = spin.result();
		int front = top == 2 || top == 5 ? 3 : 2;
		int side = top == 1 || top >= 6 ? (front == 3 ? 2 : 3) : 1;
		int[] numbers = {top, top == 7 ? 1 : 7 - top, front, 7 - front, side, 7 - side};
		Transform[] turns = {t.rotX(Math.PI / 2), t.rotX(-Math.PI / 2), t, t.rotY(Math.PI), t.rotY(Math.PI / 2), t.rotY(-Math.PI / 2)};
		Sprite real = icons.apply(new Entry(spin.kind().title, 0));
		boolean known = real != null && real.skin() != null;
		for (int i = 0; i < numbers.length; i++) {
			if (known) realFace(r, turns[i], real.skin(), spin.kind(), numbers[i], h);
			else dieFace(r, turns[i], theme, numbers[i], h);
		}
		if (!known) bevels(r, t, theme, h);

		double spread = 24 + height * 0.25;
		double fade = Math.max(0.25, 0.8 - height / 110);
		return () -> Scenes.shadow(r, camera, x, 8, left * 30, spread, spread, fade);
	}

	/** Cells of a six along its two rows of dots, and where the dots begin. */
	private static final int FINE = 23;
	private static final int DOT = 5;
	private static final int[] ALONG = {2, 9, 16};
	private static final int[] ACROSS = {3, 15};
	private static final int MIDDLE = 9;

	/** One side of the dice as they look on SkyBlock: a shell with holes, and grey dots below it. */
	private static void realFace(Raster r, Transform t, int[] skin, DiceKind kind, int number, double h) {
		int cells = number < 6 ? 8 : FINE;
		for (int layer = 0; layer < 2; layer++) {
			boolean shell = layer == 1;
			double half = shell ? h : h * 8 / 8.5;
			r.face(t, new double[] {-half, -half, half}, new double[] {half * 2, 0, 0}, new double[] {0, half * 2, 0}, cells, cells,
					side(skin, kind, number, shell), true);
		}
	}

	/**
	 * The dots of a six touch each other on the skin, which has only eight pixels for a side, and look like two lines.
	 * So a six is drawn finer, with gaps. A seven, which the skin lacks, gets one more dot in the middle.
	 */
	static Raster.Cells side(int[] skin, DiceKind kind, int number, boolean shell) {
		int[] corner = SKIN_SIDES[kind.side(number)];
		int layer = shell ? 32 : 0;
		if (number < 6) return (i, j) -> pixel(skin, corner, i + layer, j);

		// The rows can run either way.
		boolean upright = pixel(skin, corner, 32 + 3, 1) != 0;
		return (i, j) -> {
			int along = upright ? j : i;
			int across = upright ? i : j;
			int x = inDot(along, ALONG);
			int y = inDot(across, ACROSS);
			if (number == 7 && (x < 0 || y < 0)) {
				x = inDot(along, new int[] {MIDDLE});
				y = inDot(across, new int[] {MIDDLE});
			}
			if (x >= 0 && y >= 0) {
				// Shaded like the dot in the top left corner.
				return shell ? 0 : pixel(skin, corner, 1 + (upright ? y : x) * 2 / DOT, 1 + (upright ? x : y) * 2 / DOT);
			}
			if (!shell) return pixel(skin, corner, 0, 0);
			int color = pixel(skin, corner, 32 + i * 8 / FINE, j * 8 / FINE);
			return color != 0 ? color : upright ? pixel(skin, corner, 32 + 3, j * 8 / FINE) : pixel(skin, corner, 32 + i * 8 / FINE, 3);
		};
	}

	/** Place within the dot that begins at one of these cells, or -1 between them. */
	private static int inDot(int cell, int[] starts) {
		for (int start : starts) if (cell >= start && cell < start + DOT) return cell - start;
		return -1;
	}

	private static int pixel(int[] skin, int[] corner, int x, int y) {
		int color = skin[(corner[1] + y) * Sprite.SKIN + corner[0] + x];
		return color >>> 24 < 128 ? 0 : Color.opaque(color & 0xFFFFFF);
	}

	private static final double BEVEL = 2.5;

	private static void dieFace(Raster r, Transform t, Theme theme, int number, double h) {
		double e = h - BEVEL;
		r.face(t, new double[] {-e, -e, h}, new double[] {e * 2, 0, 0}, new double[] {0, e * 2, 0}, 15, 15, (i, j) -> {
			int column = i < 2 || i > 12 ? -1 : (i - 2) / 4;
			int row = j < 2 || j > 12 ? -1 : (j - 2) / 4;
			// Pips are 3x3 cells in a 4-cell grid, with a dark upper edge so they look drilled in.
			if (column >= 0 && row >= 0 && (i - 2) % 4 < 3 && (j - 2) % 4 < 3 && (PIPS[number] >> row * 3 + column & 1) != 0) {
				return Color.opaque((j - 2) % 4 == 0 ? Color.scale(theme.pip, 0.62) : theme.pip);
			}
			return Color.opaque(Color.scale(theme.die, 0.93 + Color.noise(i + number * 31, j) * 0.14));
		}, true);
	}

	/** Cut-off edges and corners in the trim colour. */
	private static void bevels(Raster r, Transform t, Theme theme, double h) {
		double e = h - BEVEL;
		Raster.Cells trim = Scenes.plain(theme.trim);
		Raster.Cells corner = (i, j) -> i + j < 4 ? Color.opaque(theme.trim) : 0;
		for (int a : new int[] {-1, 1}) {
			for (int b : new int[] {-1, 1}) {
				r.face(t, new double[] {-e, a * h, b * e}, new double[] {e * 2, 0, 0},
						new double[] {0, a * (e - h), b * (h - e)}, 15, 1, trim, true);
				r.face(t, new double[] {a * h, -e, b * e}, new double[] {0, e * 2, 0},
						new double[] {a * (e - h), 0, b * (h - e)}, 15, 1, trim, true);
				r.face(t, new double[] {a * h, b * e, -e}, new double[] {0, 0, e * 2},
						new double[] {a * (e - h), b * (h - e), 0}, 15, 1, trim, true);
				for (int c : new int[] {-1, 1}) {
					r.face(t, new double[] {a * h, b * e, c * e}, new double[] {a * (e - h), b * (h - e), 0},
							new double[] {a * (e - h), 0, c * (h - e)}, 4, 4, corner, true);
				}
			}
		}
	}
}
