package dev.hygamble.pixel;

/**
 * A 16x16 picture, 0xAARRGGBB per pixel.
 *
 * @param skin for heads the 64x64 player skin they wear, otherwise null
 */
public record Sprite(int[] pixels, int[] skin) {
	/** Width and height of a player skin. */
	public static final int SKIN = 64;
	public static final int SIZE = 16;
	private static final String[] DYE = {
			"................", "......kkkk......", "......kWWk......", ".....kkkkkk.....", "....kWccccDk....",
			"...kWcccccDDk...", "..kWcccccccDDk..", "..kWccccccccDk..", ".kWcccccccccDDk.", ".kWcccccccccDDk.",
			".kcccccccccDDDk.", ".kcccccccccDDDk.", "..kccccccDDDDk..", "...kkDDDDDDkk...", ".....kkkkkk.....",
			"................"};

	/** A coin for the jackpot shower. */
	public static final Sprite COIN = coin();

	public Sprite(int[] pixels) {
		this(pixels, null);
	}

	/** A head with the given skin. Its flat picture shows it from the same angle as the inventory. */
	public static Sprite head(int[] skin) {
		Raster view = new Raster(SIZE, SIZE, SIZE / 2.0, SIZE / 2.0, 0, 0, 1);
		view.head(Transform.IDENTITY.rotX(-0.5).rotY(-0.75).scale(0.98), skin);
		return new Sprite(view.pixels, skin);
	}

	private static Sprite coin() {
		int[] pixels = new int[SIZE * SIZE];
		for (int i = 0; i < pixels.length; i++) {
			double x = i % SIZE - 7.5;
			double y = i / SIZE - 7.5;
			double distance = Math.sqrt(x * x + y * y);
			if (distance > 7.6) continue;
			boolean mark = Math.abs(x) < 1.6 && Math.abs(y) < 4;
			pixels[i] = distance > 6 ? 0xFFFFE07A : mark ? 0xFFB9770E : 0xFFF2B021;
		}
		return new Sprite(pixels);
	}

	public int at(int x, int y) {
		return x < 0 || y < 0 || x >= SIZE || y >= SIZE ? 0 : pixels[y * SIZE + x];
	}

	/** A die showing five, seen at an angle like a block. */
	public static Sprite die(int color) {
		int[] pixels = new int[SIZE * SIZE];
		int pip = 0xFFF3DC;
		for (int y = 0; y < SIZE; y++) {
			for (int x = 0; x < SIZE; x++) {
				boolean front = x >= 1 && x <= 10 && y >= 5 && y <= 14;
				// The top and right sides lean away by one pixel per row or column.
				boolean top = y >= 1 && y < 5 && x >= 6 - y && x <= 15 - y;
				boolean side = x > 10 && x <= 14 && y >= 15 - x && y <= 24 - x;
				if (!front && !top && !side) continue;
				boolean mark = front && ((x == 3 || x == 8) && (y == 7 || y == 12) || (x == 5 || x == 6) && (y == 9 || y == 10));
				double light = top ? 1.25 : side ? 0.6 : x == 1 || y == 5 ? 1.1 : 0.95;
				pixels[y * SIZE + x] = Color.opaque(mark ? pip : Color.scale(color, light));
			}
		}
		return new Sprite(pixels);
	}

	/** A bottle of dye in the given colour. */
	public static Sprite dye(int color) {
		int[] pixels = new int[SIZE * SIZE];
		for (int i = 0; i < pixels.length; i++) {
			pixels[i] = switch (DYE[i / SIZE].charAt(i % SIZE)) {
				case 'k' -> Color.opaque(Color.scale(color, 0.35));
				case 'c' -> Color.opaque(color);
				case 'D' -> Color.opaque(Color.scale(color, 0.7));
				case 'W' -> Color.opaque(Color.mix(color, 0xFFFFFF, 0.6));
				default -> 0;
			};
		}
		return new Sprite(pixels);
	}
}
