package com.yushifishish.waterfall.network;

import com.yushifishish.waterfall.Waterfall;
import com.yushifishish.waterfall.material.SkinTagLimits;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.UUID;

public record SkinTagsS2CPayload(UUID player, int width, int height, int skinHash, boolean reset, int index,
								 int total, int[] pixels, byte[] roles) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<SkinTagsS2CPayload> TYPE =
			new CustomPacketPayload.Type<>(Waterfall.id("skin_tags_s2c"));

	public static final StreamCodec<RegistryFriendlyByteBuf, SkinTagsS2CPayload> CODEC =
			StreamCodec.of(SkinTagsS2CPayload::encode, SkinTagsS2CPayload::decode);

	private static void encode(RegistryFriendlyByteBuf buffer, SkinTagsS2CPayload payload) {
		buffer.writeUUID(payload.player);
		buffer.writeInt(payload.width);
		buffer.writeInt(payload.height);
		buffer.writeInt(payload.skinHash);
		buffer.writeBoolean(payload.reset);
		buffer.writeInt(payload.index);
		buffer.writeInt(payload.total);
		buffer.writeVarInt(payload.pixels.length);
		for (int i = 0; i < payload.pixels.length; i++) {
			buffer.writeVarInt(payload.pixels[i]);
			buffer.writeByte(payload.roles[i]);
		}
	}

	private static SkinTagsS2CPayload decode(RegistryFriendlyByteBuf buffer) {
		UUID player = buffer.readUUID();
		int width = buffer.readInt();
		int height = buffer.readInt();
		int skinHash = buffer.readInt();
		boolean reset = buffer.readBoolean();
		int index = buffer.readInt();
		int total = buffer.readInt();
		int length = buffer.readVarInt();
		if (length < 0 || length > SkinTagLimits.CHUNK_SIZE) {
			throw new IllegalArgumentException("Invalid skin tag chunk length " + length);
		}
		int[] pixels = new int[length];
		byte[] roles = new byte[length];
		for (int i = 0; i < length; i++) {
			pixels[i] = buffer.readVarInt();
			roles[i] = buffer.readByte();
		}
		return new SkinTagsS2CPayload(player, width, height, skinHash, reset, index, total, pixels, roles);
	}

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}

