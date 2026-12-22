package dev.hygamble.client;

import dev.hygamble.core.Catalog;
import dev.hygamble.core.DiceSpin;
import dev.hygamble.core.DropEvent;
import dev.hygamble.core.Entry;
import dev.hygamble.core.ReelSpin;
import dev.hygamble.core.Spin;
import java.util.ArrayDeque;
import java.util.Queue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/** Plays queued spins over the game and releases the held-back chat message once each one lands. */
public final class SpinHud {
	private static final int MAX_QUEUE = 5;
	private static final int REVEAL_MILLIS = 1800;

	private record Pending(DropEvent event, Component message, Spin spin) {
	}

	private final Queue<Pending> queue = new ArrayDeque<>();
	private boolean revealed;

	/** Returns false when the queue is full. */
	public boolean enqueue(DropEvent event, Component message) {
		if (queue.size() >= MAX_QUEUE) return false;
		int millis = HygambleClient.config().spinMillis;
		Spin spin = event.kind() == DropEvent.Kind.DICE
				? new DiceSpin(event.face(), millis, HygambleClient.RANDOM)
				: new ReelSpin(new Entry(event.item(), event.color()), Catalog.fillers(event.kind()), millis,
						HygambleClient.RANDOM);
		queue.add(new Pending(event, message, spin));
		return true;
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
			Sounds.win(current.event().kind() != DropEvent.Kind.DICE || current.event().face() > 3);
			HygambleClient.show(current.message());
		}
		if (spin.sinceLanded(now) > REVEAL_MILLIS) queue.remove();
	}

	public boolean busy() {
		return !queue.isEmpty();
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
			if (pending != queue.peek() || !revealed) {
				HygambleClient.LOGGER.info("Unrevealed: {}", pending.message().getString());
			}
		}
		queue.clear();
		revealed = false;
	}

	public void extract(GuiGraphicsExtractor graphics) {
		Pending current = queue.peek();
		if (current == null || !current.spin().started()) return;

		long now = Util.getMillis();
		Font font = Minecraft.getInstance().font;
		int cx = graphics.guiWidth() / 2;
		int top = graphics.guiHeight() / 5;
		boolean landed = current.spin().landed(now);

		if (current.spin() instanceof ReelSpin reel) {
			SpinRenderer.reel(graphics, font, reel, cx, top, Math.min(360, graphics.guiWidth() - 20), now);
		} else if (current.spin() instanceof DiceSpin dice) {
			SpinRenderer.die(graphics, font, dice.face(now), cx - 24, top, 48);
		}

		if (landed) {
			String text = current.event().kind() == DropEvent.Kind.DICE
					? current.event().item() + ": " + current.event().face() : current.event().item();
			graphics.centeredText(font, text, cx, top + 56, 0xFF000000 | current.event().color());
		} else if (queue.size() > 1) {
			graphics.centeredText(font, "+" + (queue.size() - 1) + " more", cx, top + 56, 0xFFAAAAAA);
		}
	}
}
