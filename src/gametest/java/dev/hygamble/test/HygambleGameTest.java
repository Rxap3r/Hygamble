package dev.hygamble.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hygamble.client.CasinoScreen;
import dev.hygamble.client.HygambleClient;
import dev.hygamble.core.Config;
import dev.hygamble.core.CustomDrop;
import java.util.ArrayList;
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

			send(world, "§6§lCRAZY RARE DROP! §r§f(Judgement Core) §b(+300% ✯ Magic Find)");
			context.waitFor(c -> HygambleClient.hud().busy(), TIMEOUT);
			context.waitTicks(10);
			context.takeScreenshot("1_reel_spinning");
			context.waitFor(c -> HygambleClient.hud().revealed(), TIMEOUT);
			context.waitTicks(2);
			context.takeScreenshot("2_reel_landed");
			context.waitFor(c -> !HygambleClient.hud().busy(), TIMEOUT);
			context.waitTicks(20);
			check(!context.computeOnClient(c -> HygambleClient.hud().busy()), "revealed message spun again");

			send(world, "Your High Class Archfiend Dice rolled a 6! Bonus: +300❤");
			context.waitFor(c -> HygambleClient.hud().busy(), TIMEOUT);
			context.waitTicks(3);
			context.getInput().pressKey(InputConstants.KEY_G);
			context.waitTicks(3);
			check(context.computeOnClient(c -> HygambleClient.hud().revealed()), "G did not skip the spin");
			context.takeScreenshot("3_dice_skipped");
			context.waitFor(c -> !HygambleClient.hud().busy(), TIMEOUT);

			customDrops(context, world);

			context.getInput().pressKey(InputConstants.KEY_G);
			context.waitTicks(3);
			play(context, "Dice", "Roll High Class", "4_casino_dice");
			play(context, "Dyes", "Roll a dye", "5_casino_dyes");
			play(context, "Slots", "Spin", "6_casino_slots");
			context.clickScreenButton("Drops");
			context.waitTicks(3);
			context.takeScreenshot("7_collection");
			context.clickScreenButton("Settings");
			context.waitTicks(3);
			context.takeScreenshot("8_settings");
			context.setScreen(() -> null);

			context.getInput().pressKey(InputConstants.KEY_T);
			context.waitForScreen(ChatScreen.class);
			context.getInput().typeChars("/gamble");
			context.getInput().pressKey(InputConstants.KEY_RETURN);
			context.waitForScreen(CasinoScreen.class);
			context.waitTicks(5);
			context.waitForScreen(CasinoScreen.class);
			check(context.computeOnClient(c -> config().wagered) == 30_000, "wrong amount wagered");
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
