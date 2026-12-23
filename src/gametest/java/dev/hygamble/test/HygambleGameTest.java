package dev.hygamble.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hygamble.client.CasinoScreen;
import dev.hygamble.client.DungeonCards;
import dev.hygamble.client.HygambleClient;
import dev.hygamble.client.PriceLoader;
import dev.hygamble.client.Icons;
import dev.hygamble.core.Config;
import dev.hygamble.core.CustomDrop;
import dev.hygamble.core.DiceKind;
import dev.hygamble.core.DiceLog;
import dev.hygamble.core.CardSpin;
import dev.hygamble.core.Dungeon;
import dev.hygamble.core.DropPlace;
import dev.hygamble.core.ItemMode;
import dev.hygamble.core.Prices;
import dev.hygamble.core.SlotGame;
import dev.hygamble.core.Theme;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

/** Plays through the mod in a real client. The world pretends to be SkyBlock through its sidebar. */
public class HygambleGameTest implements FabricClientGameTest {
	private static final int TIMEOUT = 2400;

	@Override
	public void runTest(ClientGameTestContext context) {
		context.runOnClient(client -> {
			client.options.guiScale().set(2);
			client.resizeGui();
			config().spinMillis = 2500;
			config().customDrops = new ArrayList<>();
		});

		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();

			send(world, "RARE DROP! Not On SkyBlock");
			context.waitTicks(5);
			check(!context.computeOnClient(c -> HygambleClient.hud().busy()), "spun outside SkyBlock");

			// Fixed prices, so that the test does not depend on the internet.
			context.runOnClient(c -> PriceLoader.use(Prices.parse("{\"products\":{}}",
					"{\"ARCHFIEND_DICE\":1719721.9,\"HIGH_CLASS_ARCHFIEND_DICE\":26076460.25,\"JUDGEMENT_CORE\":97694995,\"FUMING_POTATO_BOOK\":9000000}", "{}")));
			world.getServer().runCommand("/scoreboard objectives add sb dummy \"SKYBLOCK\"");
			world.getServer().runCommand("/scoreboard objectives setdisplay sidebar sb");
			world.getServer().runCommand("/scoreboard players set Coins sb 1");
			context.waitFor(c -> HygambleClient.active(), TIMEOUT);

			String odd = "TROPHY FISH! You caught a Lavahorse BRONZE.";
			send(world, odd);
			send(world, "Alex: RARE DROP! please");
			context.waitFor(c -> !config().unrecognised.isEmpty(), TIMEOUT);
			context.waitTicks(5);
			check(context.computeOnClient(c -> config().unrecognised).equals(List.of(odd)), "wrong lines on the unrecognised list");

			// Plain rare drops stay in chat until the player lowers the tier.
			send(world, "RARE DROP! Enchanted Bone (+300% ✯ Magic Find)");
			context.waitTicks(5);
			check(!context.computeOnClient(c -> HygambleClient.hud().busy()), "a drop below the minimum tier spun");
			check(context.computeOnClient(c -> config().seenItems).contains("Enchanted Bone"), "item was not learned");
			context.runOnClient(c -> config().setMode("Enchanted Bone", ItemMode.REEL));
			send(world, "RARE DROP! Enchanted Bone (+300% ✯ Magic Find)");
			context.waitFor(c -> HygambleClient.hud().busy(), TIMEOUT);
			context.waitFor(c -> !HygambleClient.hud().busy(), TIMEOUT);
			context.runOnClient(c -> config().history.clear());
			context.runOnClient(c -> config().minDropTier = 0);

			send(world, "§6§lINSANE DROP! §r§f(Judgement Core) §b(+300% ✯ Magic Find)");
			context.waitFor(c -> HygambleClient.hud().busy(), TIMEOUT);
			world.getServer().runCommand("/title @a title \"SPOILER\"");
			send(world, "Friend: gz on the drop");
			context.waitTicks(15);
			check(context.computeOnClient(c -> HygambleClient.focused() && HygambleClient.muting()), "focus mode is off");
			context.takeScreenshot("1_slots_spinning");
			context.waitTicks(23);
			context.takeScreenshot("1_slots_covered");
			context.waitFor(c -> HygambleClient.hud().revealed(), TIMEOUT);
			context.waitTicks(16);
			context.takeScreenshot("2_slots_landed");
			context.waitFor(c -> !HygambleClient.hud().busy(), TIMEOUT);
			context.waitTicks(20);
			check(!context.computeOnClient(c -> HygambleClient.hud().busy()), "revealed message spun again");

			send(world, "Your High Class Archfiend Dice rolled a 6! Bonus: +300❤");
			context.waitFor(c -> HygambleClient.hud().busy(), TIMEOUT);
			context.waitTicks(7);
			context.takeScreenshot("3_dice_thrown");
			context.getInput().pressKey(InputConstants.KEY_G);
			context.waitTicks(8);
			check(context.computeOnClient(c -> HygambleClient.hud().revealed()), "G did not skip the spin");
			context.takeScreenshot("3_dice_skipped");
			context.waitFor(c -> !HygambleClient.hud().busy(), TIMEOUT);

			long pictures = context.computeOnClient(c -> SlotGame.ENTRIES.stream()
					.map(e -> Arrays.hashCode(Icons.get(e.label()).pixels())).distinct().count());
			check(pictures == SlotGame.ENTRIES.size(), "two slot symbols look the same");
			customDrops(context, world);
			dungeon(context, world);

			context.getInput().pressKey(InputConstants.KEY_G);
			context.waitTicks(3);
			play(context, "Dice", "Roll High Class", "4_casino_dice");
			context.getInput().setCursorPos(740, 28);
			context.waitTicks(3);
			context.takeScreenshot("4_casino_coins_help");
			context.clickScreenButton("+");
			context.waitTicks(2);
			check(bet(context, null).equals("25K"), "+ did not raise the bet");
			bet(context, "123,456");
			context.waitTicks(2);
			context.takeScreenshot("4_casino_typed_bet");
			bet(context, "lots");
			context.waitTicks(2);
			context.takeScreenshot("4_casino_wrong_bet");
			bet(context, "10K");
			play(context, "Dyes", "Roll a dye", "5_casino_dyes");
			play(context, "Slots", "Spin", "6_casino_slots");
			check(context.computeOnClient(c -> config().history.size()) == 4, "real and custom drops missing from history");
			shot(context, "History", "7_recent");
			shot(context, "Drops", "8_types");
			context.clickScreenButton("Rare drops: All");
			check(context.computeOnClient(c -> config().drops && config().minDropTier == 1), "the level did not go up");
			context.runOnClient(c -> config().minDropTier = 0);
			shot(context, "Places", "8_places");
			context.clickScreenButton("Zombie Slayer: ON");
			check(context.computeOnClient(c -> !config().placeOn(DropPlace.ZOMBIE)), "the place was not switched off");
			context.getInput().setCursorPos(427, 200);
			for (int i = 0; i < DropPlace.values().length; i++) context.getInput().scroll(-1);
			context.waitTicks(3);
			layout(context, "Places, scrolled down");
			context.takeScreenshot("8_places_end");
			context.clickScreenButton("Everything else: ON");
			check(context.computeOnClient(c -> !config().placeOn(DropPlace.OTHER)), "the last place was not switched off");
			context.runOnClient(c -> config().placesOff.clear());
			context.runOnClient(c -> config().customDrops.getLast().oneIn = 1_000_000);
			context.runOnClient(c -> config().customDrops.getLast().name = "Extraordinarily Suspicious Pebble");
			shot(context, "My drops", "8_custom");
			context.getInput().setCursorPos(560, 190);
			context.waitTicks(2);
			context.takeScreenshot("8_custom_help");
			context.clickScreenButton("Shows: Quick reel");
			check(context.computeOnClient(c -> config().customDrops.getFirst().slots), "style button did nothing");
			context.clickScreenButton("New drop...");
			context.getInput().setCursorPos(427, 148);
			context.getInput().pressMouse(0);
			context.getInput().typeChars("Lucky Sock");
			context.clickScreenButton("Comes from: Kills");
			context.clickScreenButton("Chance: 1 in 1,000");
			context.waitTicks(2);
			context.takeScreenshot("8_new_drop");
			context.clickScreenButton("Create");
			context.waitTicks(2);
			context.takeScreenshot("8_custom_added");
			check(context.computeOnClient(c -> {
				CustomDrop sock = config().customDrops.getLast();
				return sock.name.equals("Lucky Sock") && sock.source == CustomDrop.Source.BLOCK && sock.oneIn == 2500;
			}), "the new drop is not what was entered");
			context.runOnClient(c -> config().customDrops = new ArrayList<>(List.of(config().customDrops.getLast())));
			context.clickScreenButton("Items");
			context.clickScreenButton("My drops");
			context.clickScreenButton("Delete");
			check(context.computeOnClient(c -> config().customDrops.size()) == 1, "deleted without asking");
			context.clickScreenButton("Sure?");
			check(context.computeOnClient(c -> config().customDrops.isEmpty()), "the drop was not deleted");
			shot(context, "Unrecognised", "8_unrecognised");
			context.clickScreenButton("Copy all");
			check(context.computeOnClient(c -> c.keyboardHandler.getClipboard()).equals(odd), "the list was not copied");
			context.clickScreenButton("Clear list");
			context.clickScreenButton("Sure?");
			check(context.computeOnClient(c -> config().unrecognised.isEmpty()), "the list was not cleared");
			context.waitTicks(2);
			context.takeScreenshot("8_unrecognised_empty");
			shot(context, "Dungeons", "8_dungeons");
			shot(context, "Items", "8_items");
			context.getInput().setCursorPos(427, 404);
			context.getInput().pressMouse(0);
			context.getInput().typeChars("handle");
			context.waitTicks(2);
			context.clickScreenButton("Default");
			context.clickScreenButton("Off");
			context.clickScreenButton("Quick reel");
			context.waitTicks(2);
			context.takeScreenshot("8_items_search");
			check(context.computeOnClient(c -> config().mode("Necron's Handle")) == ItemMode.SLOTS, "item button did nothing");
			shot(context, "Settings", "9_settings_fantasy");
			menuKey(context);
			// The arrows at both ends of a value go back and forth.
			context.getInput().setCursorPos(570, 218);
			context.getInput().pressMouse(0);
			context.waitTicks(1);
			check(context.computeOnClient(c -> config().spinMillis) == 2000, "the left arrow did not go back");
			context.getInput().setCursorPos(752, 218);
			context.getInput().pressMouse(0);
			context.waitTicks(1);
			check(context.computeOnClient(c -> config().spinMillis) == 2500, "the right arrow did not go on");
			context.clickScreenButton("Design: Dark Fantasy");
			check(context.computeOnClient(c -> config().theme) == Theme.NEON, "theme did not change");
			context.waitTicks(3);
			context.takeScreenshot("9_settings_neon");
			context.clickScreenButton("Play");
			play(context, "Slots", "Spin", "10_neon_slots");

			context.clickScreenButton("Settings");
			context.clickScreenButton("Animation position: Move...");
			context.waitTicks(30);
			context.getInput().setCursorPos(400, 200);
			context.getInput().holdMouse(0);
			context.getInput().moveCursor(-150, 60);
			context.waitTicks(2);
			context.getInput().releaseMouse(0);
			context.getInput().scroll(-2);
			context.waitTicks(3);
			context.takeScreenshot("11_move");
			check(context.computeOnClient(c -> config().hudX) < 0.45, "dragging did not move the display");
			check(context.computeOnClient(c -> config().hudScale) < 1, "scrolling did not resize the display");
			context.clickScreenButton("Reset");
			context.clickScreenButton("Done");
			context.setScreen(() -> null);

			// The small display leaves the screen alone but still keeps the secret.
			context.runOnClient(c -> HygambleClient.openCasino());
			context.clickScreenButton("Settings");
			context.clickScreenButton("Animation size: Full screen");
			context.clickScreenButton("Animation size: Big");
			check(context.computeOnClient(c -> config().small), "the small display did not turn on");
			context.setScreen(() -> null);
			int known = context.computeOnClient(c -> config().history.size());
			send(world, "INSANE DROP! (Judgement Core) (+300% ✯ Magic Find)");
			context.waitFor(c -> HygambleClient.hud().busy(), TIMEOUT);
			context.waitTicks(15);
			check(context.computeOnClient(c -> !HygambleClient.focused() && HygambleClient.muting()
					&& config().history.size() == known), "the small display hides the HUD or gives the drop away");
			context.takeScreenshot("15_small_spinning");
			context.waitFor(c -> HygambleClient.hud().revealed(), TIMEOUT);
			context.waitTicks(16);
			context.takeScreenshot("15_small_landed");
			context.waitFor(c -> !HygambleClient.hud().busy(), TIMEOUT);
			context.runOnClient(c -> {
				config().small = false;
				config().focus = true;
			});

			// Low health brings the HUD back in the middle of a spin.
			world.getServer().runCommand("/damage @p 14");
			context.waitFor(c -> c.player.getHealth() < 8, TIMEOUT);
			send(world, "RARE DROP! Enchanted Diamond (+300% ✯ Magic Find)");
			context.waitFor(c -> HygambleClient.hud().revealed(), TIMEOUT);
			check(!context.computeOnClient(c -> HygambleClient.focused()), "HUD stayed hidden at low health");
			context.waitTicks(8);
			context.takeScreenshot("12_neon_reel");
			check(!context.computeOnClient(c -> HygambleClient.focused()), "HUD vanished again after healing");
			context.waitFor(c -> !HygambleClient.hud().busy(), TIMEOUT);
			context.setScreen(() -> null);

			int remembered = context.computeOnClient(c -> config().history.size());
			int spins = context.computeOnClient(c -> config().realSpins);
			command(context, "/hygamble test reel");
			context.waitFor(c -> HygambleClient.hud().revealed(), TIMEOUT);
			context.waitFor(c -> !HygambleClient.hud().busy(), TIMEOUT);
			check(context.computeOnClient(c -> config().history.size() == remembered && config().realSpins == spins),
					"a test drop was counted as a real one");

			check(rolls(context) == 1, "the real roll was not counted, or something else was");
			command(context, "/hygamble test dice 5");
			context.waitFor(c -> HygambleClient.hud().revealed(), TIMEOUT);
			context.waitTicks(16);
			context.takeScreenshot("16_dice_loss");
			context.waitFor(c -> !HygambleClient.hud().busy(), TIMEOUT);
			check(rolls(context) == 1, "a test roll was counted");
			check(context.computeOnClient(c -> config().diceLogs.values().iterator().next().diceCost) == 26_076_460,
					"the used up dice has no price");
			command(context, "/hygamble test dice 6");
			context.waitFor(c -> HygambleClient.hud().revealed(), TIMEOUT);
			context.waitTicks(70);
			context.takeScreenshot("16_dice_six_archfiend");
			context.runOnClient(c -> HygambleClient.hud().clear());
			command(context, "/hygamble test highclassdice 6");
			context.waitFor(c -> HygambleClient.hud().revealed(), TIMEOUT);
			context.waitTicks(8);
			context.takeScreenshot("16_dice_six_a");
			context.waitTicks(42);
			context.takeScreenshot("16_dice_six_b");
			context.waitTicks(35);
			context.takeScreenshot("16_dice_six_c");
			context.waitFor(c -> !HygambleClient.hud().busy(), TIMEOUT);
			send(world, "INSANE DROP! (Judgement Core) (+300% ✯ Magic Find)");
			context.waitFor(c -> HygambleClient.hud().revealed(), TIMEOUT);
			context.waitTicks(80);
			context.takeScreenshot("16_price");
			context.waitFor(c -> !HygambleClient.hud().busy(), TIMEOUT);
			// Every size has to look right, also those that do not fit whole pixels.
			for (int percent : new int[] {30, 70, 110}) {
				context.runOnClient(c -> config().hudScale = percent / 100.0);
				command(context, "/hygamble test reel");
				context.waitFor(c -> HygambleClient.hud().revealed(), TIMEOUT);
				context.waitTicks(16);
				context.takeScreenshot("19_size_" + percent);
				context.runOnClient(c -> HygambleClient.hud().clear());
			}
			context.runOnClient(c -> config().hudScale = 1);
			command(context, "/hygamble test slots judgement core");
			context.waitFor(c -> HygambleClient.hud().revealed(), TIMEOUT);
			context.waitTicks(16);
			context.takeScreenshot("20_chosen_item");
			context.runOnClient(c -> HygambleClient.hud().clear());
			// Rolls count even if they are not animated.
			context.runOnClient(c -> config().dice = false);
			send(world, "Your Archfiend Dice rolled a 2! Bonus: -60❤");
			context.waitFor(c -> config().diceLogs.size() == 2, TIMEOUT);
			// The purse on the sidebar tells the exact cost once two rolls agree.
			purse(context, world, "10,000,000");
			purse(context, world, "9,333,334");
			send(world, "Your Archfiend Dice rolled a 3! Bonus: -30❤");
			purse(context, world, "8,666,668");
			context.waitFor(c -> Long.valueOf(666_666).equals(config().rollCosts.get(DiceKind.ARCHFIEND)), TIMEOUT);

			context.runOnClient(c -> {
				config().cardsWait = true;
				config().cardPace = Dungeon.Pace.FAST;
			});
			command(context, "/hygamble test dungeon First Master Star");
			context.waitFor(c -> DungeonCards.spin() != null, TIMEOUT);
			context.waitFor(c -> DungeonCards.spin().last() >= 0, TIMEOUT);
			context.waitTicks(3);
			context.takeScreenshot("17_dungeon_secret");
			context.waitFor(c -> DungeonCards.spin().landed(Util.getMillis()), TIMEOUT);
			context.waitTicks(40);
			context.takeScreenshot("17_dungeon_test");
			context.getInput().pressKey(InputConstants.KEY_SPACE);
			context.waitFor(c -> c.gui.screen() == null, TIMEOUT);

			command(context, "/hygamble");
			context.waitForScreen(CasinoScreen.class);
			context.waitTicks(5);
			context.waitForScreen(CasinoScreen.class);
			context.clickScreenButton("History");
			shot(context, "Dice profit", "18_dice_profit");
			context.clickScreenButton("Drops");
			context.waitTicks(2);
			context.clickScreenButton("History");
			context.waitTicks(2);
			var before = context.computeOnClient(c -> List.copyOf(config().history));
			// The first card, in real pixels.
			double[] card = context.computeOnClient(c -> {
				int panel = c.gui.screen().children().stream().filter(b -> b instanceof AbstractWidget w && w.getMessage().getString().equals("Play"))
						.mapToInt(b -> ((AbstractWidget) b).getX()).findFirst().orElseThrow();
				double scale = c.getWindow().getGuiScale();
				return new double[] {(panel + 30) * scale, 90 * scale};
			});
			context.getInput().setCursorPos(card[0], card[1]);
			context.waitTicks(2);
			context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
			context.waitTicks(2);
			check(context.computeOnClient(c -> config().history).equals(before.subList(1, before.size())), "right-click did not remove one drop");
			context.takeScreenshot("21_history");
			context.clickScreenButton("Clear history");
			check(!context.computeOnClient(c -> config().history.isEmpty()), "the history was cleared without asking");
			context.waitTicks(2);
			context.clickScreenButton("Sure?");
			check(context.computeOnClient(c -> config().history.isEmpty()), "the history was not cleared");
			context.waitTicks(2);
			context.takeScreenshot("21_history_empty");
			check(context.computeOnClient(c -> config().wagered) == 40_000, "wrong amount wagered");
			context.setScreen(() -> null);
		}
	}

	/** The bet field, after typing into it if there is a text. */
	private static String bet(ClientGameTestContext context, String text) {
		return context.computeOnClient(c -> {
			EditBox box = (EditBox) c.gui.screen().children().stream().filter(EditBox.class::isInstance).findFirst().orElseThrow();
			if (text != null) box.setValue(text);
			return box.getValue();
		});
	}

	/** Hypixel puts the lines of its sidebar into teams. */
	private static void purse(ClientGameTestContext context, TestSingleplayerContext world, String coins) {
		world.getServer().runCommand("/team add purse");
		world.getServer().runCommand("/team modify purse prefix \"Purse: " + coins + "\"");
		world.getServer().runCommand("/team join purse line");
		world.getServer().runCommand("/scoreboard players set line sb 2");
		context.waitTicks(10);
	}

	private static void dungeon(ClientGameTestContext context, TestSingleplayerContext world) {
		// The first chest of a run always plays, even for nothing.
		openMenu(world, "Wood Chest", item(Items.PAPER, "Wither Essence x10"), button());
		context.waitFor(c -> DungeonCards.covers(c.gui.screen()), TIMEOUT);
		if (context.computeOnClient(c -> DungeonCards.spin() == null)) context.takeScreenshot("13_cards_deciding");
		context.waitFor(c -> DungeonCards.spin() != null, TIMEOUT);
		// Item lists of other mods stay hidden and get no clicks or keys.
		context.runOnClient(c -> {
			ItemList.on = true;
			ItemList.drawn = 0;
			ItemList.inputs = 0;
		});
		check(context.computeOnClient(c -> DungeonCards.spin().prize()) == null, "a blank round has a prize");
		context.waitTicks(30);
		context.takeScreenshot("13_cards_dealt");
		context.getInput().setCursorPos(427, 190);
		context.getInput().pressMouse(0);
		context.waitTicks(1);
		check(context.computeOnClient(c -> DungeonCards.spin().isOpen(1) && DungeonCards.spin().left() == 2),
				"clicking a card did not open just that one");
		context.waitTicks(12);
		context.takeScreenshot("13_cards_one_open");
		context.getInput().pressKey(InputConstants.KEY_RETURN);
		context.waitTicks(1);
		check(context.computeOnClient(c -> DungeonCards.spin().last()) == -1, "one press opened two cards");
		context.getInput().pressKey(InputConstants.KEY_SPACE);
		context.waitFor(c -> DungeonCards.spin().landed(Util.getMillis()), TIMEOUT);
		context.waitTicks(16);
		context.takeScreenshot("13_cards_blank");
		// The result stays until the player clicks.
		context.waitTicks(80);
		check(context.computeOnClient(c -> DungeonCards.covers(c.gui.screen())), "the result left without a click");
		check(ItemList.drawn == 0, "an item list was drawn over the cards");
		check(ItemList.inputs == 0, "an item list got input meant for the cards");
		context.getInput().pressMouse(0);
		context.waitFor(c -> !DungeonCards.covers(c.gui.screen()), TIMEOUT);
		check(context.computeOnClient(c -> c.player.containerMenu.slots.get(11).hasItem()), "the click reached the chest");
		context.waitTicks(2);
		check(ItemList.drawn > 0, "the item list did not come back");
		context.runOnClient(c -> ItemList.on = false);
		// Without a button to open it there is nothing to play for, and the menu shows soon.
		openMenu(world, "Emerald Chest", item(Items.PAPER, "Undead Essence x3"), ItemStack.EMPTY);
		waitForTitle(context, "Emerald Chest");
		context.waitTicks(16);
		check(!context.computeOnClient(c -> DungeonCards.covers(c.gui.screen())), "an opened chest stayed hidden");

		context.runOnClient(c -> config().cardsWait = false);
		// A later chest plays only for something great.
		openMenu(world, "Gold Chest", item(Items.PAPER, "Undead Essence x9"), button());
		waitForTitle(context, "Gold Chest");
		context.waitFor(c -> !DungeonCards.covers(c.gui.screen()), TIMEOUT);
		check(context.computeOnClient(c -> DungeonCards.spin()) == null, "a plain later chest played");
		for (int visit = 0; visit < 2; visit++) {
			openMenu(world, "Bedrock", item(Items.STICK, "§6Necron's Handle"), button());
			waitForTitle(context, "Bedrock");
			if (visit == 1) {
				context.waitFor(c -> !DungeonCards.covers(c.gui.screen()), TIMEOUT);
				check(context.computeOnClient(c -> DungeonCards.spin()) == null, "the same chest played twice");
				break;
			}
			context.waitFor(c -> DungeonCards.spin() != null, TIMEOUT);
			context.waitTicks(20);
			for (int x : new int[] {550, 427, 300}) {
				context.getInput().setCursorPos(x, 190);
				context.getInput().pressMouse(0);
				context.waitTicks(10);
			}
			context.takeScreenshot("14_cards_suspense");
			context.waitFor(c -> DungeonCards.spin().landed(Util.getMillis()), TIMEOUT);
			context.waitTicks(16);
			context.takeScreenshot("14_cards_prize");
			context.waitFor(c -> !DungeonCards.covers(c.gui.screen()), TIMEOUT);
		}

		// Closed before any card is open: the cards still do not come twice.
		openMenu(world, "Bedrock", item(Items.STICK, "Implosion"), button());
		context.waitFor(c -> DungeonCards.spin() != null, TIMEOUT);
		CardSpin dealt = context.computeOnClient(c -> DungeonCards.spin());
		int id = context.computeOnClient(c -> c.player.containerMenu.containerId);
		openMenu(world, "Bedrock", item(Items.STICK, "Implosion"), button());
		context.waitFor(c -> c.player.containerMenu.containerId != id, TIMEOUT);
		context.waitTicks(5);
		check(context.computeOnClient(c -> DungeonCards.spin()) == dealt, "the cards were dealt anew for the same menu");
		check(context.computeOnClient(c -> DungeonCards.covers(c.gui.screen())), "the menu sent again was not covered");
		context.runOnClient(c -> c.player.closeContainer());
		context.waitTicks(3);
		openMenu(world, "Bedrock", item(Items.STICK, "Implosion"), button());
		waitForTitle(context, "Bedrock");
		context.waitFor(c -> !DungeonCards.covers(c.gui.screen()), TIMEOUT);
		check(context.computeOnClient(c -> DungeonCards.spin()) == null, "a chest closed early played twice");

		// At Croesus the page of the run plays, and then its chests do not.
		openMenu(world, "Croesus", item(Items.PAPER, "Run"), ItemStack.EMPTY);
		waitForTitle(context, "Croesus");
		ItemStack chest = item(Items.CHEST, "Obsidian");
		chest.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("Contents"),
				Component.literal("Enchanted Book (One For All I)"), Component.empty(), Component.literal("Cost"))));
		openMenu(world, "Master Catacombs - Floor VII", chest, ItemStack.EMPTY);
		context.waitFor(c -> DungeonCards.spin() != null, TIMEOUT);
		check(context.computeOnClient(c -> DungeonCards.spin().prize().label()).equals("One For All I"), "wrong prize at Croesus");
		// The cards follow the chosen key, not G.
		context.runOnClient(c -> setKey(InputConstants.KEY_H));
		context.getInput().pressKey(InputConstants.KEY_G);
		context.waitTicks(2);
		check(context.computeOnClient(c -> DungeonCards.spin().left()) == 3, "the old key still skipped the cards");
		context.getInput().pressKey(InputConstants.KEY_H);
		context.waitTicks(2);
		check(context.computeOnClient(c -> DungeonCards.spin().left()) == 0, "the chosen key did not skip the cards");
		context.runOnClient(c -> setKey(InputConstants.KEY_G));
		context.waitFor(c -> !DungeonCards.covers(c.gui.screen()), TIMEOUT);
		openMenu(world, "Obsidian", item(Items.STICK, "Implosion"), button());
		waitForTitle(context, "Obsidian");
		check(!context.computeOnClient(c -> DungeonCards.covers(c.gui.screen())), "a chest played after its run did");
		context.runOnClient(c -> c.player.closeContainer());
		// Nothing in Bedrock, but profit in Obsidian. Going back to the page does not play again.
		openMenu(world, "Croesus", item(Items.PAPER, "Run"), ItemStack.EMPTY);
		waitForTitle(context, "Croesus");
		openMenu(world, "Catacombs - Floor VII", runChest("Bedrock", "Undead Essence x20", "2,000,000 Coins"),
				runChest("Obsidian", "Fuming Potato Book", "1,000,000 Coins"));
		context.waitFor(c -> DungeonCards.spin() != null, TIMEOUT);
		check(context.computeOnClient(c -> DungeonCards.spin().prize().label()).equals("Fuming Potato Book"), "the profit in Obsidian was missed");
		context.getInput().pressKey(InputConstants.KEY_G);
		context.waitFor(c -> DungeonCards.spin().landed(Util.getMillis()), TIMEOUT);
		context.waitTicks(40);
		context.takeScreenshot("14_cards_obsidian");
		context.waitFor(c -> !DungeonCards.covers(c.gui.screen()), TIMEOUT);
		openMenu(world, "Bedrock Chest", item(Items.PAPER, "Undead Essence x20"), button());
		waitForTitle(context, "Bedrock Chest");
		check(!context.computeOnClient(c -> DungeonCards.covers(c.gui.screen())), "a chest played after its run did");
		openMenu(world, "Catacombs - Floor VII", runChest("Bedrock", "Undead Essence x20", "2,000,000 Coins"), ItemStack.EMPTY);
		waitForTitle(context, "Catacombs - Floor VII");
		check(!context.computeOnClient(c -> DungeonCards.covers(c.gui.screen())), "the page of a run played twice");
		context.runOnClient(c -> c.player.closeContainer());
		context.waitTicks(5);
	}

	/** A chest as the page of a run at Croesus lists it. */
	private static ItemStack runChest(String name, String loot, String cost) {
		ItemStack chest = item(Items.CHEST, name);
		chest.set(DataComponents.LORE, new ItemLore(Stream.of("Contents", loot, "", "Cost", cost).<Component>map(Component::literal).toList()));
		return chest;
	}

	private static void menuKey(ClientGameTestContext context) {
		context.getInput().setCursorPos(427, 363);
		context.waitTicks(2);
		context.takeScreenshot("9_settings_key_default");
		context.clickScreenButton("Menu key: G");
		context.waitTicks(2);
		context.takeScreenshot("9_settings_key");
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(1);
		check(context.computeOnClient(c -> c.gui.screen() instanceof CasinoScreen), "Escape closed the menu instead of cancelling");
		context.clickScreenButton("Menu key: G");
		context.getInput().pressKey(InputConstants.KEY_J);
		context.waitTicks(1);
		context.setScreen(() -> null);
		context.getInput().pressKey(InputConstants.KEY_G);
		context.waitTicks(3);
		check(context.computeOnClient(c -> c.gui.screen()) == null, "the old key still opens the menu");
		context.getInput().pressKey(InputConstants.KEY_J);
		context.waitForScreen(CasinoScreen.class);

		context.waitTicks(2);
		context.takeScreenshot("9_settings_key_changed");

		// Larger windows have room for headings.
		guiScale(context, 1);
		context.takeScreenshot("9_settings_large");
		guiScale(context, 2);
		context.clickScreenButton("Menu key: J");
		context.getInput().pressKey(InputConstants.KEY_G);
		context.waitTicks(1);
	}

	private static void guiScale(ClientGameTestContext context, int scale) {
		context.runOnClient(c -> {
			c.options.guiScale().set(scale);
			c.resizeGui();
		});
		context.waitTicks(2);
	}

	private static void setKey(int code) {
		HygambleClient.key().setKey(InputConstants.Type.KEYSYM.getOrCreate(code));
		KeyMapping.resetMapping();
	}

	private static void waitForTitle(ClientGameTestContext context, String title) {
		context.waitFor(c -> c.gui.screen() != null && c.gui.screen().getTitle().getString().equals(title), TIMEOUT);
	}

	private static ItemStack item(Item item, String name) {
		ItemStack stack = new ItemStack(item);
		stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
		return stack;
	}

	private static ItemStack button() {
		return item(Items.CHEST, "Open Reward Chest");
	}

	private static void openMenu(TestSingleplayerContext world, String title, ItemStack loot, ItemStack button) {
		world.getServer().runOnServer(server -> {
			SimpleContainer container = new SimpleContainer(54);
			container.setItem(11, loot);
			container.setItem(31, button);
			server.getPlayerList().getPlayers().getFirst().openMenu(new SimpleMenuProvider(
					(id, inventory, player) -> ChestMenu.sixRows(id, inventory, container), Component.literal(title)));
		});
	}

	private static void customDrops(ClientGameTestContext context, TestSingleplayerContext world) {
		CustomDrop kill = new CustomDrop("Test Kill", CustomDrop.Source.KILL, 1, 0xFFAA00);
		CustomDrop block = new CustomDrop("Test Block", CustomDrop.Source.BLOCK, 1, 0x55FFFF);
		context.runOnClient(c -> config().customDrops = new ArrayList<>(List.of(kill, block)));

		context.runOnClient(c -> c.gameMode.destroyBlock(c.player.blockPosition().below()));
		context.waitTicks(5);
		check(block.found == 1, "breaking a block rolled " + block.found + " times");

		world.getServer().runCommand("/gamemode survival @a");
		world.getServer().runCommand("/execute at @p run summon chicken ~1 ~ ~ {NoAI:1b,Health:1f}");
		context.waitFor(c -> chicken(c.level.entitiesForRendering()) != null, TIMEOUT);
		context.runOnClient(c -> {
			c.gameMode.attack(c.player, chicken(c.level.entitiesForRendering()));
			c.player.swing(InteractionHand.MAIN_HAND);
		});
		context.waitTicks(20);
		check(kill.found == 1, "killing a mob rolled " + kill.found + " times");
		context.waitFor(c -> !HygambleClient.hud().busy(), TIMEOUT);
	}

	private static LivingEntity chicken(Iterable<net.minecraft.world.entity.Entity> entities) {
		for (var entity : entities) {
			if (entity instanceof LivingEntity living && !(entity instanceof Player)
					&& living.getHealth() <= 1 && living.isAlive()) return living;
		}
		return null;
	}

	private static void play(ClientGameTestContext context, String tab, String button, String screenshot) {
		if (!tab.equals("Dice")) context.clickScreenButton(tab);
		context.waitTicks(2);
		layout(context, tab);
		context.clickScreenButton(button);
		context.waitTicks(8);
		context.takeScreenshot(screenshot + "_begin");
		context.waitTicks(12);
		context.takeScreenshot(screenshot + "_spinning");
		// Animations run on the wall clock, which can be out of step with test ticks.
		long end = System.currentTimeMillis() + 4000;
		context.waitFor(c -> System.currentTimeMillis() > end, TIMEOUT);
		context.waitTicks(2);
		context.takeScreenshot(screenshot + "_done");
	}

	private static void shot(ClientGameTestContext context, String tab, String screenshot) {
		context.clickScreenButton(tab);
		context.waitTicks(3);
		layout(context, tab);
		context.takeScreenshot(screenshot);
	}

	/** Buttons are pressed by name above, which also works for ones nobody can see. So their places are checked too. */
	private static void layout(ClientGameTestContext context, String page) {
		String problem = context.computeOnClient(c -> {
			var screen = c.gui.screen();
			List<AbstractWidget> seen = new ArrayList<>();
			for (var child : screen.children()) {
				if (!(child instanceof AbstractWidget w) || !w.visible) continue;
				String name = w.getMessage().getString();
				if (w.getX() < 0 || w.getY() < 0 || w.getRight() > screen.width || w.getBottom() > screen.height) {
					return name + " is off the screen";
				}
				for (AbstractWidget other : seen) {
					if (w.getX() < other.getRight() && other.getX() < w.getRight()
							&& w.getY() < other.getBottom() && other.getY() < w.getBottom()) {
						return name + " covers " + other.getMessage().getString();
					}
				}
				seen.add(w);
			}
			return "";
		});
		check(problem.isEmpty(), page + ": " + problem);
	}

	private static int rolls(ClientGameTestContext context) {
		return context.computeOnClient(c -> config().diceLogs.values().stream().mapToInt(DiceLog::rolls).sum());
	}

	private static void command(ClientGameTestContext context, String text) {
		context.getInput().pressKey(InputConstants.KEY_T);
		context.waitForScreen(ChatScreen.class);
		context.getInput().typeChars(text);
		context.getInput().pressKey(InputConstants.KEY_RETURN);
	}

	private static void send(TestSingleplayerContext world, String text) {
		world.getServer().runOnServer(server ->
				server.getPlayerList().broadcastSystemMessage(Component.literal(text), false));
	}

	private static Config config() {
		return HygambleClient.config();
	}

	private static void check(boolean ok, String message) {
		if (!ok) throw new AssertionError(message);
	}
}
