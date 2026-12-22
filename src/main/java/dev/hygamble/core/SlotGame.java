package dev.hygamble.core;

import java.util.List;
import java.util.random.RandomGenerator;

public final class SlotGame {
	public record Symbol(Entry entry, int weight, double triple) {
	}

	public static final List<Symbol> SYMBOLS = List.of(
			new Symbol(new Entry("Rotten Flesh", 0xAAAAAA), 8, 3),
			new Symbol(new Entry("Enchanted Diamond", 0x55FFFF), 6, 7),
			new Symbol(new Entry("Recombobulator 3000", 0xFFAA00), 4, 15),
			new Symbol(new Entry("Judgement Core", 0xFF55FF), 2, 60),
			new Symbol(new Entry("Necron's Handle", 0xFF5555), 1, 300));
	public static final List<Entry> ENTRIES = SYMBOLS.stream().map(Symbol::entry).toList();
	/** Any two matching symbols. */
	public static final double PAIR = 0.8;

	private SlotGame() {
	}

	public static Symbol[] roll(RandomGenerator random) {
		Symbol[] result = new Symbol[3];
		for (int i = 0; i < 3; i++) result[i] = Weighted.pick(SYMBOLS, Symbol::weight, random);
		return result;
	}

	public static double payout(Symbol a, Symbol b, Symbol c) {
		if (a == b && b == c) return a.triple();
		return a == b || b == c || a == c ? PAIR : 0;
	}
}
