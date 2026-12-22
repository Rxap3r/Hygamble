package dev.hygamble.core;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

public final class ReelSpin extends Spin {
	public static final int LENGTH = 44;
	public static final int WINNER = 38;

	private final List<Entry> tiles = new ArrayList<>(LENGTH);
	private final double target;

	/** Stops somewhere inside the winning tile rather than dead centre, for the near-miss feeling. */
	public ReelSpin(Entry winner, List<Entry> fillers, int duration, RandomGenerator random) {
		this(winner, fillers, duration, random, 0.1 + random.nextDouble() * 0.8);
	}

	/** @param stop where in the winning tile to stop, from 0 (left edge) to 1 (right edge) */
	public ReelSpin(Entry winner, List<Entry> fillers, int duration, RandomGenerator random, double stop) {
		super(duration);
		for (int i = 0; i < LENGTH; i++) {
			tiles.add(i == WINNER ? winner : fillers.get(random.nextInt(fillers.size())));
		}
		target = WINNER + stop;
	}

	public List<Entry> tiles() {
		return tiles;
	}

	public Entry winner() {
		return tiles.get(WINNER);
	}

	/** Position of the marker in tiles; tile {@code i} covers {@code [i, i + 1)}. */
	public double position(long now) {
		return at(progress(now));
	}

	private double at(double progress) {
		return 3 + (target - 3) * easeOut(progress);
	}

	@Override
	protected int step(double progress) {
		return (int) at(progress);
	}
}
