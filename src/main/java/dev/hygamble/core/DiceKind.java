package dev.hygamble.core;

/** The two real dice on SkyBlock, with what the item description says about coins. The names are saved, so keep them. */
public enum DiceKind {
	ARCHFIEND("Archfiend Dice", 666_666, 666_650, 666_749, 15_000_000, new int[] {1, 6, 4, 3, 2, 5}),
	HIGH_CLASS("High Class Archfiend Dice", 6_666_666, 6_650_000, 6_749_999, 100_000_000, new int[] {3, 4, 2, 5, 6, 1});

	public final String title;
	/** Coins for one roll, until {@link PurseMeter} has measured it. The description says 666.7k and 6.7M. */
	public final long cost;
	/** Coins for a six. */
	public final long prize;

	/** Everything that is written like this in the description. */
	private final long leastCost;
	private final long mostCost;

	/** Numbers on the skin of its head: front, back, top, bottom, and the sides left and right of the front. */
	private final int[] sides;

	DiceKind(String title, long cost, long leastCost, long mostCost, long prize, int[] sides) {
		this.title = title;
		this.cost = cost;
		this.leastCost = leastCost;
		this.mostCost = mostCost;
		this.prize = prize;
		this.sides = sides;
	}

	public static DiceKind of(String item) {
		return item.startsWith("High") ? HIGH_CLASS : ARCHFIEND;
	}

	/** Where on the skin a number is, in the order of the sides above. A seven is drawn on top of the six. */
	public int side(int number) {
		for (int i = 0; i < sides.length; i++) if (sides[i] == Math.min(6, number)) return i;
		throw new IllegalArgumentException("No side with " + number);
	}

	public boolean fits(long coins) {
		return coins >= leastCost && coins <= mostCost;
	}

	/** A short amount with its sign, such as "+93.3M" or "-666.7k". */
	public static String coins(long amount) {
		long size = Math.abs(amount);
		String sign = amount > 0 ? "+" : amount < 0 ? "-" : "";
		if (size >= 999_950_000) return sign + String.format(java.util.Locale.ROOT, "%.2fB", size / 1e9);
		if (size >= 999_950) return sign + String.format(java.util.Locale.ROOT, "%.1fM", size / 1e6);
		if (size >= 1000) return sign + String.format(java.util.Locale.ROOT, "%.1fk", size / 1e3);
		return sign + size;
	}
}
