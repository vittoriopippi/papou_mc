# Papou HUD

A client-side [Fabric](https://fabricmc.net/) mod for Minecraft that adds a small, toggleable HUD for playing with friends:

- **Friend panels** – one panel per player in the top-left corner, showing their name, how far away they are (or which dimension they're in), the four armor pieces they are wearing (with durability bars), their armor points and their hearts. With Papou HUD on the server too, the panels show everyone online, however far away (see [Friends far away](#friends-far-away)).
- **Compass** – a strip at the top of the screen with cardinal/intercardinal directions (north in red) and the current heading in degrees.
- **XYZ coordinates** – your block position, right below the compass.
- **Settings menu** – show or hide each element and rebind every shortcut in game.
- **Furnace XP** – furnaces, smokers and blast furnaces show how much XP they are holding, and the level you would reach by taking it, next to their title, with a button to take it without breaking the furnace.
- **Death markers** – after each death, a skull of its own color on the locator bar points to where you died, for as long as your dropped items last, with reminders in chat. `/death clear` removes them all.
- **Inventory Sorter on any server** – with [Inventory Sorter](https://modrinth.com/mod/inventory-sorting) set to "Sort by: Category", chests are sorted by category on servers without Inventory Sorter too, such as Paper (see [Inventory Sorter](#inventory-sorter)).
- **Zoom** – hold `Z` to zoom in 4 times; the mouse wheel zooms further or back while you hold it, like Essential's zoom (see [Zoom](#zoom)).
- **HUD hidden on request** – a server or plugin can hide the whole HUD for a while, as with `F1` (channel `papouhud:hide_hud`, one byte: 1 hides, 0 shows; it comes back by itself 5 seconds after the last request).
- **Mob health** – nearby mobs show their health in hearts over their heads.
- **Torch light** – a friend holding a torch (or a lantern, glowstone...) lights up the blocks around them, as a placed torch would.
- **Copper golems that sort right** – a copper golem takes an item straight to the chest that already holds it, instead of the first empty chest it opens (see [Copper golems](#copper-golems)). This one works on the server.
- **Update check** – when a new version is released, a popup at startup offers to install it.

![Friend panels in the top-left corner, compass and coordinates at the top](docs/screenshots/hud.png)

Everything works on any server, including vanilla ones, with nothing installed server-side, except the furnace XP, the panels for friends far away and the copper golem fix. Without help from the server, the friend panels show only the players your client already knows about, i.e. those within render/loading distance.

## Requirements

| Component     | Version     |
| ------------- | ----------- |
| Minecraft     | 26.3        |
| Fabric Loader | ≥ 0.19.3    |
| Fabric API    | any for 26.3 (built against 0.166.2+26.3) |
| Java          | 25          |

## Installation

1. Install [Fabric Loader](https://fabricmc.net/use/) for Minecraft 26.3.
2. Download [Fabric API](https://modrinth.com/mod/fabric-api) for 26.3.
3. Download `papouhud-<version>.jar` from the [Releases](https://github.com/vittoriopippi/papou_mc/releases) page.
4. Put both jars in your `.minecraft/mods` folder and launch the game with the Fabric profile.

## Controls

| Action                 | Default key |
| ---------------------- | ----------- |
| Toggle friend panels   | `H`         |
| Toggle compass         | `N`         |
| Toggle XYZ coordinates | `J`         |
| Zoom (hold)            | `Z`         |
| Open settings menu     | `M`         |

Shortcuts only fire while you are in game with no screen open. Toggling an element shows a short ON/OFF message above the hotbar.

In the settings menu, click a shortcut and press the new key. `Delete` or `Backspace` clears it (no key), `Esc` cancels. The **HUD size** row makes the friend panels, compass and coordinates smaller (`-`) or bigger (`+`), from 50% to 150%; the rest of the game's interface stays as it is.

![Settings menu with display toggles and shortcuts](docs/screenshots/settings.png)

## Friends far away

On its own, your game only knows about the players within loading distance, so their panels disappear as soon as they walk away. When the server has Papou HUD too, it sends everyone's name, position, hearts and armor to the players who have the mod, about twice a second. The panels then show every player online, at any distance and in any dimension. Next to the name, the panel shows how far away they are (e.g. `1.3 km`), or the dimension they're in if it isn't yours.

![Friend panels for a player nearby, one in the Nether and one 1.3 km away](docs/screenshots/far-friends.png)

- **Singleplayer, Open to LAN, Essential:** the world runs inside the host's game, so it works as long as the **host** has Papou HUD.
- **Dedicated Fabric server:** put `papouhud-<version>.jar` (and Fabric API) in the server's `mods` folder.
- **Paper server:** put `papouhud-paper-<version>.jar` from the same release in the server's `plugins` folder. It needs Paper for the same Minecraft version.
- **Any other server:** the panels show only the players nearby, as before.

The vanilla locator bar (above the hotbar) already shows the direction of the other players.

### Players without the mod (Bedrock, Xbox)

Bedrock players (Xbox, phone, Windows Bedrock, joining through [Geyser](https://geysermc.org/)) can't install Fabric mods, so the Paper plugin gives them, and any Java player without Papou HUD, a **bar at the top of the screen for each friend**. The bar shows the friend's name, hearts, armor points, and the distance with an arrow pointing to them (↑ = straight ahead), or the dimension they're in. The bar itself empties as the friend loses health, and turns yellow, then red. Up to 4 friends are shown, nearest first.

![Friend bars on a Paper server, as seen by a player without the mod](docs/screenshots/friend-bars.png)

- Type `/papou` to hide the bars, and again to bring them back (remembered per player).
- The text is in Italian for players whose game is in Italian, in English otherwise.
- Players with Papou HUD get the panels instead and never see the bars.
- The Fabric server part doesn't show bars: on a Fabric server, everyone has a Java game with the mod.

### Quiet droppers (Paper plugin)

A dropper that pushes its item into a container (another dropper, a hopper, a chest) makes no sound. It clicks only when it throws the item out, or when it fires while empty. Dropper elevators fire every dropper in the column for each item, so the empty ones click non-stop. The Paper plugin (1.4.7 or later) tells the server not to play that "empty" click. The server is the one that sends it, so it's gone for every player, Java and Bedrock alike. Droppers work as before, and dispensers keep their click.

## Furnace XP

When you open a furnace, smoker or blast furnace, the amount of XP it has stored (e.g. "15.4 XP") appears on the title row, aligned to the right, in the same style as the title, with the level you would reach by taking it on the line below ("→ lv 23"). That's the XP you get when you take the output. Hover over it for the details: your level now and after, with how far into the next level you would be. Nothing is shown while the furnace holds no XP.

| Stored XP on the title row | Tooltip on hover |
| --- | --- |
| ![Furnace showing 15.4 XP and level 23 on the title row](docs/screenshots/furnace-xp.png) | ![Tooltip: Stored experience, 15.4 XP points, level 22 to 23, you get it when you take the output](docs/screenshots/furnace-xp-tooltip.png) |

The level counts the whole points (15 of 15.4). If you wear or hold damaged gear with **Mending**, the XP repairs it first, so you would reach a lower level: the tooltip warns you when that's the case.

### Taking the XP

The game gives you a furnace's XP only when you take its output, so a furnace emptied by a hopper keeps it until you break it. The button with the Bottle o' Enchanting, in the top left above the recipe book button, gives it to you right away: the server hands it out exactly as when you take the output (the same XP orbs, the same recipes unlocked), and the output stays in the furnace. The button shows only while there is XP to take, and only on servers that can do it (Papou HUD 1.4.9 or later as a mod or Paper plugin, see below).

![The take the XP button in the top left of a furnace, with its tooltip](docs/screenshots/furnace-take-xp.png)

Stored XP only exists on the server: the game never sends it to players. Papou HUD therefore reads it on the server side and sends it to players who have the mod:

- **Singleplayer** works out of the box.
- **Hosting with Essential or Open to LAN**: the world runs inside the host's game, so it works as long as the **host** has Papou HUD. Each friend also needs the mod to see the number.
- **Dedicated server**: install Papou HUD in the server's `mods` folder as well.
- **Paper server**: the Papou HUD plugin (`papouhud-paper-<version>.jar`, 1.4.6 or later) sends it too, and from 1.4.9 hands it out with the button.

On a server without the mod or the plugin the XP line simply doesn't appear, and everything else keeps working. The value is the exact total; when you take the output, the game rounds any fraction randomly (e.g. 15.4 gives 15 XP, or 16 with a 40% chance).

## Death marker

When you die, a skull appears on the locator bar (the bar above the hotbar that shows other players). It points to the exact spot where you died, so you can walk back and pick up your items. Each death gets its own skull, in its own color (red, yellow, aqua, purple, green, orange), so if you die again on the way back you can find both spots. Up to 6 are kept; a seventh death replaces the oldest.

![Two skulls on the locator bar, their timers in the top right next to a harmful effect, and the death messages in chat](docs/screenshots/death-marker.png)

- **How long:** a skull lasts as long as the items you dropped. In Minecraft, items on the ground vanish after 5 minutes, but their clock only runs while the chunk they are in is simulated, i.e. while a player is within the server's **simulation distance** (counted in chunks; 6 chunks, about 100 blocks, on a server set to 6). Far from everyone, or with the game paused in singleplayer, the items wait. The skulls follow the same rule: their 5 minutes only run while you, or a friend the server tells Papou HUD about, are close enough. The time you spend on the death screen counts too, because your body is still there.
- **Timer in the top right:** each skull also shows up like a harmful status effect, next to the real ones: the skull in its color, with the time its items have left below it ("4:32"). While nobody is near the items the timer is paused: the skull fades and the time turns grey. In the last 30 seconds the time turns red. It follows the HUD size set in the menu.
- **Picked up:** when you get within a few blocks of a skull and no items are left on the ground around it (you picked them up, or they burned), the skull goes away.
- **Chat:** right after you respawn, the chat shows where you died and which skull points there. When a skull goes away, the chat says why.
- **Leaving the game:** the skulls are saved per server or world (in `config/papouhud-deaths.json`) and come back when you return, with a chat line listing them. The items are still there too, since nobody was near them.
- **Other dimensions:** each skull only shows in the dimension where you died.
- **Locator bar:** right after respawning, the game shows the XP bar for a few seconds before switching back to the locator bar.
- **Clearing them:** type `/death clear` in chat to remove all the skulls of the world or server you're in at once, timers included (for example when you already got the items back, or don't want them). The command runs in your own game and never reaches the server.

Everything happens in your own game, so it works on any server and with Essential. To turn it off, set `"deathMarkerEnabled": false` in the config file.

## Zoom

Hold `Z` to zoom in, as with Essential's or OptiFine's zoom; let go to zoom back out.

![Zoomed 4 times on a friend in front of the player; the hand is hidden](docs/screenshots/zoom.png)

- **How much:** 4 times at first. While you hold the key, the mouse wheel zooms further in (up) or back out (down), from 1.5 to 50 times, without changing the hotbar slot. Each new zoom starts again from 4.
- **Smooth:** zooming in and out is animated, the mouse turns as many times slower as the zoom (so aiming stays steady), and your hand is hidden while zooming, as in Essential.
- **Key:** change it in the settings menu (`M`), row **Zoom (hold)**, or turn the zoom off there. It is `Z` and not `C` because Essential zooms with `C`: with both mods on the same key the two zooms would multiply. To use `C`, unbind Essential's **Zoom** in Options › Controls › Key Binds first.
- Everything happens in your own game, so it works on any server.

## Mob health

Mobs within 20 blocks show their health over their heads, in hearts like your own health bar: a heart for every 2 health points, half a heart for an odd one, empty hearts for what they've lost. Mobs with more than 10 hearts (an Enderman, an Iron Golem) would need a very long row, so they show one heart and the numbers instead, still in hearts (e.g. "31.5/50").

![Health in hearts over a cow, a named pig, a husk and an Iron Golem](docs/screenshots/mob-health.png)

- If the mob has a name, the hearts sit above it.
- The hearts don't show through walls, so they don't give away mobs you can't see. Invisible mobs show nothing.
- Turn it on or off in the settings menu (`M`), row **Mob health**.

Everything happens in your own game, so it works on any server.

## Torch light

When a friend holds a torch in either hand, the blocks around them light up as if the torch were placed where their head is, and the light walks with them. Minecraft only lights up placed blocks, and shader packs light only the torch in your own hand, so without this a friend exploring a cave with a torch stays in the dark.

| Torch light off | Torch light on |
| --- | --- |
| ![A friend holding a torch in a closed room: all dark](docs/screenshots/torch-light-off.png) | ![The same friend lights up the room around them](docs/screenshots/torch-light.png) |

- **What gives light:** any block that gives off light when placed, at the same level: torch 14, lantern, glowstone and sea lantern 15, soul torch and soul lantern 10, redstone torch 7. A lava bucket gives 15. With a light in each hand, the brighter one counts.
- **Real light:** it is block light in your own game, so blocks (with Sodium too), mobs, the friend themselves and shader packs (Iris) all show it. The server knows nothing about it: it works on any server, and nobody else needs the mod for you to see it.
- **Your own torch:** with an Iris shader pack on, the shader already lights the torch in your hand, so Papou HUD leaves it alone (two lights would add up). Without shaders, your torch lights up too.
- **Far away:** friends near the edge of your render distance give no light; there it would barely show.
- Turn it on or off in the settings menu (`M`), row **Torch light**.

## Copper golems

A copper golem takes items from a copper chest and carries them to a chest (or trapped chest) that already holds the same item, or to an empty one. It can't see inside a chest before opening it, so it tries them one at a time, nearest first, spending 3 seconds on each, and leaves the item in the first one that fits. An empty chest always fits. So whenever an empty chest is nearer than the right one, it gets the item.

This hits sorting systems with a leftover chest hardest: an empty chest with a hopper under it that passes on whatever has no chest of its own, to the next station or to a final "unsorted" chest. Tested on a copy of a real sorter (golems in 1×1 cells, three rows of chests in front, the leftover chest above the hopper) in plain Minecraft 26.3: 20% of the items that had a chest ended up with the leftovers, 73% of those for the top right chest.

With Papou HUD on the server, a golem holding an item:

- **skips chests that can't take it** (full of other things, or holding it with no room left), which the game would open for nothing;
- **goes straight to the chest that already holds it**, when one within its search range has room and is one the golem hasn't tried yet, can reach, isn't locked and can be opened. Until then it skips empty chests too.

Otherwise it goes to the nearest empty chest, as in the game: the leftover chest still gets what has no chest of its own, and a golem that can't reach the right chest never gets stuck. In the same test, every item reached its chest.

- **Singleplayer, Open to LAN and Essential:** the mod in the host's game does it.
- **Fabric server:** put the mod in the server's `mods` folder.
- **Paper server:** the plugin, `papouhud-paper-<version>.jar` (1.4.9 or later). On Paper the golem's memory of the chests it already tried isn't part of the plugin API, so the plugin reads it from the server; if a future Paper changes that, the plugin logs a warning and golems behave as in the game.
- A golem matches items by type only, as in the game: any potion goes with potions, any enchanted book with enchanted books. A chest needs at least one item of each type it should receive.

## Inventory Sorter

[Inventory Sorter](https://modrinth.com/mod/inventory-sorting) can sort by name or by category ("Sort by: Category", the same order as the creative inventory: building blocks, then natural blocks, tools, food and so on). To switch, hover over its sort button in a chest and scroll the mouse wheel; the tooltip shows the current method.

On a server without Inventory Sorter, such as Paper, the mod sorts from your own game, and sorting by category needs the creative inventory's tabs. Minecraft fills those only when you open the creative inventory, so in survival they stay empty and every chest comes out in alphabetical order instead. Papou HUD fills them when you join a server, so "Sort by: Category" works there too. In singleplayer, and on Fabric servers with Inventory Sorter, the server does the sorting and nothing changes.

## Updates

At startup the mod checks this repository's [latest release](https://github.com/vittoriopippi/papou_mc/releases/latest). If it is newer than the installed version, a popup appears once, on the main menu:

![Update popup on the main menu](docs/screenshots/update-popup.png)

- **Update** downloads the new jar next to the current one, under a name Fabric ignores (`papouhud-update.jar.download`). When you close the game, the old jar is replaced with the new one, and the next launch runs the new version. On Windows the running jar is locked, so a small hidden PowerShell process does the swap right after the game exits.
- **Not now** closes the popup. You will be asked again at the next launch.

The download is only accepted if it is a Papou HUD jar with the version the release announces, made for the Minecraft version you are playing. A release for a newer Minecraft is refused with a message saying which version it needs, so the mod you have keeps working. If anything fails (no internet, a locked file), the old version stays installed and untouched. If the download page cannot be determined automatically, the popup offers to open the release page instead.

To turn the check off, set `"checkForUpdates": false` in the config file (see below). Versions before 1.1.0 do not have the update check, so update those by hand once.

Versions up to 1.3.0 are for Minecraft 26.2 and 1.4.0 is for 26.3. Since 1.3.0 doesn't load in a 26.3 game, install 1.4.0 by hand when you move to 26.3.

## Configuration

Settings are saved automatically to `config/papou.json` in your game directory:

```json
{
  "panelsEnabled": true,
  "compassEnabled": true,
  "coordsEnabled": true,
  "checkForUpdates": true,
  "deathMarkerEnabled": true,
  "mobHealthEnabled": true,
  "heldLightEnabled": true,
  "hudScale": 100,
  "configVersion": 3,
  "keyPanels": 11,
  "keyCompass": 17,
  "keyCoords": 13,
  "keyMenu": 16
}
```

`hudScale` is the size of the friend panels, compass and coordinates in percent, from 50 to 150 (the `-` and `+` buttons in the settings menu change it by 10). Keys use Minecraft's key codes, which since Minecraft 26.3 are SDL scancodes (e.g. `M` = 16); `-1` means no key. If the file is missing or unreadable, the defaults are used.

The mod is translated into English and Italian.

## Building from source

You need JDK 25. Then:

```bash
./gradlew build
```

The mod jar is written to `build/libs/papouhud-<version>.jar` and the Paper plugin to `paper/build/libs/papouhud-paper-<version>.jar`. `build` also runs the unit tests (`./gradlew test`), which check that the mod and the plugin write the friends and furnace XP packets byte for byte the same way, against [`src/test/resources/players-v1.hex`](src/test/resources/players-v1.hex) and [`src/test/resources/furnace-xp-v1.hex`](src/test/resources/furnace-xp-v1.hex). They also check that the torch light reaches only your own game's light, never the server's, and the copper golem rule (the same in the mod and the plugin). To start a development client with the mod loaded:

```bash
./gradlew runClient
```

The mod version is set in [`gradle.properties`](gradle.properties). To publish a release, write its notes in `release-notes/v<version>.md`, then push a `v<version>` tag: the [release workflow](.github/workflows/release.yml) builds both jars, runs the tests and publishes the release with `papouhud-<version>.jar` (the jar the update check downloads), its sources and `papouhud-paper-<version>.jar`.

The README screenshots are produced by a [client game test](src/gametest/java/com/giulio/papouhud/ScreenshotGameTest.java), which opens a game window, sets up the scene and saves them to `build/run/clientGameTest/screenshots`. Along the way it checks the torch light block by block against the built-in server's own light (it must follow the friend, come back after the server overwrites it, and leave nothing glowing once the torch is put away):

```bash
./gradlew runClientGameTest
```

The same run also checks that the built-in server sends the friends packet with the right armor. To check a real Fabric or Paper server, run the test against it: [`ServerGameTest`](src/gametest/java/com/giulio/papouhud/ServerGameTest.java) explains what the server needs (a second player wearing known armor, or the `-Dpapouhud.debug.includeSelf=true` switch when the test player is alone):

```bash
PAPOUHUD_TEST_SERVER=127.0.0.1:25590 PAPOUHUD_TEST_FRIEND=Giulio PAPOUHUD_TEST_EXPECT_BARS=1 ./gradlew runClientGameTest
```

## License

Released under [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/) (public domain), as declared in `fabric.mod.json`.
