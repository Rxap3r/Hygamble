package dev.hygamble.client;

import com.mojang.blaze3d.platform.NativeImage;
import dev.hygamble.core.Spin;
import dev.hygamble.core.Theme;
import dev.hygamble.pixel.Raster;
import dev.hygamble.pixel.Scenes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/** Draws spins into a small texture and puts it on screen. Each place that shows spins needs its own. */
final class SpinView {
	/** The scene is redrawn at most about 60 times a second, however fast the game runs. */
	private static final int FRAME_MILLIS = 15;

	private final Identifier id;
	private final Raster raster = Scenes.canvas();
	private DynamicTexture texture;
	private Spin drawn;
	private long drawnAt;

	SpinView(String name) {
		id = Identifier.fromNamespaceAndPath(HygambleClient.ID, "spin/" + name);
	}

	/** Draws the scene with its top left corner at the current origin, one unit per pixel. */
	void extract(GuiGraphicsExtractor graphics, Spin spin, int level, int color, double exit, long now) {
		if (texture == null) {
			texture = new DynamicTexture(() -> id.toString(), new NativeImage(Scenes.WIDTH, Scenes.HEIGHT, true));
			Minecraft.getInstance().getTextureManager().register(id, texture);
		}

		if (spin != drawn || now - drawnAt >= FRAME_MILLIS) {
			Theme theme = HygambleClient.config().theme;
			Scenes.draw(raster, spin, theme, entry -> Icons.get(entry.label()),
					HygambleClient.config().effects ? level : Math.min(level, 1), color, exit, now);
			NativeImage image = texture.getPixels();
			for (int y = 0; y < Scenes.HEIGHT; y++) {
				for (int x = 0; x < Scenes.WIDTH; x++) image.setPixel(x, y, raster.pixels[y * Scenes.WIDTH + x]);
			}
			texture.upload();
			drawn = spin;
			drawnAt = now;
		}

		graphics.blit(RenderPipelines.GUI_TEXTURED, id, 0, 0, 0, 0, Scenes.WIDTH, Scenes.HEIGHT, Scenes.WIDTH, Scenes.HEIGHT);
	}
}
