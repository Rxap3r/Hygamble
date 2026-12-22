package dev.hygamble.pixel;

public final class Color {
	private Color() {
	}

	public static int opaque(int rgb) {
		return 0xFF000000 | rgb;
	}

	/** Opaque colour from channels, clamped to 255. */
	public static int rgb(double r, double g, double b) {
		return 0xFF000000 | (int) Math.min(255, r) << 16 | (int) Math.min(255, g) << 8 | (int) Math.min(255, b);
	}

	/** Multiplies brightness and keeps alpha. */
	public static int scale(int color, double f) {
		int r = (int) Math.min(255, (color >> 16 & 255) * f);
		int g = (int) Math.min(255, (color >> 8 & 255) * f);
		int b = (int) Math.min(255, (color & 255) * f);
		return color & 0xFF000000 | r << 16 | g << 8 | b;
	}

	public static int mix(int a, int b, double t) {
		int result = 0;
		for (int shift = 0; shift <= 16; shift += 8) {
			result |= (int) Math.round((a >> shift & 255) * (1 - t) + (b >> shift & 255) * t) << shift;
		}
		return result;
	}

	/** Stable noise in [0, 1) for decoration. */
	public static double noise(int x, int y) {
		int h = x * 374761393 + y * 668265263;
		h = (h ^ h >>> 13) * 1274126177;
		return ((h ^ h >>> 16) & 0xFFFF) / 65536.0;
	}
}
