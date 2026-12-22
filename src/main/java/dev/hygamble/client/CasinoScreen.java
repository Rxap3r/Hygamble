package dev.hygamble.client;

import dev.hygamble.core.Catalog;
import dev.hygamble.core.Config;
import dev.hygamble.core.CustomDrop;
import dev.hygamble.core.DiceGame;
import dev.hygamble.core.DiceSpin;
import dev.hygamble.core.DropParser;
import dev.hygamble.core.Entry;
import dev.hygamble.core.ReelSpin;
import dev.hygamble.core.SlotGame;
import dev.hygamble.core.Spin;
import dev.hygamble.core.Weighted;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/** Play-money games, the custom drop collection and the settings. */
public final class CasinoScreen extends Screen {
	private enum Tab {
		DICE("Dice"), DYES("Dyes"), SLOTS("Slots"), COLLECTION("Drops"), SETTINGS("Settings");

		final String title;

		Tab(String title) {
			this.title = title;
		}
	}

	private static final int SPIN_MILLIS = 3000;
	private static final long[] BETS = {Config.MIN_BET, 10_000, 100_000, 1_000_000, 10_000_000};
	private static Tab tab = Tab.DICE;
	private static int betIndex = 1;

	private final Config config = HygambleClient.config();
	private final List<Spin> spins = new ArrayList<>();
	private final List<Button> playButtons = new ArrayList<>();
	private DiceGame diceGame = DiceGame.ARCHFIEND;
	private long bet;
	private long payout;
	private boolean announced;

	public CasinoScreen() {
		super(Component.literal("Hygamble"));
	}

	@Override
	protected void init() {
		playButtons.clear();
		int tabWidth = Math.min(70, (width - 20) / Tab.values().length);
		int x = (width - tabWidth * Tab.values().length) / 2;
		for (Tab t : Tab.values()) {
			Button button = button(x, 24, tabWidth - 2, t.title, b -> {
				tab = t;
				finishSpins();
				rebuildWidgets();
			});
			button.active = tab != t;
			x += tabWidth;
		}

		switch (tab) {
			case DICE -> {
				playButton(-102, 100, "Roll Archfiend", () -> rollDice(DiceGame.ARCHFIEND));
				playButton(2, 100, "Roll High Class", () -> rollDice(DiceGame.HIGH_CLASS));
			}
			case DYES -> playButton(-50, 100, "Roll a dye", this::rollDye);
			case SLOTS -> playButton(-50, 100, "Spin", this::rollSlots);
			case SETTINGS -> initSettings();
			case COLLECTION -> { }
		}

		if (isGame()) {
			button(width / 2 - 102, height - 28, 20, "-", b -> betIndex = Math.max(0, betIndex - 1));
			button(width / 2 + 82, height - 28, 20, "+", b -> betIndex = Math.min(BETS.length - 1, betIndex + 1));
		}
	}

	private void initSettings() {
		int[] slot = {0};
		toggle(slot, "Drops", () -> config.drops, v -> config.drops = v);
		setting(slot, () -> "Min. tier: " + DropParser.TIERS.get(config.minDropTier),
				() -> config.minDropTier = (config.minDropTier + 1) % DropParser.TIERS.size());
		toggle(slot, "Pets", () -> config.pets, v -> config.pets = v);
		toggle(slot, "Dyes", () -> config.dyes, v -> config.dyes = v);
		toggle(slot, "Archfiend dice", () -> config.dice, v -> config.dice = v);
		toggle(slot, "Fishing catches", () -> config.catches, v -> config.catches = v);
		toggle(slot, "Rare crops", () -> config.crops, v -> config.crops = v);
		toggle(slot, "Custom drops", () -> config.customDropsEnabled, v -> config.customDropsEnabled = v);
		toggle(slot, "Sounds", () -> config.sounds, v -> config.sounds = v);
		toggle(slot, "Only on SkyBlock", () -> config.onlyOnSkyblock, v -> config.onlyOnSkyblock = v);
		setting(slot, () -> String.format(Locale.ROOT, "Spin time: %.1fs", config.spinMillis / 1000.0),
				() -> config.spinMillis = config.spinMillis >= 8000 ? 1500 : config.spinMillis + 500);
	}

	private void toggle(int[] slot, String label, BooleanSupplier get, Consumer<Boolean> set) {
		setting(slot, () -> label + ": " + (get.getAsBoolean() ? "ON" : "OFF"), () -> set.accept(!get.getAsBoolean()));
	}

	private void setting(int[] slot, Supplier<String> label, Runnable change) {
		int index = slot[0]++;
		button(width / 2 + (index % 2 == 0 ? -152 : 2), 54 + index / 2 * 22, 150, label.get(), b -> {
			change.run();
			HygambleClient.markDirty();
			b.setMessage(Component.literal(label.get()));
		});
	}

	private Button button(int x, int y, int width, String label, Button.OnPress press) {
		return addRenderableWidget(Button.builder(Component.literal(label), press).pos(x, y).size(width, 20).build());
	}

	private void playButton(int offset, int width, String label, Runnable play) {
		playButtons.add(button(this.width / 2 + offset, height - 52, width, label, b -> play.run()));
	}

	private boolean isGame() {
		return tab == Tab.DICE || tab == Tab.DYES || tab == Tab.SLOTS;
	}

	private void rollDice(DiceGame game) {
		int face = game.roll(HygambleClient.RANDOM);
		if (!settle(game.payout(face))) return;
		diceGame = game;
		start(new DiceSpin(face, SPIN_MILLIS, HygambleClient.RANDOM));
	}

	private void rollDye() {
		Catalog.Dye dye = Weighted.pick(Catalog.DYES, Catalog.Dye::weight, HygambleClient.RANDOM);
		if (!settle(dye.payout())) return;
		start(new ReelSpin(new Entry(dye.name(), dye.color()), Catalog.dyeEntries(), SPIN_MILLIS, HygambleClient.RANDOM));
	}

	private void rollSlots() {
		SlotGame.Symbol[] result = SlotGame.roll(HygambleClient.RANDOM);
		if (!settle(SlotGame.payout(result[0], result[1], result[2]))) return;
		for (int i = 0; i < result.length; i++) {
			start(new ReelSpin(result[i].entry(), SlotGame.ENTRIES, 1500 + 900 * i, HygambleClient.RANDOM, 0.5));
		}
	}

	/** The outcome is booked before the animation, so closing the screen cannot dodge a loss. */
	private boolean settle(double multiplier) {
		long now = Util.getMillis();
		if (spins.stream().anyMatch(s -> !s.landed(now))) return false;
		bet = BETS[betIndex];
		payout = config.settle(bet, multiplier);
		if (payout < 0) return false;
		HygambleClient.markDirty();
		spins.clear();
		announced = false;
		return true;
	}

	private void start(Spin spin) {
		spin.start(Util.getMillis());
		spins.add(spin);
	}

	private void finishSpins() {
		spins.clear();
	}

	@Override
	public void tick() {
		long now = Util.getMillis();
		boolean spinning = false;
		boolean step = false;
		for (Spin spin : spins) {
			step |= spin.pollStep(now);
			spinning |= !spin.landed(now);
		}
		if (step) Sounds.tick();
		if (!spins.isEmpty() && !spinning && !announced) {
			announced = true;
			Sounds.win(payout > bet);
		}
		if (!spinning && config.coins < Config.MIN_BET) {
			config.coins = Config.STARTING_COINS;
			HygambleClient.markDirty();
			HygambleClient.show(Component.literal("[Hygamble] You went broke. Here is another million play coins.")
					.withColor(0xFFAA00));
		}
		for (Button button : playButtons) button.active = !spinning && BETS[betIndex] <= config.coins;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		super.extractRenderState(graphics, mouseX, mouseY, delta);
		long now = Util.getMillis();
		int cx = width / 2;
		boolean landed = spins.stream().allMatch(s -> s.landed(now));
		// Do not give the result away through the balance while still spinning.
		long balance = landed ? config.coins : config.coins - payout;
		graphics.centeredText(font, String.format("Hygamble  |  %,d play coins", balance), cx, 9, 0xFFFFD700);

		if (tab == Tab.COLLECTION) extractCollection(graphics);
		if (!isGame()) return;

		int top = Math.max(52, height / 2 - 40);
		switch (tab) {
			case DICE -> {
				int face = spins.isEmpty() ? 6 : ((DiceSpin) spins.getFirst()).face(now);
				SpinRenderer.die(graphics, font, face, cx - 24, top, 48);
			}
			case DYES -> {
				if (!spins.isEmpty()) {
					SpinRenderer.reel(graphics, font, (ReelSpin) spins.getFirst(), cx, top, Math.min(360, width - 20), now);
				}
			}
			case SLOTS -> {
				for (int i = 0; i < spins.size(); i++) {
					SpinRenderer.reel(graphics, font, (ReelSpin) spins.get(i), cx + (i - 1) * 84, top,
							SpinRenderer.TILE_WIDTH, now);
				}
			}
			default -> { }
		}

		if (spins.isEmpty()) {
			graphics.centeredText(font, "Play money only. Pick a bet and roll.", cx, top + 58, 0xFFAAAAAA);
		} else if (landed) {
			graphics.centeredText(font, resultText(), cx, top + 58, payout > bet ? 0xFF55FF55 : payout == bet ? 0xFFFFFFFF : 0xFFFF5555);
		}
		graphics.centeredText(font, String.format("Bet: %,d", BETS[betIndex]), cx, height - 22, 0xFFFFFFFF);
	}

	private String resultText() {
		String what = switch (spins.getFirst()) {
			case DiceSpin dice -> diceGame.title + " rolled " + dice.result() + ": ";
			case ReelSpin reel -> tab == Tab.DYES ? reel.winner().label() + ": " : "";
		};
		return what + (payout == 0 ? "lost your bet" : String.format("paid %,d", payout));
	}

	private void extractCollection(GuiGraphicsExtractor graphics) {
		int y = 54;
		for (CustomDrop drop : config.customDrops) {
			if (y > height - 40) break;
			graphics.text(font, drop.name, width / 2 - 150, y, 0xFF000000 | drop.color);
			graphics.text(font, String.format("1 in %,d per %s", drop.oneIn, drop.source.name().toLowerCase(Locale.ROOT)),
					width / 2, y, 0xFFAAAAAA);
			graphics.text(font, "x" + drop.found, width / 2 + 125, y, 0xFFFFFFFF);
			y += 12;
		}
		graphics.centeredText(font, "/gamble custom add <source> <1 in N> <name>", width / 2, height - 22, 0xFFAAAAAA);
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
