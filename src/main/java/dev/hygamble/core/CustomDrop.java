package dev.hygamble.core;

import java.util.random.RandomGenerator;

/** An imaginary drop the player made up. It only ever exists in this mod's collection. */
public class CustomDrop {
	public enum Source {
		ANY, KILL, BLOCK, FISH, SLAYER, DUNGEON
	}

	public String name = "";
	public Source source = Source.ANY;
	public int oneIn = 1000;
	public int color = 0xFF55FF;
	public int found;

	public CustomDrop() {
	}

	public CustomDrop(String name, Source source, int oneIn, int color) {
		this.name = name;
		this.source = source;
		this.oneIn = oneIn;
		this.color = color;
	}

	public boolean roll(Source from, RandomGenerator random) {
		return (source == Source.ANY || source == from) && random.nextInt(Math.max(1, oneIn)) == 0;
	}
}
