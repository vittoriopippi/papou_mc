package com.giulio.papouhud.paper;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;

import org.bukkit.block.Furnace;
import org.bukkit.entity.Player;
import org.bukkit.inventory.CookingRecipe;
import org.bukkit.inventory.FurnaceInventory;
import org.bukkit.inventory.Inventory;

/**
 * Come FurnaceXpSync nella mod: a chi ha Papou HUD e ha aperta una fornace, un affumicatoio o un
 * altoforno manda l'XP accumulata (il gioco non la manda mai ai giocatori), solo quando cambia.
 *
 * <p>Il pacchetto dice anche a quale finestra si riferisce (l'id del menu, come nel gioco). Paper non
 * ha un metodo per leggerlo, ma sul server, che usa i nomi di Mojang, i campi sono pubblici:
 * {@code ServerPlayer.containerMenu.containerId}. Se un giorno non ci fossero piu', la funzione si
 * spegne con un avviso nel log e il resto del plugin continua a funzionare.
 *
 * <p>Quando il giocatore preme il pulsante "prendi l'XP" della mod arriva {@link #TAKE_CHANNEL}: l'XP
 * gli viene data come quando ritira il prodotto (vedi {@link #take}).
 */
final class FurnaceXp {
	static final String CHANNEL = "papouhud:furnace_xp";
	/** Client -> server: l'id del menu della fornace di cui prendere l'XP (come TakeFurnaceXpPayload nella mod). */
	static final String TAKE_CHANNEL = "papouhud:furnace_take_xp";

	private final Logger logger;
	/** Ultimo valore inviato a ogni giocatore: id del menu nei 32 bit alti, XP nei 32 bassi. */
	private final Map<UUID, Long> lastSent = new HashMap<>();
	private Method getHandle;
	private Field containerMenu;
	private Field containerId;
	private boolean broken;
	private Field furnaceContainer;
	private Method award;
	private Object emptyStack;
	private boolean takeBroken;

	FurnaceXp(Logger logger) {
		this.logger = logger;
	}

	/** Da chiamare ogni pochi tick. Il {@code sender} manda i byte al giocatore sul canale {@link #CHANNEL}. */
	void tick(Iterable<? extends Player> online, Sender sender) {
		if (broken) {
			return;
		}
		Map<UUID, Long> stillOpen = new HashMap<>();
		for (Player player : online) {
			if (!player.getListeningPluginChannels().contains(CHANNEL)) {
				continue;
			}
			Inventory top = player.getOpenInventory().getTopInventory();
			if (!(top instanceof FurnaceInventory furnaceInventory)
					|| !(furnaceInventory.getHolder(false) instanceof Furnace furnace)) {
				continue;
			}
			int windowId = windowId(player);
			if (windowId < 0) {
				return;
			}
			float xp = storedXp(furnace.getRecipesUsed());
			long key = ((long) windowId << 32) | (Float.floatToIntBits(xp) & 0xFFFFFFFFL);
			Long previous = lastSent.get(player.getUniqueId());
			if (previous == null || previous != key) {
				sender.send(player, write(windowId, xp));
			}
			stillOpen.put(player.getUniqueId(), key);
		}
		lastSent.clear();
		lastSent.putAll(stillOpen);
	}

	interface Sender {
		void send(Player player, byte[] data);
	}

	/** Somma, per ogni ricetta cotta, volte x XP della ricetta (come fa il gioco quando si ritira l'output). */
	static float storedXp(Map<CookingRecipe<?>, Integer> recipesUsed) {
		float total = 0.0f;
		for (Map.Entry<CookingRecipe<?>, Integer> entry : recipesUsed.entrySet()) {
			total += entry.getKey().getExperience() * entry.getValue();
		}
		return total;
	}

	/** Gli stessi byte di FurnaceXpPayload nella mod: id del menu (VarInt), poi l'XP (float). */
	static byte[] write(int windowId, float xp) {
		ByteArrayOutputStream bytes = new ByteArrayOutputStream(9);
		try (DataOutputStream out = new DataOutputStream(bytes)) {
			PlayersPacket.writeVarInt(out, windowId);
			out.writeFloat(xp);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		return bytes.toByteArray();
	}

	/**
	 * Il pulsante "prendi l'XP": se il giocatore ha ancora aperta la fornace del menu {@code data}, la
	 * fornace gli da' XP e ricette come quando ritira il prodotto (sfere di esperienza dove sta lui; Paper
	 * chiama BlockExpEvent, come quando la si rompe). Il prodotto resta dov'e'.
	 *
	 * <p>Paper non ha un metodo per farlo: si chiama quello del gioco, per riflessione, sul menu aperto
	 * ({@code AbstractFurnaceMenu.container} e' la fornace). Paper gli ha aggiunto due parametri (oggetto e
	 * quantita' ritirati, per FurnaceExtractEvent): con quantita' 0 quell'evento non parte.
	 */
	void take(Player player, byte[] data) {
		if (broken || takeBroken) {
			return;
		}
		int requested;
		try {
			requested = readWindowId(data);
		} catch (IOException e) {
			return;
		}
		if (!(player.getOpenInventory().getTopInventory() instanceof FurnaceInventory) || windowId(player) != requested) {
			return;
		}
		try {
			Object handle = getHandle.invoke(player);
			Object menu = containerMenu.get(handle);
			if (furnaceContainer == null) {
				furnaceContainer = field(menu.getClass(), "container");
			}
			Object furnace = furnaceContainer.get(menu);
			if (award == null) {
				for (Method method : furnace.getClass().getMethods()) {
					if (method.getName().equals("awardUsedRecipesAndPopExperience")
							&& (award == null || method.getParameterCount() > award.getParameterCount())) {
						award = method;
					}
				}
				if (award == null) {
					throw new NoSuchMethodException("awardUsedRecipesAndPopExperience");
				}
				if (award.getParameterCount() == 3) {
					emptyStack = award.getParameterTypes()[1].getField("EMPTY").get(null);
				}
			}
			if (award.getParameterCount() == 3) {
				award.invoke(furnace, handle, emptyStack, 0);
			} else {
				award.invoke(furnace, handle);
			}
		} catch (ReflectiveOperationException | RuntimeException e) {
			takeBroken = true;
			logger.warning("Taking furnace XP with the button turned off: can't reach the furnace on this server (" + e + ")");
		}
	}

	/** Il primo campo con questo nome, nella classe o in quelle da cui deriva, reso leggibile. */
	private static Field field(Class<?> type, String name) throws NoSuchFieldException {
		for (Class<?> c = type; c != null; c = c.getSuperclass()) {
			try {
				Field field = c.getDeclaredField(name);
				field.setAccessible(true);
				return field;
			} catch (NoSuchFieldException e) {
				// Avanti con la superclasse.
			}
		}
		throw new NoSuchFieldException(name);
	}

	/** I byte di TakeFurnaceXpPayload nella mod: solo l'id del menu (VarInt). */
	static int readWindowId(byte[] data) throws IOException {
		try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(data))) {
			int value = 0;
			for (int shift = 0; shift < 35; shift += 7) {
				int b = in.readUnsignedByte();
				value |= (b & 0x7F) << shift;
				if ((b & 0x80) == 0) {
					return value;
				}
			}
			throw new IOException("VarInt too long");
		}
	}

	/** L'id della finestra aperta, o -1 (e funzione spenta) se il server non lo lascia leggere. */
	private int windowId(Player player) {
		try {
			if (getHandle == null) {
				getHandle = player.getClass().getMethod("getHandle");
			}
			Object handle = getHandle.invoke(player);
			if (containerMenu == null) {
				containerMenu = handle.getClass().getField("containerMenu");
			}
			Object menu = containerMenu.get(handle);
			if (containerId == null) {
				containerId = menu.getClass().getField("containerId");
			}
			return containerId.getInt(menu);
		} catch (ReflectiveOperationException | RuntimeException e) {
			broken = true;
			logger.warning("Furnace XP turned off: can't read the open window's id on this server (" + e + ")");
			return -1;
		}
	}
}
