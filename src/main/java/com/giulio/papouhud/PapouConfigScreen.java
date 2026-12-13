package com.giulio.papouhud;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

/** Menu di Papou: elementi attivi/disattivi, zoom, scorciatoie da tastiera, dimensione dell'HUD, vita dei mob e luce delle torce. */
public class PapouConfigScreen extends Screen {
	/** Distanza tra le righe: 24, o fino a 21 se lo schermo e' basso (vedi {@link #rowHeight()}). */
	private static final int ROW_HEIGHT = 24;
	private static final int MIN_ROW_HEIGHT = 21;
	private static final int TOGGLE_WIDTH = 80;
	private static final int KEY_WIDTH = 100;
	private static final int SIZE_BUTTON_WIDTH = 20;

	private final Screen parent;
	private final PapouConfig config = PapouConfig.get();

	private final String[] elementKeys = {
			"papouhud.element.panels", "papouhud.element.compass", "papouhud.element.coords", "papouhud.element.zoom",
			"papouhud.element.menu"};
	/** Riga dello zoom: il suo pulsante dice Attivo/Spento, non Visibile/Nascosto. */
	private static final int ZOOM_ROW = 3;
	private final Button[] toggleButtons = new Button[4];
	private final Button[] keyButtons = new Button[5];
	private Button smallerButton;
	private Button biggerButton;
	private Button mobHealthButton;
	private Button heldLightButton;
	/** Indice della scorciatoia in attesa di un tasto, -1 se nessuna. */
	private int listening = -1;

	public PapouConfigScreen(Screen parent) {
		super(Component.translatable("papouhud.config.title"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		int cx = this.width / 2;
		int top = top();

		for (int i = 0; i < elementKeys.length; i++) {
			final int row = i;
			int y = top + i * rowHeight();

			if (i < toggleButtons.length) {
				toggleButtons[i] = addRenderableWidget(Button.builder(Component.empty(), button -> {
					setEnabled(row, !isEnabled(row));
					config.save();
					refreshLabels();
				}).bounds(cx - 20, y, TOGGLE_WIDTH, 20).build());
			}

			keyButtons[i] = addRenderableWidget(Button.builder(Component.empty(), button -> {
				listening = listening == row ? -1 : row;
				refreshLabels();
			}).bounds(cx + 65, y, KEY_WIDTH, 20).build());
		}

		// Riga della dimensione dell'HUD: [-] 100% [+], nella colonna dei pulsanti Mostra.
		int sizeY = top + elementKeys.length * rowHeight();
		smallerButton = addRenderableWidget(Button.builder(Component.literal("-"), button -> changeHudScale(-1))
				.bounds(cx - 20, sizeY, SIZE_BUTTON_WIDTH, 20).build());
		biggerButton = addRenderableWidget(Button.builder(Component.literal("+"), button -> changeHudScale(1))
				.bounds(cx - 20 + TOGGLE_WIDTH - SIZE_BUTTON_WIDTH, sizeY, SIZE_BUTTON_WIDTH, 20).build());

		// Riga della vita dei mob: solo Visibile/Nascosto, senza scorciatoia.
		mobHealthButton = addRenderableWidget(Button.builder(Component.empty(), button -> {
			config.mobHealthEnabled = !config.mobHealthEnabled;
			config.save();
			refreshLabels();
		}).bounds(cx - 20, sizeY + rowHeight(), TOGGLE_WIDTH, 20).build());

		// Riga della luce delle torce in mano: anche lei senza scorciatoia.
		heldLightButton = addRenderableWidget(Button.builder(Component.empty(), button -> {
			config.heldLightEnabled = !config.heldLightEnabled;
			config.save();
			refreshLabels();
		}).bounds(cx - 20, sizeY + 2 * rowHeight(), TOGGLE_WIDTH, 20).build());

		addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> onClose())
				.bounds(cx - 100, top + rows() * rowHeight() + 10, 200, 20).build());

		refreshLabels();
	}

	/**
	 * Dove inizia la prima riga: a un quarto dello schermo, o piu' in alto se lo schermo e' basso (720p con
	 * scala dell'interfaccia 3), cosi' il pulsante Fatto ci sta sempre. Titolo e intestazioni stanno sopra.
	 */
	private int top() {
		int below = rows() * rowHeight() + 10 + 20 + 2;
		return Math.max(40, Math.min(this.height / 4, this.height - below));
	}

	/** Righe del menu: gli elementi, la dimensione dell'HUD, la vita dei mob e la luce delle torce. */
	private int rows() {
		return elementKeys.length + 3;
	}

	/**
	 * Distanza tra le righe. Con 8 righe, a 720p con scala dell'interfaccia 3 (240 di altezza) a 24 il pulsante Fatto
	 * uscirebbe dallo schermo: allora si stringono fino a 21 (i pulsanti sono alti 20).
	 */
	private int rowHeight() {
		int fit = (this.height - 40 - 10 - 20 - 2) / rows();
		return Math.max(MIN_ROW_HEIGHT, Math.min(ROW_HEIGHT, fit));
	}

	private void changeHudScale(int steps) {
		config.hudScale = PapouConfig.clampHudScale(config.hudScale + steps * PapouConfig.HUD_SCALE_STEP);
		config.save();
		refreshLabels();
	}

	private boolean isEnabled(int index) {
		return switch (index) {
			case 0 -> config.panelsEnabled;
			case 1 -> config.compassEnabled;
			case 2 -> config.coordsEnabled;
			default -> config.zoomEnabled;
		};
	}

	private void setEnabled(int index, boolean value) {
		switch (index) {
			case 0 -> config.panelsEnabled = value;
			case 1 -> config.compassEnabled = value;
			case 2 -> config.coordsEnabled = value;
			default -> config.zoomEnabled = value;
		}
	}

	private int getKey(int index) {
		return switch (index) {
			case 0 -> config.keyPanels;
			case 1 -> config.keyCompass;
			case 2 -> config.keyCoords;
			case 3 -> config.keyZoom;
			default -> config.keyMenu;
		};
	}

	private void setKey(int index, int key) {
		switch (index) {
			case 0 -> config.keyPanels = key;
			case 1 -> config.keyCompass = key;
			case 2 -> config.keyCoords = key;
			case 3 -> config.keyZoom = key;
			default -> config.keyMenu = key;
		}
	}

	private void refreshLabels() {
		smallerButton.active = config.hudScale > PapouConfig.MIN_HUD_SCALE;
		biggerButton.active = config.hudScale < PapouConfig.MAX_HUD_SCALE;
		mobHealthButton.setMessage(Component.translatable(
				config.mobHealthEnabled ? "papouhud.config.on" : "papouhud.config.off"));
		heldLightButton.setMessage(Component.translatable(
				config.heldLightEnabled ? "papouhud.config.on" : "papouhud.config.off"));
		for (int i = 0; i < toggleButtons.length; i++) {
			String on = i == ZOOM_ROW ? "papouhud.config.enabled" : "papouhud.config.on";
			String off = i == ZOOM_ROW ? "papouhud.config.disabled" : "papouhud.config.off";
			toggleButtons[i].setMessage(Component.translatable(isEnabled(i) ? on : off));
		}
		for (int i = 0; i < keyButtons.length; i++) {
			Component label;
			if (listening == i) {
				label = Component.translatable("papouhud.config.press");
			} else if (getKey(i) == PapouConfig.NO_KEY) {
				label = Component.translatable("papouhud.config.none");
			} else {
				label = InputConstants.Type.KEYBOARD.getOrCreate(getKey(i)).getDisplayName();
			}
			keyButtons[i].setMessage(label);
		}
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (listening >= 0) {
			int key = event.key();
			if (key == InputConstants.KEY_DELETE || key == InputConstants.KEY_BACKSPACE) {
				setKey(listening, PapouConfig.NO_KEY);
				config.save();
			} else if (key != InputConstants.KEY_ESCAPE) {
				setKey(listening, key);
				config.save();
			}
			listening = -1;
			refreshLabels();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);

		int cx = this.width / 2;
		int top = top();

		graphics.centeredText(this.font, this.title, cx, top - 36, 0xFFFFFFFF);
		graphics.text(this.font, Component.translatable("papouhud.config.column_show"), cx - 20, top - 14, 0xFFAAAAAA, true);
		graphics.text(this.font, Component.translatable("papouhud.config.column_key"), cx + 65, top - 14, 0xFFAAAAAA, true);

		for (int i = 0; i < elementKeys.length; i++) {
			graphics.text(this.font, Component.translatable(elementKeys[i]),
					cx - 160, top + i * rowHeight() + 6, 0xFFFFFFFF, true);
		}

		int sizeY = top + elementKeys.length * rowHeight();
		graphics.text(this.font, Component.translatable("papouhud.config.size"), cx - 160, sizeY + 6, 0xFFFFFFFF, true);
		graphics.centeredText(this.font, Component.literal(config.hudScale + "%"), cx + 20, sizeY + 6, 0xFFFFFFFF);
		graphics.text(this.font, Component.translatable("papouhud.config.mob_health"), cx - 160,
				sizeY + rowHeight() + 6, 0xFFFFFFFF, true);
		graphics.text(this.font, Component.translatable("papouhud.config.held_light"), cx - 160,
				sizeY + 2 * rowHeight() + 6, 0xFFFFFFFF, true);

		// Il suggerimento sotto Fatto, solo se c'e' posto.
		int hintY = top + rows() * rowHeight() + 38;
		if (hintY + this.font.lineHeight <= this.height) {
			graphics.centeredText(this.font, Component.translatable("papouhud.config.hint"), cx, hintY, 0xFF888888);
		}
	}

	@Override
	public void onClose() {
		config.save();
		this.minecraft.gui.setScreen(parent);
	}
}
