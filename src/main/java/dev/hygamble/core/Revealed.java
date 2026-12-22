package dev.hygamble.core;

import dev.hygamble.core.Dungeon.Chest;
import dev.hygamble.core.Dungeon.Loot;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Remembers which dungeon chests have had their cards, so each gets them only once. */
public final class Revealed {
	/** Full contents. They tell runs apart, so they are kept until the game closes. */
	private final Set<List<String>> contents = new HashSet<>();
	/** Name and great items within one run, where the rest of the contents may read a little differently. */
	private final Set<List<String>> chests = new HashSet<>();

	public void newRun() {
		chests.clear();
	}

	public void add(Chest chest) {
		contents.add(names(chest.loot()));
		chests.add(chest(chest));
	}

	public boolean contains(Chest chest) {
		return contents.contains(names(chest.loot())) || chests.contains(chest(chest));
	}

	private static List<String> names(List<Loot> loot) {
		return loot.stream().map(Loot::item).toList();
	}

	/** A reroll that brings a new great item is worth cards again, so those items count too. */
	private static List<String> chest(Chest chest) {
		List<String> key = new ArrayList<>(chest.loot().stream().filter(l -> l.level() > 0).map(Loot::item).sorted().toList());
		key.addFirst(chest.name());
		return key;
	}
}
