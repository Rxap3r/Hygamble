package dev.hygamble.core;

import java.util.random.RandomGenerator;

public final class DiceSpin extends Spin {
	private static final int STEPS = 24;
	private final int[] faces = new int[STEPS + 1];

	public DiceSpin(int result, int duration, RandomGenerator random) {
		super(duration);
		faces[STEPS] = result;
		// Walk backwards so no two neighbouring faces are equal and every step is visible.
		for (int i = STEPS - 1; i >= 0; i--) {
			do {
				faces[i] = 1 + random.nextInt(6);
			} while (faces[i] == faces[i + 1]);
		}
	}

	public int face(long now) {
		return faces[step(progress(now))];
	}

	public int result() {
		return faces[STEPS];
	}

	@Override
	protected int step(double progress) {
		// Decelerate, but only reach the last face when the spin has really landed.
		return progress >= 1 ? STEPS : Math.min(STEPS - 1, (int) (easeOut(progress) * STEPS));
	}
}
