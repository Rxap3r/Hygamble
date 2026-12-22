package dev.hygamble.client;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.Locale;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.language.I18n;

/** Design, animation and general options. */
final class SettingsPage extends MenuPage {
	SettingsPage(CasinoScreen menu) {
		super(menu);
	}

	/** Below this window height the headings are left out, so that every setting fits. */
	private static final int COMPACT = 276;
	private static final String[] SIZES = {"Full screen", "Big", "Small"};

	/** Set after a click on the key setting, until the new key is pressed. */
	private boolean waiting;

	private boolean compact() {
		return height < COMPACT;
	}

	@Override
	void init() {
		int[] y = {compact() ? 47 : 57};
		row(SettingRow.choice(left + 7, y[0], rowWidth(), "Design", () -> "Colours and style of the menu and the animations.",
				() -> config.theme.title, d -> config.theme = config.theme.next()), y);
		row(SettingRow.toggle(left + 7, y[0], rowWidth(), "Confetti and glow", "Extra confetti, coins and glowing edges for the rarest drops.",
				() -> config.effects, () -> config.effects = !config.effects), y);
		if (!compact()) y[0] = 107;
		row(SettingRow.choice(left + 7, y[0], rowWidth(), "Animation size", this::sizeHelp, () -> SIZES[size()], d -> setSize(size() + d)), y);
		row(SettingRow.choice(left + 7, y[0], rowWidth(), "Animation length", () -> "How long the slot machine spins. The quick reel and dice are shorter.",
				() -> String.format(Locale.ROOT, "%.1f s", config.spinMillis / 1000.0),
				d -> config.spinMillis = 1500 + Math.floorMod((config.spinMillis - 1500) / 500 + d, 14) * 500), y);
		row(SettingRow.action(left + 7, y[0], rowWidth(), "Animation position", () -> "Drag the animation where you want it and scroll to resize.",
				() -> "Move...", () -> Minecraft.getInstance().gui.setScreen(new MoveScreen())), y);
		if (!compact()) y[0] = 175;
		row(SettingRow.toggle(left + 7, y[0], rowWidth(), "Sounds", "Sounds made by this mod.",
				() -> config.sounds, () -> config.sounds = !config.sounds), y);
		row(SettingRow.toggle(left + 7, y[0], rowWidth(), "Only on SkyBlock", "Turn off to use the mod on other servers and in single player.",
				() -> config.onlyOnSkyblock, () -> config.onlyOnSkyblock = !config.onlyOnSkyblock), y);
		row(SettingRow.action(left + 7, y[0], rowWidth(), "Menu key", this::keyHelp,
				() -> waiting ? "Press a key..." : keyName(HygambleClient.key()), () -> waiting = !waiting), y);
		row(SettingRow.toggle(left + 7, y[0], rowWidth(), "Show prices", "Counts up what a drop is worth. Price lists come from Hypixel and hysky.de.",
				() -> config.prices, () -> config.prices = !config.prices), y);
	}

	@Override
	void extract(GuiGraphicsExtractor graphics) {
		if (compact()) return;
		heading(graphics, "Look", 47);
		heading(graphics, "Animation", 97);
		heading(graphics, "General", 165);
	}

	@Override
	String help(int mouseX, int mouseY) {
		return waiting ? keyHelp() : "Point at a setting to see what it does.";
	}

	@Override
	boolean keyPressed(KeyEvent event) {
		if (!waiting) return false;
		// Escape keeps the old key, so that the menu cannot end up without one.
		if (event.key() != InputConstants.KEY_ESCAPE) HygambleClient.changeKey(InputConstants.getKey(event));
		stopWaiting();
		return true;
	}

	@Override
	boolean mouseClicked(MouseButtonEvent event) {
		if (!waiting) return false;
		// Left and right click only cancel; the other mouse buttons can be used.
		if (event.button() > 1) HygambleClient.changeKey(InputConstants.Type.MOUSE.getOrCreate(event.button()));
		stopWaiting();
		return true;
	}

	private void stopWaiting() {
		waiting = false;
		menu.refresh();
	}

	private String keyHelp() {
		if (waiting) return "Press the new key or a side mouse button. Escape cancels.";
		KeyMapping key = HygambleClient.key();
		String text = "Opens this menu and skips animations. Default: " + key.getDefaultKey().getDisplayName().getString() + ".";
		for (KeyMapping other : Minecraft.getInstance().options.keyMappings) {
			// Debug keys only work together with F3.
			if (other == key || key.isUnbound() || !other.same(key) || other.getName().startsWith("key.debug.")) continue;
			return text + " Also used for: " + I18n.get(other.getName()) + ".";
		}
		return text;
	}

	private static String keyName(KeyMapping key) {
		return key.getTranslatedKeyMessage().getString();
	}

	private int size() {
		return config.small ? 2 : config.focus ? 0 : 1;
	}

	private void setSize(int size) {
		int next = Math.floorMod(size, SIZES.length);
		config.small = next == 2;
		config.focus = next == 0;
	}

	private String sizeHelp() {
		return switch (size()) {
			case 0 -> "Hides chat and HUD until the animation is over.";
			case 1 -> "Big animation, with your chat and HUD still visible.";
			default -> "Small in a corner, so you can keep playing.";
		};
	}

	private void heading(GuiGraphicsExtractor graphics, String text, int y) {
		graphics.text(font, text, left + 8, y, 0xFF000000 | config.theme.text);
		graphics.fill(left + 13 + font.width(text), y + 4, right - 8, y + 5, menu.line());
	}
}
