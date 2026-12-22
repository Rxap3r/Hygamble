package dev.hygamble.pixel;

/** A 16x16 picture, 0xAARRGGBB per pixel. */
public record Sprite(int[] pixels) {
	public static final int SIZE = 16;
	private static final String[] DYE = {
			"................", "......kkkk......", "......kWWk......", ".....kkkkkk.....", "....kWccccDk....",
			"...kWcccccDDk...", "..kWcccccccDDk..", "..kWccccccccDk..", ".kWcccccccccDDk.", ".kWcccccccccDDk.",
			".kcccccccccDDDk.", ".kcccccccccDDDk.", "..kccccccDDDDk..", "...kkDDDDDDkk...", ".....kkkkkk.....",
			"................"};

	/** A coin for the jackpot shower. */
	public static final Sprite COIN = coin();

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
