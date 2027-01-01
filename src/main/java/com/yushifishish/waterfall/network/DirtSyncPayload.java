package com.yushifishish.waterfall.network;

import com.yushifishish.waterfall.Waterfall;
import com.yushifishish.waterfall.body.BodyPart;
import com.yushifishish.waterfall.material.StainKind;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.UUID;

public record DirtSyncPayload(UUID player, byte[] levels) implements CustomPacketPayload {
	public static final int LEVEL_COUNT = BodyPart.COUNT * StainKind.COUNT;

	public static final CustomPacketPayload.Type<DirtSyncPayload> TYPE =
			new CustomPacketPayload.Type<>(Waterfall.id("dirt_sync"));

	public static final StreamCodec<RegistryFriendlyByteBuf, DirtSyncPayload> CODEC =
			StreamCodec.of(DirtSyncPayload::encode, DirtSyncPayload::decode);

	private static void encode(RegistryFriendlyByteBuf buffer, DirtSyncPayload payload) {
		buffer.writeUUID(payload.player);
		buffer.writeVarInt(payload.levels.length);
		buffer.writeBytes(payload.levels);
	}

	private static DirtSyncPayload decode(RegistryFriendlyByteBuf buffer) {
		UUID player = buffer.readUUID();
		int length = buffer.readVarInt();
		if (length != LEVEL_COUNT) {
			throw new IllegalArgumentException("Expected " + LEVEL_COUNT + " dirt levels, got " + length);
		}
		byte[] levels = new byte[length];
		buffer.readBytes(levels);
		return new DirtSyncPayload(player, levels);
	}

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}

