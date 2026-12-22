package com.giulio.papouhud;

import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import java.util.UUID;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.level.storage.LevelResource;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.level.Level;
import net.minecraft.client.gui.screens.inventory.AbstractFurnaceScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;

/**
 * Takes the README screenshots (run with {@code ./gradlew runClientGameTest}). They are saved in
 * the run directory's {@code screenshots} folder: friend panels + compass + coordinates, friends far
 * away, the settings menu, the zoom, mob health, a friend's torch lighting a dark room, furnace XP, the death
 * marker and the update popup. Along the way it checks that the integrated server sends the player
 * list with the right armor, and that the torch light follows the friend and leaves no glow behind.
 *
 * <p>Skipped when {@code PAPOUHUD_TEST_SERVER} is set: then only {@link ServerGameTest} runs.
 */
public class ScreenshotGameTest implements FabricClientGameTest {
	private static final int WIDTH = 1280;
	private static final int HEIGHT = 720;
	/** Compass heading of the camera: roughly north-east, so the strip shows several letters. */
	private static final float YAW = -145.0f;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getenv("PAPOUHUD_TEST_SERVER") != null) {
			return;
		}
		// Resize the real window so the GUI is laid out for 1280x720, not just rendered at that size.
		context.getInput().resizeWindow(WIDTH, HEIGHT);
		context.waitTicks(2);

		context.runOnClient(mc -> {
			PapouConfig config = PapouConfig.get();
			config.panelsEnabled = true;
			config.compassEnabled = true;
			config.coordsEnabled = true;
		});

		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();

			// A few trees in front of the camera so the background is not an empty plain.
			world.getServer().runCommand("time set 1000");
			world.getServer().runCommand("tp @a 0 -60 0 " + YAW + " 8");
			world.getConnection().waitForClientboundPackets();
			for (String offset : new String[] {"9 -60 -12", "4 -60 -15", "13 -60 -6", "-2 -60 -13"}) {
				world.getServer().runCommand("place feature minecraft:oak " + offset);
			}
			world.getConnection().waitForChunksRender();

			serverSendsPlayers(context, world);

			context.runOnClient(mc -> addFriends(mc.level, mc.player));
			// Let command feedback fade out of the chat.
			context.waitTicks(240);
			context.takeScreenshot(options("hud"));

			// The shortcuts, with their default keys: H hides the friend panels and shows them again,
			// M opens the menu. (Keys are SDL scancodes since 26.3: GLFW's M, 77, is End there.)
			tapKey(context, InputConstants.KEY_H);
			context.waitFor(mc -> !PapouConfig.get().panelsEnabled, 20);
			tapKey(context, InputConstants.KEY_H);
			context.waitFor(mc -> PapouConfig.get().panelsEnabled, 20);
			tapKey(context, InputConstants.KEY_M);
			context.waitForScreen(PapouConfigScreen.class);
			// Opening a pausing screen autosaves: wait for the "Saving world" notice to go away.
			context.waitTicks(80);
			context.takeScreenshot(options("settings"));
			context.setScreen(() -> null);

			// HUD size: the panels, compass and coordinates at 60% (not a README screenshot).
			context.runOnClient(mc -> PapouConfig.get().hudScale = 60);
			context.waitTicks(2);
			context.takeScreenshot(options("hud-60"));
			context.runOnClient(mc -> PapouConfig.get().hudScale = 100);

			hideHud(context, world);

			zoom(context);

			mobHealth(context, world);

			farFriends(context);

			heldLight(context, world);

			furnaceXp(context, world);
			deathMarker(context, world);
		}

		context.waitForScreen(TitleScreen.class);
		UpdateChecker.Release release = new UpdateChecker.Release("1.2.0",
				"https://github.com/" + UpdateChecker.REPO + "/releases/tag/v1.2.0", "papouhud-1.2.0.jar",
				UpdateChecker.DOWNLOAD_PREFIX + "v1.2.0/papouhud-1.2.0.jar");
		context.setScreen(() -> UpdateChecker.createPrompt(
				net.minecraft.client.Minecraft.getInstance(), release, new TitleScreen(), true));
		context.waitTicks(5);
		context.takeScreenshot(options("update-popup"));
		context.setScreen(TitleScreen::new);
	}

	/**
	 * A furnace that has smelted 12 raw iron (0.7 XP each) and cooked 20 beef (0.35 XP each) holds
	 * 15.4 XP: the server must send exactly that to the client, which shows it on the title row.
	 */
	private static void furnaceXp(ClientGameTestContext context, TestSingleplayerContext world) {
		BlockPos pos = new BlockPos(0, -60, 3);
		world.getServer().runCommand("setblock 0 -60 3 minecraft:furnace");
		// Level 22 and 60 of the 72 points to 23: the furnace's 15 points get the player to level 23.
		world.getServer().runCommand("experience set @a 22 levels");
		world.getServer().runCommand("experience set @a 60 points");
		world.getServer().runOnServer(server -> {
			AbstractFurnaceBlockEntity furnace = (AbstractFurnaceBlockEntity) server.overworld().getBlockEntity(pos);
			furnace.recipesUsed.addTo(recipe("iron_ingot_from_smelting_raw_iron"), 12);
			furnace.recipesUsed.addTo(recipe("cooked_beef"), 20);
			furnace.setItem(0, new ItemStack(Items.RAW_IRON, 5));
			furnace.setItem(1, new ItemStack(Items.COAL, 8));
			furnace.setItem(2, new ItemStack(Items.IRON_INGOT, 12));
			server.getPlayerList().getPlayers().getFirst().openMenu(furnace);
		});

		context.waitForScreen(AbstractFurnaceScreen.class);
		context.waitFor(client -> client.player.containerMenu.containerId == FurnaceXpOverlay.containerId);
		float received = context.computeOnClient(client -> FurnaceXpOverlay.xp);
		if (Math.abs(received - 15.4f) > 0.001f) {
			throw new AssertionError("Expected 15.4 XP from the server, got " + received);
		}
		int levelAfter = context.computeOnClient(client ->
				(int) XpLevels.levelAfter(client.player.experienceLevel, client.player.experienceProgress, 15));
		if (levelAfter != 23) {
			throw new AssertionError("Expected level 23 after taking the XP, got " + levelAfter);
		}

		// Mouse away from the badge, then over it to show the tooltip.
		context.getInput().setCursorPos(0, 0);
		context.waitTicks(5);
		context.takeScreenshot(options("furnace-xp"));

		int[] badge = context.computeOnClient(client -> {
			AbstractFurnaceScreen<?> screen = (AbstractFurnaceScreen<?>) client.gui.screen();
			int scale = client.getWindow().getGuiScale();
			// Inside the badge, which ends 8 px from the right edge on the title row.
			return new int[] {(screen.leftPos + 160) * scale, (screen.topPos + 10) * scale};
		});
		context.getInput().setCursorPos(badge[0], badge[1]);
		context.waitTicks(5);
		context.takeScreenshot(options("furnace-xp-tooltip"));

		// The button in the top left takes the XP without touching the output: level 23, 12 ingots still there.
		int[] button = context.computeOnClient(client -> {
			FurnaceXpOverlay.TakeXpButton take = takeXpButton(client);
			if (take == null || !take.visible) {
				throw new AssertionError("No 'take the XP' button in the furnace");
			}
			int scale = client.getWindow().getGuiScale();
			return new int[] {(take.getX() + 10) * scale, (take.getY() + 9) * scale};
		});
		context.getInput().setCursorPos(button[0], button[1]);
		context.waitTicks(5);
		context.takeScreenshot(options("furnace-take-xp"));
		// A real left click. Since 26.3 mouse buttons are numbered like SDL's: left is 1, not GLFW's 0.
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitFor(client -> FurnaceXpOverlay.xp == 0.0f && client.player.experienceLevel == 23, 100);
		String furnaceAfter = world.getServer().computeOnServer(server -> {
			AbstractFurnaceBlockEntity furnace = (AbstractFurnaceBlockEntity) server.overworld().getBlockEntity(pos);
			return furnace.recipesUsed.size() + " recipes, " + furnace.getItem(2).getCount() + " "
					+ BuiltInRegistries.ITEM.getKey(furnace.getItem(2).getItem());
		});
		if (!furnaceAfter.equals("0 recipes, 12 minecraft:iron_ingot")) {
			throw new AssertionError("After the 'take the XP' button the furnace holds " + furnaceAfter);
		}
		// The button follows the XP on the next frame.
		context.waitFor(client -> !takeXpButton(client).visible, 20);
		context.setScreen(() -> null);
	}

	static FurnaceXpOverlay.TakeXpButton takeXpButton(net.minecraft.client.Minecraft client) {
		return Screens.getWidgets(client.gui.screen()).stream()
				.filter(widget -> widget instanceof FurnaceXpOverlay.TakeXpButton)
				.map(widget -> (FurnaceXpOverlay.TakeXpButton) widget)
				.findFirst().orElse(null);
	}

	/**
	 * Die at two known spots: two skulls, red and yellow, on the locator bar and as timers in the top
	 * right (screenshot). Then check that the timers stop far from the spots, that a skull goes away
	 * when its items are gone, that one goes away after its 5 minutes, and that /death clear removes them all.
	 */
	private static void deathMarker(ClientGameTestContext context, TestSingleplayerContext world) {
		BlockPos first = new BlockPos(25, -60, -10);
		BlockPos second = new BlockPos(8, -60, -24);
		die(context, world, first, 1);
		DeathMarker.Marker red = context.computeOnClient(mc -> DeathMarker.markers.get(0));
		if (!red.pos.pos().equals(first) || red.pos.dimension() != Level.OVERWORLD || red.color != DeathMarker.Color.RED) {
			throw new AssertionError("First skull: " + red.color + " at " + red.pos + ", expected RED at " + first);
		}
		context.waitTicks(2);
		if (!context.computeOnClient(mc -> mc.getConnection().getWaypointManager().hasWaypoints())) {
			throw new AssertionError("Death waypoint is not on the locator bar");
		}

		// Dying again before picking up the first items: a second skull, in another color.
		die(context, world, second, 2);
		DeathMarker.Marker yellow = context.computeOnClient(mc -> DeathMarker.markers.get(1));
		if (!yellow.pos.pos().equals(second) || yellow.color != DeathMarker.Color.YELLOW) {
			throw new AssertionError("Second skull: " + yellow.color + " at " + yellow.pos + ", expected YELLOW at " + second);
		}

		// After respawning, vanilla shows the XP bar for 100 ticks before the locator bar comes back.
		// Look between the two spots so both skulls sit on the locator bar; the skulls' timers show in
		// the top right, next to a real harmful effect. Friend panels are hidden for this shot so they
		// don't cover the chat.
		context.getInput().lookAt(new BlockPos(16, -59, -17));
		context.runOnClient(mc -> PapouConfig.get().panelsEnabled = false);
		world.getServer().runCommand("effect give @a minecraft:mining_fatigue 600 0");
		context.runOnClient(mc -> DeathMarker.markers.get(0).agedTicks = 72 * 20);
		context.waitTicks(110);
		context.takeScreenshot(options("death-marker"));
		context.runOnClient(mc -> PapouConfig.get().panelsEnabled = true);
		world.getServer().runCommand("effect clear @a");

		// Far from both spots, beyond the simulation distance, the items stop aging, and so do the skulls.
		world.getServer().runCommand("tp @a 1000 -60 1000");
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(20);
		int[] before = context.computeOnClient(mc -> new int[] {
				DeathMarker.markers.get(0).agedTicks, DeathMarker.markers.get(1).agedTicks});
		context.waitTicks(40);
		int[] after = context.computeOnClient(mc -> new int[] {
				DeathMarker.markers.get(0).agedTicks, DeathMarker.markers.get(1).agedTicks});
		if (before[0] != after[0] || before[1] != after[1]) {
			throw new AssertionError("Skulls aged while nobody was near their items");
		}
		// The timers show as paused (grey).
		if (context.computeOnClient(mc -> DeathMarker.markers.stream().anyMatch(marker -> marker.running))) {
			throw new AssertionError("A skull's timer shows as running with nobody near its items");
		}

		// Back next to the second spot (its chunk, and items, load again), then its items go: the yellow
		// skull goes away as picked up.
		world.getServer().runCommand("tp @a 8 -60 -21");
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(20);
		world.getServer().runCommand("kill @e[type=item,x=8,y=-60,z=-24,distance=..10]");
		context.waitFor(mc -> DeathMarker.markers.size() == 1
				&& DeathMarker.markers.get(0).color == DeathMarker.Color.RED, 20 * 10);
		// Near the red spot again: its timer runs again.
		context.waitFor(mc -> DeathMarker.markers.get(0).running, 20 * 10);

		// The red skull ages while its items do (the player is near): after 5 minutes it's gone.
		context.runOnClient(mc -> DeathMarker.markers.get(0).agedTicks = DeathMarker.DURATION_TICKS - 1);
		context.waitTicks(3);
		boolean stillThere = context.computeOnClient(
				mc -> !DeathMarker.markers.isEmpty() || mc.getConnection().getWaypointManager().hasWaypoints());
		if (stillThere) {
			throw new AssertionError("Death marker still shown after 5 minutes");
		}

		// /death clear removes every skull at once, from the locator bar, the timers and the saved file.
		die(context, world, first, 1);
		die(context, world, second, 2);
		context.waitTicks(2);
		context.runOnClient(mc -> mc.getConnection().sendCommand("death clear"));
		context.waitFor(mc -> DeathMarker.markers.isEmpty() && !mc.getConnection().getWaypointManager().hasWaypoints(), 20);
		String saved = context.computeOnClient(mc -> {
			String folder = mc.getSingleplayerServer().getWorldPath(LevelResource.ROOT)
					.toAbsolutePath().normalize().getFileName().toString();
			try {
				return Files.readString(FabricLoader.getInstance().getConfigDir().resolve("papouhud-deaths.json"))
						.contains("\"world:" + folder + "\"") ? "still saved" : "gone";
			} catch (IOException e) {
				return "gone";
			}
		});
		if (!saved.equals("gone")) {
			throw new AssertionError("/death clear: the skulls are still in papouhud-deaths.json");
		}
		// Nothing left: the command just says so.
		context.runOnClient(mc -> mc.getConnection().sendCommand("death clear"));
		context.waitTicks(2);
		world.getServer().runCommand("kill @e[type=item]");
	}

	/** Mobs nearby with their health in hearts over their heads: a row of hearts, or a heart and numbers past 10. */
	private static void mobHealth(ClientGameTestContext context, TestSingleplayerContext world) {
		String full = "\ue000";
		String half = "\ue001";
		String empty = "\ue002";
		String cow = context.computeOnClient(mc -> MobHealthLabel.text(7.0f, 10.0f).getString());
		if (!cow.equals(full + full + full + half + empty)) {
			throw new AssertionError("7 of 10 health should be 3 and a half hearts of 5, got " + cow);
		}
		String golem = context.computeOnClient(mc -> MobHealthLabel.text(63.0f, 100.0f).getString());
		if (!golem.equals(full + " 31.5/50")) {
			throw new AssertionError("63 of 100 health should read 31.5/50 hearts, got " + golem);
		}

		world.getServer().runCommand("summon minecraft:cow 3 -60 -5 {NoAI:1b,Health:7f,Rotation:[90f,0f]}");
		world.getServer().runCommand("summon minecraft:pig 6 -60 -2 {NoAI:1b,CustomName:\"Bacon\",CustomNameVisible:1b,Rotation:[90f,0f]}");
		world.getServer().runCommand("summon minecraft:husk 1 -60 -7 {NoAI:1b,Health:13f,PersistenceRequired:1b,Rotation:[180f,0f]}");
		world.getServer().runCommand("summon minecraft:iron_golem 8 -60 -8 {NoAI:1b,Health:63f,Rotation:[135f,0f]}");
		world.getConnection().waitForClientboundPackets();
		context.runOnClient(mc -> PapouConfig.get().panelsEnabled = false);
		context.getInput().lookAt(new BlockPos(4, -59, -5));
		context.waitTicks(40);
		context.takeScreenshot(options("mob-health"));
		context.runOnClient(mc -> PapouConfig.get().panelsEnabled = true);
		// Mobs, then the items they drop.
		world.getServer().runCommand("kill @e[type=!player]");
		world.getServer().runCommand("kill @e[type=item]");
		context.getInput().setCursorPos(0, 0);
	}

	/** Gives the player something to drop, kills them at {@code spot} and respawns. */
	private static void die(ClientGameTestContext context, TestSingleplayerContext world, BlockPos spot, int markersAfter) {
		world.getServer().runCommand("give @a minecraft:cobblestone 32");
		world.getServer().runCommand("tp @a " + spot.getX() + " " + spot.getY() + " " + spot.getZ());
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(5);
		world.getServer().runCommand("kill @a");
		context.waitForScreen(DeathScreen.class);
		context.runOnClient(mc -> mc.player.respawn());
		context.waitFor(mc -> mc.player != null && mc.player.isAlive() && DeathMarker.markers.size() == markersAfter);
		context.setScreen(() -> null);
	}

	/**
	 * The integrated server sends the player list ({@link PlayersSync}). With one player it would be
	 * empty, so the test switch puts us in our own list; the armor must come through intact.
	 */
	private static void serverSendsPlayers(ClientGameTestContext context, TestSingleplayerContext world) {
		System.setProperty(PlayersSync.INCLUDE_SELF_PROPERTY, "true");
		try {
			world.getServer().runCommand("item replace entity @a armor.head with "
					+ "minecraft:diamond_helmet[damage=100,enchantments={protection:1}]");
			world.getServer().runCommand("item replace entity @a armor.legs with "
					+ "minecraft:leather_leggings[dyed_color=10511680]");
			context.waitFor(mc -> {
				PlayersPayload.Entry me = self(mc);
				return me != null && me.armor().get(0).itemId().equals("minecraft:diamond_helmet")
						&& me.armor().get(2).itemId().equals("minecraft:leather_leggings");
			}, 200);
			context.runOnClient(mc -> checkSelf(mc, self(mc)));
		} finally {
			System.clearProperty(PlayersSync.INCLUDE_SELF_PROPERTY);
			world.getServer().runCommand("item replace entity @a armor.head with minecraft:air");
			world.getServer().runCommand("item replace entity @a armor.legs with minecraft:air");
		}
		// Without the switch the list is empty again: the server sends that once.
		context.waitFor(mc -> RemotePlayers.current().isEmpty(), 100);
	}

	static PlayersPayload.Entry self(net.minecraft.client.Minecraft mc) {
		if (mc.player == null) {
			return null;
		}
		return RemotePlayers.current().stream()
				.filter(entry -> entry.uuid().equals(mc.player.getUUID()))
				.findFirst().orElse(null);
	}

	/** Our own entry, as the server sent it, wearing the diamond helmet and leather leggings above. */
	static void checkSelf(net.minecraft.client.Minecraft mc, PlayersPayload.Entry me) {
		expect(me.name().equals(mc.player.getName().getString()), "name " + me.name());
		expect(me.dimension().equals("minecraft:overworld"), "dimension " + me.dimension());
		expect(me.maxHealth() == 20.0f && me.health() > 0.0f, "health " + me.health() + "/" + me.maxHealth());
		expect(mc.player.position().distanceTo(new Vec3(me.x(), me.y(), me.z())) < 2.0, "position");
		expect(me.armorValue() == 5, "armor points " + me.armorValue() + ", expected 3 + 2");

		PlayersPayload.Armor helmet = me.armor().get(0);
		expect(helmet.damage() == 100 && helmet.maxDamage() == 363 && helmet.glint(), "helmet " + helmet);
		expect(me.armor().get(1).equals(PlayersPayload.Armor.EMPTY), "chestplate " + me.armor().get(1));
		expect(me.armor().get(2).dyeColor() == 10511680, "leggings " + me.armor().get(2));

		ItemStack rebuilt = helmet.toStack();
		expect(rebuilt.is(Items.DIAMOND_HELMET) && rebuilt.getDamageValue() == 100 && rebuilt.hasFoil(),
				"rebuilt helmet " + rebuilt);
	}

	private static void expect(boolean ok, String what) {
		if (!ok) {
			throw new AssertionError("Player list from the server: unexpected " + what);
		}
	}

	/**
	 * Friends the client can't see, as the server sends them: one in the Nether and one 1.3 km away.
	 * Papou stays nearby, so the shot has both kinds.
	 */
	private static void farFriends(ClientGameTestContext context) {
		context.runOnClient(mc -> {
			mc.level.removeEntity(900_001, Entity.RemovalReason.DISCARDED);
			mc.level.removeEntity(900_002, Entity.RemovalReason.DISCARDED);
			Vec3 me = mc.player.position();
			RemotePlayers.set(List.of(
					farFriend("Giulio", "minecraft:the_nether", me, 16.0f, 18, List.of(
							new PlayersPayload.Armor("minecraft:netherite_helmet", 40, 407, true, -1),
							new PlayersPayload.Armor("minecraft:netherite_chestplate", 120, 592, true, -1),
							new PlayersPayload.Armor("minecraft:diamond_leggings", 300, 495, false, -1),
							PlayersPayload.Armor.EMPTY)),
					farFriend("Steve", "minecraft:overworld", me.add(880, 14, -980), 9.0f, 3, List.of(
							new PlayersPayload.Armor("minecraft:iron_helmet", 90, 165, false, -1),
							PlayersPayload.Armor.EMPTY,
							PlayersPayload.Armor.EMPTY,
							new PlayersPayload.Armor("minecraft:leather_boots", 10, 65, false, 0xB02E26)))));
		});
		context.waitTicks(3);
		context.takeScreenshot(options("far-friends"));
		context.runOnClient(mc -> RemotePlayers.set(List.of()));
	}

	private static PlayersPayload.Entry farFriend(String name, String dimension, Vec3 pos, float health, int armorValue,
			List<PlayersPayload.Armor> armor) {
		return new PlayersPayload.Entry(UUID.nameUUIDFromBytes(name.getBytes()), name, dimension,
				pos.x, pos.y, pos.z, health, 20.0f, armorValue, armor);
	}

	private static ResourceKey<Recipe<?>> recipe(String id) {
		return ResourceKey.create(Registries.RECIPE, Identifier.withDefaultNamespace(id));
	}

	/**
	 * The server asks to hide the HUD, as F1 would: nothing is drawn over the world, F1's own state stays as it was, and
	 * the HUD comes back when the server says so, or by itself when it stops asking.
	 */
	private static void hideHud(ClientGameTestContext context, TestSingleplayerContext world) {
		askToHide(world, true);
		context.waitFor(mc -> mc.gui.hud.isHidden(), 40);
		context.waitTicks(3);
		context.takeScreenshot(options("hud-hidden"));
		askToHide(world, false);
		context.waitFor(mc -> !mc.gui.hud.isHidden(), 40);
		context.waitTicks(3);
		context.takeScreenshot(options("hud-back"));

		askToHide(world, true);
		context.waitFor(mc -> mc.gui.hud.isHidden(), 40);
		context.waitFor(mc -> !mc.gui.hud.isHidden(), 400);   // no more requests: back after 5 s
	}

	private static void askToHide(TestSingleplayerContext world, boolean hidden) {
		world.getServer().runOnServer(server -> net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(
				server.getPlayerList().getPlayers().getFirst(), new HideHudPayload(hidden)));
	}

	/**
	 * Zoom (see Zoom), with its default key Z: held, the view narrows 4 times (README screenshot "zoom"), the wheel zooms
	 * further without moving the hotbar, and the mouse turns as many times slower. Released, the field of view comes
	 * back exactly and the wheel moves the hotbar again.
	 */
	private static void zoom(ClientGameTestContext context) {
		// Let the "Friend panels: ON" message above the hotbar fade out of the screenshot.
		context.waitTicks(80);
		float normalFov = context.computeOnClient(mc -> mc.gameRenderer.mainCamera().getFov());
		float normalTurn = mouseTurn(context);
		context.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));

		context.getInput().holdKey(InputConstants.KEY_Z);
		context.waitFor(mc -> Zoom.current() == Zoom.DEFAULT_LEVEL, 200);
		float zoomedFov = context.computeOnClient(mc -> mc.gameRenderer.mainCamera().getFov());
		if (Math.abs(zoomedFov - normalFov / 4.0f) > 0.01f) {
			throw new AssertionError("zoomed field of view " + zoomedFov + ", expected " + normalFov / 4.0f);
		}
		context.takeScreenshot(options("zoom"));

		float zoomedTurn = mouseTurn(context);
		if (normalTurn == 0.0f) {
			System.out.println("[papouhud test] zoom: the mouse doesn't turn the player here, sensitivity not checked");
		} else if (Math.abs(zoomedTurn - normalTurn / 4.0f) > Math.abs(normalTurn) * 0.02f) {
			throw new AssertionError("mouse turn " + zoomedTurn + " while zoomed, expected " + normalTurn / 4.0f);
		}

		// Two notches up: 4 x 1.25 x 1.25 = 6.25, and the hotbar stays on slot 1.
		context.getInput().scroll(2.0);
		context.waitFor(mc -> Math.abs(Zoom.current() - 6.25) < 1.0e-6, 200);
		int slot = context.computeOnClient(mc -> mc.player.getInventory().getSelectedSlot());
		if (slot != 0) {
			throw new AssertionError("the wheel moved the hotbar to slot " + slot + " while zooming");
		}

		context.getInput().releaseKey(InputConstants.KEY_Z);
		context.waitFor(mc -> Zoom.current() == 1.0, 200);
		float backFov = context.computeOnClient(mc -> mc.gameRenderer.mainCamera().getFov());
		if (backFov != normalFov) {
			throw new AssertionError("field of view " + backFov + " after zooming, was " + normalFov);
		}
		context.getInput().scroll(-1.0);
		context.waitFor(mc -> mc.player.getInventory().getSelectedSlot() != 0, 20);
		context.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));
	}

	/** How far (in degrees of yaw) a 100-pixel mouse move turns the player; turned back afterwards. */
	private static float mouseTurn(ClientGameTestContext context) {
		float before = context.computeOnClient(mc -> mc.player.getYRot());
		context.getInput().moveCursor(100.0, 0.0);
		context.waitTicks(2);
		float turn = context.computeOnClient(mc -> mc.player.getYRot()) - before;
		context.runOnClient(mc -> mc.player.setYRot(before));
		context.waitTicks(1);
		return turn;
	}

	/**
	 * Holds a key for a couple of ticks, like a real press. The shortcuts are polled once per tick, and
	 * {@code pressKey} releases the key before the next tick runs.
	 */
	private static void tapKey(ClientGameTestContext context, int key) {
		context.getInput().holdKey(key);
		context.waitTicks(2);
		context.getInput().releaseKey(key);
		context.waitTick();
	}

	private static TestScreenshotOptions options(String name) {
		TestScreenshotOptions options = TestScreenshotOptions.of(name);
		options.disableCounterPrefix();
		return options;
	}

	/** Client-only players standing in front of the camera, so the friend panels have something to show. */
	private static void addFriends(ClientLevel level, LocalPlayer me) {
		Vec3 forward = Vec3.directionFromRotation(0.0f, me.getYRot());
		Vec3 right = new Vec3(-forward.z, 0.0, forward.x);
		Vec3 base = me.position().add(forward.scale(5.0));

		addFriend(level, me, 0, "Papou", base.add(right.scale(-1.8)), 20.0f,
				new Item[] {Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS},
				new float[] {0.1f, 0.35f, 0.2f, 0.6f});
		addFriend(level, me, 1, "Steve", base, 13.0f,
				new Item[] {Items.IRON_HELMET, Items.IRON_CHESTPLATE, null, Items.GOLDEN_BOOTS},
				new float[] {0.5f, 0.15f, 0.0f, 0.8f});
		addFriend(level, me, 2, "Alex", base.add(right.scale(1.8)), 7.0f,
				new Item[] {Items.LEATHER_HELMET, null, null, null},
				new float[] {0.7f, 0.0f, 0.0f, 0.0f});
	}

	/** Inside of the dark room used by {@link #heldLight}: x 41..55, y -60..-54, z -7..7. */
	private static final BlockPos ROOM_MIN = new BlockPos(41, -60, -7);
	private static final BlockPos ROOM_MAX = new BlockPos(55, -54, 7);
	private static final int TORCH_FRIEND_ID = 900_100;

	/**
	 * A friend holding a torch in a closed, dark room lights it up around them (screenshot). Then checks,
	 * block by block, that the light follows them as they walk, that it comes back where the server
	 * overwrites it (a torch placed and removed nearby, while they walk), that the server's own light
	 * never gets any of it, that once the torch is put away the client's light is exactly the server's
	 * again (no glow left behind), that our own torch lights up too without shaders, and the menu switch.
	 */
	private static void heldLight(ClientGameTestContext context, TestSingleplayerContext world) {
		world.getServer().runCommand("fill 40 -61 -8 56 -53 8 minecraft:stone_bricks hollow");
		world.getServer().runCommand("fill 41 -61 -7 55 -61 7 minecraft:spruce_planks");
		world.getServer().runCommand("setblock 55 -60 -7 minecraft:crafting_table");
		world.getServer().runCommand("setblock 55 -60 -6 minecraft:chest[facing=west]");
		world.getServer().runCommand("tp @a 42.5 -60 0.5 -90 12");
		world.getConnection().waitForClientboundPackets();
		waitForRoomLight(context, world, null, 0, "the dark room, before the friend comes in");

		// The friend's eyes are in the block above their feet: that's where the torch's light starts.
		context.runOnClient(mc -> addTorchFriend(mc.level, 48.5, -1.5));
		waitForRoomLight(context, world, new BlockPos(48, -59, -2), 14, "the friend's torch");
		int serverLight = world.getServer().computeOnServer(server ->
				server.overworld().getBrightness(LightLayer.BLOCK, new BlockPos(48, -59, -2)));
		if (serverLight != 0) {
			throw new AssertionError("Torch in hand: the server's own light changed too (" + serverLight + ")");
		}
		context.runOnClient(mc -> PapouConfig.get().panelsEnabled = false);
		context.waitTicks(40);
		context.takeScreenshot(options("torch-light"));
		// The same scene with the light switched off, to compare (not a README screenshot).
		context.runOnClient(mc -> PapouConfig.get().heldLightEnabled = false);
		waitForRoomLight(context, world, null, 0, "the friend's torch with the light switched off");
		context.waitTicks(20);
		context.takeScreenshot(options("torch-light-off"));
		context.runOnClient(mc -> PapouConfig.get().heldLightEnabled = true);
		waitForRoomLight(context, world, new BlockPos(48, -59, -2), 14, "the friend's torch with the light on again");
		context.runOnClient(mc -> PapouConfig.get().panelsEnabled = true);

		// The light walks with the friend.
		context.runOnClient(mc -> torchFriend(mc).snapTo(51.5, -60, -1.5, 90.0f, 0.0f));
		waitForRoomLight(context, world, new BlockPos(51, -59, -2), 14, "the friend's torch, 3 blocks further");

		// The server sends its own light for the sections around a torch placed next to the friend, which
		// replaces ours there: it must come back.
		world.getServer().runCommand("setblock 47 -60 2 minecraft:torch");
		waitForRoomLight(context, world, new BlockPos(51, -59, -2), 14, "the friend's torch, after the server's light");

		// Walking while the server keeps sending light: a torch on the floor goes on and off every 3 ticks.
		for (int step = 0; step < 36; step++) {
			double x = 43.5 + (step < 18 ? step % 12 : 11 - step % 12);
			double z = step % 2 == 0 ? -1.5 : -2.5;
			context.runOnClient(mc -> torchFriend(mc).snapTo(x, -60, z, 90.0f, 0.0f));
			if (step % 3 == 0) {
				world.getServer().runCommand("setblock 47 -60 2 minecraft:" + (step % 6 == 0 ? "air" : "torch"));
			}
			context.waitTick();
		}
		world.getServer().runCommand("setblock 47 -60 2 minecraft:torch");
		BlockPos last = context.computeOnClient(mc ->
				BlockPos.containing(torchFriend(mc).getX(), torchFriend(mc).getEyeY(), torchFriend(mc).getZ()));
		waitForRoomLight(context, world, last, 14, "the friend's torch, after walking around");

		// Torch away: exactly the server's light again, nothing left glowing.
		context.runOnClient(mc -> torchFriend(mc).setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY));
		waitForRoomLight(context, world, null, 0, "the torch put away");

		// A soul lantern in the other hand: light 10.
		context.runOnClient(mc -> torchFriend(mc).setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SOUL_LANTERN)));
		waitForRoomLight(context, world, last, 10, "a soul lantern in the friend's other hand");
		context.runOnClient(mc -> torchFriend(mc).setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY));
		waitForRoomLight(context, world, null, 0, "the soul lantern put away");

		// Our own torch: lit too, since this game has no shaders.
		world.getServer().runCommand("item replace entity @a weapon.mainhand with minecraft:torch");
		waitForRoomLight(context, world, new BlockPos(42, -59, 0), 14, "our own torch, without shaders");
		world.getServer().runCommand("item replace entity @a weapon.mainhand with minecraft:air");
		waitForRoomLight(context, world, null, 0, "our own torch put away");

		// The switch in the menu.
		context.runOnClient(mc -> {
			PapouConfig.get().heldLightEnabled = false;
			torchFriend(mc).setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.TORCH));
		});
		context.waitTicks(5);
		waitForRoomLight(context, world, null, 0, "the friend's torch with the light switched off");
		context.runOnClient(mc -> PapouConfig.get().heldLightEnabled = true);
		waitForRoomLight(context, world, last, 14, "the friend's torch with the light switched on again");

		context.runOnClient(mc -> mc.level.removeEntity(TORCH_FRIEND_ID, Entity.RemovalReason.DISCARDED));
		waitForRoomLight(context, world, null, 0, "the friend gone");
		world.getServer().runCommand("fill 40 -61 -8 56 -53 8 minecraft:air");
		world.getServer().runCommand("fill 40 -61 -8 56 -61 8 minecraft:grass_block");
		world.getServer().runCommand("tp @a 0 -60 0 " + YAW + " 8");
		world.getConnection().waitForClientboundPackets();
		world.getConnection().waitForChunksRender();
	}

	private static void addTorchFriend(ClientLevel level, double x, double z) {
		// Its own UUID: the friends of the first scene are still in the world, and a second entity with the
		// same UUID is never registered under its id.
		RemotePlayer friend = new RemotePlayer(level,
				new GameProfile(UUID.nameUUIDFromBytes("Papou with a torch".getBytes()), "Papou"));
		friend.setId(TORCH_FRIEND_ID);
		friend.snapTo(x, -60, z, 90.0f, 0.0f);
		friend.setYHeadRot(90.0f);
		friend.setYBodyRot(90.0f);
		friend.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.TORCH));
		level.addEntity(friend);
	}

	private static RemotePlayer torchFriend(net.minecraft.client.Minecraft mc) {
		return (RemotePlayer) mc.level.getEntity(TORCH_FRIEND_ID);
	}

	/** Block light of every block inside the room, in a fixed order; -1 where there is a block (not air). */
	private static int[] roomLight(Level level) {
		int[] light = new int[15 * 7 * 15];
		int i = 0;
		for (BlockPos pos : BlockPos.betweenClosed(ROOM_MIN, ROOM_MAX)) {
			light[i++] = level.getBlockState(pos).isAir() ? level.getBrightness(LightLayer.BLOCK, pos) : -1;
		}
		return light;
	}

	/**
	 * Waits until the client's light in the room is the server's, plus (with a {@code source}) the light of
	 * a torch of {@code level} there: in an empty room, level minus the number of blocks walked to get there.
	 * Only air counts (the furniture in the corner and the torch on the floor are skipped).
	 */
	private static void waitForRoomLight(ClientGameTestContext context, TestSingleplayerContext world, BlockPos source,
			int level, String what) {
		String problem = null;
		for (int attempt = 0; attempt < 60; attempt++) {
			context.waitTick();
			int[] client = context.computeOnClient(mc -> roomLight(mc.level));
			int[] server = world.getServer().computeOnServer(s -> roomLight(s.overworld()));
			problem = null;
			int i = 0;
			for (BlockPos pos : BlockPos.betweenClosed(ROOM_MIN, ROOM_MAX)) {
				int expected = server[i];
				if (expected < 0 || client[i] < 0) {
					i++;
					continue;
				}
				if (source != null) {
					expected = Math.max(expected, level - pos.distManhattan(source));
				}
				if (client[i] != expected) {
					problem = "at " + pos.toShortString() + " light " + client[i] + ", expected " + expected
							+ " (server " + server[i] + ")";
					break;
				}
				i++;
			}
			if (problem == null) {
				return;
			}
		}
		throw new AssertionError("Torch light, " + what + ": " + problem);
	}

	private static void addFriend(ClientLevel level, LocalPlayer me, int index, String name, Vec3 pos, float health,
			Item[] armor, float[] wear) {
		RemotePlayer friend = new RemotePlayer(level, new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name));
		friend.setId(900_000 + index);
		float facing = me.getYRot() + 180.0f + (index - 1) * 12.0f;
		friend.snapTo(pos.x, me.getY(), pos.z, facing, 0.0f);
		friend.setYHeadRot(facing);
		friend.setYBodyRot(facing);

		EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
		for (int i = 0; i < slots.length; i++) {
			if (armor[i] == null) {
				continue;
			}
			ItemStack stack = new ItemStack(armor[i]);
			stack.setDamageValue(Math.round(stack.getMaxDamage() * wear[i]));
			friend.setItemSlot(slots[i], stack);
		}

		friend.setHealth(health);
		level.addEntity(friend);
	}
}
