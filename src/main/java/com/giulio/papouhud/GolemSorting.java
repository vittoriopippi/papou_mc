package com.giulio.papouhud;

import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.Container;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.animal.golem.CopperGolem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;

/**
 * I copper golem non sbagliano piu' cassa.
 *
 * <p>Nel gioco il golem con un oggetto in mano prova le casse una alla volta, dalla piu' vicina, e lo
 * lascia nella prima che e' vuota oppure contiene gia' lo stesso oggetto: il contenuto non lo conosce
 * finche' non la apre. Una cassa vuota piu' vicina di quella giusta si prende quindi l'oggetto. Succede
 * di continuo nei sistemi di smistamento con la cassa degli scarti (una cassa vuota con una tramoggia
 * sotto, che passa alla postazione dopo cio' che non ha posto): se e' vicina quanto la fila alta delle
 * casse, meta' degli oggetti di quella fila finisce negli scarti.
 *
 * <p>Qui, mentre il golem cerca dove lasciare l'oggetto:
 * <ul>
 *   <li>non apre le casse che non possono prenderlo (piene d'altro, o con l'oggetto ma senza posto): il
 *       gioco le aprirebbe per niente, 3 secondi l'una;</li>
 *   <li>se nella zona in cui cerca c'e' una cassa che ha gia' quell'oggetto e c'e' posto (non ancora
 *       provata, ne' segnata come irraggiungibile, ne' chiusa a chiave o bloccata), lascia perdere anche
 *       quelle vuote: va dritto a quella giusta.</li>
 * </ul>
 * Altrimenti va alla cassa vuota piu' vicina, come nel gioco: la cassa degli scarti continua a ricevere
 * cio' che non ha posto, e se la cassa giusta e' irraggiungibile il golem non resta mai bloccato.
 *
 * <p>Gira sul server (anche quello integrato del giocatore singolo). Il plugin Paper fa lo stesso.
 */
public final class GolemSorting {
	/**
	 * Oltre questo numero di casse giuste irraggiungibili si torna al comportamento del gioco: ogni cassa
	 * irraggiungibile costa al golem un tentativo, e dopo 50 il gioco gli cancella la memoria.
	 */
	static final int MAX_UNREACHABLE_MATCHES = 8;

	private static long cachedTick = Long.MIN_VALUE;
	private static int cachedMob = Integer.MIN_VALUE;
	private static boolean cachedResult;

	private GolemSorting() {
	}

	/**
	 * Il golem puo' prendere in considerazione questa cassa? {@code false} se non puo' prendere l'oggetto
	 * che il golem ha in mano, o se e' vuota ma ce n'e' una che ha gia' quell'oggetto, con posto.
	 */
	public static boolean keep(PathfinderMob mob, Level level, BlockPos pos, Container container,
			Set<GlobalPos> visited, Set<GlobalPos> unreachable, AABB area) {
		if (!(mob instanceof CopperGolem)) {
			return true;
		}
		ItemStack held = mob.getMainHandItem();
		if (held.isEmpty()) {
			// Sta cercando una cassa di rame da cui prendere: niente da cambiare.
			return true;
		}
		if (fits(container, held)) {
			return true;
		}
		if (!container.isEmpty()) {
			return false;
		}
		return !hasBetterChest(mob, level, held, visited, unreachable, area);
	}

	/** La decisione, separata dal gioco per i test. */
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

	private static boolean hasBetterChest(PathfinderMob mob, Level level, ItemStack held,
			Set<GlobalPos> visited, Set<GlobalPos> unreachable, AABB area) {
		// La ricerca chiama keep per ogni cassa candidata nello stesso tick: basta guardarsi intorno una volta.
		long tick = level.getGameTime();
		if (tick == cachedTick && mob.getId() == cachedMob) {
			return cachedResult;
		}
		int usable = 0;
		int unreachableMatches = 0;
		ChunkPos centre = ChunkPos.containing(mob.blockPosition());
		// Gli stessi chunk che guarda il gioco (raggio orizzontale / 16 + 1).
		int radius = (int) ((area.getXsize() - 1) / 2) / 16 + 1;
		for (int cx = centre.x() - radius; cx <= centre.x() + radius; cx++) {
			for (int cz = centre.z() - radius; cz <= centre.z() + radius; cz++) {
				LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
				if (chunk == null) {
					continue;
				}
				for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
					if (!(blockEntity instanceof ChestBlockEntity)) {
						continue;
					}
					BlockPos pos = blockEntity.getBlockPos();
					BlockState state = blockEntity.getBlockState();
					if (!area.contains(pos.getX(), pos.getY(), pos.getZ())
							|| !(state.is(Blocks.CHEST) || state.is(Blocks.TRAPPED_CHEST))
							|| ((BaseContainerBlockEntity) blockEntity).isLocked()
							|| !(state.getBlock() instanceof ChestBlock chestBlock)) {
						continue;
					}
					if (state.getValue(ChestBlock.TYPE) == ChestType.RIGHT) {
						// Una cassa doppia si conta una volta sola, dalla meta' sinistra.
						continue;
					}
					Container container = ChestBlock.getContainer(chestBlock, state, level, pos, true);
					if (container == null || !fits(container, held)) {
						continue;
					}
					if (seen(unreachable, level, pos, state)) {
						unreachableMatches++;
					} else if (!seen(visited, level, pos, state) && !ChestBlock.isChestBlockedAt(level, pos)) {
						usable++;
					}
				}
			}
		}
		boolean better = !keep(true, false, true, usable, unreachableMatches);
		cachedTick = tick;
		cachedMob = mob.getId();
		cachedResult = better;
		return better;
	}

	/** Come nel gioco, una cassa doppia conta come provata se lo e' una delle due meta'. */
	private static boolean seen(Set<GlobalPos> positions, Level level, BlockPos pos, BlockState state) {
		if (positions.isEmpty()) {
			return false;
		}
		if (positions.contains(GlobalPos.of(level.dimension(), pos))) {
			return true;
		}
		if (state.getValue(ChestBlock.TYPE) == ChestType.SINGLE) {
			return false;
		}
		Direction connected = ChestBlock.getConnectedDirection(state);
		return positions.contains(GlobalPos.of(level.dimension(), pos.relative(connected)));
	}

	/**
	 * La cassa contiene gia' quell'oggetto e il golem puo' lasciarcene almeno uno: uno slot vuoto, o un
	 * mucchio uguale non pieno (il gioco riempie uno o l'altro).
	 */
	static boolean fits(Container container, ItemStack held) {
		boolean has = false;
		boolean room = false;
		for (ItemStack stack : container) {
			if (stack.isEmpty()) {
				room = true;
			} else if (ItemStack.isSameItem(stack, held)) {
				has = true;
				if (ItemStack.isSameItemSameComponents(stack, held) && stack.getCount() < stack.getMaxStackSize()) {
					room = true;
				}
			}
			if (has && room) {
				return true;
			}
		}
		return false;
	}
}
