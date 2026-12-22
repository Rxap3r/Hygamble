package dev.hygamble.pixel;

import java.util.Arrays;
import java.util.function.IntConsumer;
import java.util.stream.IntStream;

/**
 * A tiny software renderer. Shapes are flat faces split into square cells, seen through a
 * perspective camera and drawn at low resolution so that every pixel is meant to be visible. X is right, Y down, Z
 * towards the viewer, and the origin is the centre of the view.
 */
public final class Raster {
	/** Colour of one cell as 0xAARRGGBB; alpha 0 leaves a hole. */
	@FunctionalInterface
	public interface Cells {
		int at(int column, int row);
	}

	private static final double[] LIGHT = {-0.42, -0.70, 0.58};
	private static final int[] BAYER = {0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5};
	/** Distance from the camera to the origin. Smaller means stronger perspective. */
	private static final double CAMERA = 330;

	private static final int BLOOM_RADIUS = 4;

	private enum Mode { LIT, GLOWING, FLOOR }

	/** Size in dots, which is the size of the scene times the detail. */
	public final int width;
	public final int height;
	/** Dots per pixel of the scene. More dots make movement and slanted edges smoother; cells keep their size. */
	public final int detail;
	public final int[] pixels;
	private final float[] depth;
	/** Light given off per pixel, 0xRRGGBB, or 0. */
	private final int[] glow;
	/** Where the scene begins, in scene pixels. Around it is room for things that reach beyond it. */
	private final int marginX;
	private final int marginY;
	private final double centerX;
	private final double centerY;

	public Raster(int sceneWidth, int sceneHeight, double centerX, double centerY, int marginX, int marginY,
			int detail) {
		this.detail = detail;
		this.marginX = marginX;
		this.marginY = marginY;
		width = (sceneWidth + marginX * 2) * detail;
		height = (sceneHeight + marginY) * detail;
		this.centerX = (centerX + marginX) * detail;
		this.centerY = (centerY + marginY) * detail;
		pixels = new int[width * height];
		depth = new float[width * height];
		glow = new int[width * height];
	}

	public void clear() {
		Arrays.fill(pixels, 0);
		Arrays.fill(glow, 0);
		Arrays.fill(depth, Float.NEGATIVE_INFINITY);
	}

	/**
	 * Draws the parallelogram o, o+u, o+u+v, o+v as columns x rows cells. Cells that are partly transparent tint
	 * what is already behind them.
	 */
	public void face(Transform t, double[] o, double[] u, double[] v, int columns, int rows, Cells cells, boolean lit) {
		face(t, o, u, v, columns, rows, cells, lit ? Mode.LIT : Mode.GLOWING);
	}

	/** Draws only where nothing else is, so call it last. Used for shadows on the ground. */
	public void floor(Transform t, double[] o, double[] u, double[] v, int columns, int rows, Cells cells) {
		face(t, o, u, v, columns, rows, cells, Mode.FLOOR);
	}

	private void face(Transform t, double[] o, double[] u, double[] v, int columns, int rows, Cells cells, Mode mode) {
		double ox = t.apply(0, o[0], o[1], o[2], 1);
		double oy = t.apply(1, o[0], o[1], o[2], 1);
		double oz = t.apply(2, o[0], o[1], o[2], 1);
		double ux = t.apply(0, u[0], u[1], u[2], 0);
		double uy = t.apply(1, u[0], u[1], u[2], 0);
		double uz = t.apply(2, u[0], u[1], u[2], 0);
		double vx = t.apply(0, v[0], v[1], v[2], 0);
		double vy = t.apply(1, v[0], v[1], v[2], 0);
		double vz = t.apply(2, v[0], v[1], v[2], 0);

		double left = Double.MAX_VALUE;
		double right = -Double.MAX_VALUE;
		double top = Double.MAX_VALUE;
		double bottom = -Double.MAX_VALUE;
		for (int corner = 0; corner < 4; corner++) {
			int a = corner & 1;
			int b = corner >> 1;
			double distance = CAMERA - (oz + a * uz + b * vz);
			if (distance < 10) return;
			double px = centerX + (ox + a * ux + b * vx) * CAMERA * detail / distance;
			double py = centerY + (oy + a * uy + b * vy) * CAMERA * detail / distance;
			left = Math.min(left, px);
			right = Math.max(right, px);
			top = Math.min(top, py);
			bottom = Math.max(bottom, py);
		}
		int minX = (int) Math.max(0, Math.floor(left));
		int maxX = (int) Math.min(width - 1, Math.ceil(right));
		int minY = (int) Math.max(0, Math.floor(top));
		int maxY = (int) Math.min(height - 1, Math.ceil(bottom));

		// Ray through each pixel against the plane, solved with Cramer's rule. (nx, ny, nz) is v x u.
		double nx = vy * uz - vz * uy;
		double ny = vz * ux - vx * uz;
		double nz = vx * uy - vy * ux;
		double tx = -ox;
		double ty = -oy;
		double tz = CAMERA - oz;
		double ax = vy * tz - vz * ty;
		double ay = vz * tx - vx * tz;
		double az = vx * ty - vy * tx;
		double bx = ty * uz - tz * uy;
		double by = tz * ux - tx * uz;
		double bz = tx * uy - ty * ux;
		double plane = vx * bx + vy * by + vz * bz;

		double shade = 1;
		if (mode == Mode.LIT) {
			double length = Math.sqrt(nx * nx + ny * ny + nz * nz);
			if (length < 1e-9) return;
			// Light the side that faces the camera.
			double facing = nx * tx + ny * ty + nz * tz >= 0 ? 1 : -1;
			double light = (nx * LIGHT[0] + ny * LIGHT[1] + nz * LIGHT[2]) / length * facing;
			// Few brightness steps give the retro look.
			shade = 0.54 + Math.round(Math.max(0, light) * 8) / 8.0 * 0.62;
		}

		double brightness = shade;
		// Each cell covers many dots, so look its colour up only once.
		int[] colors = null;
		if (detail > 1 && columns * rows < (maxX - minX + 1) * (maxY - minY + 1)) {
			colors = new int[columns * rows];
			for (int j = 0; j < rows; j++) for (int i = 0; i < columns; i++) colors[j * columns + i] = cells.at(i, j);
		}
		int[] known = colors;
		rows(minY, maxY + 1, y -> {
			double dy = (y + 0.5 - centerY) / detail;
			for (int x = minX; x <= maxX; x++) {
				double dx = (x + 0.5 - centerX) / detail;
				double det = dx * nx + dy * ny - CAMERA * nz;
				if (Math.abs(det) < 1e-9) continue;
				double a = (dx * ax + dy * ay - CAMERA * az) / det;
				if (a < 0 || a >= 1) continue;
				double b = (dx * bx + dy * by - CAMERA * bz) / det;
				if (b < 0 || b >= 1) continue;

				int i = y * width + x;
				float z = (float) (CAMERA - CAMERA * plane / det);
				if (mode == Mode.FLOOR ? pixels[i] != 0 : z <= depth[i]) continue;
				int column = (int) (a * columns);
				int line = (int) (b * rows);
				int color = known != null ? known[line * columns + column] : cells.at(column, line);
				if (mode == Mode.FLOOR) {
					pixels[i] = color;
					continue;
				}
				int alpha = color >>> 24;
				if (alpha == 0) continue;
				if (alpha < 255) {
					if (pixels[i] != 0) pixels[i] = Color.opaque(Color.mix(pixels[i], color, alpha / 255.0));
					continue;
				}
				depth[i] = z;
				pixels[i] = Color.scale(color, brightness);
				glow[i] = mode == Mode.GLOWING ? color & 0xFFFFFF : 0;
			}
		});
	}

	/** A box built from cells of the given size, with a little colour variation from cell to cell. */
	public void box(Transform t, double x, double y, double z, double w, double h, double d, double cell, int color) {
		Cells cells = (i, j) -> Color.opaque(Color.scale(color, 0.92 + Color.noise(i, j) * 0.16));
		box(t, x, y, z, w, h, d, cell, cells, cells, true);
	}

	public void glowBox(Transform t, double x, double y, double z, double w, double h, double d, int color) {
		Cells cells = (i, j) -> Color.opaque(color);
		box(t, x, y, z, w, h, d, Math.max(w, h), cells, cells, false);
	}

	public void box(Transform t, double x, double y, double z, double w, double h, double d, double cell,
			Cells front, Cells sides, boolean lit) {
		int cw = cells(w, cell);
		int ch = cells(h, cell);
		int cd = cells(d, cell);
		double[] right = {w, 0, 0};
		double[] down = {0, h, 0};
		double[] back = {0, 0, -d};
		face(t, new double[] {x, y, z + d}, right, down, cw, ch, front, lit);
		face(t, new double[] {x, y, z}, right, down, cw, ch, sides, lit);
		face(t, new double[] {x, y, z + d}, back, down, cd, ch, sides, lit);
		face(t, new double[] {x + w, y, z + d}, back, down, cd, ch, sides, lit);
		face(t, new double[] {x, y, z + d}, right, back, cw, cd, sides, lit);
		face(t, new double[] {x, y + h, z + d}, right, back, cw, cd, sides, lit);
	}

	private static int cells(double size, double cell) {
		return Math.max(1, (int) Math.round(size / cell));
	}

	/** A player head of about ten units, centred on the origin. */
	public void head(Transform t, int[] skin) {
		cube(t, skin, 0, 5);
		cube(t, skin, 32, 5.4);
	}

	/** One layer of a head: the skin itself, or the hat around it 32 pixels further right. */
	private void cube(Transform t, int[] skin, int layer, double h) {
		double w = h * 2;
		double[] down = {0, w, 0};
		skinFace(t, skin, layer + 8, 8, new double[] {-h, -h, h}, new double[] {w, 0, 0}, down);
		skinFace(t, skin, layer, 8, new double[] {-h, -h, -h}, new double[] {0, 0, w}, down);
		skinFace(t, skin, layer + 16, 8, new double[] {h, -h, h}, new double[] {0, 0, -w}, down);
		skinFace(t, skin, layer + 24, 8, new double[] {h, -h, -h}, new double[] {-w, 0, 0}, down);
		skinFace(t, skin, layer + 8, 0, new double[] {-h, -h, -h}, new double[] {w, 0, 0}, new double[] {0, 0, w});
		skinFace(t, skin, layer + 16, 0, new double[] {-h, h, -h}, new double[] {w, 0, 0}, new double[] {0, 0, w});
	}

	private void skinFace(Transform t, int[] skin, int x, int y, double[] o, double[] u, double[] v) {
		face(t, o, u, v, 8, 8, (i, j) -> {
			int color = skin[(y + j) * Sprite.SKIN + x + i];
			return color >>> 24 < 128 ? 0 : Color.opaque(color & 0xFFFFFF);
		}, true);
	}

	/** A sprite as little cubes, centred on the origin, one unit per pixel. */
	public void item(Transform t, Sprite sprite, double thickness) {
		if (sprite.skin() != null) {
			head(t.rotX(-0.35).rotY(-0.5).scale(1.2), sprite.skin());
			return;
		}
		double z = thickness / 2;
		double half = Sprite.SIZE / 2.0;
		double[] right = {Sprite.SIZE, 0, 0};
		double[] down = {0, Sprite.SIZE, 0};
		face(t, new double[] {-half, -half, z}, right, down, Sprite.SIZE, Sprite.SIZE, sprite::at, true);
		face(t, new double[] {-half, -half, -z}, right, down, Sprite.SIZE, Sprite.SIZE, sprite::at, true);

		double[] back = {0, 0, -thickness};
		double[] pixelRight = {1, 0, 0};
		double[] pixelDown = {0, 1, 0};
		for (int y = 0; y < Sprite.SIZE; y++) {
			for (int x = 0; x < Sprite.SIZE; x++) {
				int color = sprite.at(x, y);
				if (color >>> 24 == 0) continue;
				Cells cell = (i, j) -> color;
				double px = x - half;
				double py = y - half;
				if (sprite.at(x - 1, y) >>> 24 == 0) face(t, new double[] {px, py, z}, back, pixelDown, 1, 1, cell, true);
				if (sprite.at(x + 1, y) >>> 24 == 0) face(t, new double[] {px + 1, py, z}, back, pixelDown, 1, 1, cell, true);
				if (sprite.at(x, y - 1) >>> 24 == 0) face(t, new double[] {px, py, z}, pixelRight, back, 1, 1, cell, true);
				if (sprite.at(x, y + 1) >>> 24 == 0) face(t, new double[] {px, py + 1, z}, pixelRight, back, 1, 1, cell, true);
			}
		}
	}

	/** Runs through rows, shared between processor cores when there are many dots. Rows must not affect each other. */
	private void rows(int from, int to, IntConsumer row) {
		IntStream all = IntStream.range(from, to);
		(detail > 1 && to - from > 60 ? all.parallel() : all).forEach(row);
	}

	/** Lets nearer shapes cast shadows on what lies behind them, by walking towards the light on screen. */
	public void castShadows() {
		int[] copy = pixels.clone();
		rows(0, height, y -> {
			for (int x = 0; x < width; x++) {
				int i = y * width + x;
				if (copy[i] == 0 || glow[i] != 0) continue;
				double shadow = 0;
				for (int step = detail > 2 ? 2 : 1; step <= 9 * detail; step += detail > 2 ? 2 : 1) {
					int sx = x - (step * 3 + 2) / 5;
					int sy = y - step;
					if (sx < 0 || sy < 0) break;
					float above = depth[sy * width + sx] - depth[i];
					// Has to rise above the light ray, but not float far in front.
					if (above > step * 1.1 / detail + 1.2 && above < 34) {
						shadow = step < 6 * detail ? 0.42 : 0.24;
						break;
					}
				}
				if (shadow > 0) pixels[i] = Color.scale(copy[i], 1 - shadow);
			}
		});
	}

	/** Spreads the light of glowing cells over their surroundings. */
	public void bloom(double strength) {
		// Light is soft, so it is worked out per pixel of the scene and smoothed over the dots in between.
		int w = width / detail;
		int h = height / detail;
		float[][] light = new float[3][w * h];
		boolean any = false;
		for (int i = 0; i < glow.length; i++) {
			if (glow[i] == 0) continue;
			any = true;
			int cell = i / width / detail * w + i % width / detail;
			for (int c = 0; c < 3; c++) light[c][cell] += (float) (glow[i] >> 16 - c * 8 & 255) / (detail * detail);
		}
		if (!any) return;
		for (float[] channel : light) {
			for (int pass = 0; pass < 2; pass++) {
				blur(channel, h, w, 1, w, BLOOM_RADIUS);
				blur(channel, w, h, w, 1, BLOOM_RADIUS);
			}
		}
		rows(0, height, y -> {
			double sy = Math.clamp((y + 0.5) / detail - 0.5, 0, h - 1);
			int top = Math.min((int) sy, h - 2);
			for (int x = 0; x < width; x++) {
				double sx = Math.clamp((x + 0.5) / detail - 0.5, 0, w - 1);
				int left = Math.min((int) sx, w - 2);
				int cell = top * w + left;
				if (light[0][cell] + light[1][cell] + light[2][cell] + light[0][cell + w + 1] + light[1][cell + w + 1]
						+ light[2][cell + w + 1] == 0) continue;
				double red = between(light[0], cell, w, sx - left, sy - top) * strength;
				double green = between(light[1], cell, w, sx - left, sy - top) * strength;
				double blue = between(light[2], cell, w, sx - left, sy - top) * strength;
				double peak = Math.max(red, Math.max(green, blue));
				if (peak < 6) continue;
				int i = y * width + x;
				if (pixels[i] != 0) {
					if (glow[i] != 0) continue;
					int p = pixels[i];
					pixels[i] = Color.rgb((p >> 16 & 255) + red, (p >> 8 & 255) + green, (p & 255) + blue);
				} else {
					int alpha = (int) Math.min(170, peak);
					double full = 255 / peak;
					pixels[i] = Color.rgb(red * full, green * full, blue * full) & 0xFFFFFF | alpha << 24;
				}
			}
		});
	}

	private static double between(float[] data, int i, int row, double x, double y) {
		return (data[i] * (1 - x) + data[i + 1] * x) * (1 - y) + (data[i + row] * (1 - x) + data[i + row + 1] * x) * y;
	}

	/** Running-average blur along lines of the image. */
	private static void blur(float[] data, int lines, int length, int step, int lineStep, int radius) {
		float[] copy = new float[length];
		for (int line = 0; line < lines; line++) {
			int start = line * lineStep;
			for (int i = 0; i < length; i++) copy[i] = data[start + i * step];
			float sum = 0;
			for (int i = 0; i < Math.min(radius, length); i++) sum += copy[i];
			for (int i = 0; i < length; i++) {
				if (i + radius < length) sum += copy[i + radius];
				if (i - radius - 1 >= 0) sum -= copy[i - radius - 1];
				data[start + i * step] = sum / (radius * 2 + 1);
			}
		}
	}

	/** Dark thin outline around everything drawn so far. */
	public void outline(int color) {
		for (int i = 0; i < Math.max(1, detail / 2); i++) outlineOnce(color);
	}

	private void outlineOnce(int color) {
		int[] copy = pixels.clone();
		rows(0, height, y -> {
			for (int x = 0; x < width; x++) {
				int i = y * width + x;
				if (copy[i] != 0) continue;
				if (x > 0 && copy[i - 1] != 0 || x < width - 1 && copy[i + 1] != 0
						|| y > 0 && copy[i - width] != 0 || y < height - 1 && copy[i + width] != 0) {
					pixels[i] = Color.opaque(color);
				}
			}
		});
	}

	/** Dithered glow and turning light rays behind everything drawn so far. */
	public void rays(double cx, double cy, double radius, double angle, int color, double strength) {
		if (strength <= 0) return;
		rows(0, height, y -> {
			for (int x = 0; x < width; x++) {
				int i = y * width + x;
				if (pixels[i] != 0) continue;
				double dx = x - (cx + marginX) * detail;
				double dy = y - (cy + marginY) * detail;
				double falloff = 1 - Math.sqrt(dx * dx + dy * dy) / (radius * detail);
				int threshold = BAYER[(y & 3) * 4 + (x & 3)];
				// Most dots are dark whether or not a ray crosses them, which saves the slow part.
				if (falloff <= 0 || strength * falloff * 1.15 * 16 <= threshold) continue;
				boolean ray = Math.sin((Math.atan2(dy, dx) + angle) * 10) > 0.15;
				double level = strength * falloff * (ray ? 1.15 : 0.5);
				if (level * 16 > threshold) pixels[i] = 0x90000000 | color;
			}
		});
	}

	/** A glowing speck at a point in space, hidden by anything in front of it. */
	public void spark(double x, double y, double z, double size, int color) {
		double distance = CAMERA - z;
		if (distance < 10) return;
		double zoom = CAMERA * detail / distance;
		int px = (int) Math.round(centerX + x * zoom);
		int py = (int) Math.round(centerY + y * zoom);
		if (px < 0 || py < 0 || px >= width || py >= height || depth[py * width + px] > z) return;
		dot(px, py, (int) Math.max(1, Math.round(size * zoom)), color);
	}

	/** Sets one pixel of the scene in front of everything. */
	void paint(int x, int y, int color) {
		dot((x + marginX) * detail, (y + marginY) * detail, detail, color & 0xFFFFFF);
	}

	private void dot(int left, int top, int size, int color) {
		for (int py = Math.max(0, top); py < Math.min(height, top + size); py++) {
			for (int px = Math.max(0, left); px < Math.min(width, left + size); px++) {
				pixels[py * width + px] = Color.opaque(color);
			}
		}
	}

	/** Dissolves the left and right edges in a dither pattern. */
	public void fadeSides(int margin) {
		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				int edge = Math.min(x, width - 1 - x);
				if (edge < margin * detail && edge * 16 / (margin * detail) <= BAYER[(y & 3) * 4 + (x & 3)]) pixels[y * width + x] = 0;
			}
		}
	}
}
