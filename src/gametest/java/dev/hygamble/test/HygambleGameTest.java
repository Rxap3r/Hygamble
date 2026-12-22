package dev.hygamble.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hygamble.client.CasinoScreen;
import dev.hygamble.client.HygambleClient;
import dev.hygamble.client.Icons;
import dev.hygamble.core.Config;
import dev.hygamble.core.CustomDrop;
import dev.hygamble.core.ItemMode;
import dev.hygamble.core.SlotGame;
import dev.hygamble.core.Theme;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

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

			world.getServer().runCommand("/scoreboard objectives add sb dummy \"SKYBLOCK\"");
			world.getServer().runCommand("/scoreboard objectives setdisplay sidebar sb");
			world.getServer().runCommand("/scoreboard players set Coins sb 1");
			context.waitFor(c -> HygambleClient.active(), TIMEOUT);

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
			context.waitFor(c -> HygambleClient.hud().revealed(), TIMEOUT);
			context.waitTicks(16);
			context.takeScreenshot("2_slots_landed");
			context.waitFor(c -> !HygambleClient.hud().busy(), TIMEOUT);
			context.waitTicks(20);
			check(!context.computeOnClient(c -> HygambleClient.hud().busy()), "revealed message spun again");

			send(world, "Your High Class Archfiend Dice rolled a 6! Bonus: +300❤");
			context.waitFor(c -> HygambleClient.hud().busy(), TIMEOUT);
			context.waitTicks(3);
			context.getInput().pressKey(InputConstants.KEY_G);
			context.waitTicks(8);
			check(context.computeOnClient(c -> HygambleClient.hud().revealed()), "G did not skip the spin");
			context.takeScreenshot("3_dice_skipped");
			context.waitFor(c -> !HygambleClient.hud().busy(), TIMEOUT);

			long pictures = context.computeOnClient(c -> SlotGame.ENTRIES.stream()
					.map(e -> Arrays.hashCode(Icons.get(e.label()).pixels())).distinct().count());
			check(pictures == SlotGame.ENTRIES.size(), "two slot symbols look the same");
			customDrops(context, world);

			context.getInput().pressKey(InputConstants.KEY_G);
			context.waitTicks(3);
			play(context, "Dice", "Roll High Class", "4_casino_dice");
			play(context, "Dyes", "Roll a dye", "5_casino_dyes");
			play(context, "Slots", "Spin", "6_casino_slots");
			check(context.computeOnClient(c -> config().history.size()) == 4, "real and custom drops missing from history");
			shot(context, "Recent", "7_recent");
			shot(context, "Custom", "8_custom");
			context.clickScreenButton("Reel");
			check(context.computeOnClient(c -> config().customDrops.getFirst().slots), "style button did nothing");
			shot(context, "Items", "8_items");
			context.getInput().setCursorPos(427, 430);
			context.getInput().pressMouse(0);
			context.getInput().typeChars("handle");
			context.waitTicks(2);
			context.clickScreenButton("Auto");
			context.clickScreenButton("Off");
			context.clickScreenButton("Reel");
			context.waitTicks(2);
			context.takeScreenshot("8_items_search");
			check(context.computeOnClient(c -> config().mode("Necron's Handle")) == ItemMode.SLOTS, "item button did nothing");
			shot(context, "Settings", "9_settings_fantasy");
			context.clickScreenButton("Design: Dark Fantasy");
			check(context.computeOnClient(c -> config().theme) == Theme.NEON, "theme did not change");
			context.waitTicks(3);
			context.takeScreenshot("9_settings_neon");
			play(context, "Slots", "Spin", "10_neon_slots");

			context.clickScreenButton("Settings");
			context.clickScreenButton("Move spin display");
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

			context.getInput().pressKey(InputConstants.KEY_T);
			context.waitForScreen(ChatScreen.class);
			context.getInput().typeChars("/gamble");
			context.getInput().pressKey(InputConstants.KEY_RETURN);
			context.waitForScreen(CasinoScreen.class);
			context.waitTicks(5);
			context.waitForScreen(CasinoScreen.class);
			check(context.computeOnClient(c -> config().wagered) == 40_000, "wrong amount wagered");
			context.setScreen(() -> null);
		}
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
		context.clickScreenButton(button);
		context.waitTicks(20);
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
		context.takeScreenshot(screenshot);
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
