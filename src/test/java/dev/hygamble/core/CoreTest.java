package dev.hygamble.core;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import dev.hygamble.pixel.Letters;
import dev.hygamble.pixel.Raster;
import dev.hygamble.pixel.Scenes;
import dev.hygamble.pixel.Sprite;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.function.Function;
import java.util.function.ToLongFunction;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CoreTest {
	private static Optional<DropEvent> parse(String line) {
		return DropParser.parse(line, "Steve", List.of());
	}

	private static void expect(String line, DropEvent.Kind kind, String item) {
		DropEvent event = parse(line).orElseThrow(() -> new AssertionError("No match: " + line));
		assertEquals(kind, event.kind());
		assertEquals(item, event.item());
	}

	@Test
	void parsesDrops() {
		expect("§6§lRARE DROP! §r§fEnchanted Bone §r§b(+42% §r§b✯ Magic Find§r§b)", DropEvent.Kind.DROP, "Enchanted Bone");
		expect("VERY RARE DROP!  (Revenant Viscera) (+168 ✯ Magic Find)", DropEvent.Kind.DROP, "Revenant Viscera");
		expect("RARE DROP! You dug out a Griffin Feather!", DropEvent.Kind.DROP, "Griffin Feather");
		expect("PET DROP! Baby Yeti (+200% ✯ Magic Find!)", DropEvent.Kind.PET, "Baby Yeti");
		expect("GREAT CATCH! You caught a Diamond!", DropEvent.Kind.CATCH, "Diamond");
		expect("RARE CROP! Cropie (Armor +20%)", DropEvent.Kind.CROP, "Cropie");
		assertEquals(4, parse("PRAY TO RNGESUS DROP! (Warden Heart)").orElseThrow().tier());
	}

	@Test
	void parsesDiceAndDyes() {
		expect("Your High Class Archfiend Dice rolled a 6! Bonus: +300❤", DropEvent.Kind.DICE, "High Class Archfiend Dice");
		assertEquals(6, parse("Your Archfiend Dice rolled a 6! Bonus: +120❤").orElseThrow().face());
		expect("WOW! [MVP+] Steve found a Byzantium Dye #12!", DropEvent.Kind.DYE, "Byzantium Dye");
		assertEquals(0x702963, parse("WOW! Steve found Byzantium Dye!").orElseThrow().color());
		assertTrue(parse("WOW! [MVP+] Alex found a Byzantium Dye #12!").isEmpty());
	}

	@Test
	void ignoresOtherPlayersChat() {
		assertTrue(parse("[MVP+] Alex: RARE DROP! Hyperion").isEmpty());
		assertTrue(parse("Party > Alex: Your Archfiend Dice rolled a 6!").isEmpty());
	}

	@Test
	void keepsUnknownLinesThatLookLikeDrops() {
		for (String line : List.of("TROPHY FISH! You caught a Lavahorse BRONZE.", "§6§lWOW! §r§eYou found a Shiny Thing!",
				"JACKPOT! Something great", "SUPER DROP! Odd Item (+50% ✯ Magic Find)")) {
			assertTrue(parse(line).isEmpty(), line);
			assertEquals(DropParser.clean(line), DropParser.unrecognised(line, "Steve").orElseThrow());
		}
		assertEquals("WOW! [MVP+] <me> found a Strange Orb!",
				DropParser.unrecognised("WOW! [MVP+] Steve found a Strange Orb!", "Steve").orElseThrow());
		// Nothing written by or about other players, and no ordinary messages.
		for (String line : List.of("[312] [MVP+] Alex: RARE DROP! Hyperion", "Alex: any rare dye?", "[MVP+] Alex [MOD]: WOW!",
				"Party > [MVP+] Alex: RARE", "Guild > Alex [GM]: nice DROP", "From [VIP] Alex: PET", "To Alex: RARE DROP! x",
				"WOW! [MVP+] Alex found a Byzantium Dye #12!", "[MVP+] Alex has obtained RARE Thing!",
				"Warping you to your island...")) {
			assertTrue(DropParser.unrecognised(line, "Steve").isEmpty(), line);
		}

		Config config = new Config();
		assertTrue(config.noteUnrecognised("SUPER DROP! Orb (+50%)"));
		assertFalse(config.noteUnrecognised("SUPER DROP! Orb (+1,250%)"));
		for (char c = 'a'; c <= 'z'; c++) for (int i = 0; i < 3; i++) config.noteUnrecognised("DROP " + c + "x".repeat(i));
		assertEquals(50, config.unrecognised.size());
		assertEquals("DROP zxx", config.unrecognised.getFirst());
	}

	/** The item must stay secret until all three tiles are turned over together. */
	@Test
	void slotMachineKeepsTheSecretToTheEnd() {
		SlotSpin real = SlotSpin.jackpot(new Entry("win", 1), Catalog.dyeEntries(), 1000, new Random(1));
		real.start(0);
		for (int drum = 0; drum < SlotSpin.DRUMS; drum++) {
			assertEquals(1, real.drumProgress(drum, 750));
			assertTrue(real.isCovered(drum, (int) Math.round(real.position(drum, 750))));
		}
		assertEquals(0, real.turned(890));
		assertEquals(1, real.turned(1000));
		assertFalse(real.pollBeat(700));
		assertTrue(real.pollBeat(760));
		assertFalse(real.pollBeat(770));
		assertTrue(real.pollBeat(850));
		assertFalse(real.pollBeat(950));

		Entry a = new Entry("a", 1);
		SlotSpin casino = new SlotSpin(List.of(a, a, a), Catalog.dyeEntries(), 1000, new Random(1));
		casino.start(0);
		assertFalse(casino.isCovered(0, (int) Math.round(casino.position(0, 600))));
	}

	@Test
	void customTriggerUsesCaptureGroup() {
		var trigger = new DropParser.Trigger(Pattern.compile("^LOOT! (.+)$"), "Loot", 1, false);
		assertEquals("Shiny Orb", DropParser.parse("LOOT! Shiny Orb", "Steve", List.of(trigger)).orElseThrow().item());
	}

	@Test
	void spinsLandOnTheirOutcome() {
		for (int seed = 0; seed < 500; seed++) {
			Random random = new Random(seed);
			ReelSpin reel = new ReelSpin(new Entry("win", 1), Catalog.dyeEntries(), 1000, random);
			reel.start(0);
			assertEquals("win", reel.tiles().get((int) reel.position(1000)).label());
			DiceSpin dice = new DiceSpin(DiceKind.ARCHFIEND, 1 + seed % 7, 1000);
			dice.start(0);
			assertEquals(0, dice.remaining(1000));
			SlotSpin slots = SlotSpin.jackpot(new Entry("win", 1), Catalog.dyeEntries(), 1000, random);
			slots.start(0);
			for (int drum = 0; drum < SlotSpin.DRUMS; drum++) {
				double position = slots.position(drum, 1000);
				assertEquals(Math.rint(position), position, 1e-9);
				assertEquals("win", slots.tile(drum, (int) Math.round(position)).label());
			}
		}
	}

	@Test
	void houseEdgeIsSmallButPositive() {
		for (DiceGame game : DiceGame.values()) {
			double sum = 0;
			for (int face = 1; face <= 6; face++) sum += game.payout(face);
			double seven = 1.0 / DiceGame.SEVEN_ONE_IN;
			assertFair(game.title, sum / 6 * (1 - seven) + game.payout(7) * seven);
		}

		double weight = 0;
		double value = 0;
		for (Catalog.Dye dye : Catalog.DYES) {
			weight += dye.weight();
			value += dye.weight() * dye.payout();
		}
		assertFair("dyes", value / weight);

		double total = SlotGame.SYMBOLS.stream().mapToInt(SlotGame.Symbol::weight).sum();
		double slots = 0;
		for (var a : SlotGame.SYMBOLS) for (var b : SlotGame.SYMBOLS) for (var c : SlotGame.SYMBOLS) {
			slots += a.weight() * b.weight() * c.weight() / (total * total * total) * SlotGame.payout(a, b, c);
		}
		assertFair("slots", slots);
	}

	private static void assertFair(String game, double returned) {
		System.out.printf("%s returns %.4f%n", game, returned);
		assertTrue(returned > 0.88 && returned < 1, game + " returns " + returned);
	}

	@Test
	void showScalesWithRarity() {
		assertFalse(parse("RARE DROP! Bone").orElseThrow().slots());
		assertTrue(parse("INSANE DROP! Bone").orElseThrow().slots());
		assertEquals(0, parse("RARE DROP! Bone").orElseThrow().level());
		assertEquals(3, parse("PRAY TO RNGESUS DROP! Bone").orElseThrow().level());
	}

	@Test
	void historyIsNewestFirstAndCapped() {
		Config config = new Config();
		for (int i = 0; i < 100; i++) config.remember(new DropEvent(DropEvent.Kind.DROP, "Item " + i, 0, 0, 0), i);
		assertEquals("Item 99", config.history.getFirst().name);
		assertEquals(60, config.history.size());
	}

	@Test
	void mutesOnlyRewardSounds() {
		assertTrue(Spoilers.isJingle("entity.player.levelup"));
		assertTrue(Spoilers.isJingle("block.note_block.pling"));
		assertFalse(Spoilers.isJingle("entity.wither.spawn"));
		assertFalse(Spoilers.isJingle("entity.player.hurt"));
	}

	@Test
	void lettersMeasureAndWrap() {
		int[] sheet = new int[128 * 128];
		// An "A" that is five pixels wide.
		for (int x = 0; x < 5; x++) sheet[('A' / 16 * 8) * 128 + 'A' % 16 * 8 + x] = 0xFFFFFFFF;
		Letters letters = new Letters(sheet);
		assertEquals(11, letters.width("AA"));
		assertTrue(letters.at('A', 4, 0));
		assertFalse(letters.at('A', 5, 0));
		assertFalse(letters.at('✯', 0, 0));
		assertEquals(List.of("AA", "AA AA"), letters.wrap("AA  AA AA", 27).reversed());
	}

	@Test
	void minimumTierFiltersOnlyDrops() {
		Config config = new Config();
		assertFalse(config.wants(parse("RARE DROP! Bone").orElseThrow()));
		assertTrue(config.wants(parse("VERY RARE DROP! Bone").orElseThrow()));
		config.minDropTier = 3;
		assertFalse(config.wants(parse("CRAZY RARE DROP! Bone").orElseThrow()));
		assertTrue(config.wants(parse("INSANE DROP! Bone").orElseThrow()));
		assertTrue(config.wants(parse("PET DROP! Baby Yeti").orElseThrow()));
	}

	@Test
	void itemSettingsBeatTheGeneralOnes() {
		Config config = new Config();
		DropEvent stick = parse("RARE DROP! Daedalus Stick (+300% ✯ Magic Find)").orElseThrow();
		assertFalse(config.wants(stick.with(config.mode(stick.item()))));

		config.setMode("daedalus stick", ItemMode.SLOTS);
		DropEvent chosen = stick.with(config.mode(stick.item()));
		assertTrue(config.wants(chosen) && chosen.slots());
		assertEquals(2, chosen.level());

		config.setMode("Baby Yeti", ItemMode.OFF);
		assertFalse(config.wants(parse("PET DROP! Baby Yeti").orElseThrow().with(config.mode("Baby Yeti"))));
		config.setMode("Baby Yeti", ItemMode.AUTO);
		assertEquals(1, config.itemModes.size());
	}

	@Test
	void placesSwitchOffTheirDrops(@TempDir Path dir) throws Exception {
		Config config = new Config();
		config.minDropTier = 0;
		DropEvent heart = parse("INSANE DROP! (Warden Heart) (+300% ✯ Magic Find)").orElseThrow();
		assertTrue(config.wants(heart));
		config.setPlace(DropPlace.ZOMBIE, false);
		assertFalse(config.wants(heart));
		assertTrue(config.wants(parse("INSANE DROP! (Judgement Core)").orElseThrow()));
		assertTrue(config.wants(heart.with(ItemMode.SLOTS)), "a setting for one item beats its place");

		// The pet drops from two places, so both have to be off.
		DropEvent pet = parse("PET DROP! Enderman").orElseThrow();
		config.setPlace(DropPlace.END, false);
		assertTrue(config.wants(pet));
		config.setPlace(DropPlace.ENDERMAN, false);
		assertFalse(config.wants(pet));

		config.setPlace(DropPlace.FISHING, false);
		config.setPlace(DropPlace.FARMING, false);
		config.setPlace(DropPlace.OTHER, false);
		assertFalse(config.wants(parse("GREAT CATCH! You caught 20,000 Coins!").orElseThrow()));
		assertFalse(config.wants(parse("RARE CROP! Cropie").orElseThrow()));
		assertFalse(config.wants(parse("RARE DROP! Something New").orElseThrow()));
		assertTrue(config.wants(parse("Your Archfiend Dice rolled a 6! Bonus: +300❤").orElseThrow()));
		assertTrue(config.wants(parse("WOW! Steve found a Matcha Dye!").orElseThrow()));

		assertTrue(config.dungeonCards());
		config.setPlace(DropPlace.DUNGEONS, false);
		assertFalse(config.dungeonCards());

		Path file = dir.resolve("c.json");
		config.save(file);
		assertEquals(config.placesOff, Config.load(file).placesOff);
		Files.writeString(file, "{\"placesOff\":[\"NOPE\",\"DIANA\"]}");
		assertEquals(Set.of(DropPlace.DIANA), Config.load(file).placesOff);
		Files.writeString(file, "{}");
		assertTrue(Config.load(file).placesOff.isEmpty());
	}

	@Test
	void knowsWhereItemsDrop() {
		assertEquals(Set.of(DropPlace.ZOMBIE), DropPlace.of("3x Revenant Viscera"));
		assertEquals(Set.of(DropPlace.ZOMBIE), DropPlace.of("◆ Snake Rune I"));
		assertEquals(Set.of(DropPlace.BLAZE), DropPlace.of("High Class Archfiend Dice"));
		assertEquals(Set.of(DropPlace.DUNGEONS), DropPlace.of("Shiny Necron's Handle"));
		assertEquals(Set.of(DropPlace.DUNGEONS), DropPlace.of("Enchanted Book (One For All I)"));
		assertEquals(Set.of(DropPlace.DIANA), DropPlace.of("Daedalus Stick"));
		assertEquals(Set.of(DropPlace.MINING), DropPlace.of("Scatha"));
		assertEquals(Set.of(DropPlace.FISHING), DropPlace.of("Baby Yeti"));
		assertEquals(Set.of(DropPlace.END), DropPlace.of("Ender Dragon"));
		assertEquals(Set.of(DropPlace.OTHER), DropPlace.of("Lucky Sock"));
		assertTrue(new Config().items("diana").contains("Minos Relic"));
	}

	@Test
	void learnsItemsOnceWhateverTheAmount() {
		Config config = new Config();
		assertTrue(config.see("3x Odd Thing"));
		assertFalse(config.see("odd thing x12"));
		assertFalse(config.see("Necron's Handle"));
		assertEquals(List.of("Odd Thing"), config.items("odd th"));
		assertEquals("Odd Thing", config.items("").getFirst());
	}

	@Test
	void recognisesDungeonMenus() {
		for (String title : List.of("Bedrock", "Wood Chest", "Obsidian Chest")) assertTrue(Dungeon.isChest(title));
		for (String title : List.of("Paid Chest", "Free Chest Chest", "Large Chest", "Chest")) assertFalse(Dungeon.isChest(title));
		assertTrue(Dungeon.isRun("Catacombs - Floor VII"));
		assertTrue(Dungeon.isRun("Master Catacombs - Floor VII"));
		assertFalse(Dungeon.isRun("Kuudra - Infernal"));
		assertTrue(Dungeon.isRunList("Croesus") && Dungeon.isRunList("(1/2) Croesus"));
		assertEquals(List.of(2, 3), Dungeon.contents(List.of("", "Contents", "Necron's Handle", "Wither Essence x40",
				"", "Cost", "10,000,000 Coins")));
	}

	@Test
	void findsTheBestDungeonLoot() {
		Config config = new Config();
		List<Dungeon.Loot> loot = Stream.of("Wither Essence x40", "Enchanted Book (One For All I)", "Shiny Necron's Handle")
				.map(i -> Dungeon.loot(i, 0, config)).toList();
		assertEquals("Necron's Handle", Dungeon.best(loot).orElseThrow().item());
		assertEquals("One For All I", loot.get(1).item());
		assertTrue(Dungeon.best(loot.subList(0, 1)).isEmpty());
		config.setMode("Necron's Handle", ItemMode.OFF);
		assertEquals(0, Dungeon.loot("Necron's Handle", 0, config).level());
		config.setMode("Rejuvenate I", ItemMode.SLOTS);
		assertEquals(2, Dungeon.loot("Rejuvenate I", 0, config).level());
	}

	@Test
	void lastOpenedCardIsTheRealOne() {
		CardSpin spin = new CardSpin(new Entry("Prize", 0), 1000, 0);
		assertTrue(spin.open(1, 100));
		assertFalse(spin.open(1, 150));
		assertFalse(spin.open(-1, 150));
		assertTrue(spin.openNext(200));
		assertEquals(1, spin.turned(0, 1000));
		assertEquals(-1, spin.last());
		assertFalse(spin.landed(60_000));

		assertTrue(spin.openNext(61_000));
		assertFalse(spin.openNext(61_000));
		assertEquals(2, spin.last());
		assertEquals(0, spin.turned(2, 61_700));
		assertEquals(1, spin.turned(2, 62_000));
		assertTrue(spin.landed(62_000));
	}

	@Test
	void smallDisplayHasItsOwnPlace() {
		Config config = new Config();
		config.small = true;
		config.place(0.2, 0.3, 0.6);
		assertEquals(0.2, config.spinX());
		config.small = false;
		assertEquals(0.5, config.spinX());
		config.small = true;
		config.resetPlace();
		assertEquals(0.4, config.spinScale());
	}

	@Test
	void modListShowsAnIcon() throws Exception {
		Path resources = Path.of("src/main/resources");
		var info = JsonParser.parseString(Files.readString(resources.resolve("fabric.mod.json"))).getAsJsonObject();
		var icon = ImageIO.read(resources.resolve(info.get("icon").getAsString()).toFile());
		assertEquals(icon.getWidth(), icon.getHeight());
	}

	/** Renaming or removing one of these would lose the setting for everyone who has the mod. */
	@Test
	void savedSettingsKeepTheirNames() {
		List<String> names = Stream.of(Config.class.getFields())
				.filter(f -> !Modifier.isStatic(f.getModifiers())).map(Field::getName).toList();
		assertTrue(names.containsAll(List.of(
				"onlyOnSkyblock", "drops", "pets", "dyes", "dice", "catches", "crops", "customDropsEnabled",
				"dungeon", "sounds", "minDropTier", "spinMillis", "effects", "focus", "theme", "hudX", "hudY",
				"hudScale", "small", "smallX", "smallY", "smallScale", "coins", "wagered", "won", "realSpins",
				"customDrops", "chatTriggers", "itemModes", "seenItems", "history", "unrecognised", "prices", "diceLogs",
				"rollCosts", "cardPace", "cardsWait", "placesOff")));
		assertEquals(List.of("ZOMBIE", "SPIDER", "WOLF", "ENDERMAN", "BLAZE", "VAMPIRE", "DUNGEONS", "FISHING", "FARMING", "MINING",
				"FORAGING", "END", "CRIMSON", "DIANA", "OTHER"), Stream.of(DropPlace.values()).map(Enum::name).toList());
	}

	@Test
	void aChestGetsItsCardsOnce() {
		Config config = new Config();
		var handle = Dungeon.loot("Necron's Handle", 0, config);
		var other = Dungeon.loot("Implosion", 0, config);
		var few = Dungeon.loot("Undead Essence x9", 0, config);
		var more = Dungeon.loot("Undead Essence x10", 0, config);
		Revealed revealed = new Revealed();
		assertFalse(revealed.contains(new Dungeon.Chest("Bedrock", List.of(handle, few), 0)));
		revealed.add(new Dungeon.Chest("Bedrock Chest", List.of(handle, few), 0));
		assertTrue(revealed.contains(new Dungeon.Chest("Bedrock", List.of(handle, few), 0)));
		assertTrue(revealed.contains(new Dungeon.Chest("Bedrock", List.of(more, handle), 0)));
		assertFalse(revealed.contains(new Dungeon.Chest("Obsidian", List.of(more, handle), 0)));
		assertFalse(revealed.contains(new Dungeon.Chest("Bedrock", List.of(other, few), 0)));

		// The same run can be opened again from the list, and another one can hold the same great item.
		revealed.newRun();
		assertTrue(revealed.contains(new Dungeon.Chest("Bedrock", List.of(handle, few), 0)));
		assertFalse(revealed.contains(new Dungeon.Chest("Bedrock", List.of(handle, more), 0)));
	}

	@Test
	void looksForProfitInEveryChest() {
		Config config = new Config();
		Map<String, Long> prices = Map.of("Fuming Potato Book", 9_000_000L, "Hot Potato Book", 80_000L, "Spirit Bone", 1_500_000L);
		ToLongFunction<String> worth = item -> prices.getOrDefault(item, 0L);
		Function<String, List<Dungeon.Loot>> loot = item -> List.of(Dungeon.loot("Undead Essence x9", 0, config), Dungeon.loot(item, 0, config));
		var wood = new Dungeon.Chest("Wood", loot.apply("Hot Potato Book"), 0);
		var bedrock = new Dungeon.Chest("Bedrock", loot.apply("Spirit Bone"), 2_000_000);
		var obsidian = new Dungeon.Chest("Obsidian Chest", loot.apply("Fuming Potato Book"), 1_000_000);
		assertTrue(Dungeon.prize(List.of(wood, bedrock), worth, config).isEmpty());
		Dungeon.Prize prize = Dungeon.prize(List.of(wood, bedrock, obsidian), worth, config).orElseThrow();
		assertEquals("Fuming Potato Book", prize.loot().item());
		assertEquals("Obsidian", prize.chest());
		assertEquals(2, prize.loot().level());

		// A great item wins over profit, whatever it is worth.
		var handle = new Dungeon.Chest("Bedrock", loot.apply("Necron's Handle"), 2_000_000);
		assertEquals("Bedrock", Dungeon.prize(List.of(obsidian, handle), worth, config).orElseThrow().chest());
		config.dungeon = Dungeon.Mode.GREAT_ONLY;
		assertTrue(Dungeon.prize(List.of(obsidian), worth, config).isEmpty());

		assertEquals(2_000_000, Dungeon.cost(List.of("Contents", "Necron's Handle", "", "Cost", "2,000,000 Coins", "Dungeon Chest Key")));
		assertEquals(0, Dungeon.cost(List.of("Cost", "FREE")));
		assertTrue(Dungeon.isOpened(List.of("Already opened!")));
		assertFalse(Dungeon.isOpened(List.of("Click to open!")));
	}

	@Test
	void understandsTypedBets() {
		String[] texts = {"250k", "1.5m", "1,5M", "20,000", "20.000", "20'000", "1,234,567", "2.5 k", "all", "1000", "1b", "1.250k"};
		long[] bets = {250_000, 1_500_000, 1_500_000, 20_000, 20_000, 20_000, 1_234_567, 2_500, 777_000, 1000, 1_000_000_000, 1250};
		for (int i = 0; i < texts.length; i++) assertEquals(bets[i], Bets.parse(texts[i], 777_000), texts[i]);
		for (String text : List.of("", "abc", "-5000", "999", "0", "k", "1..5m")) assertEquals(-1, Bets.parse(text, 777_000), text);
		assertTrue(Bets.parse("99999999999999999999", 0) > 0);
		for (long bet : bets) assertEquals(bet, Bets.parse(Bets.format(bet), 0));
		assertEquals("2.5M", Bets.format(2_500_000));
		assertEquals(25_000, Bets.step(10_000, true, 1_000_000));
		assertEquals(5_000, Bets.step(10_000, false, 1_000_000));
		assertEquals(777_000, Bets.step(500_000, true, 777_000));
		assertEquals(1_000, Bets.step(1_000, false, 777_000));
		assertEquals(1_000, Bets.step(-1, true, 777_000));
	}

	@Test
	void settlesBets() {
		Config config = new Config();
		config.coins = 100;
		assertEquals(-1, config.settle(101, 2));
		assertEquals(120, config.settle(60, 2));
		assertEquals(160, config.coins);
	}

	@Test
	void configRoundTripsAndSurvivesBadInput(@TempDir Path dir) throws Exception {
		Path file = dir.resolve("c.json");
		Config config = new Config();
		config.customDrops.getFirst().found = 3;
		config.setMode("Null Atom", ItemMode.REEL);
		config.save(file);
		assertEquals(ItemMode.REEL, Config.load(file).mode("Null Atom"));
		assertEquals(3, Config.load(file).customDrops.getFirst().found);

		Files.writeString(file, "{\"minDropTier\":99,\"customDrops\":[{\"name\":\"x\",\"source\":\"NOPE\"}],"
				+ "\"chatTriggers\":[{\"regex\":\"(\"}]}");
		Config odd = Config.load(file);
		assertEquals(4, odd.minDropTier);
		assertTrue(odd.customDrops.isEmpty());
		assertTrue(odd.triggers().isEmpty());

		Files.writeString(file, "{oops");
		assertThrows(java.io.IOException.class, () -> Config.load(file));
		assertTrue(Files.exists(dir.resolve("c.json.broken")));
	}

	@Test
	void fillersComeFromTheSameSourceAsTheDrop() {
		List<String> zombie = fillerNames("VERY RARE DROP! (3x Revenant Viscera) (+300 ✯ Magic Find)");
		assertTrue(zombie.contains("Warden Heart"));
		assertFalse(zombie.contains("Judgement Core"));
		assertTrue(fillerNames("CRAZY RARE DROP! (Spirit Rune I)").contains("Overflux Capacitor"));
		assertFalse(fillerNames("RARE DROP! Something New").isEmpty());
	}

	/** The first row of the scene stays free as well, as it can be the edge of the screen. */
	@Test
	void theDieIsNeverCutOff() {
		for (int face = 1; face <= 7; face++) {
			DiceSpin spin = new DiceSpin(DiceKind.HIGH_CLASS, face, 3000);
			Raster raster = Scenes.canvas(spin, 1);
			spin.start(0);
			for (int now = 0; now < 3000; now += 15) {
				Scenes.draw(raster, spin, Theme.FANTASY, e -> null, 0, 0xFFFFFF, null, 0, now);
				for (int y = 0; y < raster.height; y++) {
					assertEquals(0, raster.pixels[y * raster.width], "cut off on the left after " + now);
					assertEquals(0, raster.pixels[(y + 1) * raster.width - 1], "cut off on the right after " + now);
				}
				for (int x = 0; x < raster.width; x++) {
					assertEquals(0, raster.pixels[Scenes.DIE_TOP * raster.width + x], "too high after " + now);
				}
			}
		}
	}

	/** Whatever is on it, a card that has not turned yet must look like any other. */
	@Test
	void cardsKeepTheirSecretUntilTheyTurn() {
		int[] skin = new int[Sprite.SKIN * Sprite.SKIN];
		java.util.Arrays.fill(skin, 0xFFFF00FF);
		int[] flat = new int[Sprite.SIZE * Sprite.SIZE];
		java.util.Arrays.fill(flat, 0xFFFF00FF);
		for (Sprite sprite : List.of(Sprite.head(skin), new Sprite(flat, null))) {
			CardSpin prize = new CardSpin(new Entry("Prize", 0xFF00FF), 1500, 0);
			CardSpin blank = new CardSpin(null, 1500, 0);
			int compared = 0;
			for (long now = 0; now < 4000; now += 45) {
				for (CardSpin spin : List.of(prize, blank)) {
					if (now >= 900) spin.open(0, now);
					if (now >= 1200) spin.open(2, now);
					if (now >= 1500) spin.open(1, now);
				}
				// Half turned is the earliest moment the front can be seen.
				if (prize.turned(1, now) > 0.4) break;
				Raster with = Scenes.canvas(prize, 1);
				Raster without = Scenes.canvas(blank, 1);
				Scenes.draw(with, prize, Theme.FANTASY, e -> sprite, 3, 0xFF00FF, null, 0, now);
				Scenes.draw(without, blank, Theme.FANTASY, e -> sprite, 0, 0, null, 0, now);
				org.junit.jupiter.api.Assertions.assertArrayEquals(without.pixels, with.pixels, "given away after " + now);
				compared++;
			}
			assertTrue(compared > 50, "stopped too early");
		}
	}

	@Test
	void cardsOpenByThemselvesAtTheChosenPace() {
		CardSpin spin = new CardSpin(null, 1000, 0);
		assertFalse(spin.due(0, 60_000));
		assertFalse(spin.due(250, 500));
		assertTrue(spin.due(250, 800));
		spin.open(0, 800);
		assertFalse(spin.due(1000, 1700));
		assertTrue(spin.due(1000, 1800));
		spin.open(1, 1800);
		spin.open(2, 2800);
		assertFalse(spin.due(1000, 60_000));
	}

	@Test
	void diceProfitIsCountedPerKind(@TempDir Path folder) throws Exception {
		Config config = new Config();
		config.countRoll(parse("Your High Class Archfiend Dice rolled a 6! Bonus: +300❤").orElseThrow());
		config.countRoll(parse("Your High Class Archfiend Dice rolled a 2! Bonus: -200❤").orElseThrow());
		config.countRoll(parse("Your Archfiend Dice rolled a 1! Bonus: -120❤").orElseThrow());
		Path file = folder.resolve("config.json");
		config.save(file);
		DiceLog high = Config.load(file).diceLogs.get(DiceKind.HIGH_CLASS);
		assertEquals(2, high.rolls());
		assertEquals(100_000_000 - 2 * 6_666_666, high.profit());
		assertEquals(high.profit() / 2, high.average());
		assertEquals(1, high.usedUp());
		assertEquals(-666_666, Config.load(file).diceLogs.get(DiceKind.ARCHFIEND).profit());

		Files.writeString(file, "{\"diceLogs\":{\"HIGH_CLASS\":{\"faces\":[1]},\"NONSENSE\":{}}}");
		assertTrue(Config.load(file).diceLogs.isEmpty());
		for (DiceKind kind : DiceKind.values()) {
			for (int face = 1; face <= 6; face++) {
				// Sides 0 and 1, 2 and 3, 4 and 5 are opposite and add up to seven.
				assertEquals(kind.side(face) ^ 1, kind.side(7 - face));
			}
		}
		assertEquals("+93.3M", DiceKind.coins(93_333_334));
		assertEquals("-666.7k", DiceKind.coins(-666_666));
	}

	@Test
	void countsHowManyRollsASixTook(@TempDir Path folder) throws Exception {
		Config config = new Config();
		assertEquals(1, config.rollsForSix(DiceKind.ARCHFIEND));
		for (int face : new int[] {1, 5, 7}) config.countRoll(parse("Your Archfiend Dice rolled a " + face + "!").orElseThrow());
		config.countRoll(parse("Your High Class Archfiend Dice rolled a 2!").orElseThrow());
		assertEquals(4, config.rollsForSix(DiceKind.ARCHFIEND));
		assertEquals(2, config.rollsForSix(DiceKind.HIGH_CLASS));
		Path file = folder.resolve("config.json");
		config.save(file);
		assertEquals(4, Config.load(file).rollsForSix(DiceKind.ARCHFIEND));
		config.countRoll(parse("Your Archfiend Dice rolled a 6!").orElseThrow());
		assertEquals(1, config.rollsForSix(DiceKind.ARCHFIEND));
		assertEquals(2, config.rollsForSix(DiceKind.HIGH_CLASS));

		// From before the streak was kept.
		Files.writeString(file, "{\"diceLogs\":{\"ARCHFIEND\":{\"faces\":[3,2,0,0,0,0,0]}}}");
		assertEquals(6, Config.load(file).rollsForSix(DiceKind.ARCHFIEND));
	}

	@Test
	void usedUpDiceCountOnceTheirPriceIsKnown() {
		DiceLog log = new DiceLog();
		log.add(DiceKind.ARCHFIEND, 6, 666_666);
		log.add(DiceKind.ARCHFIEND, 7, 666_666);
		assertFalse(log.price(0, 0));
		assertEquals(3, log.unpriced());
		assertTrue(log.price(1_700_000, 42_000_000));
		assertFalse(log.price(9_000_000, 9_000_000));
		assertEquals(0, log.unpriced());
		assertEquals(15_000_000 + 42_000_000 - 2 * 1_700_000 - 2 * 666_666, log.profit());
	}

	@Test
	void measuresTheCostOfARollWithThePurse() {
		assertEquals(1_234_567, PurseMeter.read("Purse: 1,234,567 (+5)"));
		assertEquals(20, PurseMeter.read("Piggy: 20.4"));
		assertEquals(-1, PurseMeter.read("Bits: 1,000"));
		Config config = new Config();
		config.countRoll(parse("Your Archfiend Dice rolled a 1!").orElseThrow());
		PurseMeter meter = new PurseMeter(config::learnRollCost);
		meter.purse(10_000_000, 0);
		meter.rolled(DiceKind.ARCHFIEND, 1000);
		meter.purse(9_333_333, 1200);
		assertEquals(Map.of(), config.rollCosts);
		// Something else that was bought does not count, whichever arrives first.
		meter.purse(9_000_000, 20_000);
		meter.rolled(DiceKind.ARCHFIEND, 20_100);
		meter.purse(8_333_333, 20_300);
		assertEquals(Map.of(DiceKind.ARCHFIEND, 666_667L), config.rollCosts);
		assertEquals(-666_667, config.diceLogs.get(DiceKind.ARCHFIEND).profit());
	}

	@Test
	void findsPrices() throws Exception {
		ItemTable table = ItemTable.read(Files.newInputStream(Path.of("src/main/resources/assets/hygamble/skyblock_items.tsv")));
		Prices prices = Prices.parse("""
				{"products":{"NULL_ATOM":{"quick_status":{"sellPrice":10000.004}},
				"ENCHANTMENT_THUNDERLORD_7":{"quick_status":{"sellPrice":5}},
				"ENCHANTMENT_ULTIMATE_SOUL_EATER_1":{"quick_status":{"sellPrice":7}}}}""",
				"{\"HIGH_CLASS_ARCHFIEND_DICE\":26076460.25,\"LVL_1_EPIC_ENDERMAN\":3,\"SNAKE_RUNE_1\":4}",
				"{\"HIGH_CLASS_ARCHFIEND_DICE\":29000000,\"JUDGEMENT_CORE\":98888888}");
		assertEquals(26_076_460, price(prices, table, "High Class Archfiend Dice", -1));
		assertEquals(98_888_888, price(prices, table, "Judgement Core", -1));
		assertEquals(30_000, price(prices, table, "3x Null Atom", -1));
		assertEquals(4, price(prices, table, "Snake Rune I", -1));
		assertEquals(5, price(prices, table, "Thunderlord VII", -1));
		assertEquals(7, price(prices, table, "Soul Eater I", -1));
		assertEquals(3, price(prices, table, "Enderman", Prices.rarity(0xAA00AA)));
		assertEquals(0, price(prices, table, "Enderman", Prices.rarity(0xFFAA00)));
		assertEquals(25_000, price(prices, table, "25,000 Coins", -1));
		assertEquals(0, price(prices, table, "Lucky Sock", -1));
	}

	private static long price(Prices prices, ItemTable table, String item, int rarity) {
		return prices.of(item, table.find(item).orElse(null), rarity);
	}

	@Test
	void coinsCountUpToTheExactAmount() {
		for (long coins : new long[] {-666_666, 1, 5_000, 26_076_460, 100_000_000, 3_000_000_000L}) {
			long last = 0;
			for (int now = 0; now <= CountUp.stay(coins); now += 10) {
				long shown = CountUp.shown(coins, now / 1000.0);
				assertTrue(Math.abs(shown) >= Math.abs(last), "went back");
				last = shown;
			}
			assertEquals(coins, last);
		}
		assertEquals(0, CountUp.stay(0));
		assertEquals(4, CountUp.size(100_000_000));
	}

	@Test
	void testDropsAreRandomAndUnderstood() {
		Random random = new Random(1);
		List<java.util.function.Supplier<TestDrops.Line>> kinds = List.of(() -> TestDrops.slots(random), () -> TestDrops.reel(random),
				() -> TestDrops.pet(random), () -> TestDrops.dye("Me", random));
		for (var kind : kinds) {
			java.util.Set<String> items = new java.util.HashSet<>();
			for (int i = 0; i < 60; i++) {
				String line = kind.get().text();
				items.add(DropParser.parse(line, "Me", List.of()).orElseThrow(() -> new AssertionError(line)).item());
			}
			assertTrue(items.size() > 4, "always the same: " + items);
		}
		assertEquals("Judgement Core", parse(TestDrops.slots("judgement core").text()).orElseThrow().item());
		assertTrue(parse(TestDrops.slots("Hyperion").text()).orElseThrow().slots());
		assertFalse(parse(TestDrops.reel("Hyperion").text()).orElseThrow().slots());
		assertEquals("Necron Dye", DropParser.parse(TestDrops.dye("Me", "Necron").text(), "Me", List.of()).orElseThrow().item());
		assertEquals("Scatha", parse(TestDrops.pet("Scatha").text()).orElseThrow().item());
		for (int face = 1; face <= 7; face++) assertEquals(face, parse(TestDrops.dice(DiceKind.HIGH_CLASS, face).text()).orElseThrow().face());
	}

	@Test
	void everyBuiltInItemHasItsRealLook() throws Exception {
		ItemTable table = ItemTable.read(Files.newInputStream(Path.of("src/main/resources/assets/hygamble/skyblock_items.tsv")));
		List<String> missing = Catalog.ITEMS.stream().filter(i -> table.find(i).isEmpty() && !i.equals("Copper Dye")).toList();
		assertEquals(List.of(), missing);
		assertEquals("minecraft:stick", table.find("Necron's Handle").orElseThrow().model());
		assertEquals(table.find("Null Atom"), table.find("3x Null Atom"));
		assertFalse(table.find("Snake Rune I").orElseThrow().skin().isEmpty());
		assertNotEquals(table.find("Archfiend Dice"), table.find("High Class Archfiend Dice"));
		assertTrue(table.find("Lucky Sock").isEmpty());
		assertEquals(List.of("First Master Star"), table.search("first master star", 1));
	}

	private static List<String> fillerNames(String line) {
		return Catalog.fillers(DropParser.parse(line, "Me", List.of()).orElseThrow()).stream().map(Entry::label).toList();
	}
}
