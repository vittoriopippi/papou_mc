package com.giulio.papouhud;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;

/**
 * Zoom come quello di Essential: finche' si tiene premuto il tasto (Z di default, si cambia dal menu; Essential usa C)
 * la visuale si stringe di 4 volte. Mentre si zooma la rotella del mouse avvicina o allontana (da 1,5 a 50 volte)
 * invece di cambiare lo slot della hotbar. Entrata e uscita sono animate, il mouse rallenta in proporzione allo zoom
 * (si mira con calma) e la mano sparisce, come in Essential. Ogni nuovo zoom riparte da 4 volte.
 *
 * <p>Agganci: {@code CameraMixin} (campo visivo), {@code MouseHandlerMixin} (rotella e sensibilita') e
 * {@code FirstPersonHandsAndItemsRendererMixin} (mano). Tutto lato client: il server non ne sa niente.
 */
public final class Zoom {
	public static final double DEFAULT_LEVEL = 4.0;
	public static final double MIN_LEVEL = 1.5;
	public static final double MAX_LEVEL = 50.0;
	/** Ogni scatto della rotella moltiplica (in su) o divide (in giu') lo zoom per questo. */
	public static final double STEP = 1.25;
	/** Velocita' dell'animazione, al secondo: circa 150 ms per fare il 90% della strada. */
	private static final double SPEED = 15.0;

	/** Il tasto e' tenuto premuto, in gioco (nessuna schermata aperta). */
	private static boolean zooming;
	/** Lo zoom scelto per questa volta (4, poi quello della rotella). */
	private static double level = DEFAULT_LEVEL;
	/** Lo zoom mostrato adesso (1 = normale): va verso {@link #level} o verso 1 con l'animazione. */
	private static double current = 1.0;
	private static long lastNanos;

	private Zoom() {
	}

	/** Dal calcolo del campo visivo, una volta per fotogramma: aggiorna lo zoom e lo applica. */
	public static float applyToFov(float fov) {
		update(Minecraft.getInstance());
		return (float) (fov / current);
	}

	private static void update(Minecraft mc) {
		boolean held = isHeld(mc);
		if (held && !zooming) {
			level = DEFAULT_LEVEL;
		}
		zooming = held;
		long now = System.nanoTime();
		double seconds = lastNanos == 0 ? 0.0 : Math.min(0.25, (now - lastNanos) / 1.0e9);
		lastNanos = now;
		current = approach(current, zooming ? level : 1.0, seconds);
	}

	private static boolean isHeld(Minecraft mc) {
		PapouConfig config = PapouConfig.get();
		return config.zoomEnabled && config.keyZoom != PapouConfig.NO_KEY && mc.player != null
				&& mc.gui.screen() == null && InputConstants.isKeyDown(config.keyZoom);
	}

	/**
	 * Un passo dell'animazione, in scala logaritmica (da 2 a 4 dura quanto da 20 a 40). Arrivato vicino si ferma
	 * esattamente sul valore, cosi' a zoom finito il campo visivo torna identico a prima.
	 */
	static double approach(double from, double to, double seconds) {
		double a = Math.log(from);
		double b = Math.log(to);
		double next = a + (b - a) * (1.0 - Math.exp(-SPEED * seconds));
		return Math.abs(b - next) < 0.002 ? to : Math.exp(next);
	}

	/** Lo zoom dopo {@code notches} scatti di rotella (positivi = in su = piu' vicino), entro i limiti. */
	static double step(double level, int notches) {
		return Math.max(MIN_LEVEL, Math.min(MAX_LEVEL, level * Math.pow(STEP, notches)));
	}

	/**
	 * La rotella, in scatti interi (come per la hotbar). Restituisce true se l'ha presa lo zoom: allora la hotbar
	 * non si muove.
	 */
	public static boolean onScroll(int notches) {
		if (!zooming || notches == 0) {
			return false;
		}
		level = step(level, notches);
		return true;
	}

	/** Si sta zoomando, o l'animazione di uscita non e' finita: mano nascosta, mouse rallentato. */
	public static boolean active() {
		return current > 1.001;
	}

	/** Di quanto rallentare il mouse: con lo zoom a 4 gira 4 volte piu' piano, cosi' sullo schermo va come prima. */
	public static double sensitivityFactor() {
		return 1.0 / current;
	}

	/** Lo zoom mostrato adesso (1 = normale), per i test. */
	public static double current() {
		return current;
	}
}
