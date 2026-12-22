package dev.hygamble.client;

import com.mojang.blaze3d.platform.NativeImage;
import dev.hygamble.core.Spin;
import dev.hygamble.core.Theme;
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
	/** Only touched by the worker while a picture is pending, and by the game otherwise. */
	private final Raster raster = Scenes.canvas();
	private DynamicTexture texture;
	private Future<?> pending;
	private Spin pendingSpin;
	private Spin shown;
	private long requestedAt;

	SpinView(String name) {
		id = Identifier.fromNamespaceAndPath(HygambleClient.ID, "spin/" + name);
	}

	/** Draws the scene with its top left corner at the current origin, one unit per pixel. */
	void extract(GuiGraphicsExtractor graphics, Spin spin, int level, int color, double exit, long now) {
		if (texture == null) {
			texture = new DynamicTexture(() -> id.toString(), new NativeImage(Scenes.WIDTH, Scenes.HEIGHT, true));
			Minecraft.getInstance().getTextureManager().register(id, texture);
		}

		if (pending != null && pending.isDone()) upload();
		if (pending == null && now - requestedAt >= FRAME_MILLIS) {
			Theme theme = HygambleClient.config().theme;
			int shownLevel = HygambleClient.config().effects ? level : Math.min(level, 1);
			pendingSpin = spin;
			requestedAt = now;
			pending = WORKER.submit(() ->
					Scenes.draw(raster, spin, theme, entry -> Icons.get(entry.label()), shownLevel, color, exit, now));
		}

		// Until the first picture of a new spin is ready, the texture still holds the previous one.
		if (shown == spin) {
			graphics.blit(RenderPipelines.GUI_TEXTURED, id, 0, 0, 0, 0, Scenes.WIDTH, Scenes.HEIGHT, Scenes.WIDTH, Scenes.HEIGHT);
		}
	}

	private void upload() {
		try {
			pending.get();
			NativeImage image = texture.getPixels();
			for (int y = 0; y < Scenes.HEIGHT; y++) {
				for (int x = 0; x < Scenes.WIDTH; x++) image.setPixel(x, y, raster.pixels[y * Scenes.WIDTH + x]);
			}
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
