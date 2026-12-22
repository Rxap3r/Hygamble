package dev.hygamble.core;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * How SkyBlock items look, by name. SkyBlock tells the game which item model to draw, whatever the item is
 * underneath (mostly paper), and gives heads a skin of their own.
 */
public final class ItemTable {
	/**
	 * @param id SkyBlock's own id, which some resource packs go by
	 * @param model item model, such as "minecraft:stick"
	 * @param skin name of the skin on Mojang's texture server, or empty if it is not a head
	 */
	public record Look(String id, String model, String skin) {
	}

	private final List<String> names = new ArrayList<>();
	private final Map<String, Look> byName = new HashMap<>();
	private final Map<String, Look> byId = new HashMap<>();

	/** Lines of name, id, model and skin, separated by tabs. The skin can be left out. */
	public static ItemTable read(InputStream in) throws IOException {
		ItemTable table = new ItemTable();
		try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
			for (String line; (line = reader.readLine()) != null; ) {
				String[] parts = line.split("\t");
				if (parts.length < 3) continue;
				Look look = new Look(parts[1], parts[2].contains(":") ? parts[2] : "minecraft:" + parts[2],
						parts.length > 3 ? parts[3] : "");
				table.names.add(parts[0]);
				table.byName.put(parts[0].toLowerCase(Locale.ROOT), look);
				table.byId.putIfAbsent(parts[1], look);
			}
		}
		return table;
	}

	/** Names that contain the text, whatever its case, those that begin with it first. */
	public List<String> search(String text, int limit) {
		String typed = text.strip().toLowerCase(Locale.ROOT);
		return names.stream().filter(n -> n.toLowerCase(Locale.ROOT).contains(typed))
				.sorted(Comparator.comparing((String n) -> !n.toLowerCase(Locale.ROOT).startsWith(typed))
						.thenComparingInt(String::length).thenComparing(Comparator.naturalOrder()))
				.limit(limit).toList();
	}

	public Optional<Look> find(String item) {
		String name = Config.itemName(item).toLowerCase(Locale.ROOT).replaceAll("^[^\\p{L}\\d]+", "");
		Look look = byName.get(name);
		// Runes and the like come with a level: "Snake Rune I".
		if (look == null) look = byName.get(name.replaceFirst(" [ivx]+$", ""));
		// Some items have been renamed, but their id stays the same.
		if (look == null) look = byId.get(name.replaceAll("[^a-z0-9 ]", "").strip().replace(' ', '_').toUpperCase(Locale.ROOT));
		if (look == null && name.matches(".+ [ivx]+")) look = new Look("ENCHANTED_BOOK", "minecraft:enchanted_book", "");
		return Optional.ofNullable(look);
	}
}
