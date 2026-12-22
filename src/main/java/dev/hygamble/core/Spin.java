package dev.hygamble.core;

/** A running animation whose outcome is fixed before it starts. Times are milliseconds. */
public abstract sealed class Spin permits ReelSpin, DiceSpin, SlotSpin, CardSpin {
	private final int duration;
	/** Volatile because scenes are drawn on another thread. */
	private volatile long start = -1;
	private int lastStep;

	protected Spin(int duration) {
		this.duration = Math.max(1, duration);
	}

	public final void start(long now) {
		start = now;
	}

	public final boolean started() {
		return start >= 0;
	}

	/** 0 at the start, 1 once landed. */
	public final double progress(long now) {
		return started() ? Math.clamp((now - start) / (double) duration, 0, 1) : 0;
	}

	/** Milliseconds since the start. */
	public final long elapsed(long now) {
		return started() ? now - start : 0;
	}

	public final boolean landed(long now) {
		return progress(now) >= 1;
	}

	public final long sinceLanded(long now) {
		return now - start - duration;
	}

	public final void skip(long now) {
		if (!landed(now)) start = now - duration;
	}

	/** True once for every tile or face passed, which drives the ticking sound. */
	public final boolean pollStep(long now) {
		int step = step(progress(now));
		if (step == lastStep) return false;
		lastStep = step;
		return true;
	}

	protected abstract int step(double progress);

	protected static double easeOut(double t) {
		return 1 - Math.pow(1 - t, 4);
	}
}
