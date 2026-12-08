package com.giulio.papouhud.paper;

import java.lang.reflect.Method;
import java.util.Collection;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.Chest;
import org.bukkit.block.data.type.Chest.Type;
import org.bukkit.entity.CopperGolem;
import org.bukkit.entity.Entity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import io.papermc.paper.event.entity.ItemTransportingEntityValidateTargetEvent;

/**
 * Come GolemSorting nella mod: i copper golem non sbagliano piu' cassa.
 *
 * <p>Il golem con un oggetto in mano prova le casse dalla piu' vicina e lo lascia nella prima vuota o
 * che ha gia' lo stesso oggetto, quindi una cassa vuota piu' vicina (per esempio quella degli scarti)
 * si prende oggetti che avevano gia' la loro cassa. Paper chiede a ogni cassa candidata se va bene
 * ({@link ItemTransportingEntityValidateTargetEvent}). Vengono scartate le casse che non possono prendere
 * l'oggetto (piene d'altro, o con l'oggetto ma senza posto: il gioco le aprirebbe per niente), e, finche'
 * nella zona di ricerca c'e' una cassa che ha gia' l'oggetto, con posto, non ancora provata ne'
 * irraggiungibile, anche quelle vuote. Altrimenti il golem va alla cassa vuota piu' vicina, come nel gioco.
 *
 * <p>Le casse gia' provate e quelle irraggiungibili sono nella memoria del golem, che Paper non mostra:
 * le legge dal server, che usa i nomi di Mojang ({@code Brain.getMemory} con
 * {@code VISITED_BLOCK_POSITIONS} e {@code UNREACHABLE_TRANSPORT_BLOCK_POSITIONS}). Se un giorno non
 * ci fossero piu', la funzione si spegne con un avviso nel log e i golem fanno come nel gioco.
 */
final class GolemSorting implements Listener {
	/** Come nella mod: oltre questo numero di casse giuste irraggiungibili si torna al gioco. */
	static final int MAX_UNREACHABLE_MATCHES = 8;
	/** Come nel gioco (CopperGolemAi): la zona di ricerca del golem. */
	private static final int HORIZONTAL_SEARCH = 32;
	private static final int VERTICAL_SEARCH = 8;

	private final Logger logger;
	private boolean broken;
	private Method getHandle;
	private Method getBrain;
	private Method getMemory;
	private Method level;
	private Method levelDimension;
	private Object visitedKey;
	private Object unreachableKey;
	private Method globalPos;
	private Method dimension;
	private Method blockX;
	private Method blockY;
	private Method blockZ;

	private long cachedTick = Long.MIN_VALUE;
	private int cachedEntity = Integer.MIN_VALUE;
	private boolean cachedResult;

	GolemSorting(Logger logger) {
		this.logger = logger;
	}

	@EventHandler(ignoreCancelled = true)
	public void onValidateTarget(ItemTransportingEntityValidateTargetEvent event) {
		if (broken || !event.isAllowed() || !(event.getEntity() instanceof CopperGolem golem)) {
			return;
		}
		ItemStack held = golem.getEquipment().getItemInMainHand();
		if (held.getType().isAir()) {
			// Sta cercando una cassa di rame da cui prendere: niente da cambiare.
			return;
		}
		Inventory candidate = inventory(event.getBlock());
		if (candidate == null || fits(candidate, held)) {
			return;
		}
		if (!candidate.isEmpty() || hasBetterChest(golem, held)) {
			event.setAllowed(false);
		}
	}

	/** La decisione, separata dal server per i test (identica a quella della mod). */
	static boolean keep(boolean holding, boolean candidateFits, boolean candidateEmpty, int usableMatches,
			int unreachableMatches) {
		if (!holding || candidateFits) {
			return true;
		}
		if (!candidateEmpty) {
			// Piena d'altro, o con l'oggetto ma senza posto: il gioco la aprirebbe per niente.
			return false;
		}
		return usableMatches == 0 || unreachableMatches >= MAX_UNREACHABLE_MATCHES;
	}

	private boolean hasBetterChest(CopperGolem golem, ItemStack held) {
		long tick = golem.getWorld().getGameTime();
		if (tick == cachedTick && golem.getEntityId() == cachedEntity) {
			return cachedResult;
		}
		Set<Long> visited;
		Set<Long> unreachable;
		try {
			if (getHandle == null) {
				getHandle = golem.getClass().getMethod("getHandle");
			}
			Object mob = getHandle.invoke(golem);
			if (getMemory == null) {
				init(mob);
			}
			visited = memory(mob, visitedKey);
			unreachable = memory(mob, unreachableKey);
		} catch (ReflectiveOperationException | RuntimeException e) {
			broken = true;
			logger.log(Level.WARNING, "Copper golem sorting turned off: can't read the golem's memory", e);
			return false;
		}
		Block at = golem.getLocation().getBlock();
		int horizontal = golem.isInsideVehicle() ? 1 : HORIZONTAL_SEARCH;
		int minX = at.getX() - horizontal;
		int maxX = at.getX() + 1 + horizontal;
		int minY = at.getY() - VERTICAL_SEARCH;
		int maxY = at.getY() + 1 + VERTICAL_SEARCH;
		int minZ = at.getZ() - horizontal;
		int maxZ = at.getZ() + 1 + horizontal;
		int radius = horizontal / 16 + 1;
		World world = golem.getWorld();
		int usable = 0;
		int unreachableMatches = 0;
		for (int cx = (at.getX() >> 4) - radius; cx <= (at.getX() >> 4) + radius; cx++) {
			for (int cz = (at.getZ() >> 4) - radius; cz <= (at.getZ() >> 4) + radius; cz++) {
				if (!world.isChunkLoaded(cx, cz)) {
					continue;
				}
				Chunk chunk = world.getChunkAt(cx, cz);
				Collection<BlockState> chests = chunk.getTileEntities(
						block -> block.getType() == Material.CHEST || block.getType() == Material.TRAPPED_CHEST, false);
				for (BlockState state : chests) {
					int x = state.getX();
					int y = state.getY();
					int z = state.getZ();
					// Come AABB.contains nel gioco: estremo minimo incluso, massimo escluso.
					if (x < minX || x >= maxX || y < minY || y >= maxY || z < minZ || z >= maxZ
							|| !(state instanceof Chest chest) || chest.isLocked()) {
						continue;
					}
					Type type = chestType(state);
					if (type == Type.RIGHT) {
						// Una cassa doppia si conta una volta sola, dalla meta' sinistra.
						continue;
					}
					if (!fits(chest.getInventory(), held)) {
						continue;
					}
					long here = pack(x, y, z);
					long other = type == Type.SINGLE ? here : connected(state);
					if (unreachable.contains(here) || unreachable.contains(other)) {
						unreachableMatches++;
					} else if (!visited.contains(here) && !visited.contains(other) && !chest.isBlocked()) {
						usable++;
					}
				}
			}
		}
		boolean better = !keep(true, false, true, usable, unreachableMatches);
		cachedTick = tick;
		cachedEntity = golem.getEntityId();
		cachedResult = better;
		return better;
	}

	private static Inventory inventory(Block block) {
		if (block.getType() != Material.CHEST && block.getType() != Material.TRAPPED_CHEST) {
			return null;
		}
		return block.getState(false) instanceof Chest chest ? chest.getInventory() : null;
	}

	private static Type chestType(BlockState state) {
		return state.getBlockData() instanceof org.bukkit.block.data.type.Chest data ? data.getType() : Type.SINGLE;
	}

	/** L'altra meta' di una cassa doppia (come ChestBlock.getConnectedDirection nel gioco). */
	private static long connected(BlockState state) {
		org.bukkit.block.data.type.Chest data = (org.bukkit.block.data.type.Chest) state.getBlockData();
		BlockFace facing = data.getFacing();
		// LEFT: verso orario rispetto a dove guarda; RIGHT: antiorario.
		BlockFace side = data.getType() == Type.LEFT ? clockwise(facing) : clockwise(clockwise(clockwise(facing)));
		return pack(state.getX() + side.getModX(), state.getY(), state.getZ() + side.getModZ());
	}

	private static BlockFace clockwise(BlockFace face) {
		return switch (face) {
			case NORTH -> BlockFace.EAST;
			case EAST -> BlockFace.SOUTH;
			case SOUTH -> BlockFace.WEST;
			default -> BlockFace.NORTH;
		};
	}

	/**
	 * La cassa contiene gia' quell'oggetto e il golem puo' lasciarcene almeno uno: uno slot vuoto, o un
	 * mucchio uguale non pieno (il gioco riempie uno o l'altro).
	 */
	static boolean fits(Inventory inventory, ItemStack held) {
		boolean has = false;
		boolean room = false;
		for (ItemStack stack : inventory.getStorageContents()) {
			if (stack == null || stack.getType().isAir()) {
				room = true;
			} else if (stack.getType() == held.getType()) {
				has = true;
				if (stack.isSimilar(held) && stack.getAmount() < stack.getMaxStackSize()) {
					room = true;
				}
			}
			if (has && room) {
				return true;
			}
		}
		return false;
	}

	static long pack(int x, int y, int z) {
		return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFF);
	}

	/** Cerca una volta i metodi del server che servono per leggere la memoria del golem. */
	private void init(Object mob) throws ReflectiveOperationException {
		Class<?> memoryType = Class.forName("net.minecraft.world.entity.ai.memory.MemoryModuleType");
		Object visited = memoryType.getField("VISITED_BLOCK_POSITIONS").get(null);
		Object unreachable = memoryType.getField("UNREACHABLE_TRANSPORT_BLOCK_POSITIONS").get(null);
		Method brain = findMethod(mob.getClass(), "getBrain");
		Method memory = findMethod(brain.invoke(mob).getClass(), "getMemory", memoryType);
		Method mobLevel = findMethod(mob.getClass(), "level");
		Method levelDimension = findMethod(mobLevel.invoke(mob).getClass(), "dimension");
		Class<?> globalPosClass = Class.forName("net.minecraft.core.GlobalPos");
		Class<?> vec3i = Class.forName("net.minecraft.core.Vec3i");
		globalPos = globalPosClass.getMethod("pos");
		dimension = globalPosClass.getMethod("dimension");
		blockX = vec3i.getMethod("getX");
		blockY = vec3i.getMethod("getY");
		blockZ = vec3i.getMethod("getZ");
		visitedKey = visited;
		unreachableKey = unreachable;
		getBrain = brain;
		getMemory = memory;
		level = mobLevel;
		this.levelDimension = levelDimension;
	}

	/** Le posizioni salvate in una memoria del golem, solo quelle del suo mondo. */
	private Set<Long> memory(Object mob, Object key) throws ReflectiveOperationException {
		Optional<?> value = (Optional<?>) getMemory.invoke(getBrain.invoke(mob), key);
		Set<Long> out = new HashSet<>();
		if (value.isEmpty()) {
			return out;
		}
		Object ownDimension = levelDimension.invoke(level.invoke(mob));
		for (Object entry : (Collection<?>) value.get()) {
			if (ownDimension.equals(dimension.invoke(entry))) {
				Object pos = globalPos.invoke(entry);
				out.add(pack((int) blockX.invoke(pos), (int) blockY.invoke(pos), (int) blockZ.invoke(pos)));
			}
		}
		return out;
	}

	private static Method findMethod(Class<?> type, String name, Class<?>... parameters) throws NoSuchMethodException {
		for (Class<?> c = type; c != null; c = c.getSuperclass()) {
			try {
				Method method = c.getDeclaredMethod(name, parameters);
				method.setAccessible(true);
				return method;
			} catch (NoSuchMethodException e) {
				// prova nella superclasse
			}
		}
		throw new NoSuchMethodException(type.getName() + "." + name);
	}
}
