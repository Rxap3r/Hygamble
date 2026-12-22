package dev.hygamble.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hygamble.core.CardSpin;
import dev.hygamble.core.Config;
import dev.hygamble.core.Dungeon;
import dev.hygamble.core.Dungeon.Loot;
import dev.hygamble.core.DropParser;
import dev.hygamble.core.Entry;
import dev.hygamble.pixel.Caption;
import dev.hygamble.pixel.Letters;
import dev.hygamble.pixel.Scenes;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.Util;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

/**
 * Covers dungeon reward menus with a card game before their loot can be seen. The menu itself is never touched and
 * nothing is clicked in it; while covered it just gets no input.
 */
public final class DungeonCards {
	/** Give up and show the menu if it does not look like a reward menu after this long. */
	private static final int LOAD_MILLIS = 1500;
	/** Items can arrive over several ticks, so wait until nothing has changed for this many. */
	private static final int SETTLED_TICKS = 3;
	private static final int REVEAL_MILLIS = 3200;
	private static final int BLANK_MILLIS = 1600;
	private static final int EXIT_MILLIS = 300;
	private static final String[] PROMPTS = {"Open a card", "Open another", "The last one..."};
	private static int maxDetail = 4;
	private static final int BLANK_COLOR = 0xA8A4B8;

	private static final SpinView VIEW = new SpinView("cards");

	/** The covered menu, or null. */
	private static AbstractContainerMenu menu;
	private static boolean run;
	private static long openedAt;
	private static List<Loot> loot = List.of();
	private static int settled;
	private static CardSpin spin;
	private static Loot prize;
	private static boolean landed;

	/** Contents already revealed, so going back to a menu does not play again. */
	private static final Set<String> seen = new HashSet<>();
	private static boolean played;
	/** Set at Croesus, where the page of the run has already given away what its chests hold. */
	private static boolean runShown;
	private static Object world;

	private DungeonCards() {
	}

	static void register() {
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (screen instanceof AbstractContainerScreen<?> container) opened(container);
		});
		ClientTickEvents.END_CLIENT_TICK.register(DungeonCards::tick);
	}

	/** A dungeon has just been finished. */
	static void newRun() {
		played = false;
		runShown = false;
	}

	private static void opened(AbstractContainerScreen<?> screen) {
		if (!(screen.getMenu() instanceof ChestMenu chest) || !HygambleClient.active()) return;
		String title = DropParser.clean(screen.getTitle().getString());
		if (Dungeon.isRunList(title)) newRun();

		boolean isRun = Dungeon.isRun(title);
		if (!isRun && !Dungeon.isChest(title)) return;
		if (HygambleClient.config().dungeon == Dungeon.Mode.OFF || !isRun && runShown) return;

		// Also called when the window is resized, which must not start over.
		if (menu != chest) {
			uncover();
			menu = chest;
			run = isRun;
			openedAt = Util.getMillis();
		}

		ScreenMouseEvents.allowMouseClick(screen).register((s, event) -> {
			if (!covers(s)) return true;
			click(s, event.x(), event.y());
			return false;
		});
		ScreenMouseEvents.allowMouseRelease(screen).register((s, event) -> !covers(s));
		ScreenMouseEvents.allowMouseDrag(screen).register((s, event, dx, dy) -> !covers(s));
		ScreenMouseEvents.allowMouseScroll(screen).register((s, x, y, dx, dy) -> !covers(s));
		ScreenKeyboardEvents.allowKeyPress(screen).register((s, event) -> {
			if (!covers(s) || event.key() == InputConstants.KEY_ESCAPE
					|| Minecraft.getInstance().options.keyInventory.matches(event)) return true;
			if (event.key() == InputConstants.KEY_G) skip();
			else if (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_SPACE) next();
			return false;
		});
	}

	/** Whether this screen is hidden behind the cards. */
	public static boolean covers(Screen screen) {
		return menu != null && screen instanceof AbstractContainerScreen<?> container && container.getMenu() == menu;
	}

	/** The running game, or null. */
	public static CardSpin spin() {
		return spin;
	}

	private static void uncover() {
		// Only between games, as changing it blanks the picture for a moment.
		if (spin != null && VIEW.slow()) maxDetail = Math.max(1, maxDetail / 2);
		menu = null;
		spin = null;
		prize = null;
		landed = false;
		loot = List.of();
		settled = 0;
	}

	private static void tick(Minecraft client) {
		if (client.level != world) {
			world = client.level;
			newRun();
		}
		if (menu == null) return;
		// Closed before the end: nothing was revealed, so it plays again next time.
		if (!covers(client.gui.screen())) {
			uncover();
			return;
		}

		long now = Util.getMillis();
		if (spin == null) {
			load(now);
			return;
		}
		if (spin.pollStep(now) && !spin.landed(now)) Sounds.heartbeat();
		if (!spin.landed(now)) return;
		if (!landed) {
			landed = true;
			Sounds.win(prize == null ? -1 : prize.level());
			finish();
		}
		if (spin.sinceLanded(now) > stay()) uncover();
	}

	/** Waits for the contents, then decides whether there is anything to play for. */
	private static void load(long now) {
		List<Loot> current = read();
		settled = !current.isEmpty() && current.equals(loot) ? settled + 1 : 0;
		loot = current;
		if (settled < SETTLED_TICKS) {
			if (now - openedAt > LOAD_MILLIS) uncover();
			return;
		}

		Config config = HygambleClient.config();
		Optional<Loot> best = Dungeon.best(loot);
		boolean everyRun = config.dungeon == Dungeon.Mode.EVERY_RUN && !played;
		if (seen.contains(key()) || best.isEmpty() && !everyRun) {
			finish();
			uncover();
			return;
		}
		prize = best.orElse(null);
		Entry entry = prize == null ? null : new Entry(prize.item(), prize.color());
		spin = new CardSpin(entry, Math.max(1200, config.spinMillis * 2 / 5), now);
	}

	/** Called once the contents are no secret any more. */
	private static void finish() {
		seen.add(key());
		played = true;
		if (run) runShown = true;
		for (Loot item : loot) {
			if (!item.item().contains("Essence") && HygambleClient.config().see(item.item())) HygambleClient.markDirty();
		}
	}

	private static String key() {
		return String.join("\n", loot.stream().map(Loot::item).toList());
	}

	/** The loot in the covered menu, or nothing while it is still loading. */
	private static List<Loot> read() {
		List<Loot> found = new ArrayList<>();
		boolean ready = false;
		int size = ((ChestMenu) menu).getRowCount() * 9;
		for (int slot = 0; slot < size; slot++) {
			ItemStack stack = menu.slots.get(slot).getItem();
			if (stack.isEmpty()) continue;
			Component hover = stack.getHoverName();
			String name = DropParser.clean(hover.getString());
			List<Component> lore = stack.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines();
			List<String> lines = lore.stream().map(l -> DropParser.clean(l.getString())).toList();

			if (run) {
				if (!Dungeon.isChest(name)) continue;
				for (int line : Dungeon.contents(lines)) add(found, lines.get(line), color(lore.get(line)));
				ready = true;
			} else if (name.contains(Dungeon.OPEN_BUTTON)) {
				ready = true;
			} else if (name.equals("Enchanted Book") && !lines.isEmpty()) {
				add(found, lines.getFirst(), color(lore.getFirst()));
			} else if (!name.isEmpty() && !name.equals("Close") && !name.equals("Go Back") && !name.equals("Reroll Chest")) {
				add(found, name, color(hover));
			}
		}
		return ready ? found : List.of();
	}

	private static void add(List<Loot> found, String name, int color) {
		found.add(Dungeon.loot(name, color, HygambleClient.config()));
	}

	/** The first colour in the text, given either as a style or as an old formatting code. */
	private static int color(Component text) {
		return text.visit((style, part) -> {
			for (int i = 0; i + 1 < part.length() && part.charAt(i) == '§'; i += 2) {
				var format = net.minecraft.ChatFormatting.getByCode(part.charAt(i + 1));
				TextColor color = format == null ? null : TextColor.fromLegacyFormat(format);
				if (color != null) return Optional.of(color.getValue());
			}
			return Optional.ofNullable(style.getColor()).map(TextColor::getValue);
		}, net.minecraft.network.chat.Style.EMPTY).orElse(0xFFAA00);
	}

	private static int stay() {
		return prize == null ? BLANK_MILLIS : REVEAL_MILLIS;
	}

	private static void click(Screen screen, double x, double y) {
		if (spin == null) return;
		long now = Util.getMillis();
		if (spin.landed(now)) leave(now);
		else if (spin.open(card(screen, x, y), now)) Sounds.card();
	}

	/** The same without a mouse. */
	private static void next() {
		if (spin == null) return;
		long now = Util.getMillis();
		if (spin.landed(now)) leave(now);
		else if (spin.openNext(now)) Sounds.card();
	}

	/** One more press moves on, but not one made in the heat of the reveal. */
	private static void leave(long now) {
		if (spin.sinceLanded(now) > 600) uncover();
	}

	private static void skip() {
		if (spin == null) return;
		long now = Util.getMillis();
		while (spin.openNext(now)) continue;
		spin.skip(now);
	}

	private static double scale(int width, int height) {
		return SpinHud.wholeScale(Math.min(2, height * 0.8 / Scenes.HEIGHT), width, height);
	}

	/** The card at a point of the screen, or -1. */
	private static int card(Screen screen, double x, double y) {
		double scale = scale(screen.width, screen.height);
		return Scenes.cardAt((x - Math.round((screen.width - Scenes.WIDTH * scale) / 2)) / scale,
				(y - Math.round((screen.height - Scenes.HEIGHT * scale) / 2)) / scale);
	}

	/** Draws the game in place of the whole screen. */
	public static void extract(Screen screen, GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		graphics.nextStratum();
		graphics.fill(0, 0, screen.width, screen.height, 0xF00C0812);
		if (spin == null) return;

		long now = Util.getMillis();
		spin.hover(card(screen, mouseX, mouseY), now);
		double exit = spin.landed(now) ? Math.clamp((spin.sinceLanded(now) - stay() + EXIT_MILLIS) / (double) EXIT_MILLIS, 0, 1) : 0;
		int level = prize == null ? 0 : prize.level();
		int color = prize == null ? BLANK_COLOR : prize.color();
		if (prize != null && level == 3 && spin.landed(now) && HygambleClient.config().effects) {
			SpinHud.screenGlow(graphics, color, spin.sinceLanded(now) / 1000.0, 1 - exit);
		}

		double scale = scale(screen.width, screen.height);
		// One dot per real pixel of the screen, as cards turn slowly enough for every jagged step to be seen.
		int dots = (int) Math.round(scale * Minecraft.getInstance().getWindow().getGuiScale());
		while (dots > maxDetail) dots = dots % 2 == 0 ? dots / 2 : 1;
		VIEW.detail(Math.max(1, dots));
		graphics.pose().pushMatrix();
		graphics.pose().translate(Math.round((screen.width - Scenes.WIDTH * scale) / 2),
				Math.round((screen.height - Scenes.HEIGHT * scale) / 2));
		graphics.pose().scale((float) scale, (float) scale);
		Letters letters = Icons.letters();
		String text = spin.last() < 0 ? PROMPTS[CardSpin.CARDS - spin.left()] : prize == null ? "Nothing this time" : prize.item();
		VIEW.extract(graphics, spin, level, color,
				letters == null ? null : new Caption(letters, text, prize != null && !text.endsWith(" Dye")), exit, now);
		graphics.pose().popMatrix();
	}
}
