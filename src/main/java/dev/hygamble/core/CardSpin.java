package dev.hygamble.core;

/**
 * Three face-down cards that the player opens one by one. The first two always turn out blank, so the last one holds
 * the prize if there is one, whatever the order. The spin starts with that last card.
 */
public final class CardSpin extends Spin {
	public static final int CARDS = 3;
	private static final int TURN_MILLIS = 380;
	private static final int DEAL_MILLIS = 750;
	private static final double[] HEARTBEATS = {0.12, 0.3, 0.46, 0.6, 0.72};
	/** Milliseconds a card takes to rise under the mouse. */
	private static final double LIFT_MILLIS = 60;

	private final Entry prize;
	private final long dealt;
	/** When each card was opened, or -1. The arrays are replaced as a whole because scenes are drawn on another thread. */
	private volatile long[] opened = {-1, -1, -1};
	private volatile double[] lift = new double[CARDS];
	private volatile int last = -1;
	private volatile long changedAt;
	private long hoveredAt;

	/** @param prize what the last card shows, or null for a third blank */
	public CardSpin(Entry prize, int duration, long now) {
		super(duration);
		this.prize = prize;
		dealt = now;
		changedAt = now;
		hoveredAt = now;
	}

	public Entry prize() {
		return prize;
	}

	/** The card opened last, or -1 while others are left. */
	public int last() {
		return last;
	}

	public int left() {
		int left = 0;
		for (long at : opened) if (at < 0) left++;
		return left;
	}

	/** Milliseconds since the cards were dealt. */
	public long age(long now) {
		return now - dealt;
	}

	/** Milliseconds since the last card was opened, or since the deal. */
	public long sinceChange(long now) {
		return now - changedAt;
	}

	public boolean isOpen(int card) {
		return opened[card] >= 0;
	}

	/** Returns false if there is no such card or it is open already. */
	public boolean open(int card, long now) {
		if (card < 0 || card >= CARDS || isOpen(card)) return false;
		boolean finale = left() == 1;
		long[] next = opened.clone();
		next[card] = now;
		if (finale) {
			last = card;
			start(now);
		}
		opened = next;
		changedAt = now;
		return true;
	}

	/** Whether it is time for the next card if they open by themselves. The deal needs a moment first. */
	public boolean due(int pause, long now) {
		return pause > 0 && last < 0 && sinceChange(now) >= pause && age(now) >= DEAL_MILLIS;
	}

	/** Opens the leftmost closed card, for playing without a mouse. */
	public boolean openNext(long now) {
		for (int card = 0; card < CARDS; card++) if (open(card, now)) return true;
		return false;
	}

	/** @param card card under the mouse, or -1 */
	public void hover(int card, long now) {
		double step = 1 - Math.exp(-Math.max(0, now - hoveredAt) / LIFT_MILLIS);
		hoveredAt = now;
		double[] next = lift.clone();
		for (int i = 0; i < CARDS; i++) next[i] += ((i == card && !isOpen(i) ? 1 : 0) - next[i]) * step;
		lift = next;
	}

	public double lift(int card) {
		return lift[card];
	}

	/** 0 while face down, 1 once face up. */
	public double turned(int card, long now) {
		if (card == last) return ease((progress(now) - 0.8) / 0.2);
		long at = opened[card];
		return at < 0 ? 0 : ease((now - at) / (double) TURN_MILLIS);
	}

	/** Rises from 0 to 1 before the last card turns. */
	public double suspense(long now) {
		return ease(progress(now) / 0.5);
	}

	private static double ease(double t) {
		double x = Math.clamp(t, 0, 1);
		return x * x * (3 - 2 * x);
	}

	@Override
	protected int step(double progress) {
		int step = 0;
		while (step < HEARTBEATS.length && progress >= HEARTBEATS[step]) step++;
		return step;
	}
}
