package com.yushifishish.waterfall.network;

import com.yushifishish.waterfall.Waterfall;
import com.yushifishish.waterfall.body.BodyPart;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.UUID;

public record WetnessSyncPayload(UUID player, byte[] levels) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<WetnessSyncPayload> TYPE =
			new CustomPacketPayload.Type<>(Waterfall.id("wetness_sync"));

	public static final StreamCodec<RegistryFriendlyByteBuf, WetnessSyncPayload> CODEC =
			StreamCodec.of(WetnessSyncPayload::encode, WetnessSyncPayload::decode);

	private static void encode(RegistryFriendlyByteBuf buffer, WetnessSyncPayload payload) {
		buffer.writeUUID(payload.player);
		buffer.writeVarInt(payload.levels.length);
		buffer.writeBytes(payload.levels);
	}

	private static WetnessSyncPayload decode(RegistryFriendlyByteBuf buffer) {
		UUID player = buffer.readUUID();
		int length = buffer.readVarInt();
		if (length != BodyPart.COUNT) {
			throw new IllegalArgumentException("Expected " + BodyPart.COUNT + " wetness levels, got " + length);
		}
		byte[] levels = new byte[length];
		buffer.readBytes(levels);
		return new WetnessSyncPayload(player, levels);
	}

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}

