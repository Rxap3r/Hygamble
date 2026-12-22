package dev.hygamble.client;

import dev.hygamble.core.DiceKind;
import dev.hygamble.core.DropEvent;
import dev.hygamble.core.Prices;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.zip.GZIPInputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Util;

/** Downloads item prices now and then. The same public lists for everyone: nothing about the player is sent. */
public final class PriceLoader {
	private static final URI BAZAAR = URI.create("https://api.hypixel.net/v2/skyblock/bazaar");
	private static final URI LOWEST = URI.create("https://hysky.de/api/auctions/lowestbins");
	private static final URI AVERAGE = URI.create("https://hysky.de/api/auctions/lowestbins/average?days=1");
	private static final String DYE = "Archfiend Dye";
	private static final long FRESH_MILLIS = 20 * 60_000;
	private static final long RETRY_MILLIS = 3 * 60_000;

	private static volatile Prices prices = Prices.NONE;
	private static boolean loading;
	private static long nextAt = Long.MIN_VALUE;

	private PriceLoader() {
	}

	/** Loads prices if they are wanted and out of date. */
	static void refresh() {
		long now = Util.getMillis();
		if (!HygambleClient.config().prices || loading || nextAt != Long.MIN_VALUE && now < nextAt) return;
		loading = true;
		HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
				.followRedirects(HttpClient.Redirect.NORMAL).build();
		CompletableFuture<String> bazaar = fetch(client, BAZAAR);
		CompletableFuture<String> average = fetch(client, AVERAGE);
		CompletableFuture<String> lowest = fetch(client, LOWEST);
		CompletableFuture.allOf(bazaar, average, lowest)
				.thenApply(done -> Prices.parse(bazaar.join(), average.join(), lowest.join())).whenComplete((loaded, error) -> {
			Minecraft.getInstance().execute(() -> {
				loading = false;
				nextAt = Util.getMillis() + (error == null ? FRESH_MILLIS : RETRY_MILLIS);
				if (error == null) set(loaded);
				if (error == null) HygambleClient.LOGGER.info("Loaded {} item prices", loaded.size());
				else HygambleClient.LOGGER.warn("Could not load item prices, trying again later: {}", error.toString());
			});
		});
	}

	private static CompletableFuture<String> fetch(HttpClient client, URI address) {
		HttpRequest request = HttpRequest.newBuilder(address).timeout(Duration.ofSeconds(30)).header("User-Agent", "Hygamble").header("Accept-Encoding", "gzip").build();
		return client.sendAsync(request, HttpResponse.BodyHandlers.ofByteArray()).thenApply(response -> {
			if (response.statusCode() != 200) throw new IllegalStateException(address.getHost() + " answered " + response.statusCode());
			return text(response.body());
		});
	}

	private static String text(byte[] body) {
		boolean packed = body.length > 2 && (body[0] & 0xFF) == 0x1F && (body[1] & 0xFF) == 0x8B;
		try (InputStream in = packed ? new GZIPInputStream(new ByteArrayInputStream(body)) : new ByteArrayInputStream(body)) {
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		} catch (IOException e) {
			throw new IllegalStateException("Damaged price list", e);
		}
	}

	/** Fixed prices for tests. Nothing is downloaded any more. */
	public static void use(Prices next) {
		nextAt = Long.MAX_VALUE;
		set(next);
	}

	private static void set(Prices next) {
		prices = next;
		priceDice();
	}

	/** Adds the price of used up dice to the profit as soon as it is known. */
	static void priceDice() {
		HygambleClient.config().diceLogs.forEach((kind, log) -> {
			if (log.price(of(kind.title, -1), of(DYE, -1))) HygambleClient.markDirty();
		});
	}

	/** Coins an item is worth, or 0 if that is unknown or not wanted. */
	static long of(String item, int rarity) {
		if (!HygambleClient.config().prices) return 0;
		return prices.of(item, ItemLooks.look(item).orElse(null), rarity);
	}

	/**
	 * Coins to show below a result, or 0 for none.
	 *
	 * @param color colour of the item's name in chat
	 */
	static long of(DropEvent event, int color) {
		return switch (event.kind()) {
			case DICE -> {
				DiceKind kind = DiceKind.of(event.item());
				yield event.face() == 7 ? of(DYE, -1) : event.face() == 6 ? kind.prize : -HygambleClient.config().rollCost(kind);
			}
			case TRIGGER -> 0;
			case PET -> of(event.item(), Math.max(0, Prices.rarity(color)));
			default -> of(event.item(), -1);
		};
	}
}
