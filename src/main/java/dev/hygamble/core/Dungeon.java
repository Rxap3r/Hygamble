package dev.hygamble.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.ToLongFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Recognises dungeon reward menus and what is worth a reveal inside them. */
public final class Dungeon {
	/** When the cards are dealt. */
	public enum Mode {
		EVERY_RUN("Once per run"),
		GREAT_ONLY("Great loot only"),
		OFF("Off");

		public final String title;

		Mode(String title) {
			this.title = title;
		}

		public Mode next() {
			return values()[(ordinal() + 1) % values().length];
		}
	}

	/** Who opens the cards, and how fast. The names are saved, so keep them. */
	public enum Pace {
		CLICK("By clicking", 0),
		SLOW("Every 2 s", 2000),
		NORMAL("Every 1 s", 1000),
		FAST("Very fast", 250);

		public final String title;
		/** Milliseconds between two cards, or 0 if the player opens them. */
		public final int millis;

		Pace(String title, int millis) {
			this.title = title;
			this.millis = millis;
		}

		public Pace step(int by) {
			return values()[Math.floorMod(ordinal() + by, values().length)];
		}
	}

	/** @param level 2 for a great item, 3 for the best ones, 0 for anything else */
	public record Loot(String item, int color, int level) {
	}

	/** @param cost coins to open it */
	public record Chest(String name, List<Loot> loot, long cost) {
		/** "Bedrock" and "Bedrock Chest" are the same. */
		public Chest {
			name = name.endsWith(" Chest") ? name.substring(0, name.length() - 6) : name;
		}
	}

	/** @param chest name of the chest that holds it */
	public record Prize(Loot loot, String chest) {
	}

	/** Coins a chest has to bring in, after its cost, to be worth a reveal without a great item. */
	public static final long MIN_PROFIT = 100_000;

	/** Button that every unopened reward chest has. */
	public static final String OPEN_BUTTON = "Open Reward Chest";

	private static final Pattern CHEST = Pattern.compile("(?:Wood|Gold|Diamond|Emerald|Obsidian|Bedrock)(?: Chest)?");
	private static final Pattern RUN = Pattern.compile("(?:Master (?:Mode )?)?(?:The )?(?:Master Mode )?Catacombs - Flo.*");
	private static final Pattern RUN_LIST = Pattern.compile("(?:\\(\\d+/\\d+\\) )?Croesus");
	private static final Pattern COST = Pattern.compile("([\\d,]{1,15}) Coins");
	private static final Pattern OPENED = Pattern.compile("(?i).*\\bopened\\b.*");
	private static final Pattern BOOK = Pattern.compile("Enchanted Book \\((.+)\\)");

	private Dungeon() {
	}

	public static boolean isChest(String title) {
		return CHEST.matcher(title).matches();
	}

	/** The page of one finished run at Croesus, which lists all of its chests. */
	public static boolean isRun(String title) {
		return RUN.matcher(title).matches();
	}

	public static boolean isRunList(String title) {
		return RUN_LIST.matcher(title).matches();
	}

	/** Coins to open a chest according to its description, or 0 if it is free. */
	public static long cost(List<String> lore) {
		for (String line : lore) {
			Matcher m = COST.matcher(line.strip());
			if (m.matches()) return Long.parseLong("0" + m.group(1).replace(",", ""));
		}
		return 0;
	}

	public static boolean isOpened(List<String> lore) {
		return lore.stream().anyMatch(line -> OPENED.matcher(line).matches());
	}

	/** The plain item name: books become their enchantment, stars and "Shiny" go. */
	public static String itemName(String raw) {
		String name = DropParser.clean(raw).replaceAll("[✪✦➊➋➌➍➎⚚]", "").strip();
		Matcher book = BOOK.matcher(name);
		if (book.matches()) return book.group(1);
		return name.startsWith("Shiny ") ? name.substring(6) : name;
	}

	/** Positions of the lines listing items in the description of a chest at Croesus. */
	public static List<Integer> contents(List<String> lore) {
		List<Integer> lines = new ArrayList<>();
		boolean inside = false;
		for (int i = 0; i < lore.size(); i++) {
			String line = lore.get(i).strip();
			if (line.startsWith("Contents")) inside = true;
			else if (line.isEmpty() || line.startsWith("Cost")) inside = false;
			else if (inside) lines.add(i);
		}
		return lines;
	}

	public static Loot loot(String raw, int color, Config config) {
		String item = itemName(raw);
		ItemMode mode = config.mode(item);
		int level = Catalog.DUNGEON_BEST.contains(item) ? 3 : Catalog.DUNGEON_GREAT.contains(item) ? 2 : 0;
		// A setting for this one item beats the built-in list.
		if (mode == ItemMode.OFF) level = 0;
		else if (mode != ItemMode.AUTO) level = Math.max(2, level);
		return new Loot(item, color, level);
	}

	/**
	 * What to reveal out of all these chests: the best great item, or else the dearest item of the most profitable chest.
	 *
	 * @param worth coins for an item, 0 if unknown
	 */
	public static Optional<Prize> prize(List<Chest> chests, ToLongFunction<String> worth, Config config) {
		Prize great = null;
		Prize dearest = null;
		long most = MIN_PROFIT - 1;
		for (Chest chest : chests) {
			Optional<Loot> best = best(chest.loot());
			if (best.isPresent() && (great == null || best.get().level() > great.loot().level())) great = new Prize(best.get(), chest.name());

			long profit = chest.loot().stream().mapToLong(l -> worth.applyAsLong(l.item())).sum() - chest.cost();
			Optional<Loot> top = chest.loot().stream().filter(l -> config.mode(l.item()) != ItemMode.OFF)
					.max(Comparator.comparingLong(l -> worth.applyAsLong(l.item())));
			if (profit > most && top.isPresent() && worth.applyAsLong(top.get().item()) > 0) {
				most = profit;
				dearest = new Prize(new Loot(top.get().item(), top.get().color(), 2), chest.name());
			}
		}
		if (great != null) return Optional.of(great);
		return config.dungeon == Mode.GREAT_ONLY ? Optional.empty() : Optional.ofNullable(dearest);
	}

	public static Optional<Loot> best(List<Loot> loot) {
		return loot.stream().filter(l -> l.level() > 0).max(Comparator.comparingInt(Loot::level));
	}
}
