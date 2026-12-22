package dev.hygamble.client;

import com.google.common.collect.ImmutableMultimap;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import com.mojang.blaze3d.platform.NativeImage;
import dev.hygamble.core.ItemTable;
import dev.hygamble.core.ItemTable.Look;
import dev.hygamble.pixel.Sprite;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ResolvableProfile;

/** Builds SkyBlock items the way the server sends them, so that the game and its resource packs decide how they look. */
final class ItemLooks {
	private static final ItemTable TABLE = load();
	private static final Map<String, Optional<ItemStack>> STACKS = new ConcurrentHashMap<>();

	private ItemLooks() {
	}

	private static ItemTable load() {
		try (InputStream in = ItemLooks.class.getResourceAsStream("/assets/hygamble/skyblock_items.tsv")) {
			if (in != null) return ItemTable.read(in);
			HygambleClient.LOGGER.error("The list of item pictures is missing");
		} catch (IOException e) {
			HygambleClient.LOGGER.error("Could not read the list of item pictures", e);
		}
		return new ItemTable();
	}

	static void clear() {
		STACKS.clear();
	}

	static List<String> search(String text, int limit) {
		return TABLE.search(text, limit);
	}

	static Optional<Look> look(String name) {
		return TABLE.find(name);
	}

	/** The item itself, or nothing if it is unknown or no resource pack has its model. */
	static Optional<ItemStack> stack(String name) {
		return STACKS.computeIfAbsent(name, n -> TABLE.find(n).map(ItemLooks::build)
				.filter(s -> s.has(DataComponents.PROFILE) || texture(s).isPresent()));
	}

	private static ItemStack build(Look look) {
		ItemStack stack = new ItemStack(Items.PAPER);
		stack.set(DataComponents.ITEM_MODEL, Identifier.parse(look.model()));
		CompoundTag tag = new CompoundTag();
		tag.putString("id", look.id());
		stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
		// Only plain heads show their skin. Other models can carry one that is never seen.
		if (look.model().equals("minecraft:player_head") && !look.skin().isEmpty()) {
			stack.set(DataComponents.PROFILE, ResolvableProfile.createResolved(profile(look.skin())));
		}
		return stack;
	}

	private static GameProfile profile(String skin) {
		String json = "{\"textures\":{\"SKIN\":{\"url\":\"http://textures.minecraft.net/texture/" + skin + "\"}}}";
		String value = Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
		return new GameProfile(UUID.nameUUIDFromBytes(skin.getBytes(StandardCharsets.UTF_8)), "",
				new PropertyMap(ImmutableMultimap.of("textures", new Property("textures", value))));
	}

	/** The picture of a flat item, as a path below "textures". */
	static Optional<Identifier> texture(ItemStack stack) {
		Minecraft client = Minecraft.getInstance();
		ItemStackRenderState state = new ItemStackRenderState();
		client.getItemModelResolver().updateForTopItem(state, stack, ItemDisplayContext.GUI, client.level, null, 0);
		if (state.isEmpty()) return Optional.empty();
		var material = state.pickParticleMaterial(RandomSource.create(0));
		if (material == null) return Optional.empty();
		Identifier name = material.sprite().contents().name();
		return name.equals(MissingTextureAtlasSprite.getLocation()) ? Optional.empty() : Optional.of(name);
	}

	/** Hands over the picture of a head once its skin is there. The game downloads and keeps skins by itself. */
	static void head(ItemStack stack, Consumer<Sprite> ready) {
		Minecraft client = Minecraft.getInstance();
		client.getSkinManager().get(stack.get(DataComponents.PROFILE).partialProfile()).thenAcceptAsync(found -> found.ifPresent(skin -> {
			// Without a connection the game falls back to one of its own skins, which is no picture of the item.
			if (!(client.getTextureManager().getTexture(skin.body().texturePath()) instanceof DynamicTexture texture)) return;
			NativeImage image = texture.getPixels();
			if (image == null || image.getWidth() < Sprite.SKIN || image.getHeight() < Sprite.SKIN) return;
			int[] pixels = new int[Sprite.SKIN * Sprite.SKIN];
			for (int i = 0; i < pixels.length; i++) pixels[i] = image.getPixel(i % Sprite.SKIN, i / Sprite.SKIN);
			ready.accept(Sprite.head(pixels));
		}), client).exceptionally(e -> {
			HygambleClient.LOGGER.warn("Could not load the skin of an item", e);
			return null;
		});
	}
}
