package dev.hygamble.client;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.hygamble.core.Config;
import dev.hygamble.core.CustomDrop;
import dev.hygamble.core.DropEvent;
import dev.hygamble.core.DropParser;
import dev.hygamble.core.ItemMode;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

final class HygambleCommand {
	private HygambleCommand() {
	}

	static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
		LiteralArgumentBuilder<FabricClientCommandSource> add = literal("add");
		for (CustomDrop.Source source : CustomDrop.Source.values()) {
			add.then(literal(source.name().toLowerCase(Locale.ROOT))
					.then(argument("oneIn", IntegerArgumentType.integer(1))
							.then(argument("name", StringArgumentType.greedyString()).executes(c -> {
								CustomDrop drop = new CustomDrop(StringArgumentType.getString(c, "name").strip(), source,
										IntegerArgumentType.getInteger(c, "oneIn"), 0xFF55FF);
								config().customDrops.add(drop);
								HygambleClient.markDirty();
								return say(c.getSource(), "Added " + drop.name + " (1 in " + drop.oneIn + ")");
							}))));
		}

		dispatcher.register(literal("hygamble")
				.executes(c -> {
					// The chat screen closes after the command returns and would close ours with it.
					Minecraft.getInstance().schedule(HygambleClient::openCasino);
					return 1;
				})
				.then(literal("stats").executes(c -> {
					Config config = config();
					return say(c.getSource(), String.format("Real drops spun: %,d | Play coins: %,d | Wagered: %,d | Won: %,d",
							config.realSpins, config.coins, config.wagered, config.won));
				}))
				.then(literal("reload").executes(c -> {
					return say(c.getSource(), HygambleClient.reload() ? "Config reloaded" : "Config is invalid, see the log");
				}))
				.then(literal("test")
						.then(test("slots", "PRAY TO RNGESUS DROP! (Warden Heart) (+300 ✯ Magic Find)"))
						.then(test("reel", "VERY RARE DROP! (Revenant Viscera) (+300 ✯ Magic Find)"))
						.then(test("pet", "PET DROP! Baby Yeti (+300 ✯ Magic Find)"))
						.then(test("dye", "WOW! %s found a Necron Dye!"))
						.then(test("dice", "Your Archfiend Dice rolled a 5! Bonus: +90❤"))
						.then(test("highclassdice", "Your High Class Archfiend Dice rolled a 6! Bonus: +300❤"))
						.then(literal("dungeon").executes(c -> dungeon("Necron's Handle"))
								.then(literal("empty").executes(c -> dungeon(null)))))
				.then(items())
				.then(literal("custom")
						.then(literal("list").executes(c -> {
							for (CustomDrop drop : config().customDrops) {
								say(c.getSource(), String.format("%s: 1 in %,d per %s, found %,d", drop.name, drop.oneIn,
										drop.source.name().toLowerCase(Locale.ROOT), drop.found));
							}
							return 1;
						}))
						.then(style("slots", true))
						.then(style("reel", false))
						.then(literal("remove").then(argument("name", StringArgumentType.greedyString())
								.suggests(HygambleCommand::suggestDrops)
								.executes(c -> {
									String name = StringArgumentType.getString(c, "name").strip();
									boolean removed = config().customDrops.removeIf(d -> d.name.equalsIgnoreCase(name));
									if (removed) HygambleClient.markDirty();
									return say(c.getSource(), removed ? "Removed " + name : "No custom drop called " + name);
								})))
						.then(add)));
	}

	private static LiteralArgumentBuilder<FabricClientCommandSource> items() {
		LiteralArgumentBuilder<FabricClientCommandSource> item = literal("item");
		for (ItemMode mode : ItemMode.values()) {
			item.then(literal(mode.name().toLowerCase(Locale.ROOT)).then(argument("name", StringArgumentType.greedyString())
					.suggests((c, builder) -> {
						config().items(builder.getRemaining()).forEach(builder::suggest);
						return builder.buildFuture();
					})
					.executes(c -> {
						String name = StringArgumentType.getString(c, "name").strip();
						config().see(name);
						config().setMode(name, mode);
						HygambleClient.markDirty();
						return say(c.getSource(), name + ": " + mode.title);
					})));
		}
		return item;
	}

	private static LiteralArgumentBuilder<FabricClientCommandSource> style(String name, boolean slots) {
		return literal(name).then(argument("name", StringArgumentType.greedyString()).suggests(HygambleCommand::suggestDrops)
				.executes(c -> {
					String drop = StringArgumentType.getString(c, "name").strip();
					boolean known = false;
					for (CustomDrop custom : config().customDrops) {
						if (!custom.name.equalsIgnoreCase(drop)) continue;
						custom.slots = slots;
						known = true;
					}
					if (known) HygambleClient.markDirty();
					return say(c.getSource(), known ? drop + " now uses the " + (slots ? "slot machine" : "reel")
							: "No custom drop called " + drop);
				}));
	}

	private static CompletableFuture<Suggestions> suggestDrops(CommandContext<FabricClientCommandSource> context,
			SuggestionsBuilder builder) {
		String typed = builder.getRemainingLowerCase();
		config().customDrops.stream().map(d -> d.name)
				.filter(n -> n.toLowerCase(Locale.ROOT).startsWith(typed)).forEach(builder::suggest);
		return builder.buildFuture();
	}

	private static int dungeon(String prize) {
		// As with the menu: only after the chat screen has closed.
		Minecraft.getInstance().schedule(() -> DungeonCards.preview(prize));
		return 1;
	}

	private static LiteralArgumentBuilder<FabricClientCommandSource> test(String name, String template) {
		return literal(name).executes(c -> {
			String player = Minecraft.getInstance().getUser().getName();
			String line = template.replace("%s", player);
			DropEvent event = DropParser.parse(line, player, List.of()).orElseThrow();
			HygambleClient.hud().preview(event, Component.literal("[Hygamble test] " + line).withColor(event.color()));
			return 1;
		});
	}

	private static Config config() {
		return HygambleClient.config();
	}

	private static int say(FabricClientCommandSource source, String text) {
		source.sendFeedback(Component.literal("[Hygamble] ").withColor(0xFFAA00)
				.append(Component.literal(text).withColor(0xFFFFFF)));
		return 1;
	}
}
