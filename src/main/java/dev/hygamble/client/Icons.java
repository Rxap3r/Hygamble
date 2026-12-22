package dev.hygamble.client;

import com.mojang.blaze3d.platform.NativeImage;
import dev.hygamble.core.Catalog;
import dev.hygamble.pixel.Color;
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
			{"necron's handle", "stick"}, {"judgement core", "nether_star"}, {"warden heart", "heart_of_the_sea"},
			{"overflux", "end_crystal"}, {"scythe blade", "diamond_hoe"}, {"mosquito", "spider_eye"},
			{"shredded", "prismarine_shard"}, {"beheaded", "bone"}, {"null atom", "ender_eye"},
			{"viscera", "beef"}, {"foul flesh", "rotten_flesh"}, {"catalyst", "ghast_tear"},
			{"ender dragon", "dragon_breath"}, {"yeti", "snowball"}, {"scatha", "string"}, {"tarantula", "spider_eye"},
			{"hound", "bone"}, {"enderman", "ender_pearl"}, {"squid", "ink_sac"}, {"silverfish", "iron_nugget"},
			{"griffin", "feather"}, {"recomb", "clock_00"}, {"cropie", "wheat"}, {"squash", "pumpkin_pie"},
			{"fermento", "fermented_spider_eye"}, {"lily pad", "lily_pad"}, {"rolled a", "blaze_powder"},
			{"golden rat", "gold_nugget"}, {"pebble", "flint"}, {"ticket", "paper"},
			{"exp bottle", "experience_bottle"}, {"book", "enchanted_book"}, {"rune", "amethyst_shard"},
			{"coin", "gold_nugget"}, {"handle", "stick"}, {"heart", "heart_of_the_sea"}, {"core", "nether_star"},
			{"sword", "diamond_sword"}, {"blade", "iron_sword"}, {"bow", "bow"}, {"helmet", "diamond_helmet"},
			{"chestplate", "diamond_chestplate"}, {"leggings", "diamond_leggings"}, {"boots", "diamond_boots"},
			{"fragment", "prismarine_shard"}, {"shard", "echo_shard"}, {"scroll", "paper"}, {"egg", "egg"},
			{"gem", "emerald"}, {"crystal", "amethyst_shard"}, {"ring", "gold_nugget"}, {"feather", "feather"}};

	private static final Map<String, Sprite> CACHE = new ConcurrentHashMap<>();

	private Icons() {
	}

	public static Sprite get(String name) {
		return CACHE.computeIfAbsent(name, Icons::find);
	}

	/** Forget everything, so a changed resource pack is picked up. */
	static void clear() {
		CACHE.clear();
	}

	private static Sprite find(String name) {
		if (name.endsWith(" Dye")) return Sprite.dye(Catalog.dyeColor(name));

		String lower = name.toLowerCase(Locale.ROOT);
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
