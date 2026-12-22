package dev.hygamble.pixel;

/** Immutable 3x4 affine transform. Each call applies inside the transforms before it, like a matrix stack. */
public record Transform(double[] m) {
	public static final Transform IDENTITY = new Transform(new double[] {1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0});

	private Transform then(double... b) {
		double[] r = new double[12];
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 4; col++) {
				double sum = col == 3 ? m[row * 4 + 3] : 0;
				for (int k = 0; k < 3; k++) sum += m[row * 4 + k] * b[k * 4 + col];
				r[row * 4 + col] = sum;
			}
		}
		return new Transform(r);
	}

	public Transform move(double x, double y, double z) {
		return then(1, 0, 0, x, 0, 1, 0, y, 0, 0, 1, z);
	}

	public Transform scale(double s) {
		return then(s, 0, 0, 0, 0, s, 0, 0, 0, 0, s, 0);
	}

	public Transform rotX(double a) {
		double c = Math.cos(a);
		double s = Math.sin(a);
		return then(1, 0, 0, 0, 0, c, -s, 0, 0, s, c, 0);
	}

	public Transform rotY(double a) {
		double c = Math.cos(a);
		double s = Math.sin(a);
		return then(c, 0, s, 0, 0, 1, 0, 0, -s, 0, c, 0);
	}

	public Transform rotZ(double a) {
		double c = Math.cos(a);
		double s = Math.sin(a);
		return then(c, -s, 0, 0, s, c, 0, 0, 0, 0, 1, 0);
	}

	double apply(int row, double x, double y, double z, double w) {
		return m[row * 4] * x + m[row * 4 + 1] * y + m[row * 4 + 2] * z + m[row * 4 + 3] * w;
	}
}
