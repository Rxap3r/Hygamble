package dev.hygamble.core;

import java.util.List;
import java.util.Locale;
import java.util.random.RandomGenerator;
import java.util.stream.Stream;

/** Made-up chat messages for the test commands, different every time. */
public final class TestDrops {
	private static final String LUCK = " (+300 ✯ Magic Find)";
	private static final List<String> HIGH = List.of("INSANE", "PRAY TO RNGESUS");
	private static final List<String> LOW = List.of("VERY RARE", "CRAZY RARE");

	/** @param color colour of the item's name, as a pet's price depends on it */
	public record Line(String text, int color) {
	}

	private TestDrops() {
	}

	private static <T> T pick(List<T> list, RandomGenerator random) {
		return list.get(random.nextInt(list.size()));
	}

	public static Line slots(RandomGenerator random) {
		List<Entry> best = Catalog.slayerDrops().stream().filter(e -> e.color() == 0xFFAA00 || e.color() == 0xAA00AA).toList();
		return drop(pick(HIGH, random), pick(best, random));
	}

	/** A slayer drop, a catch or a crop. */
	public static Line reel(RandomGenerator random) {
		return switch (random.nextInt(4)) {
			case 0 -> {
				Entry entry = pick(Catalog.catches(), random);
				yield new Line("GREAT CATCH! You caught " + entry.label() + "!", entry.color());
			}
			case 1 -> {
				Entry entry = pick(Catalog.crops(), random);
				yield new Line("RARE CROP! " + entry.label(), entry.color());
			}
			default -> drop(pick(LOW, random), pick(Catalog.slayerDrops(), random));
		};
	}

	private static Line drop(String tier, Entry entry) {
		return new Line(tier + " DROP! (" + entry.label() + ")" + LUCK, entry.color());
	}

	public static Line pet(RandomGenerator random) {
		Entry entry = pick(Catalog.pets(), random);
		return new Line("PET DROP! " + entry.label() + LUCK, entry.color());
	}

	public static Line dye(String player, RandomGenerator random) {
		return new Line("WOW! " + player + " found a " + pick(Catalog.dyeEntries(), random).label() + "!", 0);
	}

	public static Line dice(DiceKind kind, int face) {
		return new Line("Your " + kind.title + " rolled a " + face + (face == 6 ? "! Nice!" : "!"), 0);
	}

	/** The chosen item as a slayer drop. */
	public static Line slots(String item) {
		return drop(HIGH.getFirst(), entry(item));
	}

	public static Line reel(String item) {
		return drop(LOW.getFirst(), entry(item));
	}

	public static Line pet(String pet) {
		Entry entry = entry(pet);
		return new Line("PET DROP! " + entry.label() + LUCK, entry.color());
	}

	public static Line dye(String player, String dye) {
		String name = entry(dye).label();
		return new Line("WOW! " + player + " found a " + (name.toLowerCase(Locale.ROOT).endsWith(" dye") ? name : name + " Dye") + "!", 0);
	}

	/** Known items get their usual colour, the rest counts as legendary. */
	private static Entry entry(String name) {
		return Stream.of(Catalog.slayerDrops(), Catalog.pets(), Catalog.dyeEntries(), Catalog.catches(), Catalog.crops())
				.flatMap(List::stream).filter(e -> e.label().equalsIgnoreCase(name)).findFirst().orElse(new Entry(name, 0xFFAA00));
	}

	public static String dungeon(RandomGenerator random) {
		return pick(Stream.concat(Catalog.DUNGEON_BEST.stream(), Catalog.DUNGEON_GREAT.stream()).toList(), random);
	}
}
