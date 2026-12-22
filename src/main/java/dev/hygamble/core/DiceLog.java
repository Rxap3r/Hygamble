package dev.hygamble.core;

import java.util.Arrays;

/** Everything rolled with one kind of dice. Coins are added up as they come, in case Hypixel changes the prices. */
public class DiceLog {
	/** How often each number came up, 1 to 7. */
	public int[] faces = new int[7];
	public long spent;
	public long won;

	public void add(DiceKind kind, int face) {
		faces[face - 1]++;
		spent += kind.cost;
		won += kind.profit(face) + kind.cost;
	}

	public void add(DiceLog other) {
		for (int i = 0; i < faces.length; i++) faces[i] += other.faces[i];
		spent += other.spent;
		won += other.won;
	}

	public int rolls() {
		return Arrays.stream(faces).sum();
	}

	/** A six or a seven uses the dice up. */
	public int usedUp() {
		return faces[5] + faces[6];
	}

	public long profit() {
		return won - spent;
	}

	public long average() {
		return rolls() == 0 ? 0 : Math.round((double) profit() / rolls());
	}
}
