package dev.hygamble.client;

import dev.hygamble.core.CustomDrop.Source;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.client.player.ClientPlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;

/** Turns what the player does into rolls for custom drops. Only observes; never acts for the player. */
final class ActivityTracker {
	/** Ticks after the last melee hit during which a death still counts as yours. */
	private static final int KILL_WINDOW = 100;
	/** Ticks a bobber must have been out, so spam-casting does not roll. */
	private static final int MIN_FISHING_TICKS = 40;

	private static final Map<LivingEntity, Integer> attacked = new HashMap<>();
	private static int fishingTicks;

	private ActivityTracker() {
	}

	static void register() {
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (level.isClientSide() && player == Minecraft.getInstance().player && entity instanceof LivingEntity living) {
				attacked.put(living, KILL_WINDOW);
			}
			return InteractionResult.PASS;
		});
		ClientPlayerBlockBreakEvents.AFTER.register((level, player, pos, state) ->
				HygambleClient.rollCustomDrops(Source.BLOCK));
		ClientTickEvents.END_CLIENT_TICK.register(ActivityTracker::tick);
	}

	private static void tick(Minecraft client) {
		if (client.player == null) {
			attacked.clear();
			fishingTicks = 0;
			return;
		}

		int kills = 0;
		for (Iterator<Map.Entry<LivingEntity, Integer>> it = attacked.entrySet().iterator(); it.hasNext(); ) {
			Map.Entry<LivingEntity, Integer> entry = it.next();
			if (entry.getKey().isDeadOrDying()) {
				it.remove();
				kills++;
			} else if (entry.getKey().isRemoved() || entry.getValue() <= 0) {
				it.remove();
			} else {
				entry.setValue(entry.getValue() - 1);
			}
		}
		for (int i = 0; i < kills; i++) HygambleClient.rollCustomDrops(Source.KILL);

		if (client.player.fishing != null) {
			fishingTicks++;
		} else {
			if (fishingTicks >= MIN_FISHING_TICKS) HygambleClient.rollCustomDrops(Source.FISH);
			fishingTicks = 0;
		}
	}

	static void onChat(String line) {
		if (line.startsWith("NICE! SLAYER BOSS SLAIN!")) HygambleClient.rollCustomDrops(Source.SLAYER);
		else if (line.equals("> EXTRA STATS <")) {
			DungeonCards.newRun();
			HygambleClient.rollCustomDrops(Source.DUNGEON);
		}
	}
}
