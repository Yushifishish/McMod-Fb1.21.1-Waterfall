package com.yushifishish.waterfall.server;

import com.yushifishish.waterfall.body.BodyPart;
import com.yushifishish.waterfall.body.PlayerBodyBoxes;
import com.yushifishish.waterfall.material.BlockStainCategory;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class BlockContact {
	private BlockContact() {
	}

	/**
	 * Returns a bitmask of {@link BlockStainCategory} values for each body part.
	 * Contact deliberately uses the block's visible outline shape rather than
	 * its collision shape: redstone dust, plants and signs have a visible shape
	 * and can therefore take part in the stain rules.
	 */
	public static int[] scan(ServerLevel level, ServerPlayer player) {
		AABB[] parts = PlayerBodyBoxes.parts(player);
		int[] result = new int[BodyPart.COUNT];
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int part = 0; part < result.length; part++) {
			AABB contact = parts[part].inflate(0.02);
			int minX = Mth.floor(contact.minX);
			int maxX = Mth.floor(contact.maxX - 1.0E-7);
			int minY = Mth.floor(contact.minY);
			int maxY = Mth.floor(contact.maxY - 1.0E-7);
			int minZ = Mth.floor(contact.minZ);
			int maxZ = Mth.floor(contact.maxZ - 1.0E-7);
			int bits = 0;
			for (int x = minX; x <= maxX; x++) {
				for (int y = minY; y <= maxY; y++) {
					for (int z = minZ; z <= maxZ; z++) {
						pos.set(x, y, z);
						BlockState state = level.getBlockState(pos);
						VoxelShape shape = state.getShape(level, pos);
						if (shape.isEmpty()) {
							continue;
						}
						boolean touching = false;
						for (AABB box : shape.toAabbs()) {
							if (contact.intersects(box.move(x, y, z))) {
								touching = true;
								break;
							}
						}
						if (touching) {
							bits |= BlockStainRegistry.get(state).bit();
						}
					}
				}
			}
			result[part] = bits;
		}
		return result;
	}
}

