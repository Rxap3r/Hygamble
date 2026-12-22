package dev.hygamble.core;

/** The two real dice on SkyBlock, with what the item description says about coins. The names are saved, so keep them. */
public enum DiceKind {
	ARCHFIEND("Archfiend Dice", 666_666, 15_000_000, new int[] {1, 6, 4, 3, 2, 5}),
	HIGH_CLASS("High Class Archfiend Dice", 6_666_666, 100_000_000, new int[] {3, 4, 2, 5, 6, 1});

	public final String title;
	/** Coins for one roll. */
	public final long cost;
	/** Coins for a six. */
	public final long prize;

	/** Numbers on the skin of its head: front, back, top, bottom, and the sides left and right of the front. */
	private final int[] sides;

	DiceKind(String title, long cost, long prize, int[] sides) {
		this.title = title;
		this.cost = cost;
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

	/** Coins won or lost with one roll. The price of the dice, which a six uses up, is not known. */
	public long profit(int face) {
		return (face == 6 ? prize : 0) - cost;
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
