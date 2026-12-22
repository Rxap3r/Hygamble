package dev.hygamble.client;

import com.mojang.blaze3d.platform.NativeImage;
import dev.hygamble.core.Catalog;
import dev.hygamble.pixel.Color;
import dev.hygamble.pixel.Letters;
import dev.hygamble.pixel.Sprite;
import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;

/** Finds a picture for a SkyBlock item by name, using the textures of the active resource packs. Safe from any thread. */
public final class Icons {
	private static final String FALLBACK = "nether_star";

	/** Items whose name does not match a vanilla texture. The first key contained in the name wins. */
	private static final String[][] KEYWORDS = {
			{"necron's handle", "stick"}, {"implosion", "fire_charge"},
			{"shadow warp", "ender_pearl"}, {"wither shield", "netherite_ingot"}, {"claymore", "netherite_sword"},
			{"giant's sword", "iron_sword"}, {"shadow fury", "diamond_sword"}, {"master star", "nether_star"},
			{"precursor eye", "ender_eye"}, {"spirit wing", "feather"}, {"last breath", "bow"}, {"warped stone", "flint"},
			{"thunderlord", "enchanted_book"}, {"one for all", "enchanted_book"}, {"soul eater", "enchanted_book"},
			{"judgement core", "nether_star"}, {"warden heart", "heart_of_the_sea"},
			{"overflux", "end_crystal"}, {"scythe blade", "diamond_hoe"}, {"mosquito", "spider_eye"},
			{"shredded", "prismarine_shard"}, {"beheaded", "bone"}, {"null atom", "ender_eye"},
			{"viscera", "beef"}, {"foul flesh", "rotten_flesh"}, {"revenant flesh", "rotten_flesh"},
			{"tarantula web", "cobweb"}, {"wolf tooth", "ghast_tear"}, {"hamster wheel", "oak_trapdoor"},
			{"null sphere", "firework_star"}, {"derelict ashe", "gunpowder"}, {"catalyst", "ghast_tear"},
			{"ender dragon", "dragon_breath"}, {"yeti", "snowball"}, {"scatha", "string"}, {"tarantula", "spider_eye"},
			{"hound", "bone"}, {"enderman", "ender_pearl"}, {"squid", "ink_sac"}, {"silverfish", "iron_nugget"},
			{"griffin", "feather"}, {"recomb", "clock_00"}, {"cropie", "wheat"}, {"squash", "pumpkin_pie"},
			{"fermento", "fermented_spider_eye"}, {"lily pad", "lily_pad"}, {"rolled a", "blaze_powder"},
			{"golden rat", "gold_nugget"}, {"pebble", "flint"}, {"ticket", "paper"},
			{"exp bottle", "experience_bottle"}, {"book", "enchanted_book"}, {"rune", "amethyst_shard"},
			{"antique remedies", "suspicious_stew"}, {"crown", "golden_helmet"}, {"daedalus", "blaze_rod"},
			{"shelmet", "turtle_helmet"}, {"artifact upgrader", "end_crystal"}, {"swatter", "golden_shovel"},
			{"chalice", "redstone"}, {"minos relic", "totem_of_undying"}, {"plasma", "glowstone_dust"},
			{"espresso", "cocoa_beans"}, {"sorrow", "ghast_tear"}, {"transmission tuner", "comparator"},
			{"volta", "copper_ingot"}, {"wisp", "water_bucket"}, {"wasp", "honeycomb"}, {"souvenir", "nautilus_shell"},
			{"t-shirt", "leather_chestplate"}, {"master skull", "skull_banner_pattern"}, {"wither helmet", "netherite_helmet"},
			{"wither chestplate", "netherite_chestplate"}, {"wither leggings", "netherite_leggings"},
			{"wither boots", "netherite_boots"}, {"coin", "gold_nugget"}, {"handle", "stick"}, {"heart", "heart_of_the_sea"}, {"core", "nether_star"},
			{"sword", "diamond_sword"}, {"blade", "iron_sword"}, {"bow", "bow"}, {"helmet", "diamond_helmet"},
			{"chestplate", "diamond_chestplate"}, {"leggings", "diamond_leggings"}, {"boots", "diamond_boots"},
			{"fragment", "prismarine_shard"}, {"shard", "echo_shard"}, {"scroll", "paper"}, {"egg", "egg"},
			{"gem", "emerald"}, {"crystal", "amethyst_shard"}, {"ring", "gold_nugget"}, {"feather", "feather"}};

	private static final Map<String, Sprite> CACHE = new ConcurrentHashMap<>();

	private static volatile Letters letters;

	private Icons() {
	}

	public static Sprite get(String name) {
		return CACHE.computeIfAbsent(name, Icons::find);
	}

	/** Forget everything, so a changed resource pack is picked up. */
	static void clear() {
		CACHE.clear();
		letters = null;
	}

	private static Sprite find(String name) {
		if (name.endsWith(" Dye")) return Sprite.dye(Catalog.dyeColor(name));

		String lower = name.toLowerCase(Locale.ROOT);
		if (lower.endsWith(" dice") || lower.startsWith("rolled a ")) {
			return Sprite.die(lower.startsWith("high") ? 0x8D43E0 : lower.startsWith("sinful") ? 0x3E8E6A : 0xC8202F);
		}
		for (String[] keyword : KEYWORDS) {
			// Known SkyBlock names come before a chance match with a vanilla texture.
			if (!lower.contains(keyword[0])) continue;
			Sprite sprite = load(keyword[1]);
			if (sprite != null) return sprite;
		}

		String path = lower.replaceAll("^[\\d,]+x? ", "").replace("enchanted ", "").replaceAll("[^a-z0-9 ]", "")
				.strip().replace(' ', '_');
		Sprite sprite = path.isEmpty() ? null : load(path);
		if (sprite == null) sprite = load(FALLBACK);
		return sprite != null ? sprite : Sprite.COIN;
	}

	/** The letters of the active resource packs, or null if they cannot be read. */
	static Letters letters() {
		if (letters != null) return letters;
		Optional<Resource> resource = Minecraft.getInstance().getResourceManager()
				.getResource(Identifier.withDefaultNamespace("textures/font/ascii.png"));
		if (resource.isEmpty()) return null;
		try (InputStream in = resource.get().open(); NativeImage image = NativeImage.read(in)) {
			int[] sheet = new int[128 * 128];
			for (int i = 0; i < sheet.length; i++) {
				sheet[i] = image.getPixel((i % 128 * 2 + 1) * image.getWidth() / 256, (i / 128 * 2 + 1) * image.getHeight() / 256);
			}
			letters = new Letters(sheet);
		} catch (IOException e) {
			HygambleClient.LOGGER.warn("Could not read the font", e);
		}
		return letters;
	}

	private static Sprite load(String texture) {
		for (String folder : new String[] {"item", "block"}) {
			Optional<Resource> resource = Minecraft.getInstance().getResourceManager()
					.getResource(Identifier.withDefaultNamespace("textures/" + folder + "/" + texture + ".png"));
			if (resource.isEmpty()) continue;
			try (InputStream in = resource.get().open(); NativeImage image = NativeImage.read(in)) {
				return sample(image);
			} catch (IOException e) {
				HygambleClient.LOGGER.warn("Could not read the texture of {}", texture, e);
			}
		}
		return null;
	}

	/** Shrinks high-resolution packs to 16x16 and takes the first frame of animated textures. */
	private static Sprite sample(NativeImage image) {
		int size = Math.min(image.getWidth(), image.getHeight());
		int[] pixels = new int[Sprite.SIZE * Sprite.SIZE];
		for (int i = 0; i < pixels.length; i++) {
			int x = (i % Sprite.SIZE * 2 + 1) * size / (Sprite.SIZE * 2);
			int y = (i / Sprite.SIZE * 2 + 1) * size / (Sprite.SIZE * 2);
			int color = image.getPixel(x, y);
			pixels[i] = color >>> 24 < 40 ? 0 : Color.opaque(color & 0xFFFFFF);
		}
		return new Sprite(pixels);
	}
}
