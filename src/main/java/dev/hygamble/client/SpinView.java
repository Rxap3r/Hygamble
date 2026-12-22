package dev.hygamble.client;

import com.mojang.blaze3d.platform.NativeImage;
import dev.hygamble.core.DropEvent;
import dev.hygamble.core.Spin;
import dev.hygamble.core.Theme;
import dev.hygamble.pixel.Caption;
import dev.hygamble.pixel.Letters;
import dev.hygamble.pixel.Raster;
import dev.hygamble.pixel.Scenes;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import org.lwjgl.system.MemoryUtil;

/**
 * Draws spins into a small texture and puts it on screen. The drawing happens on a background thread, so that it
 * never costs the game frame time. Each place that shows spins needs its own view.
 */
final class SpinView {
	/** Allows a new picture for every frame up to about 165 frames per second. */
	private static final int FRAME_MILLIS = 6;
	private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(task -> {
		Thread thread = new Thread(task, "Hygamble animation");
		thread.setDaemon(true);
		return thread;
	});

	private final Identifier id;
	/** Longest average time per picture that still looks smooth. */
	private static final double SLOW_MILLIS = 20;

	private int detail;
	/** Running average, written by the worker. */
	private volatile double drawMillis;
	/** Colours of the finished picture in the byte order of textures. */
	private int[] finished;
	/** Only touched by the worker while a picture is pending, and by the game otherwise. */
	private Raster raster;
	private DynamicTexture texture;
	private Future<?> pending;
	private Spin pendingSpin;
	private Spin shown;
	private long requestedAt;

	SpinView(String name) {
		this(name, 1);
	}

	/** @param detail dots per pixel of the scene */
	SpinView(String name, int detail) {
		this.detail = detail;
		id = Identifier.fromNamespaceAndPath(HygambleClient.ID, "spin/" + name);
	}

	/** Whether this computer struggles with the current detail. */
	boolean slow() {
		return drawMillis > SLOW_MILLIS;
	}

	/** Changes the number of dots per pixel, at the latest once the picture in progress is done. */
	void detail(int wanted) {
		if (wanted == detail || pending != null) return;
		detail = wanted;
		// Registering the next texture closes this one.
		texture = null;
		shown = null;
		drawMillis = 0;
	}

	/**
	 * Draws the scene with its top left corner at the current origin, one unit per pixel.
	 *
	 * @param caption name to show below once landed, or null to leave that space out
	 */
	void extract(GuiGraphicsExtractor graphics, Spin spin, int level, int color, Caption caption, double exit, long now) {
		if (texture == null) {
			raster = Scenes.canvas(detail);
			finished = new int[raster.pixels.length];
			texture = new DynamicTexture(() -> id.toString(), new NativeImage(raster.width, raster.height, true));
			Minecraft.getInstance().getTextureManager().register(id, texture);
		}

		if (pending != null && pending.isDone()) upload();
		if (pending == null && now - requestedAt >= FRAME_MILLIS) {
			Theme theme = HygambleClient.config().theme;
			int shownLevel = HygambleClient.config().effects ? level : Math.min(level, 1);
			pendingSpin = spin;
			requestedAt = now;
			pending = WORKER.submit(() -> {
				long began = System.nanoTime();
				Scenes.draw(raster, spin, theme, entry -> Icons.get(entry.label()), shownLevel, color, caption, exit, now);
				for (int i = 0; i < finished.length; i++) {
					int argb = raster.pixels[i];
					finished[i] = argb & 0xFF00FF00 | argb >> 16 & 0xFF | (argb & 0xFF) << 16;
				}
				drawMillis += ((System.nanoTime() - began) / 1e6 - drawMillis) * 0.1;
			});
		}

		// Until the first picture of a new spin is ready, the texture still holds the previous one.
		if (shown == spin) {
			int height = caption == null ? Scenes.STAGE : Scenes.HEIGHT;
			graphics.blit(RenderPipelines.GUI_TEXTURED, id, 0, 0, 0, 0, Scenes.WIDTH, height, Scenes.WIDTH, Scenes.HEIGHT);
		}
	}

	static Caption caption(DropEvent event) {
		Letters letters = Icons.letters();
		if (letters == null) return null;
		String text = event.kind() == DropEvent.Kind.DICE ? "Rolled a " + event.face() + "!" : event.item();
		return new Caption(letters, text, event.kind() != DropEvent.Kind.DYE);
	}

	private void upload() {
		try {
			pending.get();
			MemoryUtil.memIntBuffer(texture.getPixels().getPointer(), finished.length).put(finished);
			texture.upload();
			shown = pendingSpin;
		} catch (ExecutionException e) {
			HygambleClient.LOGGER.error("Could not draw a spin", e.getCause());
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		} finally {
			pending = null;
		}
	}
}
