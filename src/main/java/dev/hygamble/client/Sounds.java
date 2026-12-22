package dev.hygamble.client;

import dev.hygamble.core.CountUp;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

final class Sounds {
	private Sounds() {
	}

	static void tick() {
		play(SoundEvents.NOTE_BLOCK_HAT.value(), 1.4F, 0.5F);
	}

	static void heartbeat() {
		play(SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 0.6F, 1);
	}

	static void card() {
		play(SoundEvents.BOOK_PAGE_TURN, 1.3F, 0.9F);
	}

	/** @param level -1 for a loss, otherwise how big the win is */
	static void win(int level) {
		if (level < 0) {
			play(SoundEvents.NOTE_BLOCK_BASS.value(), 0.6F, 0.8F);
			return;
		}
		play(SoundEvents.NOTE_BLOCK_PLING.value(), 1.2F + level * 0.2F, 0.7F);
		if (level >= 1) play(SoundEvents.PLAYER_LEVELUP, 1.2F, 0.6F);
		if (level >= 3) play(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1, 0.8F);
	}

	private static final int COUNT_MILLIS = 65;
	private static long lastCount;

	/** Ever higher notes while an amount counts up, and a finish that fits it. Call it every tick. */
	static void count(long coins, long sinceLanded) {
		if (coins <= 0 || !CountUp.started(sinceLanded / 1000.0)) {
			lastCount = 0;
			return;
		}
		double progress = CountUp.progress(coins, sinceLanded / 1000.0);
		long step = progress >= 1 ? -1 : 1 + sinceLanded / COUNT_MILLIS;
		if (step == lastCount || lastCount == -1) return;
		lastCount = step;
		if (step > 0) {
			play(SoundEvents.NOTE_BLOCK_CHIME.value(), (float) (0.6 + progress * 1.4), 0.5F);
			return;
		}
		int size = CountUp.size(coins);
		play(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.8F, 0.8F);
		if (size >= 2) play(SoundEvents.PLAYER_LEVELUP, 0.8F, 0.8F);
		if (size >= 3) play(SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1, 0.9F);
		if (size >= 4) play(SoundEvents.FIREWORK_ROCKET_TWINKLE, 1, 0.9F);
	}

	private static void play(SoundEvent sound, float pitch, float volume) {
		if (HygambleClient.config().sounds) {
			Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
		}
	}
}
