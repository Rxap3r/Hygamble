package dev.hygamble.pixel;

import dev.hygamble.core.CardSpin;
import dev.hygamble.core.DiceSpin;
import dev.hygamble.core.Entry;
import dev.hygamble.core.ReelSpin;
import dev.hygamble.core.SlotSpin;
import dev.hygamble.core.Spin;
import dev.hygamble.core.Theme;
import java.util.Map;
import java.util.function.Function;

/** Draws each kind of spin into a {@link Raster}. Pure functions of the spin and the time. */
public final class Scenes {
	public static final int WIDTH = 220;
	/** Height of the animation alone; the name goes below it. */
	public static final int STAGE = 170;
	public static final int HEIGHT = 206;
	private static final int CX = WIDTH / 2;
	private static final int CY = 90;
	private static final int OUTLINE = 0x0B0810;

	/** 3x5 letters for the sign, one octal digit per row. */
	private static final Map<Character, String> FONT = Map.ofEntries(
			Map.entry('A', "25755"), Map.entry('C', "34443"), Map.entry('D', "65556"), Map.entry('E', "74647"),
			Map.entry('F', "74644"), Map.entry('H', "55755"), Map.entry('I', "72227"), Map.entry('J', "11152"),
			Map.entry('K', "55655"), Map.entry('N', "65555"), Map.entry('O', "25552"), Map.entry('P', "65644"),
			Map.entry('R', "65655"), Map.entry('T', "72222"), Map.entry('U', "55557"));

	/** Pips on a 3x3 grid, bit 0 is the top left. */
	private static final int[] PIPS = {0, 0b000_010_000, 0b100_000_001, 0b100_010_001, 0b101_000_101,
			0b101_010_101, 0b101_101_101, 0b101_111_101};

	private Scenes() {
	}

	/** @param detail see {@link Raster#detail} */
	public static Raster canvas(int detail) {
		return new Raster(WIDTH, HEIGHT, CX, CY, detail);
	}

	/**
	 * @param level 0 to 3, how much of a show to make of the result
	 * @param color colour of the result, used for the light behind it
	 * @param caption name to show once landed, or null
	 * @param exit 0 while shown, rising to 1 as the scene leaves
	 */
	public static void draw(Raster r, Spin spin, Theme theme, Function<Entry, Sprite> icons, int level, int color,
			Caption caption, double exit, long now) {
		r.clear();
		// Seconds since landing, negative while spinning.
		double won = spin.started() && spin.landed(now) ? spin.sinceLanded(now) / 1000.0 : -1;
		double time = (spin instanceof CardSpin cards ? cards.age(now) : spin.elapsed(now)) / 1000.0;
		double size = overshoot(Math.min(1, time / 0.45)) * (1 - exit * exit);
		if (size < 0.03) return;

		// Shadows on the ground go only where nothing solid was drawn, so they come after it.
		Runnable ground = switch (spin) {
			case SlotSpin slots -> machine(r, slots, theme, icons, level, size, now, time, won);
			case ReelSpin reel -> carousel(r, reel, theme, icons, size, now, won);
			case DiceSpin dice -> die(r, dice, theme, size, now, won);
			case CardSpin cards -> cards(r, cards, theme, icons, level, color, now, time, won, exit);
		};

		if (level >= 2 && won >= 0 && !(spin instanceof DiceSpin)) coins(r, level, won, 58);
		r.castShadows();
		r.outline(OUTLINE);
		r.bloom(1.1);
		ground.run();
		if (spin instanceof ReelSpin) r.fadeSides(26);
		if (spin instanceof CardSpin cards) {
			double glow = won < 0 ? cards.suspense(now) : 0;
			// The same light for a prize and a blank, so it gives nothing away.
			if (glow > 0) r.rays(CX, CY - 6, 74, time * 0.9, theme.glow, glow * 0.6);
			if (cards.last() < 0 && caption != null && time > 0.7) {
				double shown = cards.sinceChange(now) / 1000.0 - (cards.left() == CardSpin.CARDS ? 0.7 : 0);
				caption.draw(r, CX, STAGE - 7, WIDTH - 12, theme, theme.text, 1, shown, 0);
			}
		}
		boolean blank = spin instanceof CardSpin cards && cards.prize() == null;
		if (won >= 0) {
			double fade = Math.min(1, won * 5) * (1 - exit);
			if (!blank) r.rays(CX, CY - 6, 60 + level * 24, time * 0.4, color, fade * (0.35 + level * 0.2));
			particles(r, theme, level * 40, won);
			if (caption != null && won > 0.12) {
				caption.draw(r, CX, STAGE - 7, WIDTH - 12, theme, color, level, won - 0.12, exit);
			}
		}
	}

	/** Eases to 1 and briefly goes past it. */
	private static double overshoot(double t) {
		double left = t - 1;
		return 1 + 2.4 * left * left * left + 1.4 * left * left;
	}

	/** Soft round shadow on a horizontal plane, as dithered cells. */
	private static void shadow(Raster r, Transform t, double x, double y, double z, double rx, double rz, double strength) {
		int cells = 40;
		r.floor(t, new double[] {x - rx, y, z - rz}, new double[] {rx * 2, 0, 0}, new double[] {0, 0, rz * 2}, cells, cells,
				(i, j) -> {
					double dx = (i + 0.5) / cells * 2 - 1;
					double dy = (j + 0.5) / cells * 2 - 1;
					double inside = 1 - Math.sqrt(dx * dx + dy * dy);
					return inside <= 0 ? 0 : (int) (Math.min(1, inside * 2.2) * strength * 6) * 26 << 24;
				});
	}

	private static Runnable machine(Raster r, SlotSpin spin, Theme theme, Function<Entry, Sprite> icons, int level,
			double size, long now, double time, double won) {
		boolean neon = theme == Theme.NEON;
		boolean lit = won >= 0 && level > 0;

		// The cabinet sways, and every drum that locks in gives it a knock.
		double knock = 0;
		for (int drum = 0; drum < SlotSpin.DRUMS; drum++) {
			double after = spin.drumProgress(drum, now) * 10 - 9.2;
			if (after > 0 && after < 0.8) knock += Math.sin(after / 0.8 * Math.PI) * (drum == 2 ? 0.05 : 0.025);
		}
		double shake = lit && won < 0.5 ? Math.sin(won * 70) * 0.05 * (1 - won * 2) : 0;
		// Swings in from the side, then faces the player and only sways a little.
		double yaw = Math.sin(time * 1.1) * 0.13 - 1.1 * Math.exp(-time * 3.2);
		Transform view = Transform.IDENTITY.move(0, 4, 0).rotX(-0.15).scale(1.12 * size);
		Transform t = view.rotY(yaw).rotX(-knock).rotZ(shake).move(0, 0, 14);

		for (int drum = 0; drum < SlotSpin.DRUMS; drum++) drum(r, t, spin, drum, theme, icons, now);

		// Cabinet around the window, which spans x -39..39 and y -19..19.
		Raster.Cells wall = neon ? plain(theme.body) : bricks(theme.body);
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
		int frame = blink ? Color.mix(theme.trim, 0xFFFFFF, 0.6) : theme.trim;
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
			double out = overshoot(Math.min(1, won / 0.7));
			Transform prize = Transform.IDENTITY.move(0, 4 - out * 8 - Math.sin(won * 2.5) * 3, 30 + out * 62)
					.rotX(-0.2).rotY(won * 2.4 + (1 - Math.min(1, won / 0.7)) * 5).scale((0.6 + out * 1.5) * size);
			r.item(prize, icons.apply(spin.result(1)), 2);
		}

		return () -> shadow(r, view, 0, 53, 0, 72, 44, 0.8);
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
			r.face(facet, new double[] {-12, -half, radius}, new double[] {24, 0, 0}, new double[] {0, half * 2, 0},
					20, 18, (i, j) -> {
						int red = 0;
						int green = 0;
						int blue = 0;
						for (int k = -smear; k <= smear; k++) {
							int c = icon.at(i - 2, j - 1 + k);
							if (c >>> 24 == 0) c = theme.drum;
							red += c >> 16 & 255;
							green += c >> 8 & 255;
							blue += c & 255;
						}
						double f = shade / (smear * 2 + 1) * (j == 0 ? 0.7 : 1);
						return Color.rgb(red * f, green * f, blue * f);
					}, true);
		}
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
		r.box(tilted, -w / 2, -h, -5, w, h, 8, cell, letters, plain(theme.trim), true);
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

	/** Item cards on a big wheel turning past the player. */
	private static Runnable carousel(Raster r, ReelSpin spin, Theme theme, Function<Entry, Sprite> icons, double size,
			long now, double won) {
		double step = 0.36;
		double radius = 116;
		double position = spin.position(now);
		double speed = Math.abs(position - spin.position(now - 16));
		int nearest = (int) Math.floor(position);
		// Leans into the turn while fast.
		Transform wheel = Transform.IDENTITY.move(0, -25, -radius).rotX(-0.16).rotZ(Math.min(0.06, speed * 0.12)).scale(size);

		for (int n = Math.max(0, nearest - 4); n <= Math.min(spin.tiles().size() - 1, nearest + 4); n++) {
			Entry entry = spin.tiles().get(n);
			boolean winner = won >= 0 && n == ReelSpin.WINNER;
			double pop = winner ? overshoot(Math.min(1, won / 0.4)) : 0;
			double dim = won >= 0 && !winner ? 1 - 0.5 * Math.min(1, won * 4) : 1;
			int frame = Color.scale(entry.color(), dim);
			int inside = Color.scale(Color.mix(theme.panel, entry.color(), 0.2), dim);
			Transform card = wheel.rotY((n + 0.5 - position) * step).move(0, 0, radius + pop * 22).scale(1 + pop * 0.08);

			r.box(card, -19, -24, -5, 38, 48, 5, 2, (i, j) -> {
				boolean border = i == 0 || j == 0 || i == 18 || j == 23;
				if (border) return Color.opaque(frame);
				// Glow rising from the bottom of the card.
				return Color.opaque(Color.mix(inside, frame, Math.max(0, j / 4 - 2) * 0.16));
			}, plain(Color.scale(frame, 0.8)), true);
			// Raised rim, so the item sits inside a frame.
			r.box(card, -19, -24, 0, 38, 2, 2, 2, frame);
			r.box(card, -19, 22, 0, 38, 2, 2, 2, frame);
			r.box(card, -19, -22, 0, 2, 44, 2, 2, frame);
			r.box(card, 17, -22, 0, 2, 44, 2, 2, frame);
			double turn = winner ? won * 2.4 : Math.sin(now / 700.0 + n) * 0.25;
			r.item(card.move(0, -2 - pop * 2, 8 + pop * 8).rotY(turn).scale(1.7 + pop * 0.4), icons.apply(entry), 2);
		}

		for (int i = 0; i < 4; i++) {
			r.glowBox(Transform.IDENTITY, -4 + i, -48 + i * 2, 24, 8 - i * 2, 2, 2, theme.trim);
			r.glowBox(Transform.IDENTITY, -4 + i, 34 - i * 2, 24, 8 - i * 2, 2, 2, theme.trim);
		}
		return () -> { };
	}

	private static final int CARD_GAP = 64;
	private static final int CARD_WIDTH = 50;
	private static final int CARD_HEIGHT = 74;
	private static final int CARD_Y = -10;

	/** The face-down card at a point of the scene, or -1. */
	public static int cardAt(double x, double y) {
		if (Math.abs(y - CY - CARD_Y) > CARD_HEIGHT / 2.0 + 4) return -1;
		for (int i = 0; i < CardSpin.CARDS; i++) {
			if (Math.abs(x - CX - (i - 1) * CARD_GAP) <= CARD_WIDTH / 2.0 + 3) return i;
		}
		return -1;
	}

	private static Runnable cards(Raster r, CardSpin spin, Theme theme, Function<Entry, Sprite> icons, int level,
			int color, long now, double time, double won, double exit) {
		int last = spin.last();
		double suspense = spin.suspense(now);
		int place = -1;
		for (int i = 0; i < CardSpin.CARDS; i++) {
			// Dealt one after another from below, spinning into place.
			double in = Math.clamp((time - i * 0.13) / 0.45, 0, 1);
			if (in <= 0) continue;
			double left = Math.pow(1 - in, 3);
			double x = (i - 1) * CARD_GAP * (1 - left);
			double y = CARD_Y + left * 150 + Math.sin(time * 2 + i * 1.3) * 1.5;
			double z = 0;
			double yaw = Math.sin(time * 1.4 + i) * 0.09;
			double roll = left * 2.5;
			double dim = 1;

			double turned = spin.turned(i, now);
			boolean chosen = i == last;
			if (!chosen) dim -= spin.turned(i, now) * 0.25;
			if (last >= 0 && !chosen) {
				// The blanks make way for the card that matters.
				x += (place * 78 - x) * suspense;
				z -= suspense * 60;
				dim -= suspense * 0.25;
				place = 1;
			}
			if (chosen) {
				x *= 1 - suspense;
				z += suspense * 55;
				if (won < 0) {
					double shake = suspense * (1 - turned);
					roll += Math.sin(time * 46) * 0.045 * shake;
					x += Math.sin(time * 61) * 1.2 * shake;
				} else if (spin.prize() != null) {
					z += 14 * Math.exp(-won * 5);
				}
			}
			double lift = spin.lift(i);
			z += lift * 22 + Math.sin(turned * Math.PI) * 34;
			y -= lift * 5;

			Transform t = Transform.IDENTITY.move(x, y + exit * exit * 40, z).rotX(-0.08 - lift * 0.08)
					.rotY(yaw * (1 - lift) + Math.PI * (1 + turned)).rotZ(roll).scale(1 - exit * exit);
			card(r, t, theme, chosen ? spin.prize() : null, icons, color, dim, time, won);
		}
		return () -> { };
	}

	/** One card with its face towards +Z. */
	private static void card(Raster r, Transform t, Theme theme, Entry prize, Function<Entry, Sprite> icons, int color,
			double dim, double time, double won) {
		int columns = CARD_WIDTH / 2;
		int rows = CARD_HEIGHT / 2;
		double left = -CARD_WIDTH / 2.0;
		double top = -CARD_HEIGHT / 2.0;
		int edge = Color.scale(prize == null ? theme.trim : Color.mix(color, 0xFFFFFF, 0.15), dim);
		double[] corner = {left, top, 1.6};
		double[] right = {CARD_WIDTH, 0, 0};
		double[] down = {0, CARD_HEIGHT, 0};
		int inside = Color.scale(prize == null ? 0x34303C : Color.mix(theme.panel, color, 0.3), dim);
		// Only the side that can be seen, plus a margin for the slant of the view.
		double facing = t.apply(2, 0, 0, 1, 0);
		if (facing > -0.3) r.face(t, corner, right, down, columns, rows, (i, j) -> {
			int rim = Math.min(Math.min(i, columns - 1 - i), Math.min(j, rows - 1 - j));
			if (rim == 0) return Color.opaque(prize == null ? Color.scale(0x6A6476, dim) : edge);
			if (prize == null) {
				// A dull cross on worn paper.
				int dx = Math.abs(i - columns / 2);
				int dy = Math.abs(j - rows / 2);
				if (dx < 7 && Math.abs(dx - dy) < 2) return Color.opaque(Color.scale(0x7D7689, dim));
				return Color.opaque(Color.scale(inside, 0.85 + Color.noise(i, j) * 0.3));
			}
			double glow = Math.max(0, 1 - Math.hypot(i - columns / 2.0, j - rows / 2.0) / 15);
			return Color.opaque(Color.mix(rim == 1 ? Color.scale(edge, 0.6) : inside, edge, rim == 1 ? 0 : glow * 0.55));
		}, true);

		// The back carries a diamond pattern around a glowing question mark.
		Transform back = t.rotY(Math.PI);
		double pulse = 0.75 + 0.25 * Math.sin(time * 4);
		if (facing < 0.3) r.face(back, corner, right, down, columns, rows, (i, j) -> {
			int rim = Math.min(Math.min(i, columns - 1 - i), Math.min(j, rows - 1 - j));
			if (rim == 0 || rim == 2) return Color.opaque(Color.scale(theme.trim, dim));
			int body = theme == Theme.NEON ? theme.body : theme.bodyDark;
			if (rim == 1) return Color.opaque(Color.scale(body, dim * 0.7));
			int d = Math.abs(i - columns / 2) + Math.abs(j - rows / 2);
			if (d == 11) return Color.opaque(Color.scale(theme.trim, dim));
			return Color.opaque(Color.scale(body, dim * (d < 11 ? 0.6 : (i + j) % 4 == 0 || (i - j) % 4 == 0 ? 1.35 : 0.95)));
		}, true);
		String[] mark = {"01110", "11011", "00011", "00110", "00100", "00000", "00100"};
		for (int j = 0; j < mark.length && facing < 0.3; j++) {
			for (int i = 0; i < 5; i++) {
				if (mark[j].charAt(i) == '1') {
					r.glowBox(back, -5 + i * 2, -7 + j * 2, 1.6, 2, 2, 1.4, Color.scale(theme.text, dim * pulse));
				}
			}
		}

		r.box(t, left, top, -1.5, CARD_WIDTH, CARD_HEIGHT, 3, 2, Color.scale(theme.trim, dim * 0.8));

		if (prize != null) {
			double out = won < 0 ? 0 : overshoot(Math.min(1, won / 0.5));
			r.item(t.move(0, -out * 2, 4 + out * 16).rotY(won < 0 ? 0 : won * 2.4).scale(1.7 + out * 0.7), icons.apply(prize), 2);
		}
	}

	/** Fractions of the throw at which the die touches down. */
	private static final double[] BOUNCES = {0, 0.3, 0.54, 0.7, 0.8};
	private static final double[] BOUNCE_HEIGHTS = {44, 27, 12, 4};

	private static Runnable die(Raster r, DiceSpin spin, Theme theme, double size, long now, double won) {
		double progress = spin.progress(now);
		double height = 0;
		for (int i = 0; i < BOUNCE_HEIGHTS.length; i++) {
			if (progress >= BOUNCES[i] && progress < BOUNCES[i + 1]) {
				double x = (progress - BOUNCES[i]) / (BOUNCES[i + 1] - BOUNCES[i]);
				height = 4 * x * (1 - x) * BOUNCE_HEIGHTS[i];
			}
		}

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
		Transform t = camera.move(x, 8 - lowest * (h - 1.5) - height, left * 30).rotY(left * 3).rotZ(-left * 11).rotX(left * 7);

		// Opposite faces add up to seven and the result is on top. A rolled 7 replaces the top face.
		int top = spin.result();
		int front = top == 2 || top == 5 ? 3 : 2;
		int side = top == 1 || top >= 6 ? (front == 3 ? 2 : 3) : 1;
		dieFace(r, t.rotX(Math.PI / 2), theme, top, h);
		dieFace(r, t.rotX(-Math.PI / 2), theme, top == 7 ? 1 : 7 - top, h);
		dieFace(r, t, theme, front, h);
		dieFace(r, t.rotY(Math.PI), theme, 7 - front, h);
		dieFace(r, t.rotY(Math.PI / 2), theme, side, h);
		dieFace(r, t.rotY(-Math.PI / 2), theme, 7 - side, h);
		bevels(r, t, theme, h);

		double spread = 24 + height * 0.25;
		double fade = Math.max(0.25, 0.8 - height / 110);
		return () -> shadow(r, camera, x, 8, left * 30, spread, spread, fade);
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
		Raster.Cells trim = plain(theme.trim);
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

	/** Coins burst out and bounce on the ground. */
	private static void coins(Raster r, int level, double t, double floor) {
		for (int i = 0; i < level * 7; i++) {
			double age = t - Color.noise(i, 11) * 0.7;
			if (age < 0 || age > 2.2) continue;
			double x = (Color.noise(i, 12) - 0.5) * 150 * age;
			double z = 42 + Color.noise(i, 13) * 55 * age;
			double rise = 70 + Color.noise(i, 14) * 90;
			double y = 20 - rise * age + 150 * age * age;
			double limit = floor - 4;
			if (y > limit) {
				// One flat bounce after touchdown, then it drops out of sight.
				double hit = (rise + Math.sqrt(rise * rise + 600 * (limit - 20))) / 300;
				double after = age - hit;
				y = limit - 45 * after + 150 * after * after;
			}
			r.item(Transform.IDENTITY.move(x, y, z).rotX(age * 7 + i).rotY(age * 5 + i * 2).scale(0.42), Sprite.COIN, 3);
		}
	}

	/** Confetti falls in the neon style, embers drift upwards in the fantasy style. */
	private static void particles(Raster r, Theme theme, int count, double t) {
		boolean neon = theme == Theme.NEON;
		double life = neon ? 2.4 : 2.8;
		if (t > life) return;
		for (int i = 0; i < count; i++) {
			double end = life * (0.5 + Color.noise(i, 4) / 2);
			if (t > end) continue;
			double angle = Color.noise(i, 1) * Math.PI * 2;
			double tilt = Color.noise(i, 5) * 2 - 1;
			double speed = (40 + Color.noise(i, 2) * 100) * (1 - Math.exp(-2 * t));
			double x = Math.cos(angle) * speed;
			double y = -10 + Math.sin(angle) * speed * 0.65;
			double z = 20 + tilt * speed;
			int color = theme.particles[i % theme.particles.length];
			double size = 1.4 + Color.noise(i, 6) * 1.6;
			if (neon) {
				y += 55 * t * t - 20 * t;
				// Paper turning over catches the light.
				color = Color.scale(color, 0.65 + 0.35 * Math.abs(Math.sin(t * 9 + i)));
			} else {
				x += Math.sin(t * 3 + i) * 4;
				y -= 30 * t * Color.noise(i, 3);
				color = Color.scale(color, 1 - 0.6 * t / end);
				size *= 1 - 0.5 * t / end;
			}
			r.spark(x, y, z, size, color);
		}
	}

	private static Raster.Cells plain(int color) {
		return (i, j) -> Color.opaque(Color.scale(color, 0.93 + Color.noise(i, j) * 0.14));
	}

	private static Raster.Cells bricks(int color) {
		return (i, j) -> {
			boolean gap = j % 4 == 3 || (i + (j / 4 % 2) * 4) % 8 == 7;
			return Color.opaque(Color.scale(color, gap ? 0.6 : 0.85 + Color.noise(i / 3, j / 4) * 0.3));
		};
	}
}
