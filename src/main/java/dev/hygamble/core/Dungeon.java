package dev.hygamble.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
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

	/** Button that every unopened reward chest has. */
	public static final String OPEN_BUTTON = "Open Reward Chest";

	private static final Pattern CHEST = Pattern.compile("(?:Wood|Gold|Diamond|Emerald|Obsidian|Bedrock)(?: Chest)?");
	private static final Pattern RUN = Pattern.compile("(?:Master (?:Mode )?)?(?:The )?(?:Master Mode )?Catacombs - Flo.*");
	private static final Pattern RUN_LIST = Pattern.compile("(?:\\(\\d+/\\d+\\) )?Croesus");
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

	public static Optional<Loot> best(List<Loot> loot) {
		return loot.stream().filter(l -> l.level() > 0).max(Comparator.comparingInt(Loot::level));
	}
}
