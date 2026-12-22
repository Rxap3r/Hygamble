package dev.hygamble.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import dev.hygamble.core.DiceSpin;
import dev.hygamble.core.DropEvent;
import dev.hygamble.core.ReelSpin;
import dev.hygamble.core.SlotSpin;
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

	/** Dots per pixel of the scene, see {@link Raster#detail}. */
	private int detail = 1;
	private int maxDetail = 4;
	private static final int MAX_GROW = 3;
	/** How often each dot is repeated, so that big pixels stay sharp at any size. */
	private int grow = 1;
	/** Whether dots fall exactly on real pixels. Otherwise they are blended a little, or some would come out wider. */
	private boolean exact = true;
	/** Room around the scene, see {@link Scenes#side}. */
	private int side;
	private int top;
	private Spin fitted;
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

		id = Identifier.fromNamespaceAndPath(HygambleClient.ID, "spin/" + name);
	}

	/**
	 * Picks one dot per real pixel of the screen, or a whole fraction of that. Dice stay in big pixels on purpose.
	 *
	 * @param scale size of a scene pixel on the screen
	 */
	private void fit(Spin spin, double scale) {
		if (spin != fitted) {
			// Only between spins, as changing it blanks the picture for a moment.
			if (drawMillis > SLOW_MILLIS) maxDetail = Math.max(1, detail / 2);
			fitted = spin;
			if (spin instanceof ReelSpin reel) WORKER.execute(() -> Icons.prepare(reel.tiles()));
			if (spin instanceof SlotSpin slots) WORKER.execute(() -> Icons.prepare(slots.tiles()));
		}
		double real = scale * Minecraft.getInstance().getWindow().getGuiScale();
		boolean whole = real >= 1 && Math.abs(real - Math.round(real)) < 0.01;
		int needed = Math.max(1, whole ? (int) Math.round(real) : (int) Math.ceil(real));
		int dots = 1;
		if (!(spin instanceof DiceSpin)) {
			dots = needed;
			if (whole) while (dots > maxDetail) dots = dots % 2 == 0 ? dots / 2 : 1;
			else dots = Math.min(dots, maxDetail);
		}
		int repeat = whole || dots > 1 ? 1 : Math.min(MAX_GROW, needed);
		boolean sameSize = side == Scenes.side(spin) && top == Scenes.top(spin) && grow == repeat && exact == whole;
		if (dots == detail && sameSize || pending != null && !pending.isDone()) return;
		detail = dots;
		grow = repeat;
		exact = whole;
		side = Scenes.side(spin);
		top = Scenes.top(spin);
		pending = null;
		drawMillis = 0;
		// Registering the next texture closes this one.
		texture = null;
		shown = null;
	}

	/**
	 * Draws the scene with its top left corner at the current origin, one unit per pixel.
	 *
	 * @param scale size of a scene pixel on the screen
	 * @param caption name to show below once landed, or null to leave that space out
	 */
	void extract(GuiGraphicsExtractor graphics, double scale, Spin spin, int level, int color, Caption caption, double exit,
			long now) {
		fit(spin, scale);
		if (texture == null) {
			raster = Scenes.canvas(spin, detail);
			finished = new int[raster.pixels.length * grow * grow];
			texture = new Picture(id.toString(), new NativeImage(raster.width * grow, raster.height * grow, true), !exact);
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
				int row = raster.width * grow;
				for (int i = 0; i < finished.length; i++) {
					int argb = raster.pixels[i / row / grow * raster.width + i % row / grow];
					finished[i] = argb & 0xFF00FF00 | argb >> 16 & 0xFF | (argb & 0xFF) << 16;
				}
				drawMillis += ((System.nanoTime() - began) / 1e6 - drawMillis) * 0.1;
			});
		}

		// Until the first picture of a new spin is ready, the texture still holds the previous one.
		if (shown == spin) {
			int width = Scenes.WIDTH + side * 2;
			int height = top + (caption == null ? Scenes.STAGE : Scenes.HEIGHT);
			graphics.blit(RenderPipelines.GUI_TEXTURED, id, -side, -top, 0, 0, width, height, width, top + Scenes.HEIGHT);
		}
	}

	private static final class Picture extends DynamicTexture {
		Picture(String name, NativeImage image, boolean smooth) {
			super(() -> name, image);
			if (smooth) sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
		}
	}

	/**
	 * @param coins amount to count up below the name, or 0
	 * @param note small line below that, or null
	 */
	static Caption caption(DropEvent event, long coins, String note) {
		Letters letters = Icons.letters();
		if (letters == null) return null;
		String text = event.kind() == DropEvent.Kind.DICE ? "Rolled a " + event.face() + "!" : event.item();
		return new Caption(letters, text, event.kind() != DropEvent.Kind.DYE, coins, note, HygambleClient.config().effects);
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
