package dev.hygamble.client;

import dev.hygamble.core.Catalog;
import dev.hygamble.core.Config;
import dev.hygamble.core.CountUp;
import dev.hygamble.core.DiceKind;
import dev.hygamble.core.DiceSpin;
import dev.hygamble.core.DropEvent;
import dev.hygamble.core.Entry;
import dev.hygamble.core.ReelSpin;
import dev.hygamble.core.SlotSpin;
import dev.hygamble.core.Spin;
import dev.hygamble.pixel.Scenes;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Locale;
import java.util.Queue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/** Plays queued spins over the game and releases the held-back chat message once each one lands. */
public final class SpinHud {
	private static final int MAX_QUEUE = 5;
	/** How long the result stays, by level. */
	private static final int[] REVEAL_MILLIS = {2200, 2500, 3200, 4200};
	private static final int EXIT_MILLIS = 300;
	static final double SCALE_STEP = 0.1;
	/** Small line below the current result, or null. */
	private String note;

	private record Pending(DropEvent event, Component message, Spin spin, boolean preview, long coins) {
		/** Milliseconds the result stays. */
		int stay() {
			return Math.max(REVEAL_MILLIS[event.level()], CountUp.stay(coins));
		}
	}

	private final Queue<Pending> queue = new ArrayDeque<>();
	private final SpinView view = new SpinView("hud");
	private boolean revealed;

	/**
	 * Returns false when the queue is full.
	 *
	 * @param coins what it is worth, or 0
	 */
	public boolean enqueue(DropEvent event, Component message, long coins) {
		return enqueue(event, message, coins, false);
	}

	/** Plays a spin that is only a test, so it is left out of the history and statistics. */
	boolean preview(DropEvent event, Component message, long coins) {
		return enqueue(event, message, coins, true);
	}

	private boolean enqueue(DropEvent event, Component message, long coins, boolean preview) {
		if (queue.size() >= MAX_QUEUE) return false;
		queue.add(new Pending(event, message, spinFor(event), preview, coins));
		return true;
	}

	static Spin spinFor(DropEvent event) {
		Icons.refresh();
		int millis = HygambleClient.config().spinMillis;
		if (event.kind() == DropEvent.Kind.DICE) return new DiceSpin(DiceKind.of(event.item()), event.face(), Math.max(1000, millis * 2 / 3));

		Entry winner = new Entry(event.item(), event.color());
		List<Entry> fillers = Catalog.fillers(event);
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
		if (spin instanceof SlotSpin slots && slots.pollBeat(now)) Sounds.heartbeat();
		if (!spin.landed(now)) return;

		if (!revealed) {
			revealed = true;
			DropEvent event = current.event();
			Sounds.win(event.kind() == DropEvent.Kind.DICE && event.face() <= 3 ? -1 : event.level());
			note = note(event);
			if (!current.preview()) HygambleClient.remember(event);
			HygambleClient.show(current.message());
		}
		Sounds.count(current.coins(), spin.sinceLanded(now));
		if (spin.sinceLanded(now) > current.stay()) {
			queue.remove();
			revealed = false;
		}
	}

	/** How long a six took. Has to be asked before the roll is counted. */
	static String note(DropEvent event) {
		if (event.kind() != DropEvent.Kind.DICE || event.face() != 6) return null;
		int rolls = HygambleClient.config().rollsForSix(DiceKind.of(event.item()));
		return rolls == 1 ? "It took only 1 roll" : String.format(Locale.ROOT, "It took %,d rolls", rolls);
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
			if (!pending.preview()) HygambleClient.remember(pending.event());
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
				? Math.clamp((spin.sinceLanded(now) - current.stay() + EXIT_MILLIS) / (double) EXIT_MILLIS, 0, 1) : 0;

		if (landed && event.level() == 3 && HygambleClient.config().effects && !HygambleClient.config().small) {
			screenGlow(graphics, event.color(), spin.sinceLanded(now) / 1000.0, 1 - exit);
		}

		begin(graphics);
		view.extract(graphics, scale(graphics.guiWidth(), graphics.guiHeight()), spin, event.level(), event.color(), SpinView.caption(event, current.coins(), note), exit, now);
		if (!landed && queue.size() > 1) {
			graphics.centeredText(Minecraft.getInstance().font, "+" + (queue.size() - 1) + " more", Scenes.WIDTH / 2,
					Scenes.STAGE + 2, 0xFFAAAAAA);
		}
		graphics.pose().popMatrix();
	}

	/** Moves the origin to the top left of the spin display. The caller pops the matrix. */
	static void begin(GuiGraphicsExtractor graphics) {
		Config config = HygambleClient.config();
		double scale = scale(graphics.guiWidth(), graphics.guiHeight());
		double w = Scenes.WIDTH * scale;
		double h = Scenes.HEIGHT * scale;
		double x = Math.clamp(config.spinX() * graphics.guiWidth() - w / 2, 0, Math.max(0, graphics.guiWidth() - w));
		double y = Math.clamp(config.spinY() * graphics.guiHeight() - h / 2, 0, Math.max(0, graphics.guiHeight() - h));
		graphics.pose().pushMatrix();
		graphics.pose().translate((float) Math.round(x), (float) Math.round(y));
		graphics.pose().scale((float) scale, (float) scale);
	}

	/** The configured size, or the largest step that fits on the screen. */
	static double scale(int width, int height) {
		double fit = Math.min(width / (double) Scenes.WIDTH, height / (double) Scenes.HEIGHT);
		double size = HygambleClient.config().spinScale();
		return size <= fit ? size : Math.max(Config.MIN_SCALE, Math.floor(fit / SCALE_STEP) * SCALE_STEP);
	}

	/** Rounded so that every pixel of the scene covers a whole number of real pixels. */
	static double wholeScale(double size, int width, int height) {
		double fit = Math.min(width / (double) Scenes.WIDTH, height / (double) Scenes.HEIGHT);
		double wanted = Math.min(size, fit);
		int guiScale = Math.max(1, (int) Minecraft.getInstance().getWindow().getGuiScale());
		double whole = Math.round(wanted * guiScale) / (double) guiScale;
		if (whole > fit) whole -= 1.0 / guiScale;
		return whole > 0 ? whole : wanted;
	}

	/** A short flash and a lasting glow at the edges of the screen, for the very rarest drops. */
	static void screenGlow(GuiGraphicsExtractor graphics, int color, double seconds, double fade) {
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
