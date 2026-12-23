package dev.hygamble.core;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Where a drop comes from, so that a whole place can be switched off. The names are stored in the settings. */
public enum DropPlace {
	ZOMBIE("Zombie Slayer", "Revenant Horror, such as Scythe Blade and Warden Heart."),
	SPIDER("Spider Slayer", "Tarantula Broodfather, such as Digested Mosquito."),
	WOLF("Wolf Slayer", "Sven Packmaster, such as Overflux Capacitor."),
	ENDERMAN("Enderman Slayer", "Voidgloom Seraph, such as Judgement Core."),
	BLAZE("Blaze Slayer", "Inferno Demonlord, such as High Class Archfiend Dice. Rolls are on the Types page."),
	VAMPIRE("Vampire Slayer", "Riftstalker Bloodfiend in the Rift."),
	DUNGEONS("Dungeons", "Dungeon loot, including the cards at reward chests and Croesus."),
	FISHING("Fishing", "Sea creatures and treasure, such as Baby Yeti."),
	FARMING("Farming", "Rare crops and pests in the Garden."),
	MINING("Mining", "Ghosts, Scatha, goblins and Glacite corpses."),
	FORAGING("Foraging", "Gifts from trees."),
	END("The End", "Dragons, zealots and the End Stone Protector."),
	CRIMSON("Crimson Isle", "Bosses such as Ashfang and Bladesoul."),
	DIANA("Diana", "Griffin burrows and mythological creatures."),
	OTHER("Everything else", "Items that are on none of the lists above.");

	public final String title;
	/** What belongs to it, in one line. */
	public final String help;

	DropPlace(String title, String help) {
		this.title = title;
		this.help = help;
	}

	private static final Map<String, Set<DropPlace>> BY_ITEM = read();

	/** Lines of place and item, separated by a tab. An item with several places has several lines. */
	private static Map<String, Set<DropPlace>> read() {
		Map<String, Set<DropPlace>> places = new HashMap<>();
		try (InputStream in = DropPlace.class.getResourceAsStream("/assets/hygamble/drop_places.tsv")) {
			if (in == null) throw new IOException("the list is missing");
			BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
			for (String line; (line = reader.readLine()) != null; ) {
				String[] parts = line.split("\t");
				add(places, parts[1], valueOf(parts[0]));
			}
		} catch (IOException e) {
			System.err.println("[Hygamble] Could not read where items drop: " + e.getMessage());
		}
		// Hypixel has renamed some items, so the names used here count as well.
		List<List<Entry>> slayers = Catalog.slayers();
		for (int i = 0; i < slayers.size(); i++) {
			for (Entry entry : slayers.get(i)) add(places, entry.label(), values()[i]);
		}
		Catalog.DUNGEON_BEST.forEach(item -> add(places, item, DUNGEONS));
		Catalog.DUNGEON_GREAT.forEach(item -> add(places, item, DUNGEONS));
		return places;
	}

	private static void add(Map<String, Set<DropPlace>> places, String item, DropPlace place) {
		places.computeIfAbsent(item.toLowerCase(Locale.ROOT), k -> EnumSet.noneOf(DropPlace.class)).add(place);
	}

	/** Every place an item can come from. Never empty: unknown items belong to {@link #OTHER}. */
	public static Set<DropPlace> of(String item) {
		String name = Dungeon.itemName(Config.itemName(item)).toLowerCase(Locale.ROOT).replaceAll("^[^\\p{L}\\d]+", "");
		Set<DropPlace> places = BY_ITEM.get(name);
		// Runes come with a level: "Snake Rune I".
		if (places == null) places = BY_ITEM.get(name.replaceFirst(" rune [ivx]+$", " rune"));
		return places == null ? EnumSet.of(OTHER) : places;
	}

	/**
	 * Where a drop comes from, or nothing if places do not matter for it: dyes drop almost everywhere and dice are rolled
	 * anywhere, so each has only its own setting.
	 */
	public static Set<DropPlace> of(DropEvent event) {
		return switch (event.kind()) {
			case DROP, PET -> of(event.item());
			case CATCH -> EnumSet.of(FISHING);
			case CROP -> EnumSet.of(FARMING);
			case DYE, DICE, TRIGGER -> EnumSet.noneOf(DropPlace.class);
		};
	}

	/** The places of an item as text, such as "Fishing, Mining". Dyes have none. */
	public static String describe(String item) {
		if (item.endsWith(" Dye")) return "Dyes";
		return of(item).stream().map(p -> p.title).collect(Collectors.joining(", "));
	}
}
