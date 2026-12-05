package com.giulio.papouhud;

import java.lang.reflect.Method;
import java.util.BitSet;

import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.lighting.LayerLightEventListener;

/**
 * La luce delle torce in mano ai giocatori: chi tiene una torcia (o una lanterna, la glowstone, un
 * secchio di lava...) in una delle due mani illumina i blocchi intorno a se', come farebbe la stessa
 * torcia appoggiata dove ha la testa. Il gioco da solo non lo fa: la luce viene solo dai blocchi, e
 * gli shader illuminano soltanto la torcia in mano a chi gioca.
 *
 * <p>La luce entra nel motore della luce dei blocchi del client: il mixin su {@code BlockLightEngine}
 * fa "emettere" alla posizione del giocatore la luce dell'oggetto che ha in mano (vedi
 * {@link #emission}). Cosi' i livelli di luce sono quelli veri, e tutto cio' che li legge li vede:
 * i blocchi (anche con Sodium), le entita' e gli shader di Iris. Quando il giocatore cambia blocco
 * o oggetto, si chiede al motore di ricalcolare la vecchia e la nuova posizione; il motore aggiorna
 * la luce e fa ridisegnare le sezioni toccate. Il server non ne sa nulla: e' tutto nel proprio gioco.
 *
 * <p>Il server manda la sua luce di una sezione quando li' cambia un blocco (o quando il chunk
 * arriva), e la sua sostituisce la nostra. Togliere una luce cancellata a meta' lascerebbe aloni
 * accesi nelle sezioni accanto, quindi: se il server ha cancellato la luce nel blocco della torcia, la
 * si rimette prima di toccarla; se ha mandato una sezione vicina a una torcia (vedi {@link #serverLight}),
 * tutte le torce si tolgono e si rimettono, cosi' la luce rientra anche li'.
 *
 * <p>La propria torcia si illumina solo senza shader: gli shader di Iris la illuminano gia' loro, e
 * le due luci si sommerebbero.
 */
public final class HeldLight {
	/** Ogni quanti tick si guarda di nuovo se Iris ha un pacchetto di shader attivo. */
	private static final int SHADER_CHECK_TICKS = 20;

	/** Il motore della luce dei blocchi del mondo del client: l'unico a cui si aggiungono le torce in mano. */
	private static Object clientEngine;
	private static ClientLevel level;
	/** Le sorgenti di luce attive: posizione del blocco (BlockPos.asLong) -> livello di luce. */
	private static Long2IntOpenHashMap sources = new Long2IntOpenHashMap();
	/** Il server ha mandato la luce di una sezione vicina a una torcia: al prossimo tick si rimettono tutte. */
	private static boolean serverReplacedLight;

	private static int shaderCheckIn;
	private static boolean shaders;
	private static Method irisInUse;
	private static Object irisApi;

	private HeldLight() {
	}

	/**
	 * La luce che le torce in mano aggiungono al blocco {@code packedPos}, per il motore {@code engine}.
	 * La chiama il mixin per ogni motore della luce dei blocchi, anche per quello del server integrato
	 * (nel suo thread): per tutti tranne quello del client risponde 0 senza toccare le sorgenti.
	 */
	public static int emission(Object engine, long packedPos) {
		if (engine != clientEngine || sources.isEmpty()) {
			return 0;
		}
		return sources.get(packedPos);
	}

	/**
	 * Il client sta per sostituire la luce dei blocchi del chunk {@code chunkX, chunkZ} con quella del
	 * server, nelle sezioni segnate nelle due maschere (indice 0 = sezione {@code minSection}). Se una
	 * di queste e' vicina a una torcia in mano, la torcia va rimessa (la chiama il mixin su ClientPacketListener).
	 */
	public static void serverLight(int chunkX, int chunkZ, int minSection, BitSet yMask, BitSet emptyYMask) {
		if (serverReplacedLight || sources.isEmpty()) {
			return;
		}
		for (long pos : sources.keySet()) {
			// La luce arriva al massimo a 14 blocchi: solo la sezione della torcia e quelle accanto.
			if (Math.abs(SectionPos.blockToSectionCoord(BlockPos.getX(pos)) - chunkX) > 1
					|| Math.abs(SectionPos.blockToSectionCoord(BlockPos.getZ(pos)) - chunkZ) > 1) {
				continue;
			}
			int index = SectionPos.blockToSectionCoord(BlockPos.getY(pos)) - minSection;
			for (int i = Math.max(0, index - 1); i <= index + 1; i++) {
				if (yMask.get(i) || emptyYMask.get(i)) {
					serverReplacedLight = true;
					return;
				}
			}
		}
	}

	static void tick(Minecraft mc) {
		ClientLevel current = mc.level;
		if (current != level) {
			// Mondo nuovo (o nessuno): le sorgenti del vecchio spariscono con lui.
			level = current;
			sources = new Long2IntOpenHashMap();
			serverReplacedLight = false;
			clientEngine = current == null ? null
					: current.getChunkSource().getLightEngine().getLayerListener(LightLayer.BLOCK);
		}
		if (current == null) {
			return;
		}

		LayerLightEventListener engine = (LayerLightEventListener) clientEngine;
		Long2IntOpenHashMap wanted = PapouConfig.get().heldLightEnabled
				? collect(mc, current, engine) : new Long2IntOpenHashMap();
		boolean replaced = serverReplacedLight;
		serverReplacedLight = false;
		// (anyErased qui puo' anche solo voler dire che il motore non ha ancora fatto il suo giro: lo si
		// ricontrolla sotto, dopo averglielo fatto fare.)
		if (!replaced && wanted.equals(sources) && !anyErased(engine)) {
			return;
		}

		Long2IntOpenHashMap old = sources;
		if (!old.isEmpty()) {
			// Prima di togliere o spostare una luce, la si rimette intera dove il server l'ha cancellata:
			// il primo giro applica anche la luce arrivata dal server e non ancora usata.
			engine.runLightUpdates();
			if (anyErased(engine)) {
				for (long pos : old.keySet()) {
					engine.checkBlock(BlockPos.of(pos));
				}
				engine.runLightUpdates();
			}
			if (replaced) {
				// Il server ha sostituito anche sezioni vicine: via tutte le luci, poi si rimettono e rientrano.
				sources = new Long2IntOpenHashMap();
				for (long pos : old.keySet()) {
					engine.checkBlock(BlockPos.of(pos));
				}
				engine.runLightUpdates();
				old = sources;
			}
		}

		sources = wanted;
		for (Long2IntMap.Entry entry : old.long2IntEntrySet()) {
			if (wanted.get(entry.getLongKey()) != entry.getIntValue()) {
				engine.checkBlock(BlockPos.of(entry.getLongKey()));
			}
		}
		for (long pos : wanted.keySet()) {
			if (!old.containsKey(pos)) {
				engine.checkBlock(BlockPos.of(pos));
			}
		}
	}

	/** In qualche blocco di una torcia la luce e' meno di quella della torcia: il server l'ha sostituita. */
	private static boolean anyErased(LayerLightEventListener engine) {
		for (Long2IntMap.Entry entry : sources.long2IntEntrySet()) {
			if (engine.getLightValue(BlockPos.of(entry.getLongKey())) < entry.getIntValue()) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Per ogni giocatore con un oggetto luminoso in mano: il blocco dove sta la luce e quanto e' forte.
	 * Solo fino a due chunk prima del bordo dei chunk caricati: piu' in la' la luce quasi non si vede, e
	 * resterebbe nei chunk che il gioco sta per scaricare (e che Voxy, se c'e', copia nei suoi LOD).
	 */
	private static Long2IntOpenHashMap collect(Minecraft mc, ClientLevel level, LayerLightEventListener engine) {
		Long2IntOpenHashMap wanted = new Long2IntOpenHashMap();
		boolean includeSelf = !shadersInUse();
		double reach = Math.max(1, mc.options.getEffectiveRenderDistance() - 2) * 16.0;
		for (AbstractClientPlayer player : level.players()) {
			if (player.isSpectator() || !player.isAlive() || (player == mc.player && !includeSelf)
					|| (mc.player != null && player.distanceToSqr(mc.player.getX(), player.getY(), mc.player.getZ()) > reach * reach)) {
				continue;
			}
			int light = Math.max(lightOf(player.getMainHandItem()), lightOf(player.getOffhandItem()));
			if (light <= 0) {
				continue;
			}
			BlockPos pos = sourcePos(level, player);
			// Solo dove il client tiene la luce: chunk caricato, con la luce accesa, dentro l'altezza del mondo.
			if (pos == null || level.isOutsideBuildHeight(pos)
					|| engine.getDataLayerData(SectionPos.of(pos)) == null
					|| !level.getChunkSource().getLightEngine().lightOnInColumn(
							SectionPos.getZeroNode(SectionPos.blockToSection(pos.asLong())))) {
				continue;
			}
			wanted.mergeInt(pos.asLong(), light, Math::max);
		}
		return wanted;
	}

	/** La luce di un oggetto in mano: quella del blocco che piazzerebbe (torcia 14, lanterna 15...), la lava 15. */
	static int lightOf(ItemStack stack) {
		if (stack.isEmpty()) {
			return 0;
		}
		if (stack.getItem() instanceof BlockItem item) {
			return item.getBlock().defaultBlockState().getLightEmission();
		}
		return stack.is(Items.LAVA_BUCKET) ? 15 : 0;
	}

	/**
	 * Il blocco da cui parte la luce: quello degli occhi, dove sta anche la mano (accovacciati o mentre si
	 * nuota gli occhi sono piu' in basso, e la luce con loro). Se e' pieno (la testa dentro un blocco),
	 * quello dei piedi; se anche quello e' pieno, nessuna luce.
	 */
	private static BlockPos sourcePos(ClientLevel level, AbstractClientPlayer player) {
		BlockPos eyes = BlockPos.containing(player.getX(), player.getEyeY(), player.getZ());
		if (level.getBlockState(eyes).getLightDampening() < 15) {
			return eyes;
		}
		BlockPos feet = player.blockPosition();
		return level.getBlockState(feet).getLightDampening() < 15 ? feet : null;
	}

	/** Iris ha un pacchetto di shader attivo? Letto con la sua API pubblica, senza dipendere da Iris. */
	private static boolean shadersInUse() {
		if (--shaderCheckIn > 0) {
			return shaders;
		}
		shaderCheckIn = SHADER_CHECK_TICKS;
		if (!FabricLoader.getInstance().isModLoaded("iris")) {
			return shaders = false;
		}
		try {
			if (irisInUse == null) {
				Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
				irisApi = api.getMethod("getInstance").invoke(null);
				irisInUse = api.getMethod("isShaderPackInUse");
			}
			return shaders = (Boolean) irisInUse.invoke(irisApi);
		} catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
			// API di Iris cambiata: meglio nessuna luce propria che due luci sommate.
			return shaders = true;
		}
	}
}
