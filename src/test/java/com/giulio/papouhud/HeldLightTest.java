package com.giulio.papouhud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LightChunk;
import net.minecraft.world.level.chunk.LightChunkGetter;
import net.minecraft.world.level.lighting.BlockLightEngine;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The torch light without a game window: the mixin on BlockLightEngine adds the light of a torch in hand,
 * but only for the client's engine (here, the one HeldLight is told about), never for the server's.
 * The block by block checks in a real world are in the client game test (ScreenshotGameTest.heldLight).
 */
class HeldLightTest {
	private static final LightChunkGetter NO_CHUNKS = new LightChunkGetter() {
		@Override
		public LightChunk getChunkForLighting(int x, int z) {
			return null;
		}

		@Override
		public BlockGetter getLevel() {
			return null;
		}
	};

	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@AfterEach
	void reset() throws ReflectiveOperationException {
		set("clientEngine", null);
		set("sources", new Long2IntOpenHashMap());
	}

	@Test
	void torchInHandLightsOnlyTheClientEngine() throws ReflectiveOperationException {
		BlockLightEngine client = new BlockLightEngine(NO_CHUNKS);
		BlockLightEngine server = new BlockLightEngine(NO_CHUNKS);
		BlockPos eyes = new BlockPos(48, -59, -2);
		Long2IntOpenHashMap sources = new Long2IntOpenHashMap();
		sources.put(eyes.asLong(), 14);
		set("clientEngine", client);
		set("sources", sources);

		BlockState air = Blocks.AIR.defaultBlockState();
		assertEquals(14, emission(client, eyes, air));
		assertEquals(0, emission(client, eyes.above(), air), "only the source block emits");
		assertEquals(0, emission(server, eyes, air), "the server's engine never gets the torch in hand");
		set("clientEngine", null);
		assertEquals(0, emission(client, eyes, air), "no world loaded: no torch light");
	}

	/** The mixin on ClientPacketListener (server light arriving) applies too: its handler is in the class. */
	@Test
	void serverLightHookApplies() throws ClassNotFoundException {
		Class<?> listener = Class.forName("net.minecraft.client.multiplayer.ClientPacketListener", false,
				HeldLightTest.class.getClassLoader());
		assertTrue(Arrays.stream(listener.getDeclaredMethods()).anyMatch(m -> m.getName().contains("papouhud$serverLight")));
	}

	/**
	 * BlockLightEngine.getEmission, which the mixin changes. Vanilla gives a placed light block's light only in
	 * sections where light is on, which these empty engines never have: so here only the torch in hand shows.
	 */
	private static int emission(BlockLightEngine engine, BlockPos pos, BlockState state) throws ReflectiveOperationException {
		Method method = BlockLightEngine.class.getDeclaredMethod("getEmission", long.class, BlockState.class);
		method.setAccessible(true);
		return (int) method.invoke(engine, pos.asLong(), state);
	}

	private static void set(String name, Object value) throws ReflectiveOperationException {
		Field field = HeldLight.class.getDeclaredField(name);
		field.setAccessible(true);
		field.set(null, value);
	}
}
