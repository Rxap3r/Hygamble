package dev.hygamble.client;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.hygamble.core.Config;
import dev.hygamble.core.CustomDrop;
import dev.hygamble.core.DiceKind;
import dev.hygamble.core.DropEvent;
import dev.hygamble.core.DropParser;
import dev.hygamble.core.ItemMode;
import dev.hygamble.core.TestDrops;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

final class HygambleCommand {
	private static final int MAX_SUGGESTIONS = 50;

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
						.then(test("slots", () -> TestDrops.slots(HygambleClient.RANDOM), TestDrops::slots))
						.then(test("reel", () -> TestDrops.reel(HygambleClient.RANDOM), TestDrops::reel))
						.then(test("pet", () -> TestDrops.pet(HygambleClient.RANDOM), TestDrops::pet))
						.then(test("dye", () -> TestDrops.dye(player(), HygambleClient.RANDOM), item -> TestDrops.dye(player(), item)))
						.then(dice("dice", DiceKind.ARCHFIEND))
						.then(dice("highclassdice", DiceKind.HIGH_CLASS))
						.then(literal("dungeon").executes(c -> dungeon(TestDrops.dungeon(HygambleClient.RANDOM)))
								.then(literal("empty").executes(c -> dungeon(null)))
								.then(item(c -> dungeon(typed(c))))))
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

	/** A random drop, or the item typed after it. */
	private static LiteralArgumentBuilder<FabricClientCommandSource> test(String name, Supplier<TestDrops.Line> random,
			Function<String, TestDrops.Line> chosen) {
		return literal(name).executes(c -> play(random.get(), name)).then(item(c -> play(chosen.apply(typed(c)), name)));
	}

	private static RequiredArgumentBuilder<FabricClientCommandSource, String> item(Command<FabricClientCommandSource> command) {
		return argument("item", StringArgumentType.greedyString()).suggests((c, builder) -> {
			ItemLooks.search(builder.getRemaining(), MAX_SUGGESTIONS).forEach(builder::suggest);
			return builder.buildFuture();
		}).executes(command);
	}

	/** The typed item, spelled as on SkyBlock if it is known. */
	private static String typed(CommandContext<FabricClientCommandSource> context) {
		String name = StringArgumentType.getString(context, "item").strip();
		return ItemLooks.search(name, 1).stream().filter(name::equalsIgnoreCase).findFirst().orElse(name);
	}

	/** Rolls any number, or the one that is given. */
	private static LiteralArgumentBuilder<FabricClientCommandSource> dice(String name, DiceKind kind) {
		return literal(name).executes(c -> play(TestDrops.dice(kind, 1 + HygambleClient.RANDOM.nextInt(6)), name))
				.then(argument("number", IntegerArgumentType.integer(1, 7))
						.executes(c -> play(TestDrops.dice(kind, IntegerArgumentType.getInteger(c, "number")), name)));
	}

	private static int play(TestDrops.Line line, String kind) {
		PriceLoader.refresh();
		DropEvent event = DropParser.parse(line.text(), player(), List.of()).orElseThrow();
		// A dye would take the slot machine by itself.
		if (kind.equals("reel")) event = event.with(ItemMode.REEL);
		HygambleClient.hud().preview(event, Component.literal("[Hygamble test] " + line.text()).withColor(event.color()),
				PriceLoader.of(event, line.color()));
		return 1;
	}

	private static String player() {
		return Minecraft.getInstance().getUser().getName();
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
