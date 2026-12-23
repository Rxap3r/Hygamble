package dev.hygamble.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;

/** Reel fillers and the dye list. Only cosmetic: real drops always come from the chat message. */
public final class Catalog {
	/** @param weight casino odds, not Hypixel's drop chance */
	public record Dye(String name, int color, int weight, double payout) {
	}

	public static final List<Dye> DYES = new ArrayList<>();
	private static final int UNKNOWN_DYE = 0xFFFFFF;

	private static void dyes(int weight, double payout, Object... nameAndColor) {
		for (int i = 0; i < nameAndColor.length; i += 2) {
			DYES.add(new Dye(nameAndColor[i] + " Dye", (Integer) nameAndColor[i + 1], weight, payout));
		}
	}

	static {
		dyes(200, 0.2, "Bone", 0xE3DAC9, "Brick Red", 0xCB4154, "Chocolate", 0x7B3F00, "Copper", 0xB87333,
				"Dung", 0x4F2A2A, "Fossil", 0x866F12, "Holly", 0x3C6746, "Mocha", 0x967969,
				"Pelt", 0x50414C, "Secret", 0x7D7D7D);
		dyes(80, 1.5, "Aquamarine", 0x7FFFD4, "Bingo Blue", 0x002FA7, "Celadon", 0xACE1AF, "Celeste", 0xB2FFFF,
				"Cyclamen", 0xF56FA1, "Dark Purple", 0x301934, "Iceberg", 0x71A6D2, "Mango", 0xFDBE02,
				"Matcha", 0x74A12E, "Nadeshiko", 0xF6ADC6, "Nyanza", 0xE9FFDB, "Periwinkle", 0xCCCCFF);
		dyes(20, 4, "Byzantium", 0x702963, "Carmine", 0x960018, "Emerald", 0x50C878, "Flame", 0xE25822,
				"Frostbitten", 0x09D8EB, "Jade", 0x00A86B, "Sangria", 0xD40808, "Tentacle", 0x324D6C,
				"Wild Strawberry", 0xFF43A4);
		dyes(3, 25, "Archfiend", 0xB80036, "Livid", 0xCEB7AA, "Midnight", 0x50216C, "Necron", 0xE7413C,
				"Pearlescent", 0x115555);
	}

	/** What drops together, one list per slayer boss, so a reel never shows items that cannot come from the same place. */
	private static final List<List<Entry>> SLAYERS = List.of(
			// Zombie
			List.of(new Entry("Revenant Flesh", 0x55FF55), new Entry("Foul Flesh", 0x5555FF),
					new Entry("Undead Catalyst", 0x5555FF), new Entry("Revenant Viscera", 0x5555FF),
					new Entry("Revenant Catalyst", 0xAA00AA), new Entry("Snake Rune", 0xAA00AA),
					new Entry("Beheaded Horror", 0xAA00AA), new Entry("Shredded Sinew", 0xAA00AA),
					new Entry("Scythe Blade", 0xFFAA00), new Entry("Warden Heart", 0xFFAA00)),
			// Spider
			List.of(new Entry("Tarantula Web", 0x55FF55), new Entry("Spider Catalyst", 0x5555FF),
					new Entry("Bite Rune", 0x5555FF), new Entry("Fly Swatter", 0xAA00AA),
					new Entry("Tarantula Talisman", 0xAA00AA), new Entry("Digested Mosquito", 0xFFAA00)),
			// Wolf
			List.of(new Entry("Wolf Tooth", 0x55FF55), new Entry("Hamster Wheel", 0x5555FF),
					new Entry("Spirit Rune", 0x5555FF), new Entry("Couture Rune", 0xAA00AA),
					new Entry("Red Claw Egg", 0xAA00AA), new Entry("Overflux Capacitor", 0xFFAA00)),
			// Enderman
			List.of(new Entry("Null Sphere", 0x55FF55), new Entry("Null Atom", 0x5555FF),
					new Entry("Transmission Tuner", 0xAA00AA), new Entry("Pocket Espresso Machine", 0xAA00AA),
					new Entry("Handy Blood Chalice", 0x5555FF), new Entry("Sinful Dice", 0xAA00AA),
					new Entry("Exceedingly Rare Ender Artifact Upgrader", 0xFFAA00), new Entry("Judgement Core", 0xFFAA00)),
			// Blaze
			List.of(new Entry("Derelict Ashe", 0x55FF55), new Entry("Lavatears Rune", 0x5555FF),
					new Entry("Wisp's Ice-Flavored Water", 0x5555FF), new Entry("Archfiend Dice", 0xAA00AA),
					new Entry("High Class Archfiend Dice", 0xFFAA00)));
	/** For drops whose source is not known. */
	private static final List<Entry> DROPS = SLAYERS.stream().flatMap(List::stream).toList();
	private static final List<Entry> PETS = List.of(
			new Entry("Ender Dragon", 0xFFAA00), new Entry("Baby Yeti", 0xFFAA00),
			new Entry("Scatha", 0xFFAA00), new Entry("Tarantula", 0xAA00AA),
			new Entry("Hound", 0xAA00AA), new Entry("Enderman", 0x5555FF),
			new Entry("Squid", 0x55FF55), new Entry("Silverfish", 0xAAAAAA));
	private static final List<Entry> CATCHES = List.of(
			new Entry("100,000 Coins", 0xFFAA00), new Entry("20,000 Coins", 0xAA00AA),
			new Entry("Enchanted Diamond", 0x55FF55), new Entry("Grand Exp Bottle", 0x55FF55),
			new Entry("Lily Pad", 0xAAAAAA), new Entry("Clay Ball", 0xAAAAAA));
	private static final List<Entry> CROPS = List.of(
			new Entry("Cropie", 0x5555FF), new Entry("Squash", 0xAA00AA),
			new Entry("Fermento", 0xFFAA00));

	/** Dungeon loot that gets the full show. */
	public static final Set<String> DUNGEON_BEST = Set.of("Necron's Handle", "Implosion", "Shadow Warp", "Wither Shield",
			"Dark Claymore", "Giant's Sword", "Fifth Master Star", "Necron Dye", "Livid Dye", "Thunderlord VII",
			"Master Skull - Tier 5");
	/** Dungeon loot that is still worth a real card. */
	public static final Set<String> DUNGEON_GREAT = Set.of("First Master Star", "Second Master Star", "Third Master Star",
			"Fourth Master Star", "Shadow Fury", "Auto Recombobulator", "Recombobulator 3000", "Precursor Eye",
			"One For All I", "Wither Chestplate", "Wither Helmet", "Wither Leggings", "Wither Boots", "Spirit Wing",
			"Warped Stone", "Last Breath", "Soul Eater I", "Master Skull - Tier 4");

	/** Well-known drops for the item settings. Anything missing is added once it shows up in chat. */
	public static final List<String> ITEMS = Stream.of(DYES.stream().map(Dye::name), Stream.of(
			"Antique Remedies", "Baby Yeti", "Beheaded Horror", "Bluetooth Ring", "Cropie", "Crown of Greed",
			"Daedalus Stick", "Digested Mosquito", "Dwarf Turtle Shelmet", "Enchanted Book",
			"Ender Dragon", "Exceedingly Rare Ender Artifact Upgrader", "Fermento", "Fly Swatter", "Foul Flesh",
			"Griffin Feather", "Handy Blood Chalice", "High Class Archfiend Dice", "Archfiend Dice", "Hound",
			"Judgement Core", "Kelly's T-Shirt", "Minos Relic", "Necron's Handle", "Null Atom", "Overflux Capacitor",
			"Plasma", "Pocket Espresso Machine", "Red Claw Egg", "Revenant Catalyst", "Revenant Viscera",
			"Scatha", "Scythe Blade", "Severed Hand", "Shredded Sinew", "Shriveled Wasp", "Sinful Dice",
			"Snake Rune", "Sorrow", "Spirit Rune", "Squash", "Tarantula", "Tarantula Talisman", "Transmission Tuner",
			"Undead Catalyst", "Volta", "Warden Heart", "Washed-up Souvenir", "Wisp's Ice-Flavored Water"),
			DUNGEON_BEST.stream(), DUNGEON_GREAT.stream()).flatMap(s -> s)
			.distinct().sorted().toList();

	private Catalog() {
	}

	public static int dyeColor(String name) {
		return DYES.stream().filter(d -> d.name().equalsIgnoreCase(name)).mapToInt(Dye::color)
				.findFirst().orElse(UNKNOWN_DYE);
	}

	/** Zombie, spider, wolf, enderman and blaze, in this order. */
	static List<List<Entry>> slayers() {
		return SLAYERS;
	}

	public static List<Entry> slayerDrops() {
		return DROPS;
	}

	public static List<Entry> pets() {
		return PETS;
	}

	public static List<Entry> catches() {
		return CATCHES;
	}

	public static List<Entry> crops() {
		return CROPS;
	}

	public static List<Entry> dyeEntries() {
		return DYES.stream().map(d -> new Entry(d.name(), d.color())).toList();
	}

	public static List<Entry> fillers(DropEvent event) {
		return switch (event.kind()) {
			case PET -> PETS;
			case DYE -> dyeEntries();
			case CATCH -> CATCHES;
			case CROP -> CROPS;
			default -> SLAYERS.stream().filter(items -> items.stream().anyMatch(i -> contains(event.item(), i.label())))
					.findFirst().orElse(DROPS);
		};
	}

	/** Ignores additions such as the "3x " in front or the level after a rune. */
	private static boolean contains(String item, String name) {
		return item.toLowerCase(Locale.ROOT).contains(name.toLowerCase(Locale.ROOT));
	}
}
