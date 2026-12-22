package dev.hygamble.core;

/** An amount of coins that counts up. It gathers pace, and slows down again just before the end. */
public final class CountUp {
	/** Seconds after the reveal, so that the name can be read first. */
	private static final double START = 0.7;
	/** From these amounts on the colour changes and the effects grow. */
	private static final long[] STEPS = {100_000, 1_000_000, 10_000_000, 100_000_000};
	/** Milliseconds the full amount can be read at least. */
	private static final int READ_MILLIS = 2200;

	private CountUp() {
	}

	/** Seconds the counting takes. Losses are not dragged out. */
	public static double length(long coins) {
		if (coins <= 0) return 0.5;
		return Math.clamp(0.5 + 0.42 * (Math.log10(coins) - 3), 0.5, 3.4);
	}

	/** Milliseconds after the reveal until the result may go, or 0 without an amount. */
	public static int stay(long coins) {
		return coins == 0 ? 0 : (int) ((START + length(coins)) * 1000) + READ_MILLIS;
	}

	/** 0 before the start to 1 at the end. */
	public static double progress(long coins, double seconds) {
		return Math.clamp((seconds - START) / length(coins), 0, 1);
	}

	public static boolean started(double seconds) {
		return seconds > START;
	}

	/** Seconds since the full amount was reached, negative before. */
	public static double finished(long coins, double seconds) {
		return seconds - START - length(coins);
	}

	private static double share(double progress) {
		double smooth = progress * progress * (3 - 2 * progress);
		return smooth * smooth;
	}

	public static long shown(long coins, double seconds) {
		double progress = progress(coins, seconds);
		return progress >= 1 ? coins : Math.round(coins * share(progress));
	}

	/** 0 to 4, how impressive an amount is. */
	public static int size(long coins) {
		int size = 0;
		while (size < STEPS.length && coins >= STEPS[size]) size++;
		return size;
	}

	/** Seconds since the amount shown last grew by a size, or a negative number if it has not. */
	public static double sinceStep(long coins, double seconds) {
		int size = size(shown(coins, seconds));
		if (size == 0) return -1;
		// The amount only ever grows, so the moment can be found by halving.
		double low = START;
		double high = Math.min(seconds, START + length(coins));
		for (int i = 0; i < 20; i++) {
			double middle = (low + high) / 2;
			if (shown(coins, middle) >= STEPS[size - 1]) high = middle;
			else low = middle;
		}
		return seconds - high;
	}
}
