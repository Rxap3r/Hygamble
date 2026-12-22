package dev.hygamble.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hygamble.core.Config;
import dev.hygamble.core.CustomDrop;
import dev.hygamble.core.PurseMeter;
import dev.hygamble.core.DiceKind;
import dev.hygamble.core.DropEvent;
import dev.hygamble.core.DropParser;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Optional;
import java.util.Random;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class HygambleClient implements ClientModInitializer {
	public static final String ID = "hygamble";
	public static final Logger LOGGER = LoggerFactory.getLogger("Hygamble");
	public static final Random RANDOM = new Random();
	private static final Path CONFIG_FILE = FabricLoader.getInstance().getConfigDir().resolve("hygamble.json");
	private static final SpinHud HUD = new SpinHud();
	private static final PurseMeter PURSE = new PurseMeter((kind, coins) -> {
		if (config().learnRollCost(kind, coins)) markDirty();
	});

	private static Config config = new Config();
	private static KeyMapping key;
	private static boolean dirty;
	private static int ticks;
	private static boolean inDanger;
	/** Set while a held-back message is put into chat, so it is not caught a second time. */
	private static boolean replaying;

	@Override
	public void onInitializeClient() {
		reload();

		Identifier id = Identifier.fromNamespaceAndPath(ID, "main");
		key = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.hygamble.open",
				InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, KeyMapping.Category.register(id)));

		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, id,
				(graphics, delta) -> HUD.extract(graphics));
		ClientReceiveMessageEvents.ALLOW_GAME.register(HygambleClient::onMessage);
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, context) -> HygambleCommand.register(dispatcher));
		ActivityTracker.register();
		DungeonCards.register();

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (key.consumeClick()) {
				if (!HUD.skip()) openCasino();
			}
			HUD.tick();
			if (ticks % 5 == 0 && active()) {
				PriceLoader.refresh();
				long coins = PurseWatch.read(client.level);
				if (coins >= 0) PURSE.purse(coins, Util.getMillis());
			}
			watchHealth(client.player);
			// Batch writes; the collection and balance can change often.
			if (++ticks % 200 == 0) saveIfDirty();
		});
		ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> client.execute(() -> {
			HUD.clear();
			PURSE.reset();
			saveIfDirty();
		}));
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> saveIfDirty());
	}

	private static boolean onMessage(Component message, boolean overlay) {
		if (overlay || replaying || !active()) return true;

		String text = message.getString();
		ActivityTracker.onChat(DropParser.clean(text));

		String name = Minecraft.getInstance().getUser().getName();
		Optional<DropEvent> event = DropParser.parse(text, name, config.triggers());
		if (event.isEmpty()) {
			DropParser.unrecognised(text, name).filter(config::noteUnrecognised).ifPresent(line -> markDirty());
		}
		if (event.isPresent() && event.get().hasItem()) {
			String item = event.get().item();
			if (config.see(item)) markDirty();
			event = Optional.of(event.get().with(config.mode(item)));
		}
		if (event.isEmpty()) return true;
		if (event.get().kind() == DropEvent.Kind.DICE) PURSE.rolled(DiceKind.of(event.get().item()), Util.getMillis());
		if (!config.wants(event.get())) {
			String note = SpinHud.note(event.get());
			countRoll(event.get());
			// After the message itself, which shows up once this returns.
			if (note != null) Minecraft.getInstance().schedule(() -> show(Component.literal("[Hygamble] " + note + ".").withColor(0xFFAA00)));
			return true;
		}

		// When too many are waiting the message simply shows up as usual.
		if (HUD.enqueue(event.get(), message, PriceLoader.of(event.get(), nameColor(message, event.get().item())))) return false;
		countRoll(event.get());
		return true;
	}

	/** Colour of an item's name in a message, given as a style or as an old formatting code, or white. */
	private static int nameColor(Component message, String item) {
		return message.visit((style, part) -> {
			int at = part.indexOf(item);
			if (at < 0) return Optional.empty();
			for (int i = part.lastIndexOf('§', at); i >= 0; i = part.lastIndexOf('§', i - 1)) {
				var format = i + 1 < part.length() ? net.minecraft.ChatFormatting.getByCode(part.charAt(i + 1)) : null;
				var color = format == null ? null : net.minecraft.network.chat.TextColor.fromLegacyFormat(format);
				if (color != null) return Optional.of(color.getValue());
			}
			return Optional.ofNullable(style.getColor()).map(net.minecraft.network.chat.TextColor::getValue);
		}, net.minecraft.network.chat.Style.EMPTY).orElse(0xFFFFFF);
	}

	/** Called when the result can be seen, so that the dice statistics cannot spoil a running roll either. */
	private static void countRoll(DropEvent event) {
		if (event.kind() != DropEvent.Kind.DICE) return;
		config.countRoll(event);
		PriceLoader.priceDice();
		markDirty();
	}

	/** Whether the mod should react to the world: on SkyBlock, or anywhere if so configured. */
	public static boolean active() {
		Minecraft client = Minecraft.getInstance();
		if (client.level == null || client.player == null) return false;
		if (!config.onlyOnSkyblock) return true;
		Objective sidebar = client.level.getScoreboard().getDisplayObjective(DisplaySlot.SIDEBAR);
		return sidebar != null && DropParser.clean(sidebar.getDisplayName().getString()).startsWith("SKYBLOCK");
	}

	public static void rollCustomDrops(CustomDrop.Source source) {
		if (!config.customDropsEnabled || !active()) return;
		for (CustomDrop drop : config.customDrops) {
			if (drop.roll(source, RANDOM)) {
				drop.found++;
				markDirty();
				announceCustomDrop(drop);
			}
		}
	}

	public static void announceCustomDrop(CustomDrop drop) {
		Component message = Component.literal("[Hygamble] ").withColor(0xFFAA00)
				.append(Component.literal("CUSTOM DROP! ").withColor(0xFF55FF))
				.append(Component.literal(drop.name).withColor(drop.color))
				.append(Component.literal(" (1 in " + drop.oneIn + ", found " + drop.found + ")").withColor(0xAAAAAA));
		if (!HUD.enqueue(drop.event(), message, 0)) show(message);
	}

	/** Called when a real drop is shown, not before, so the recent drops page cannot spoil a running spin. */
	static void remember(DropEvent event) {
		countRoll(event);
		config.realSpins++;
		config.remember(event, System.currentTimeMillis());
		markDirty();
	}

	/** Prints a message locally. Nothing is ever sent to the server. */
	public static void show(Component message) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null) {
			LOGGER.info("Missed chat message: {}", message.getString());
			return;
		}
		replaying = true;
		try {
			client.player.sendSystemMessage(message);
		} finally {
			replaying = false;
		}
	}

	/** Below this share of health the HUD comes back, so focus mode cannot get you killed. */
	private static final float DANGER = 0.4F;

	/** Whether only the spin should be on screen right now. */
	public static boolean focused() {
		return config.focus && !config.small && HUD.busy() && !inDanger;
	}

	private static void watchHealth(LocalPlayer player) {
		// Stays set until all spins are over, so healing a little does not make the HUD flicker.
		if (player == null || !HUD.busy()) inDanger = false;
		if (player != null && player.getHealth() <= player.getMaxHealth() * DANGER) inDanger = true;
	}

	/** Whether reward jingles from the server should stay quiet. */
	public static boolean muting() {
		return (config.focus || config.small) && HUD.secret();
	}

	public static SpinHud hud() {
		return HUD;
	}

	/** The key that opens the menu and skips animations. G is only the default. */
	public static KeyMapping key() {
		return key;
	}

	/** Stored by Minecraft together with all other keys, so it can be changed in both places. */
	static void changeKey(InputConstants.Key next) {
		key.setKey(next);
		KeyMapping.resetMapping();
		Minecraft.getInstance().options.save();
	}

	public static void openCasino() {
		Icons.clear();
		Minecraft.getInstance().gui.setScreen(new CasinoScreen());
	}

	public static Config config() {
		return config;
	}

	public static void markDirty() {
		dirty = true;
	}

	public static boolean reload() {
		try {
			config = Config.load(CONFIG_FILE);
			dirty = false;
			return true;
		} catch (IOException e) {
			LOGGER.error("Could not read {}, keeping the current settings", CONFIG_FILE, e);
			return false;
		}
	}

	public static void saveIfDirty() {
		if (!dirty) return;
		try {
			config.save(CONFIG_FILE);
			dirty = false;
		} catch (IOException e) {
			LOGGER.error("Could not save {}", CONFIG_FILE, e);
		}
	}
}
