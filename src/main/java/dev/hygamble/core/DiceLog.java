package dev.hygamble.core;

import java.util.Arrays;

/** Everything rolled with one kind of dice. Coins are added up as they come, as prices change. */
public class DiceLog {
	/** How often each number came up, 1 to 7. */
	public int[] faces = new int[7];
	/** Rolls since the last six. */
	public int sinceSix;
	/** Coins paid to roll. */
	public long spent;
	/** Coins from sixes, and the price of dyes from sevens. */
	public long won;
	/** What the dice that were used up would have sold for. */
	public long diceCost;
	/** How many used up dice and won dyes are included in the amounts above. */
	public int pricedDice;
	public int pricedDyes;

	public void add(DiceKind kind, int face, long rollCost) {
		faces[face - 1]++;
		sinceSix = face == 6 ? 0 : sinceSix + 1;
		spent += rollCost;
		if (face == 6) won += kind.prize;
	}

	/**
	 * Adds the price of dice and dyes that have none yet, for example because the prices were not loaded.
	 *
	 * @param dice price of one, or 0 if unknown
	 * @param dye the same for the Archfiend Dye
	 * @return whether anything changed
	 */
	public boolean price(long dice, long dye) {
		int newDice = dice > 0 ? usedUp() - pricedDice : 0;
		int newDyes = dye > 0 ? faces[6] - pricedDyes : 0;
		diceCost += dice * newDice;
		won += dye * newDyes;
		pricedDice += newDice;
		pricedDyes += newDyes;
		return newDice + newDyes > 0;
	}

	/** How many dice and dyes are missing in the profit. */
	public int unpriced() {
		return usedUp() - pricedDice + faces[6] - pricedDyes;
	}

	public void add(DiceLog other) {
		for (int i = 0; i < faces.length; i++) faces[i] += other.faces[i];
		spent += other.spent;
		won += other.won;
		diceCost += other.diceCost;
		pricedDice += other.pricedDice;
		pricedDyes += other.pricedDyes;
	}

	public int rolls() {
		return Arrays.stream(faces).sum();
	}

	/** A six or a seven uses the dice up. */
	public int usedUp() {
		return faces[5] + faces[6];
	}

	public long profit() {
		return won - spent - diceCost;
	}

	public long average() {
		return rolls() == 0 ? 0 : Math.round((double) profit() / rolls());
	}
}
