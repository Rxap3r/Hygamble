package dev.hygamble.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hygamble.core.CardSpin;
import dev.hygamble.core.Config;
import dev.hygamble.core.CountUp;
import dev.hygamble.core.Dungeon;
import dev.hygamble.core.Dungeon.Chest;
import dev.hygamble.core.Dungeon.Loot;
import dev.hygamble.core.DropParser;
import dev.hygamble.core.Entry;
import dev.hygamble.core.Revealed;
import dev.hygamble.pixel.Caption;
import dev.hygamble.pixel.Letters;
import dev.hygamble.pixel.Scenes;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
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
	/** A full menu that still has nothing to open after this many ticks is not a reward menu, or already opened. */
	private static final int NO_REWARD_TICKS = 10;
	/** Time for the background to turn dark once the cards are dealt. */
	private static final int DARKEN_MILLIS = 200;
	private static final int REVEAL_MILLIS = 3200;
	private static final int BLANK_MILLIS = 1600;
	private static final int EXIT_MILLIS = 300;
	private static final String[] PROMPTS = {"Open a card", "Open another", "The last one..."};
	private static final String[] AUTO_PROMPTS = {"The first card...", "The second card...", "The last one..."};
	/** Milliseconds until the hint to click appears. */
	private static final int HINT_MILLIS = 1200;
	private static final int BLANK_COLOR = 0xA8A4B8;

	private static final SpinView VIEW = new SpinView("cards");

	/** The covered menu, or null. */
	private static AbstractContainerMenu menu;
	/** The screen of a test, or null. */
	private static Preview preview;
	private static String title;
	private static boolean run;
	private static long openedAt;
	private static List<Chest> chests = List.of();
	private static int settled;
	private static int filled;
	private static int filledTicks;
	private static long dealtAt;
	private static CardSpin spin;
	private static Loot prize;
	/** Chest that holds the prize, or null if that is clear. */
	private static String prizeChest;
	/** What the prize is worth, or 0. */
	private static long coins;
	private static boolean landed;
	/** When the result began to leave, or -1. */
	private static long leavingAt = -1;

	private static final Revealed revealed = new Revealed();
	private static boolean played;
	/** Set at Croesus, where the cards are for all chests of a run at once. */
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

	/** Stands in for a reward menu, to try the cards without a dungeon. */
	private static final class Preview extends Screen {
		Preview() {
			super(Component.literal("Dungeon cards"));
		}

		@Override
		public boolean isPauseScreen() {
			return false;
		}
	}

	/** Deals the cards as a test. Nothing about it is remembered. */
	static void preview(String item) {
		uncover();
		preview = new Preview();
		Minecraft.getInstance().gui.setScreen(preview);
		prize = item == null ? null : Dungeon.loot(item, 0xFFAA00, new Config());
		deal(Util.getMillis());
	}

	/** A dungeon has just been finished. */
	static void newRun() {
		played = false;
		runShown = false;
		revealed.newRun();
	}

	private static void opened(AbstractContainerScreen<?> screen) {
		if (!(screen.getMenu() instanceof ChestMenu chest) || !HygambleClient.active()) return;
		String name = DropParser.clean(screen.getTitle().getString());
		if (Dungeon.isRunList(name)) newRun();

		boolean isRun = Dungeon.isRun(name);
		if (!isRun && !Dungeon.isChest(name)) return;
		// The server can send the same menu again. The cards on the table stay.
		if (menu != null && menu != chest && spin != null && name.equals(title)) {
			menu = chest;
			return;
		}
		if (HygambleClient.config().dungeon == Dungeon.Mode.OFF || runShown) return;

		// Also called when the window is resized, which must not start over.
		if (menu != chest) {
			uncover();
			menu = chest;
			title = name;
			run = isRun;
			openedAt = Util.getMillis();
		}
	}

	/** @return whether the cards took the click */
	public static boolean mouseClicked(Screen screen, MouseButtonEvent event) {
		if (!covers(screen)) return false;
		if (HygambleClient.key().matchesMouse(event)) skip();
		else click(screen, event.x(), event.y());
		return true;
	}

	/** @return whether the cards took the key. The keys that close a menu still do. */
	public static boolean keyPressed(Screen screen, KeyEvent event) {
		if (!covers(screen) || event.key() == InputConstants.KEY_ESCAPE
				|| Minecraft.getInstance().options.keyInventory.matches(event)) return false;
		if (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_SPACE) next();
		else if (HygambleClient.key().matches(event)) skip();
		return true;
	}

	/** Whether this screen is hidden behind the cards. */
	public static boolean covers(Screen screen) {
		if (preview != null) return screen == preview;
		return menu != null && screen instanceof AbstractContainerScreen<?> container && container.getMenu() == menu;
	}

	/** The running game, or null. */
	public static CardSpin spin() {
		return spin;
	}

	private static void uncover() {
		Preview shown = preview;
		preview = null;
		if (shown != null && Minecraft.getInstance().gui.screen() == shown) Minecraft.getInstance().gui.setScreen(null);
		menu = null;
		spin = null;
		prize = null;
		prizeChest = null;
		landed = false;
		leavingAt = -1;
		chests = List.of();
		settled = 0;
		filled = 0;
		filledTicks = 0;
	}

	private static void tick(Minecraft client) {
		if (client.level != world) {
			world = client.level;
			newRun();
		}
		if (menu == null && preview == null) return;
		// Closed before the end. The cards were dealt, so next time the menu just opens.
		if (!covers(client.gui.screen())) {
			uncover();
			return;
		}

		long now = Util.getMillis();
		if (spin == null) {
			load(now);
			return;
		}
		if (spin.due(HygambleClient.config().cardPace.millis, now) && spin.openNext(now)) Sounds.card();
		if (spin.pollStep(now) && !spin.landed(now)) Sounds.heartbeat();
		if (!spin.landed(now)) return;
		if (!landed) {
			landed = true;
			Sounds.win(prize == null ? -1 : prize.level());
			finish();
		}
		Sounds.count(coins, spin.sinceLanded(now));
		if (leavingAt < 0 && !HygambleClient.config().cardsWait && spin.sinceLanded(now) > stay() - EXIT_MILLIS) leavingAt = now;
		if (leavingAt >= 0 && now - leavingAt > EXIT_MILLIS) uncover();
	}

	/** Waits for the contents, then decides whether there is anything to play for. */
	private static void load(long now) {
		List<Chest> current = read();
		settled = !current.isEmpty() && current.equals(chests) ? settled + 1 : 0;
		chests = current;
		if (settled < SETTLED_TICKS) {
			int before = filled;
			filled = (int) menu.slots.stream().limit(((ChestMenu) menu).getRowCount() * 9L).filter(slot -> slot.hasItem()).count();
			filledTicks = current.isEmpty() && filled > 0 && filled == before ? filledTicks + 1 : 0;
			if (filledTicks >= NO_REWARD_TICKS || now - openedAt > LOAD_MILLIS) uncover();
			return;
		}

		Config config = HygambleClient.config();
		// Chests whose loot is no secret are left out. Some of them may have been opened inside the dungeon.
		List<Chest> fresh = chests.stream().filter(c -> !c.loot().isEmpty() && !revealed.contains(c)).toList();
		Optional<Dungeon.Prize> best = Dungeon.prize(fresh, item -> PriceLoader.of(item, -1), config);
		boolean everyRun = config.dungeon == Dungeon.Mode.EVERY_RUN && !played && fresh.size() == chests.size();
		if (best.isEmpty() && !everyRun) {
			remember();
			finish();
			uncover();
			return;
		}
		prize = best.map(Dungeon.Prize::loot).orElse(null);
		prizeChest = run ? best.map(Dungeon.Prize::chest).orElse(null) : null;
		remember();
		deal(now);
	}

	private static void deal(long now) {
		dealtAt = now;
		coins = prize == null ? 0 : PriceLoader.of(prize.item(), -1);
		Icons.refresh();
		Entry entry = prize == null ? null : new Entry(prize.item(), prize.color());
		if (entry != null) Icons.prepare(List.of(entry));
		Config config = HygambleClient.config();
		int duration = config.cardPace == Dungeon.Pace.FAST ? 700 : Math.max(1200, config.spinMillis * 2 / 5);
		spin = new CardSpin(entry, duration, now);
	}

	/** From now on this menu opens without cards, also if the player closes it before the end. */
	private static void remember() {
		for (Chest chest : chests) if (!chest.loot().isEmpty()) revealed.add(chest);
		played = true;
		if (run) runShown = true;
	}

	/** Called once the contents are no secret any more. */
	private static void finish() {
		if (preview != null) return;
		for (Chest chest : chests) for (Loot item : chest.loot()) {
			if (!item.item().contains("Essence") && HygambleClient.config().see(item.item())) HygambleClient.markDirty();
		}
	}

	/** The loot in the covered menu, or nothing while it is still loading. */
	private static List<Chest> read() {
		List<Chest> all = new ArrayList<>();
		long cost = 0;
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
				List<Loot> inside = new ArrayList<>();
				if (!Dungeon.isOpened(lines)) for (int line : Dungeon.contents(lines)) add(inside, lines.get(line), color(lore.get(line)));
				all.add(new Chest(name, inside, Dungeon.cost(lines)));
				ready = true;
			} else if (name.contains(Dungeon.OPEN_BUTTON)) {
				ready = true;
				cost = Dungeon.cost(lines);
			} else if (name.equals("Enchanted Book") && !lines.isEmpty()) {
				add(found, lines.getFirst(), color(lore.getFirst()));
			} else if (!name.isEmpty() && !name.equals("Close") && !name.equals("Go Back") && !name.equals("Reroll Chest")) {
				add(found, name, color(hover));
			}
		}
		if (!run) all.add(new Chest(title, found, cost));
		return ready ? all : List.of();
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
		return prize == null ? BLANK_MILLIS : Math.max(REVEAL_MILLIS, CountUp.stay(coins));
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
		if (leavingAt < 0 && spin.sinceLanded(now) > 600) leavingAt = now;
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
		// Every menu begins like this, so one without a game just seems to open a moment later.
		screen.extractTransparentBackground(graphics);
		if (spin == null) return;

		long now = Util.getMillis();
		int dark = (int) (0xF0 * Math.clamp((now - dealtAt) / (double) DARKEN_MILLIS, 0, 1));
		graphics.fill(0, 0, screen.width, screen.height, dark << 24 | 0x0C0812);
		spin.hover(card(screen, mouseX, mouseY), now);
		double exit = leavingAt < 0 ? 0 : Math.clamp((now - leavingAt) / (double) EXIT_MILLIS, 0, 1);
		int level = prize == null ? 0 : prize.level();
		int color = prize == null ? BLANK_COLOR : prize.color();
		if (prize != null && level == 3 && spin.landed(now) && HygambleClient.config().effects) {
			SpinHud.screenGlow(graphics, color, spin.sinceLanded(now) / 1000.0, 1 - exit);
		}

		double scale = scale(screen.width, screen.height);
		graphics.pose().pushMatrix();
		graphics.pose().translate(Math.round((screen.width - Scenes.WIDTH * scale) / 2),
				Math.round((screen.height - Scenes.HEIGHT * scale) / 2));
		graphics.pose().scale((float) scale, (float) scale);
		Letters letters = Icons.letters();
		String text = spin.last() < 0 ? (HygambleClient.config().cardPace.millis > 0 ? AUTO_PROMPTS : PROMPTS)[CardSpin.CARDS - spin.left()] : prize == null ? "Nothing this time" : prize.item();
		VIEW.extract(graphics, scale, spin, level, color,
				letters == null ? null : new Caption(letters, text, prize != null && !text.endsWith(" Dye"),
						spin.last() < 0 ? 0 : coins, null, HygambleClient.config().effects), exit, now);
		graphics.pose().popMatrix();

		if (prizeChest != null && spin.landed(now) && leavingAt < 0) {
			graphics.centeredText(Minecraft.getInstance().font, "In the " + prizeChest + " Chest", screen.width / 2, 10, 0xFFFFD23C);
		}
		if (HygambleClient.config().cardsWait && leavingAt < 0 && spin.landed(now) && spin.sinceLanded(now) > HINT_MILLIS) {
			int shine = 0x90 + (int) (0x50 * Math.sin(now / 350.0));
			graphics.centeredText(Minecraft.getInstance().font, "Click to continue", screen.width / 2, screen.height - 14, shine << 24 | 0xFFFFFF);
		}
	}
}
