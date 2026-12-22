package dev.hygamble.core;

/** A die thrown in from the side. The result is on its front face once it lands. */
public final class DiceSpin extends Spin {
	private static final int STEPS = 24;
	private final int result;

	public DiceSpin(int result, int duration) {
		super(duration);
		this.result = result;
	}

	public int result() {
		return result;
	}

	/** Runs from 1 when thrown to 0 at rest. */
	public double remaining(long now) {
		return 1 - easeOut(progress(now));
	}

	@Override
	protected int step(double progress) {
		return (int) (easeOut(progress) * STEPS);
	}
}
