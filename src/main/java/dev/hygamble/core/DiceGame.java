package dev.hygamble.core;

import java.util.random.RandomGenerator;

/** Casino version of the Archfiend Dice. The payouts and the odds of a 7 are Hygamble's own. */
public enum DiceGame {
	ARCHFIEND("Archfiend Dice", new double[] {0, 0.2, 0.5, 1, 1.4, 2.5}, 50),
	HIGH_CLASS("High Class Dice", new double[] {0, 0, 0, 0, 1.2, 4.4}, 100);

	/** One roll in this many is a 7. */
	public static final int SEVEN_ONE_IN = 5000;

	public final String title;
	private final double[] payouts;
	private final double sevenPayout;

	DiceGame(String title, double[] payouts, double sevenPayout) {
		this.title = title;
		this.payouts = payouts;
		this.sevenPayout = sevenPayout;
	}

	public int roll(RandomGenerator random) {
		return random.nextInt(SEVEN_ONE_IN) == 0 ? 7 : 1 + random.nextInt(6);
	}

	public double payout(int face) {
		return face == 7 ? sevenPayout : payouts[face - 1];
	}

	public static int faceColor(int face) {
		return switch (face) {
			case 1, 2, 3 -> 0xFF5555;
			case 6 -> 0xFFAA00;
			case 7 -> 0xFF55FF;
			default -> 0x55FF55;
		};
	}
}
