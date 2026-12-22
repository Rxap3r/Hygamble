package dev.hygamble.client;

import dev.hygamble.core.Bets;
import dev.hygamble.core.CardSpin;
import dev.hygamble.core.Catalog;
import dev.hygamble.core.Config;
import dev.hygamble.core.DiceGame;
import dev.hygamble.core.DiceKind;
import dev.hygamble.core.DiceSpin;
import dev.hygamble.core.Entry;
import dev.hygamble.core.ReelSpin;
import dev.hygamble.core.SlotGame;
import dev.hygamble.core.SlotSpin;
import dev.hygamble.core.Spin;
import dev.hygamble.core.Weighted;
import dev.hygamble.pixel.Color;
import dev.hygamble.pixel.Scenes;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/** Dice, dyes and slots for play money. */
final class PlayPage extends MenuPage {
	private static final int SPIN_MILLIS = 3000;
	/** As typed. Remembered for the next time the page is opened. */
	private static String betText = "10K";

	enum Game { DICE, DYES, SLOTS }

	private final Game game;
	private final SpinView view;
	private EditBox betBox;
	private final List<Button> playButtons = new ArrayList<>();
	private DiceGame diceGame = DiceGame.ARCHFIEND;
	private Spin spin;
	private int resultColor;
	private long bet;
	private long payout;
	private boolean announced;

	PlayPage(CasinoScreen menu, Game game) {
		super(menu);
		this.game = game;
		view = menu.view;
	}

	@Override
	void init() {
		playButtons.clear();
		switch (game) {
			case DICE -> {
				playButton(-152, "Roll Archfiend", "Small losses, small wins. A 4 gives your bet back, 5 and 6 pay more, a 7 pays 50x.", () -> rollDice(DiceGame.ARCHFIEND));
				playButton(52, "Roll High Class", "Riskier: only 5 and 6 pay, but a 6 pays 4.4x. A 7 pays 100x.", () -> rollDice(DiceGame.HIGH_CLASS));
			}
			case DYES -> playButton(-152, "Roll a dye", "The rarer the dye, the more it pays, up to 25x.", this::rollDye);
			case SLOTS -> playButton(-152, "Spin", "Three of a kind pays 3x to 300x. Two of a kind gives most of your bet back.", this::rollSlots);
		}
		menu.button(width / 2 - 48, height - 30, 18, "-", false, b -> step(false))
				.setTooltip(Tooltip.create(Component.literal("Lower bet")));
		menu.button(width / 2 + 30, height - 30, 18, "+", false, b -> step(true))
				.setTooltip(Tooltip.create(Component.literal("Higher bet")));

		betBox = new EditBox(font, width / 2 - 28, height - 30, 56, 18, Component.literal("Bet"));
		betBox.setMaxLength(20);
		betBox.setHint(Component.literal("Bet"));
		betBox.setValue(betText);
		betBox.moveCursorToStart(false);
		betBox.setResponder(text -> betText = text);
		betBox.setTooltip(Tooltip.create(Component.literal("Your bet. Type any amount from 1,000, such as 250k, 1.5m or all.")));
		menu.add(betBox);
	}

	/** The typed bet, or -1 if it is not one. */
	private long stake() {
		return Bets.parse(betText, balance());
	}

	private void step(boolean up) {
		betBox.setValue(Bets.format(Bets.step(stake(), up, balance())));
		betBox.moveCursorToStart(false);
	}

	/** Does not give the result away while still spinning. */
	long balance() {
		return spinning() ? config.coins - payout : config.coins;
	}

	private void playButton(int offset, String label, String help, Runnable play) {
		Button button = menu.button(width / 2 + offset, height - 30, 100, label, false, b -> play.run());
		// This page has no help line, as its buttons are in that place.
		button.setTooltip(Tooltip.create(Component.literal(help)));
		playButtons.add(button);
	}

	private void rollDice(DiceGame game) {
		int face = game.roll(HygambleClient.RANDOM);
		if (!settle(game.payout(face))) return;
		diceGame = game;
		start(new DiceSpin(game == DiceGame.HIGH_CLASS ? DiceKind.HIGH_CLASS : DiceKind.ARCHFIEND, face, 2600), DiceGame.faceColor(face));
	}

	private void rollDye() {
		Catalog.Dye dye = Weighted.pick(Catalog.DYES, Catalog.Dye::weight, HygambleClient.RANDOM);
		if (!settle(dye.payout())) return;
		start(new ReelSpin(new Entry(dye.name(), dye.color()), Catalog.dyeEntries(), SPIN_MILLIS, HygambleClient.RANDOM),
				dye.color());
	}

	private void rollSlots() {
		SlotGame.Symbol[] result = SlotGame.roll(HygambleClient.RANDOM);
		if (!settle(SlotGame.payout(result[0], result[1], result[2]))) return;
		start(new SlotSpin(Arrays.stream(result).map(SlotGame.Symbol::entry).toList(), SlotGame.ENTRIES, SPIN_MILLIS,
				HygambleClient.RANDOM), result[1].entry().color());
	}

	/** The outcome is booked before the animation, so closing the screen cannot dodge a loss. */
	private boolean settle(double multiplier) {
		if (spinning()) return false;
		long stake = stake();
		long result = config.settle(stake, multiplier);
		if (result < 0) return false;
		bet = stake;
		payout = result;
		HygambleClient.markDirty();
		return true;
	}

	private void start(Spin next, int color) {
		spin = next;
		resultColor = color;
		announced = false;
		next.start(Util.getMillis());
	}

	private boolean spinning() {
		return spin != null && !spin.landed(Util.getMillis());
	}

	private int level() {
		return payout >= bet * 10 ? 3 : payout > bet ? 2 : 0;
	}

	@Override
	void tick() {
		boolean spinning = spinning();
		if (spin != null) {
			if (spin.pollStep(Util.getMillis())) Sounds.tick();
			if (!spinning && !announced) {
				announced = true;
				Sounds.win(payout > bet ? level() : -1);
			}
		}
		if (!spinning && config.coins < Config.MIN_BET) {
			config.coins = Config.STARTING_COINS;
			HygambleClient.markDirty();
			HygambleClient.show(Component.literal("[Hygamble] You went broke. Here is another million play coins.")
					.withColor(0xFFAA00));
		}
		long stake = stake();
		betBox.setTextColor(stake > 0 && stake <= balance() ? 0xFFFFFFFF : 0xFFFF5555);
		for (Button button : playButtons) button.active = !spinning && stake > 0 && stake <= config.coins;
	}

	@Override
	void extract(GuiGraphicsExtractor graphics) {
		int top = 63;
		int bottom = height - 46;
		int floor = Color.scale(config.theme.panel, 0.55);
		graphics.fillGradient(left + 6, top, right - 6, bottom, 0xFF000000 | floor,
				0xFF000000 | Color.mix(config.theme.panel, config.theme.glow, 0.25));

		if (spin == null) {
			graphics.centeredText(font, "Play money only. Type a bet and roll.", width / 2, (top + bottom) / 2 - 4, 0xFFAAAAAA);
		} else {
			float scale = Math.min((bottom - top) / (float) Scenes.STAGE, 1.5F);
			// The whole throw of a die has to fit between the edges.
			scale = Math.min(scale, (right - left - 12F) / (Scenes.WIDTH + Scenes.side(spin) * 2));
			graphics.enableScissor(left + 6, top, right - 6, bottom);
			graphics.pose().pushMatrix();
			graphics.pose().translate(width / 2F - Scenes.WIDTH * scale / 2, top);
			graphics.pose().scale(scale, scale);
			view.extract(graphics, scale, spin, level(), resultColor, null, 0, Util.getMillis());
			graphics.pose().popMatrix();
			graphics.disableScissor();
			if (!spinning()) {
				graphics.centeredText(font, resultText(), width / 2, height - 42,
						payout > bet ? 0xFF55FF55 : payout == bet ? 0xFFFFFFFF : 0xFFFF5555);
			}
		}
	}

	private String resultText() {
		String what = switch (spin) {
			case DiceSpin dice -> diceGame.title + " rolled " + dice.result() + ": ";
			case ReelSpin reel -> reel.winner().label() + ": ";
			case SlotSpin slots -> "";
			case CardSpin cards -> "";
		};
		return what + (payout == 0 ? "lost your bet" : String.format("paid %,d", payout));
	}
}
