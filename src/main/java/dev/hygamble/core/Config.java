package dev.hygamble.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import java.util.stream.Stream;

/** Settings, play-money balance and collection, stored as one JSON file. */
public class Config {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
	public static final long STARTING_COINS = 1_000_000;
	public static final long MIN_BET = 1_000;

	public boolean onlyOnSkyblock = true;
	public boolean drops = true;
	public boolean pets = true;
	public boolean dyes = true;
	public boolean dice = true;
	public boolean catches = true;
	public boolean crops = true;
	public boolean customDropsEnabled = true;
	public Dungeon.Mode dungeon = Dungeon.Mode.EVERY_RUN;
	public Dungeon.Pace cardPace = Dungeon.Pace.CLICK;
	/** Whether the result of the cards stays until the player clicks. */
	public boolean cardsWait = true;
	public boolean sounds = true;
	/** Lowest tier that spins; see {@link DropParser#TIERS}. Plain rare drops are too common to spin by default. */
	public int minDropTier = 1;
	public int spinMillis = 4500;
	/** Show what a drop is worth. Prices are downloaded. */
	public boolean prices = true;

	/** Big effects such as particles, coins and flashes. */
	public boolean effects = true;
	/** Hide the rest of the HUD and mute reward jingles while a spin is on screen. */
	public boolean focus = true;
	public Theme theme = Theme.FANTASY;
	/** Centre of the spin display, as a fraction of the screen. */
	public static final double MIN_SCALE = 0.1;
	public double hudX = 0.5;
	public double hudY = 0.32;
	public double hudScale = 1;
	/** Show spins small in a corner, with the rest of the screen left alone. Has its own place and size. */
	public boolean small = false;
	public double smallX = 1;
	public double smallY = 1;
	public double smallScale = 0.4;

	public double spinX() {
		return small ? smallX : hudX;
	}

	public double spinY() {
		return small ? smallY : hudY;
	}

	public double spinScale() {
		return small ? smallScale : hudScale;
	}

	public void place(double x, double y, double scale) {
		if (small) {
			smallX = x;
			smallY = y;
			smallScale = scale;
		} else {
			hudX = x;
			hudY = y;
			hudScale = scale;
		}
	}

	public void resetPlace() {
		Config defaults = new Config();
		defaults.small = small;
		place(defaults.spinX(), defaults.spinY(), defaults.spinScale());
	}

	public long coins = STARTING_COINS;
	public long wagered;
	public long won;
	public int realSpins;

	public List<CustomDrop> customDrops = new ArrayList<>(List.of(
			new CustomDrop("Golden Rat", CustomDrop.Source.KILL, 2500, 0xFFAA00),
			new CustomDrop("Suspicious Pebble", CustomDrop.Source.BLOCK, 10000, 0x55FFFF),
			new CustomDrop("Soggy Lottery Ticket", CustomDrop.Source.FISH, 300, 0x5555FF),
			new CustomDrop("Slayer's Lucky Coin", CustomDrop.Source.SLAYER, 100, 0xFF55FF),
			new CustomDrop("Handle of Nothing", CustomDrop.Source.DUNGEON, 50, 0xFF5555)));
	public List<ChatTrigger> chatTriggers = new ArrayList<>();

	/** Places whose drops do not spin. Only these are stored, so that a new place starts switched on. */
	public Set<DropPlace> placesOff = EnumSet.noneOf(DropPlace.class);

	public boolean placeOn(DropPlace place) {
		return !placesOff.contains(place);
	}

	public void setPlace(DropPlace place, boolean on) {
		if (on) placesOff.remove(place);
		else placesOff.add(place);
	}

	/** A drop that can come from several places counts as long as one of them is on. */
	private boolean placeWanted(DropEvent event) {
		Set<DropPlace> places = DropPlace.of(event);
		return places.isEmpty() || places.stream().anyMatch(this::placeOn);
	}

	/** Whether dungeon menus get their cards at all. */
	public boolean dungeonCards() {
		return dungeon != Dungeon.Mode.OFF && placeOn(DropPlace.DUNGEONS);
	}

	/** Settings of single items, by {@link #itemKey}. Items on AUTO are left out. */
	public Map<String, ItemMode> itemModes = new TreeMap<>();
	/** Names of items that turned up in chat, newest first. */
	public List<String> seenItems = new ArrayList<>();
	private static final int MAX_SEEN = 300;

	/** The name without amounts such as "3x " or " x3", so every stack size shares one setting. */
	static String itemName(String item) {
		return item.replaceFirst("^[\\d,]+x\\s+", "").replaceFirst("\\s+x[\\d,]+$", "").strip();
	}

	private static String itemKey(String item) {
		return itemName(item).toLowerCase(Locale.ROOT);
	}

	public ItemMode mode(String item) {
		return itemModes.getOrDefault(itemKey(item), ItemMode.AUTO);
	}

	public void setMode(String item, ItemMode mode) {
		if (mode == ItemMode.AUTO) itemModes.remove(itemKey(item));
		else itemModes.put(itemKey(item), mode);
	}

	/** Adds an item to the list of known ones. Returns false if it was there already. */
	public boolean see(String item) {
		String name = itemName(item);
		if (name.isEmpty() || items("").stream().anyMatch(name::equalsIgnoreCase)) return false;
		seenItems.addFirst(name);
		while (seenItems.size() > MAX_SEEN) seenItems.removeLast();
		return true;
	}

	/** Every known item whose name or place contains the text: first the ones seen in chat, then the built-in list. */
	public List<String> items(String search) {
		String text = search.strip().toLowerCase(Locale.ROOT);
		return Stream.concat(seenItems.stream(), Catalog.ITEMS.stream())
				
				.filter(i -> i.toLowerCase(Locale.ROOT).contains(text)
						|| DropPlace.describe(i).toLowerCase(Locale.ROOT).contains(text)).toList();
	}

	/** Chat lines that look like a drop but fit no pattern, newest first. They never leave this computer by themselves. */
	public List<String> unrecognised = new ArrayList<>();
	private static final int MAX_UNRECOGNISED = 50;

	/** Keeps a line unless the same one, apart from its numbers, is there already. */
	public boolean noteUnrecognised(String line) {
		String shape = line.replaceAll("[\\d,.]+", "0");
		if (unrecognised.stream().anyMatch(l -> l.replaceAll("[\\d,.]+", "0").equals(shape))) return false;
		unrecognised.addFirst(line);
		while (unrecognised.size() > MAX_UNRECOGNISED) unrecognised.removeLast();
		return true;
	}

	/** Newest first. */
	public List<Drop> history = new ArrayList<>();
	private static final int MAX_HISTORY = 60;

	public static class Drop {
		public String name = "";
		/** Item to show if it is not the one in the name, or null. */
		public String picture;
		public int color;
		/** Milliseconds since 1970. */
		public long time;
	}

	public void remember(DropEvent event, long time) {
		Drop drop = new Drop();
		drop.name = event.kind() == DropEvent.Kind.DICE ? "Rolled a " + event.face() : event.item();
		if (event.kind() == DropEvent.Kind.DICE) drop.picture = event.item();
		drop.color = event.color();
		drop.time = time;
		history.addFirst(drop);
		while (history.size() > MAX_HISTORY) history.removeLast();
	}

	/** Real rolls of the Archfiend Dice, by kind. */
	public Map<DiceKind, DiceLog> diceLogs = new EnumMap<>(DiceKind.class);

	/** Counts a real roll, whether or not it was animated. */
	public void countRoll(DropEvent event) {
		DiceKind kind = DiceKind.of(event.item());
		diceLogs.computeIfAbsent(kind, k -> new DiceLog()).add(kind, event.face(), rollCost(kind));
	}

	/** How many rolls a six takes if it comes with the next one, itself included. */
	public int rollsForSix(DiceKind kind) {
		DiceLog log = diceLogs.get(kind);
		return log == null ? 1 : log.sinceSix + 1;
	}

	/** Exact coins for one roll as measured with the purse. */
	public Map<DiceKind, Long> rollCosts = new EnumMap<>(DiceKind.class);

	public long rollCost(DiceKind kind) {
		return rollCosts.getOrDefault(kind, kind.cost);
	}

	/** Remembers the exact cost, and corrects the rolls counted so far. Returns false if it was known. */
	public boolean learnRollCost(DiceKind kind, long coins) {
		if (Long.valueOf(coins).equals(rollCosts.get(kind))) return false;
		DiceLog log = diceLogs.get(kind);
		if (log != null) log.spent += (coins - rollCost(kind)) * log.rolls();
		rollCosts.put(kind, coins);
		return true;
	}

	public static class ChatTrigger {
		public boolean slots;
		public String regex = "";
		public String label = "Custom Drop";
		public int color = 0xFF55FF;
	}

	private transient List<DropParser.Trigger> compiled;

	public static Config load(Path file) throws IOException {
		if (!Files.exists(file)) return new Config();

		try {
			Config config = GSON.fromJson(Files.readString(file), Config.class);
			if (config == null) return new Config();
			config.sanitize();
			return config;
		} catch (JsonParseException e) {
			// Keep the broken file: it may hold a hand-written trigger list and the collection.
			Files.copy(file, file.resolveSibling(file.getFileName() + ".broken"), StandardCopyOption.REPLACE_EXISTING);
			throw new IOException("Invalid config, a copy was kept as " + file.getFileName() + ".broken", e);
		}
	}

	public void save(Path file) throws IOException {
		Files.createDirectories(file.getParent());
		Path temp = file.resolveSibling(file.getFileName() + ".tmp");
		Files.writeString(temp, GSON.toJson(this));
		Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
	}

	private void sanitize() {
		minDropTier = Math.clamp(minDropTier, 0, DropParser.TIERS.size() - 1);
		spinMillis = Math.clamp(spinMillis, 500, 15_000);
		coins = Math.max(0, coins);
		if (customDrops == null) customDrops = new ArrayList<>();
		if (chatTriggers == null) chatTriggers = new ArrayList<>();
		if (dungeon == null) dungeon = Dungeon.Mode.EVERY_RUN;
		if (cardPace == null) cardPace = Dungeon.Pace.CLICK;
		Set<DropPlace> off = EnumSet.noneOf(DropPlace.class);
		if (placesOff != null) placesOff.stream().filter(Objects::nonNull).forEach(off::add);
		placesOff = off;
		if (itemModes == null) itemModes = new TreeMap<>();
		itemModes.values().removeIf(Objects::isNull);
		if (seenItems == null) seenItems = new ArrayList<>();
		seenItems.removeIf(Objects::isNull);
		if (unrecognised == null) unrecognised = new ArrayList<>();
		unrecognised.removeIf(Objects::isNull);
		if (history == null) history = new ArrayList<>();
		history.removeIf(d -> d == null || d.name == null);
		Map<DiceKind, DiceLog> logs = new EnumMap<>(DiceKind.class);
		if (diceLogs != null) {
			diceLogs.forEach((kind, log) -> {
				if (kind != null && log != null && log.faces != null && log.faces.length == 7) {
					// Counted before the number was kept. Without any six it is known all the same.
					if (log.faces[5] == 0) log.sinceSix = log.rolls();
					logs.put(kind, log);
				}
			});
		}
		diceLogs = logs;
		Map<DiceKind, Long> costs = new EnumMap<>(DiceKind.class);
		if (rollCosts != null) {
			rollCosts.forEach((kind, coins) -> {
				if (kind != null && coins != null && kind.fits(coins)) costs.put(kind, coins);
			});
		}
		rollCosts = costs;
		if (theme == null) theme = Theme.FANTASY;
		hudX = Math.clamp(hudX, 0, 1);
		hudY = Math.clamp(hudY, 0, 1);
		hudScale = Math.clamp(hudScale, MIN_SCALE, 2);
		smallX = Math.clamp(smallX, 0, 1);
		smallY = Math.clamp(smallY, 0, 1);
		smallScale = Math.clamp(smallScale, MIN_SCALE, 2);
		// Gson leaves unknown enum values and explicit nulls as null.
		customDrops.removeIf(d -> d == null || d.name == null || d.name.isBlank() || d.source == null);
		chatTriggers.removeIf(t -> t == null || t.regex == null || t.regex.isBlank());
	}

	/** Compiled chat triggers; ones with invalid regexes are skipped. */
	public List<DropParser.Trigger> triggers() {
		if (compiled == null) {
			compiled = new ArrayList<>();
			for (ChatTrigger t : chatTriggers) {
				try {
					compiled.add(new DropParser.Trigger(Pattern.compile(t.regex),
							t.label == null ? "Custom Drop" : t.label, t.color, t.slots));
				} catch (PatternSyntaxException e) {
					System.err.println("[Hygamble] Ignoring invalid chat trigger: " + e.getMessage());
				}
			}
		}
		return compiled;
	}

	public boolean wants(DropEvent event) {
		if (event.mode() != ItemMode.AUTO) return event.mode() != ItemMode.OFF;
		if (!placeWanted(event)) return false;
		return switch (event.kind()) {
			case DROP -> drops && event.tier() >= minDropTier;
			case PET -> pets;
			case DYE -> dyes;
			case DICE -> dice;
			case CATCH -> catches;
			case CROP -> crops;
			case TRIGGER -> true;
		};
	}

	/** Takes the bet and credits the payout in one step. Returns the payout, or -1 if unaffordable. */
	public long settle(long bet, double multiplier) {
		if (bet <= 0 || bet > coins) return -1;
		long payout = Math.round(bet * multiplier);
		coins += payout - bet;
		wagered += bet;
		won += payout;
		return payout;
	}
}
