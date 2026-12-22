package dev.hygamble.core;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/** Three drums that stop one after another. */
public final class SlotSpin extends Spin {
	public static final int DRUMS = 3;
	private static final double[] STOP = {0.55, 0.78, 1};

	private final List<List<Entry>> drums = new ArrayList<>();

	public SlotSpin(List<Entry> results, List<Entry> fillers, int duration, RandomGenerator random) {
		super(duration);
		for (int drum = 0; drum < DRUMS; drum++) {
			List<Entry> tiles = new ArrayList<>();
			for (int i = 0; i < target(drum) + 5; i++) tiles.add(fillers.get(random.nextInt(fillers.size())));
			tiles.set(target(drum), results.get(drum));
			drums.add(tiles);
		}
	}

	/** Every drum shows the same item, for a real drop. */
	public static SlotSpin jackpot(Entry winner, List<Entry> fillers, int duration, RandomGenerator random) {
		return new SlotSpin(List.of(winner, winner, winner), fillers, duration, random);
	}

	private static int target(int drum) {
		return 20 + drum * 6;
	}

	public Entry result(int drum) {
		return drums.get(drum).get(target(drum));
	}

	/** Tiles repeat before the start so the drum never shows a gap. */
	public Entry tile(int drum, int index) {
		List<Entry> tiles = drums.get(drum);
		return tiles.get(Math.floorMod(index, tiles.size()));
	}

	/** 0 to 1 progress of one drum. */
	public double drumProgress(int drum, long now) {
		return Math.min(1, progress(now) / STOP[drum]);
	}

	/** The tile facing the player; a whole number means it is centred. */
	public double position(int drum, long now) {
		return at(drum, progress(now));
	}

	private static double at(int drum, double progress) {
		// Runs slightly past the target and falls back into place.
		double left = Math.min(1, progress / STOP[drum]) - 1;
		return target(drum) * (1 + 1.55 * left * left * left + 0.55 * left * left);
	}

	@Override
	protected int step(double progress) {
		int sum = 0;
		for (int drum = 0; drum < DRUMS; drum++) sum += (int) at(drum, progress);
		return sum;
	}
}
