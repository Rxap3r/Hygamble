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
		addRenderableWidget(new ThemedButton(width / 2 - 82, height - 28, 80, "Reset", false, b -> {
			config.resetPlace();
			HygambleClient.markDirty();
		}));
		addRenderableWidget(new ThemedButton(width / 2 + 2, height - 28, 80, "Done", false, b -> onClose()));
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
		view.extract(graphics, SpinHud.scale(width, height), spin, SAMPLE.level(), SAMPLE.color(), SpinView.caption(SAMPLE), 0, now);
		graphics.outline(0, 0, Scenes.WIDTH, Scenes.HEIGHT, 0xFF000000 | config.theme.trim);
		graphics.pose().popMatrix();

		// Behind the text and buttons, or the hearts and hotbar would shine through.
		ThemedButton.slab(graphics, width / 2 - 120, height - 46, 240, 43, 3, config.theme.panel, config.theme.trim);
		super.extractRenderState(graphics, mouseX, mouseY, delta);
		graphics.centeredText(font, String.format("Drag to move, scroll to resize (%.0f%%)", SpinHud.scale(width, height) * 100),
				width / 2, height - 40, 0xFFFFFFFF);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		double scale = SpinHud.scale(width, height);
		double marginX = Math.min(0.5, Scenes.WIDTH * scale / 2 / width);
		double marginY = Math.min(0.5, Scenes.HEIGHT * scale / 2 / height);
		// Keep the stored position inside the screen, so dragging back reacts at once.
		config.place(Math.clamp(Math.clamp(config.spinX(), marginX, 1 - marginX) + dx / width, marginX, 1 - marginX),
				Math.clamp(Math.clamp(config.spinY(), marginY, 1 - marginY) + dy / height, marginY, 1 - marginY), config.spinScale());
		HygambleClient.markDirty();
		return true;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
		// One step is one real pixel per scene pixel, see SpinHud.scale.
		double step = 1.0 / Math.max(1, (int) minecraft.getWindow().getGuiScale());
		config.place(config.spinX(), config.spinY(),
				Math.clamp(SpinHud.scale(width, height) + Math.signum(vertical) * step, Config.MIN_SCALE, 2));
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
