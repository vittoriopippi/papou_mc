package com.giulio.papouhud.paper;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Papou HUD sui server Paper (Minecraft Cross), dove la mod Fabric non puo' girare:
 * <ul>
 *   <li>a chi ha la mod manda lo stesso pacchetto {@code papouhud:players} del server Fabric, due
 *       volte al secondo, cosi' i pannelli mostrano tutti, anche lontani o in un'altra dimensione;</li>
 *   <li>a tutti gli altri (Bedrock/Xbox via Geyser, Java senza mod) mostra le barre degli amici
 *       ({@link FriendBars}).</li>
 *   <li>a chi ha la mod manda l'XP accumulata nella fornace aperta, e gliela da' quando preme il
 *       pulsante "prendi l'XP" ({@link FurnaceXp});</li>
 *   <li>toglie il click dei dropper che scattano vuoti, per tutti ({@link QuietDroppers});</li>
 *   <li>i copper golem lasciano gli oggetti nella cassa che li ha gia', non nella prima cassa vuota
 *       ({@link GolemSorting}).</li>
 * </ul>
 */
public final class PapouHudPaper extends JavaPlugin {
	private static final long PACKET_INTERVAL_TICKS = 10;
	private static final long BAR_INTERVAL_TICKS = 5;
	/** Come FurnaceXpSync nella mod. */
	private static final long FURNACE_INTERVAL_TICKS = 5;

	/** Solo per i test: manda a ognuno anche i propri dati, cosi' basta un giocatore per provarlo. */
	private final boolean includeSelf = Boolean.getBoolean("papouhud.debug.includeSelf");
	/** Chi ha gia' ricevuto un elenco vuoto: non serve ripeterlo ogni mezzo secondo. */
	private final Set<UUID> sentEmpty = new HashSet<>();
	private FriendBars bars;
	private FurnaceXp furnaceXp;

	@Override
	public void onEnable() {
		getServer().getMessenger().registerOutgoingPluginChannel(this, PlayersPacket.CHANNEL);
		getServer().getMessenger().registerOutgoingPluginChannel(this, FurnaceXp.CHANNEL);
		furnaceXp = new FurnaceXp(getLogger());
		// Il pulsante "prendi l'XP" della mod (il client lo mostra solo se il server ha questo canale).
		getServer().getMessenger().registerIncomingPluginChannel(this, FurnaceXp.TAKE_CHANNEL,
				// Sul thread principale del server, come il resto: i messaggi possono arrivare da quello della rete.
				(channel, player, data) -> getServer().getScheduler().runTask(this, () -> furnaceXp.take(player, data)));

		bars = new FriendBars(this, includeSelf);
		getServer().getPluginManager().registerEvents(bars, this);
		getServer().getPluginManager().registerEvents(new QuietDroppers(), this);
		getServer().getPluginManager().registerEvents(new GolemSorting(getLogger()), this);
		PluginCommand command = getCommand("papou");
		if (command != null) {
			command.setExecutor(bars);
		}

		getServer().getScheduler().runTaskTimer(this, this::sendPlayers, PACKET_INTERVAL_TICKS, PACKET_INTERVAL_TICKS);
		getServer().getScheduler().runTaskTimer(this,
				() -> bars.update(getServer().getOnlinePlayers()), BAR_INTERVAL_TICKS, BAR_INTERVAL_TICKS);
		getServer().getScheduler().runTaskTimer(this,
				() -> furnaceXp.tick(getServer().getOnlinePlayers(),
						(player, data) -> player.sendPluginMessage(this, FurnaceXp.CHANNEL, data)),
				FURNACE_INTERVAL_TICKS, FURNACE_INTERVAL_TICKS);
	}

	@Override
	public void onDisable() {
		if (bars != null) {
			bars.hideAll(getServer().getOnlinePlayers());
		}
	}

	private void sendPlayers() {
		Collection<? extends Player> online = getServer().getOnlinePlayers();
		List<PlayersPacket.Entry> all = null;
		for (Player receiver : online) {
			if (!FriendBars.hasMod(receiver)) {
				continue;
			}
			if (all == null) {
				all = new ArrayList<>(online.size());
				for (Player player : online) {
					all.add(PlayersPacket.Entry.of(player));
				}
			}
			List<PlayersPacket.Entry> others = new ArrayList<>(all.size());
			for (PlayersPacket.Entry entry : all) {
				if (includeSelf || !entry.uuid().equals(receiver.getUniqueId())) {
					others.add(entry);
				}
			}
			// Un elenco vuoto basta mandarlo una volta (svuota i pannelli di chi e' appena uscito).
			boolean send = true;
			if (others.isEmpty()) {
				send = sentEmpty.add(receiver.getUniqueId());
			} else {
				sentEmpty.remove(receiver.getUniqueId());
			}
			if (send) {
				receiver.sendPluginMessage(this, PlayersPacket.CHANNEL, PlayersPacket.write(others));
			}
		}
		if (sentEmpty.size() > online.size()) {
			sentEmpty.retainAll(online.stream().map(Player::getUniqueId).toList());
		}
	}
}
