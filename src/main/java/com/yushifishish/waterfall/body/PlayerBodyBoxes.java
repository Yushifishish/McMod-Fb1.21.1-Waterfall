package com.yushifishish.waterfall.body;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;

/**
 * Approximate player body parts for environmental contact tests. The player's
 * bounding box is only used as a frame; each part gets its own, smaller box.
 * Minecraft does not expose per-pixel collision, so this is deliberately the
 * closest stable approximation that works with vanilla's entity system.
 */
public final class PlayerBodyBoxes {
	private PlayerBodyBoxes() {
	}

	public static AABB[] parts(Entity entity) {
		AABB box = entity.getBoundingBox();
		double width = box.getXsize();
		double depth = Math.min(box.getZsize(), Math.max(0.06, width * 0.25));
		double height = box.getYsize();
		double centerX = (box.minX + box.maxX) * 0.5;
		double centerZ = (box.minZ + box.maxZ) * 0.5;
		double zMin = centerZ - depth * 0.5;
		double zMax = centerZ + depth * 0.5;
		double feet = box.minY;

		AABB[] result = new AABB[BodyPart.COUNT];
		result[BodyPart.HEAD.index()] = part(centerX, feet, height, zMin, zMax,
				width * 0.25, 0.75, 1.0);
		result[BodyPart.TORSO.index()] = part(centerX, feet, height, zMin, zMax,
				width * 0.25, 0.375, 0.75);
		result[BodyPart.LEFT_ARM.index()] = part(centerX + width * 0.375, feet, height, zMin, zMax,
				width * 0.125, 0.375, 0.75);
		result[BodyPart.RIGHT_ARM.index()] = part(centerX - width * 0.375, feet, height, zMin, zMax,
				width * 0.125, 0.375, 0.75);
		result[BodyPart.LEFT_LEG.index()] = part(centerX + width * 0.125, feet, height, zMin, zMax,
				width * 0.125, 0.0, 0.375);
		result[BodyPart.RIGHT_LEG.index()] = part(centerX - width * 0.125, feet, height, zMin, zMax,
				width * 0.125, 0.0, 0.375);
		return result;
	}

	private static AABB part(double centerX, double feet, double height, double zMin, double zMax,
							 double halfWidth, double from, double to) {
		return new AABB(
				centerX - halfWidth, feet + height * from, zMin,
				centerX + halfWidth, feet + height * to, zMax);
	}
}
