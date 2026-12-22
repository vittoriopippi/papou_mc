package com.giulio.papouhud;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.junit.jupiter.api.Test;

/** papouhud:hide_hud is one byte, 1 or 0: other servers' plugins write it by hand. */
class HideHudPayloadTest {
	@Test
	void oneByte() {
		for (boolean hidden : new boolean[] {true, false}) {
			RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
			HideHudPayload.CODEC.encode(buf, new HideHudPayload(hidden));
			byte[] bytes = new byte[buf.readableBytes()];
			buf.getBytes(0, bytes);
			assertArrayEquals(new byte[] {(byte) (hidden ? 1 : 0)}, bytes);
			assertEquals(hidden, HideHudPayload.CODEC.decode(buf).hidden());
		}
	}
}
