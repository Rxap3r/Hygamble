package dev.hygamble.client;

import dev.hygamble.core.Catalog;
import dev.hygamble.core.Config;
import dev.hygamble.core.DiceSpin;
import dev.hygamble.core.DropEvent;
import dev.hygamble.core.Entry;
import dev.hygamble.core.ReelSpin;
import dev.hygamble.core.SlotSpin;
import dev.hygamble.core.Spin;
import dev.hygamble.pixel.Scenes;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/** Plays queued spins over the game and releases the held-back chat message once each one lands. */
public final class SpinHud {
	private static final int MAX_QUEUE = 5;
	/** How long the result stays, by level. */
	private static final int[] REVEAL_MILLIS = {1400, 1900, 2800, 3800};
	private static final int EXIT_MILLIS = 300;

	private record Pending(DropEvent event, Component message, Spin spin) {
	}

	private final Queue<Pending> queue = new ArrayDeque<>();
	private final SpinView view = new SpinView("hud");
	private boolean revealed;

	/** Returns false when the queue is full. */
	public boolean enqueue(DropEvent event, Component message) {
		if (queue.size() >= MAX_QUEUE) return false;
		queue.add(new Pending(event, message, spinFor(event)));
		return true;
	}

	static Spin spinFor(DropEvent event) {
		int millis = HygambleClient.config().spinMillis;
		if (event.kind() == DropEvent.Kind.DICE) return new DiceSpin(event.face(), Math.max(1000, millis * 2 / 3));

		Entry winner = new Entry(event.item(), event.color());
		List<Entry> fillers = Catalog.fillers(event.kind());
		// Frequent drops get the short version.
		return event.slots() ? SlotSpin.jackpot(winner, fillers, millis, HygambleClient.RANDOM)
				: new ReelSpin(winner, fillers, Math.max(500, millis * 3 / 5), HygambleClient.RANDOM);
	}

	/** Runs per tick, not per frame, so messages are still released while the HUD is hidden with F1. */
	public void tick() {
		Pending current = queue.peek();
		if (current == null) return;

		long now = Util.getMillis();
		Spin spin = current.spin();
		if (!spin.started()) {
			spin.start(now);
			revealed = false;
		}
		if (spin.pollStep(now)) Sounds.tick();
		if (!spin.landed(now)) return;

		if (!revealed) {
			revealed = true;
			DropEvent event = current.event();
			Sounds.win(event.kind() == DropEvent.Kind.DICE && event.face() <= 3 ? -1 : event.level());
			HygambleClient.remember(event);
			HygambleClient.show(current.message());
		}
		if (spin.sinceLanded(now) > REVEAL_MILLIS[current.event().level()]) {
			queue.remove();
			revealed = false;
		}
	}

	public boolean busy() {
		return !queue.isEmpty();
	}

	/** Whether an outcome is still secret. */
	public boolean secret() {
		return busy() && !revealed;
	}

	/** Whether the current spin has landed and its message is in chat. */
	public boolean revealed() {
		return busy() && revealed;
	}

	/** Returns true if a spin was still running. */
	public boolean skip() {
		Pending current = queue.peek();
		if (current == null || !current.spin().started()) return false;
		long now = Util.getMillis();
		if (current.spin().landed(now)) return false;
		current.spin().skip(now);
		return true;
	}

	public void clear() {
		for (Pending pending : queue) {
			if (pending == queue.peek() && revealed) continue;
			HygambleClient.LOGGER.info("Unrevealed: {}", pending.message().getString());
			HygambleClient.remember(pending.event());
		}
		queue.clear();
		revealed = false;
	}

	public void extract(GuiGraphicsExtractor graphics) {
		Pending current = queue.peek();
		if (current == null || !current.spin().started()) return;

		DropEvent event = current.event();
		Spin spin = current.spin();
		long now = Util.getMillis();
		boolean landed = spin.landed(now);
		double exit = landed
				? Math.clamp((spin.sinceLanded(now) - REVEAL_MILLIS[event.level()] + EXIT_MILLIS) / (double) EXIT_MILLIS, 0, 1) : 0;

		if (landed && event.level() == 3 && HygambleClient.config().effects) {
			screenGlow(graphics, event.color(), spin.sinceLanded(now) / 1000.0, 1 - exit);
		}

		begin(graphics);
		view.extract(graphics, spin, event.level(), event.color(), exit, now);
		if (landed && exit == 0) {
			String text = event.kind() == DropEvent.Kind.DICE ? "Rolled a " + event.face() : event.item();
			title(graphics, text, event.color());
		} else if (!landed && queue.size() > 1) {
			graphics.centeredText(Minecraft.getInstance().font, "+" + (queue.size() - 1) + " more", Scenes.WIDTH / 2,
					Scenes.HEIGHT + 2, 0xFFAAAAAA);
		}
		graphics.pose().popMatrix();
	}

	/** Moves the origin to the top left of the spin display. The caller pops the matrix. */
	static void begin(GuiGraphicsExtractor graphics) {
		Config config = HygambleClient.config();
		double scale = scale(graphics.guiWidth(), graphics.guiHeight());
		double w = Scenes.WIDTH * scale;
		double h = Scenes.HEIGHT * scale;
		double x = Math.clamp(config.hudX * graphics.guiWidth() - w / 2, 0, Math.max(0, graphics.guiWidth() - w));
		double y = Math.clamp(config.hudY * graphics.guiHeight() - h / 2, 0, Math.max(0, graphics.guiHeight() - h));
		graphics.pose().pushMatrix();
		graphics.pose().translate((float) Math.round(x), (float) Math.round(y));
		graphics.pose().scale((float) scale, (float) scale);
	}

	/** The configured size, reduced if it would not fit on the screen. */
	static double scale(int width, int height) {
		return Math.min(HygambleClient.config().hudScale,
				Math.min(width / (double) Scenes.WIDTH, height / (double) Scenes.HEIGHT));
	}

	static void title(GuiGraphicsExtractor graphics, String text, int color) {
		Font font = Minecraft.getInstance().font;
		float size = Math.min(1.5F, (Scenes.WIDTH - 8F) / Math.max(1, font.width(text)));
		int half = font.width(text) / 2;
		graphics.pose().pushMatrix();
		graphics.pose().translate(Scenes.WIDTH / 2F, Scenes.HEIGHT - 13F);
		graphics.pose().scale(size, size);
		graphics.fill(-half - 4, -3, half + 4, 11, 0xB0100C16);
		graphics.fill(-half - 4, 11, half + 4, 12, 0xFF000000 | color);
		graphics.centeredText(font, text, 0, 0, 0xFF000000 | color);
		graphics.pose().popMatrix();
	}

	/** A short flash and a lasting glow at the edges of the screen, for the very rarest drops. */
	private static void screenGlow(GuiGraphicsExtractor graphics, int color, double seconds, double fade) {
		int width = graphics.guiWidth();
		int height = graphics.guiHeight();
		int flash = (int) (150 * Math.max(0, 1 - seconds * 3));
		if (flash > 0) graphics.fill(0, 0, width, height, flash << 24 | color);
		int edge = (int) ((90 + 40 * Math.sin(seconds * 5)) * fade);
		int band = height / 4;
		graphics.fillGradient(0, 0, width, band, edge << 24 | color, color);
		graphics.fillGradient(0, height - band, width, height, color, edge << 24 | color);
	}
}
