package dev.hygamble.core;

import java.util.List;
import java.util.function.ToIntFunction;
import java.util.random.RandomGenerator;

public final class Weighted {
	private Weighted() {
	}

	public static <T> T pick(List<T> options, ToIntFunction<T> weight, RandomGenerator random) {
		int total = options.stream().mapToInt(weight).sum();
		int roll = random.nextInt(total);

		for (T option : options) {
			roll -= weight.applyAsInt(option);
			if (roll < 0) return option;
		}

		throw new IllegalStateException("Unreachable: weights changed while picking");
	}
}
