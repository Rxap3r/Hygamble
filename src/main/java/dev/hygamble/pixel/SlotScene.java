package dev.hygamble.pixel;

import dev.hygamble.core.Entry;
import dev.hygamble.core.SlotSpin;
import dev.hygamble.core.Theme;
import java.util.Map;
import java.util.function.Function;

/** The slot machine. */
final class SlotScene {
	/** 3x5 letters for the sign, one octal digit per row. */
	private static final Map<Character, String> FONT = Map.ofEntries(
			Map.entry('A', "25755"), Map.entry('C', "34443"), Map.entry('D', "65556"), Map.entry('E', "74647"),
			Map.entry('F', "74644"), Map.entry('H', "55755"), Map.entry('I', "72227"), Map.entry('J', "11152"),
			Map.entry('K', "55655"), Map.entry('N', "65555"), Map.entry('O', "25552"), Map.entry('P', "65644"),
			Map.entry('R', "65655"), Map.entry('T', "72222"), Map.entry('U', "55557"));

	private static final int TILE_COLUMNS = 20;
	private static final int TILE_ROWS = 18;
	private static final String[] QUESTION = {" ### ", "#   #", "    #", "  ## ", "  #  ", "     ", "  #  "};

	static Runnable draw(Raster r, SlotSpin spin, Theme theme, Function<Entry, Sprite> icons, int level,
			double size, long now, double time, double won) {
		boolean neon = theme == Theme.NEON;
		boolean lit = won >= 0 && level > 0;

		// The cabinet sways, and every drum that locks in gives it a knock.
		double knock = 0;
		for (int drum = 0; drum < SlotSpin.DRUMS; drum++) {
			double after = spin.drumProgress(drum, now) * 10 - 9.2;
			if (after > 0 && after < 0.8) knock += Math.sin(after / 0.8 * Math.PI) * (drum == 2 ? 0.05 : 0.025);
		}
		// Rumbles harder and harder while the covered tiles wait to be turned.
		double suspense = won < 0 ? spin.suspense(now) * (1 - spin.turned(now)) : 0;
		double shake = lit && won < 0.5 ? Math.sin(won * 70) * 0.05 * (1 - won * 2) : Math.sin(time * 58) * 0.014 * suspense;
		// Swings in from the side, then faces the player and only sways a little.
		double yaw = Math.sin(time * 1.1) * 0.13 - 1.1 * Math.exp(-time * 3.2);
		Transform view = Transform.IDENTITY.move(0, 4, 0).rotX(-0.15).scale(1.12 * size);
		Transform t = view.rotY(yaw).rotX(-knock).rotZ(shake).move(0, 0, 14);

		// The back wall, seen past the tiles while they turn.
		r.face(t, new double[] {-46, -30, -33}, new double[] {92, 0, 0}, new double[] {0, 60, 0}, 1, 1,
				(i, j) -> Color.opaque(Color.scale(theme.bodyDark, 0.35)), true);
		for (int drum = 0; drum < SlotSpin.DRUMS; drum++) drum(r, t, spin, drum, theme, icons, now);

		// Cabinet around the window, which spans x -39..39 and y -19..19.
		Raster.Cells wall = neon ? Scenes.plain(theme.body) : Scenes.bricks(theme.body);
		int cell = 2;
		r.box(t, -48, -34, -34, 96, 15, 36, cell, wall, wall, true);
		r.box(t, -48, 19, -34, 96, 28, 36, cell, wall, wall, true);
		r.box(t, -48, -19, -34, 9, 38, 36, cell, wall, wall, true);
		r.box(t, 39, -19, -34, 9, 38, 36, cell, wall, wall, true);
		r.box(t, -52, 47, -37, 104, 6, 43, cell, theme.bodyDark);
		r.box(t, -50, -37, -36, 100, 3, 40, cell, neon ? theme.trim : theme.bodyDark);
		if (neon) {
			for (int side : new int[] {-49, 45}) r.box(t, side, -34, 0, 4, 81, 4, cell, theme.trim);
		}

		// Raised window frame, brighter on a win.
		boolean blink = lit && Math.floorMod((int) (won * 8), 2) == 0;
		int frame = Color.mix(theme.trim, 0xFFFFFF, blink ? 0.6 : suspense * (0.3 + 0.2 * Math.sin(time * 16)));
		r.box(t, -41, -21, 2, 82, 2, 4, cell, frame);
		r.box(t, -41, 19, 2, 82, 2, 4, cell, frame);
		for (int x : new int[] {-41, -14, 12, 39}) r.box(t, x, -21, 2, 2, 42, 4, cell, frame);
		if (blink) r.glowBox(t, -39, -0.7, 4, 78, 1.4, 1, 0xFFF6A0);

		// A reflection slides over the glass now and then.
		double sheen = (time * 0.45 % 1) * 70 - 15;
		r.face(t, new double[] {-39, -19, 3}, new double[] {78, 0, 0}, new double[] {0, 38, 0}, 39, 19, (i, j) -> {
			double band = i + j * 0.6 - sheen;
			return band > 0 && band < 5 || band > 7 && band < 9 ? 0x38FFFFFF : 0;
		}, false);

		sign(r, t, theme, time, lit);

		if (neon) {
			for (int i = 0; i < 15; i++) {
				boolean on = Math.floorMod(i - (int) (time * (lit ? 16 : 7)), 3) == 0;
				for (int y : new int[] {-29, 24}) {
					if (on) r.glowBox(t, -43 + i * 6, y, 2, 2, 2, 2, 0xFFE9A0);
					else r.box(t, -43 + i * 6, y, 2, 2, 2, 2, 2, 0x8A4A14);
				}
			}
			r.box(t, -20, 31, 2, 40, 10, 6, cell, theme.trim);
			r.box(t, -17, 33, 8, 34, 6, 0.5, cell, 0x2A0410);
		} else {
			for (int i = 0; i < 7; i++) rune(r, t, -42 + i * 13, 27, i, lit ? 0xFF7A3C : 0xB66BFF, time);
			for (int side : new int[] {-1, 1}) {
				for (int step = 0; step < 5; step++) {
					double w = 14 - step * 3;
					r.box(t, side * 43 - w / 2, -42 - step * 5, -8 - w / 2, w, 5, w, cell, theme.bodyDark);
				}
				torch(r, t, side * 44, 1, lit ? 0xFF7A1F : 0xA03CFF, time);
			}
		}

		// Lever, pulled as the spin begins and springing back.
		double pull = time < 0.35 ? Math.sin(time / 0.35 * Math.PI / 2) : Math.exp(-(time - 0.35) * 5) * Math.cos((time - 0.35) * 14);
		Transform lever = t.move(50, 8, -14).rotX(-pull * 1.3);
		r.box(t, 48, 2, -20, 6, 12, 12, cell, theme.bodyDark);
		r.box(lever, 0.5, -26, -1.5, 3, 26, 3, 1.5, 0xB9BAC6);
		ball(r, lever.move(2, -30, 0), 5, neon ? 0xFF2A4D : 0xB04BFF);

		// The prize flies out of the machine and turns in front of it.
		if (won >= 0 && level >= 2) {
			double out = Scenes.overshoot(Math.min(1, won / 0.7));
			Transform prize = Transform.IDENTITY.move(0, 4 - out * 8 - Math.sin(won * 2.5) * 3, 30 + out * 62)
					.rotX(-0.2).rotY(won * 2.4 + (1 - Math.min(1, won / 0.7)) * 5).scale((0.6 + out * 1.5) * size);
			r.item(prize, icons.apply(spin.result(1)), 2);
		}

		return () -> Scenes.shadow(r, view, 0, 53, 0, 72, 44, 0.8);
	}

	/** A round knob made of stacked slabs. */
	private static void ball(Raster r, Transform t, double radius, int color) {
		for (int i = -2; i <= 2; i++) {
			double y = i * radius * 0.4;
			double w = Math.sqrt(radius * radius - y * y * 0.8);
			r.box(t, -w, y - radius * 0.2, -w, w * 2, radius * 0.4, w * 2, 2, color);
		}
	}

	private static void drum(Raster r, Transform t, SlotSpin spin, int drum, Theme theme, Function<Entry, Sprite> icons, long now) {
		double radius = 30;
		double step = Math.PI * 2 / 9;
		double half = radius * Math.tan(step / 2);
		double position = spin.position(drum, now);
		double speed = Math.abs(position - spin.position(drum, now - 16));
		// Smear icons along the direction of travel while the drum is fast.
		int smear = (int) Math.min(4, speed * 16);
		int nearest = (int) Math.round(position);
		for (int n = nearest - 2; n <= nearest + 2; n++) {
			Sprite icon = icons.apply(spin.tile(drum, n));
			Transform facet = t.move(-26 + drum * 26, 0, -31).rotX((n - position) * step);
			// The drum darkens as it curves away behind the window.
			double shade = 1 - Math.min(0.6, Math.abs(n - position) * 0.42);
			Raster.Cells item = (i, j) -> {
				int c = icon.at(i - 2, j - 1);
				return c >>> 24 == 0 ? theme.drum : c;
			};
			if (!spin.isCovered(drum, n)) {
				tile(r, facet.move(0, 0, radius), half, item, smear, shade);
				continue;
			}
			double turn = spin.turned(now);
			double angle = (1 - Math.cos(turn * Math.PI)) / 2 * Math.PI;
			// Steps back while turning, so its edge does not hit the glass.
			Transform turning = facet.move(0, 0, radius - 13 * Math.sin(angle));
			double light = 0.3 * spin.suspense(now) * (1 - turn);
			if (turn < 0.5) tile(r, turning.rotY(angle), half, cover(theme, light), smear, shade);
			else tile(r, turning.rotY(angle - Math.PI), half, item, smear, shade);
		}
	}

	private static void tile(Raster r, Transform t, double half, Raster.Cells cells, int smear, double shade) {
		r.face(t, new double[] {-12, -half, 0}, new double[] {24, 0, 0}, new double[] {0, half * 2, 0},
				TILE_COLUMNS, TILE_ROWS, (i, j) -> {
					int red = 0;
					int green = 0;
					int blue = 0;
					for (int k = -smear; k <= smear; k++) {
						int c = cells.at(i, j + k);
						red += c >> 16 & 255;
						green += c >> 8 & 255;
						blue += c & 255;
					}
					double f = shade / (smear * 2 + 1) * (j == 0 ? 0.7 : 1);
					return Color.rgb(red * f, green * f, blue * f);
				}, true);
	}

	/** A framed plate with a question mark, the same for every item. */
	private static Raster.Cells cover(Theme theme, double light) {
		int plate = Color.mix(theme.marquee, 0xFFFFFF, light * 0.5);
		int frame = Color.mix(theme.trim, 0xFFFFFF, light);
		int mark = Color.mix(theme.text, 0xFFFFFF, light);
		return (i, j) -> {
			if (i < 1 || j < 1 || i >= TILE_COLUMNS - 1 || j >= TILE_ROWS - 1) return Color.scale(frame, 0.7);
			if (i == 1 || j == 1 || i == TILE_COLUMNS - 2 || j == TILE_ROWS - 2) return frame;
			int x = Math.floorDiv(i - 5, 2);
			int y = Math.floorDiv(j - 2, 2);
			boolean on = x >= 0 && x < 5 && y >= 0 && y < QUESTION.length && QUESTION[y].charAt(x) == '#';
			return on ? mark : plate;
		};
	}

	private static void sign(Raster r, Transform t, Theme theme, double time, boolean lit) {
		int length = theme.sign.length() * 4 - 1;
		int columns = length + 6;
		int text = lit && Math.floorMod((int) (time * 8), 2) == 0 ? 0xFFFFFF : theme.text;
		Raster.Cells letters = (i, j) -> {
			if (i == 0 || j == 0 || i == columns - 1 || j == 8) return Color.opaque(theme.trim);
			int x = i - 3;
			int y = j - 2;
			if (x >= 0 && x < length && y >= 0 && y < 5 && x % 4 < 3
					&& (FONT.get(theme.sign.charAt(x / 4)).charAt(y) - '0' >> 2 - x % 4 & 1) != 0) {
				return Color.opaque(text);
			}
			return Color.opaque(theme.marquee);
		};
		double cell = Math.min(2.2, 84.0 / columns);
		double w = columns * cell;
		double h = 9 * cell;
		Transform tilted = t.move(0, -36, -4).rotX(0.16);
		r.box(tilted, -w / 2, -h, -5, w, h, 8, cell, letters, Scenes.plain(theme.trim), true);
	}

	private static void rune(Raster r, Transform t, double x, double y, int seed, int color, double time) {
		double pulse = 0.55 + 0.45 * Math.abs(Math.sin(time * 2 + seed));
		for (int i = 0; i < 12; i++) {
			if (i % 3 == 1 || Color.noise(seed * 7 + 3, i) > 0.6) {
				r.glowBox(t, x + i % 3 * 2, y + i / 3 * 2, 2, 2, 2, 0.6, Color.scale(color, pulse));
			}
		}
	}

	private static void torch(Raster r, Transform t, double x, double y, int color, double time) {
		r.box(t, x - 1.5, y, 3, 3, 10, 3, 1.5, 0x6B4423);
		for (int i = 0; i < 4; i++) {
			double size = 5 - i;
			double sway = Math.sin(time * 9 + i + x) * i * 0.5;
			r.glowBox(t, x - size / 2 + sway, y - 3 - i * 3, 2 + (5 - size) / 2, size, 3, size,
					Color.mix(color, 0xFFF0B0, i == 0 ? 0.7 : 0.25 * (3 - i) / 3));
		}
	}

	private SlotScene() {
	}
}
