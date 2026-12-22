package dev.hygamble.core;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * Three drums that stop one after another. For a real drop they stop on a covered tile, and all three are turned over
 * together at the very end. Otherwise the first drum would already give the item away.
 */
public final class SlotSpin extends Spin {
	public static final int DRUMS = 3;
	private static final double[] STOP = {0.55, 0.78, 1};
	private static final double[] STOP_COVERED = {0.4, 0.56, 0.72};
	/** When the covered tiles begin to turn. */
	private static final double TURN = 0.9;

	private final boolean covered;
	private int lastBeat;

	private final List<List<Entry>> drums = new ArrayList<>();

	public SlotSpin(List<Entry> results, List<Entry> fillers, int duration, RandomGenerator random) {
		this(results, fillers, duration, random, false);
	}

	private SlotSpin(List<Entry> results, List<Entry> fillers, int duration, RandomGenerator random, boolean covered) {
		super(duration);
		this.covered = covered;
		for (int drum = 0; drum < DRUMS; drum++) {
			List<Entry> tiles = new ArrayList<>();
			for (int i = 0; i < target(drum) + 5; i++) tiles.add(fillers.get(random.nextInt(fillers.size())));
			tiles.set(target(drum), results.get(drum));
			drums.add(tiles);
		}
	}

	/** Every drum holds the same item, covered until the end, for a real drop. */
	public static SlotSpin jackpot(Entry winner, List<Entry> fillers, int duration, RandomGenerator random) {
		return new SlotSpin(List.of(winner, winner, winner), fillers, duration, random, true);
	}

	private static int target(int drum) {
		return 20 + drum * 6;
	}

	public Entry result(int drum) {
		return drums.get(drum).get(target(drum));
	}

	/** Every item on the drums. */
	public List<Entry> tiles() {
		return drums.stream().flatMap(List::stream).distinct().toList();
	}

	/** Tiles repeat before the start so the drum never shows a gap. */
	public Entry tile(int drum, int index) {
		List<Entry> tiles = drums.get(drum);
		return tiles.get(Math.floorMod(index, tiles.size()));
	}

	/** Whether this tile keeps its item secret until it is turned. */
	public boolean isCovered(int drum, int index) {
		return covered && index == target(drum);
	}

	/** How far the covered tiles are turned over, from 0 to 1. The item can be seen from the middle on. */
	public double turned(long now) {
		return covered ? Math.clamp((progress(now) - TURN) / (1 - TURN), 0, 1) : 1;
	}

	/** 0 while the drums run, then rising to 1 until the tiles are turned. */
	public double suspense(long now) {
		double last = STOP_COVERED[DRUMS - 1];
		return covered ? Math.clamp((progress(now) - last) / (TURN - last), 0, 1) : 0;
	}

	/** True twice while all drums stand still and wait to be turned, for a heartbeat. */
	public boolean pollBeat(long now) {
		double suspense = suspense(now);
		int beat = suspense <= 0 ? 0 : suspense < 0.5 ? 1 : 2;
		if (beat == lastBeat) return false;
		lastBeat = beat;
		return beat > 0 && !landed(now);
	}

	private double stop(int drum) {
		return covered ? STOP_COVERED[drum] : STOP[drum];
	}

	/** 0 to 1 progress of one drum. */
	public double drumProgress(int drum, long now) {
		return Math.min(1, progress(now) / stop(drum));
	}

	/** The tile facing the player; a whole number means it is centred. */
	public double position(int drum, long now) {
		return at(drum, progress(now));
	}

	private double at(int drum, double progress) {
		// Runs slightly past the target and falls back into place.
		double left = Math.min(1, progress / stop(drum)) - 1;
		return target(drum) * (1 + 1.55 * left * left * left + 0.55 * left * left);
	}

	@Override
	protected int step(double progress) {
		int sum = 0;
		for (int drum = 0; drum < DRUMS; drum++) sum += (int) at(drum, progress);
		return sum;
	}
}
