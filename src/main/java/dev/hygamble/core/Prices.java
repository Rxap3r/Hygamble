package dev.hygamble.core;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** What items are worth: the Bazaar's instant-sell price, or else the lowest BIN in the Auction House, averaged over a
 * day. The current lowest BIN alone is often far off, when someone sells too cheap or only overpriced ones are left. */
public final class Prices {
	public static final Prices NONE = new Prices();
	/** Colours of common to mythic. */
	private static final List<Integer> RARITIES = List.of(0xFFFFFF, 0x55FF55, 0x5555FF, 0xAA00AA, 0xFFAA00, 0xFF55FF);
	private static final List<String> RARITY_NAMES = List.of("COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY", "MYTHIC");
	private static final Pattern AMOUNT = Pattern.compile("^([\\d,]+)x\\s+.+|^.+\\s+x([\\d,]+)$");
	private static final Pattern COINS = Pattern.compile("^([\\d,]+) Coins$");
	private static final Pattern LEVEL = Pattern.compile("^(.+) ([IVX]+)$");
	private static final List<String> ROMAN = List.of("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X");

	private final Map<String, Double> bazaar = new HashMap<>();
	private final Map<String, Double> auctions = new HashMap<>();

	private Prices() {
	}

	/**
	 * @param bazaar answer of Hypixel's Bazaar API
	 * @param average lowest BIN by item id, averaged over a day
	 * @param lowest the current ones, for items without an average
	 * @throws RuntimeException if one of them is not what it should be
	 */
	public static Prices parse(String bazaar, String average, String lowest) {
		Prices prices = new Prices();
		for (Map.Entry<String, JsonElement> product : JsonParser.parseString(bazaar).getAsJsonObject().getAsJsonObject("products").entrySet()) {
			JsonObject status = product.getValue().getAsJsonObject().getAsJsonObject("quick_status");
			if (status != null && status.has("sellPrice")) prices.bazaar.put(product.getKey(), status.get("sellPrice").getAsDouble());
		}
		for (String list : List.of(lowest, average)) {
			for (Map.Entry<String, JsonElement> item : JsonParser.parseString(list).getAsJsonObject().entrySet()) {
				prices.auctions.put(item.getKey(), item.getValue().getAsDouble());
			}
		}
		return prices;
	}

	public int size() {
		return bazaar.size() + auctions.size();
	}

	/** The place of a name's colour among the rarities, or -1. */
	public static int rarity(int color) {
		return RARITIES.indexOf(color);
	}

	/**
	 * @param look what is known about the item, or null
	 * @param rarity for pets, whose price depends on it, otherwise -1
	 * @return coins for the whole stack, or 0 if unknown
	 */
	public long of(String item, ItemTable.Look look, int rarity) {
		Matcher coins = COINS.matcher(item);
		if (coins.matches()) return number(coins.group(1));
		if (look == null) return 0;
		Matcher amount = AMOUNT.matcher(item);
		long count = !amount.matches() ? 1 : number(amount.group(1) != null ? amount.group(1) : amount.group(2));
		return Math.round(single(Config.itemName(item), look, rarity) * count);
	}

	private double single(String name, ItemTable.Look look, int rarity) {
		Matcher level = LEVEL.matcher(name);
		int number = level.matches() ? ROMAN.indexOf(level.group(2)) + 1 : 0;
		if (look.id().equals("ENCHANTED_BOOK")) {
			if (number == 0) return 0;
			String id = level.group(1).toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9 ]", "").replace(' ', '_');
			return first(bazaar.get("ENCHANTMENT_" + id + "_" + number), bazaar.get("ENCHANTMENT_ULTIMATE_" + id + "_" + number));
		}
		if (rarity >= 0) return first(auctions.get("LVL_1_" + RARITY_NAMES.get(rarity) + "_" + look.id()));
		// Runes are sold by level.
		return first(bazaar.get(look.id()), auctions.get(look.id()), auctions.get(look.id() + "_" + Math.max(1, number)));
	}

	private static double first(Double... prices) {
		for (Double price : prices) if (price != null && price > 0) return price;
		return 0;
	}

	private static long number(String text) {
		try {
			return Long.parseLong(text.replace(",", ""));
		} catch (NumberFormatException e) {
			return 0;
		}
	}
}
