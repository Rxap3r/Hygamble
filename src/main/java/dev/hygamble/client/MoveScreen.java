package dev.hygamble.client;

import dev.hygamble.core.Config;
import dev.hygamble.core.DropEvent;
import dev.hygamble.core.Spin;
import dev.hygamble.pixel.Scenes;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/** Drag the spin display around and scroll to resize it, with a live preview. */
final class MoveScreen extends Screen {
	private static final DropEvent SAMPLE = new DropEvent(DropEvent.Kind.DROP, "Necron's Handle", 0xAA00AA, 4, 0);
	private static final int PAUSE_MILLIS = 3000;

	private final Config config = HygambleClient.config();
	private final SpinView view = new SpinView("move");
	private Spin spin = start();

	MoveScreen() {
		super(Component.literal("Move spin display"));
	}

	private static Spin start() {
		Spin spin = SpinHud.spinFor(SAMPLE);
		spin.start(Util.getMillis());
		return spin;
	}

	@Override
	protected void init() {
		addRenderableWidget(new ThemedButton(width / 2 - 82, height - 26, 80, "Reset", false, b -> {
			Config defaults = new Config();
			config.hudX = defaults.hudX;
			config.hudY = defaults.hudY;
			config.hudScale = defaults.hudScale;
			HygambleClient.markDirty();
		}));
		addRenderableWidget(new ThemedButton(width / 2 + 2, height - 26, 80, "Done", false, b -> onClose()));
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		// No blur: the point is to see where the display ends up.
		graphics.fill(0, 0, width, height, 0x50000000);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		long now = Util.getMillis();
		if (spin.landed(now) && spin.sinceLanded(now) > PAUSE_MILLIS) spin = start();

		SpinHud.begin(graphics);
		graphics.fill(0, 0, Scenes.WIDTH, Scenes.HEIGHT, 0x30FFFFFF);
		view.extract(graphics, spin, SAMPLE.level(), SAMPLE.color(), SpinView.caption(SAMPLE), 0, now);
		graphics.outline(0, 0, Scenes.WIDTH, Scenes.HEIGHT, 0xFF000000 | config.theme.trim);
		graphics.pose().popMatrix();

		super.extractRenderState(graphics, mouseX, mouseY, delta);
		graphics.centeredText(font, String.format("Drag to move, scroll to resize (%.0f%%)", config.hudScale * 100),
				width / 2, height - 38, 0xFFFFFFFF);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		double scale = SpinHud.scale(width, height);
		double marginX = Math.min(0.5, Scenes.WIDTH * scale / 2 / width);
		double marginY = Math.min(0.5, Scenes.HEIGHT * scale / 2 / height);
		// Keep the stored position inside the screen, so dragging back reacts at once.
		config.hudX = Math.clamp(Math.clamp(config.hudX, marginX, 1 - marginX) + dx / width, marginX, 1 - marginX);
		config.hudY = Math.clamp(Math.clamp(config.hudY, marginY, 1 - marginY) + dy / height, marginY, 1 - marginY);
		HygambleClient.markDirty();
		return true;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
		// One step is one real pixel per scene pixel, see SpinHud.scale.
		double step = 1.0 / Math.max(1, (int) minecraft.getWindow().getGuiScale());
		config.hudScale = Math.clamp(SpinHud.scale(width, height) + Math.signum(vertical) * step, 0.5, 2);
		HygambleClient.markDirty();
		return true;
	}

	@Override
	public void onClose() {
		HygambleClient.openCasino();
	}

	@Override
	public void removed() {
		HygambleClient.saveIfDirty();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
