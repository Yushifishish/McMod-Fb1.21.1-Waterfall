package com.yushifishish.waterfall.client.skin;

import com.mojang.blaze3d.platform.NativeImage;
import com.yushifishish.waterfall.body.BodyPart;
import com.yushifishish.waterfall.material.SkinTagLimits;
import net.minecraft.client.resources.PlayerSkin;
import com.yushifishish.waterfall.material.StainKind;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Maps every occupied skin texel to a body part, an allowed/forbidden flag and
 * an automatically inferred material. Only the narrowest torso/leg junction is
 * kept from showing flesh; it still gets wet, but clothing there reveals white
 * instead of the detected skin tone. Stains use the separate dirt role.
 * Pixels outside the standard UV layout for the current skin model are
 * ignored, including anything hidden in unused texture areas.
 */
public final class SkinClassification {
	public static final byte NONE = 0;
	public static final byte CLOTHES = 1;
	public static final byte HAIR = 2;
	public static final byte SKIN = 3;
	public static final byte EXCLUDED = 4;

	private static final int[][] HAIR_SEED_RECTS = {
			{8, 0, 8, 8}, {0, 8, 8, 8}, {16, 8, 8, 8}, {24, 8, 8, 8},
			{40, 0, 8, 8}, {48, 0, 8, 8}, {32, 8, 8, 8}, {40, 8, 8, 8},
			{48, 8, 8, 8}, {56, 8, 8, 8}
	};
	private static final int[][] SKIN_SEED_RECTS = {{9, 12, 6, 4}};
	private static final int[][] TORSO_SEED_RECTS = {
			{20, 16, 8, 4}, {28, 16, 8, 4}, {16, 20, 4, 12}, {20, 20, 8, 12},
			{28, 20, 4, 12}, {32, 20, 8, 12},
			{20, 32, 8, 4}, {28, 32, 8, 4}, {16, 36, 4, 12}, {20, 36, 8, 12},
			{28, 36, 4, 12}, {32, 36, 8, 12}
	};

	public final int width;
	public final int height;
	public final int factor;
	public final boolean legacy;
	public final int skinHash;
	public final int skinColor;
	public final byte[] autoRole;
	public final byte[] partMask;
	public final boolean[] allowed;
	public final boolean[] opaque;

	private SkinClassification(int width, int height, int factor, boolean legacy, int skinHash,
							   int skinColor, byte[] autoRole, byte[] partMask, boolean[] allowed,
							   boolean[] opaque) {
		this.width = width;
		this.height = height;
		this.factor = factor;
		this.legacy = legacy;
		this.skinHash = skinHash;
		this.skinColor = skinColor;
		this.autoRole = autoRole;
		this.partMask = partMask;
		this.allowed = allowed;
		this.opaque = opaque;
	}

	public static SkinClassification create(NativeImage image, PlayerSkin.Model model) {
		int width = image.getWidth();
		int height = image.getHeight();
		if (width < 64 || width > SkinTagLimits.MAX_DIMENSION || width % 64 != 0) {
			return null;
		}
		int factor = width / 64;
		boolean legacy = height == 32 * factor;
		if (!legacy && height != 64 * factor) {
			return null;
		}
		boolean slim = !legacy && model == PlayerSkin.Model.SLIM;
		int cells = width * height;
		byte[] autoRole = new byte[cells];
		byte[] partMask = new byte[cells];
		boolean[] allowed = new boolean[cells];
		boolean[] opaque = new boolean[cells];
		Arrays.fill(allowed, true);

		int hash = 0x811C9DC5;
		hash = (hash ^ width) * 0x01000193;
		hash = (hash ^ height) * 0x01000193;
		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				int color = image.getPixelRGBA(x, y);
				opaque[y * width + x] = (color >>> 24) != 0;
				hash = (hash ^ color) * 0x01000193;
			}
		}

		int head = BodyPart.HEAD.bit();
		int torso = BodyPart.TORSO.bit();
		int leftArm = BodyPart.LEFT_ARM.bit();
		int rightArm = BodyPart.RIGHT_ARM.bit();
		int leftLeg = BodyPart.LEFT_LEG.bit();
		int rightLeg = BodyPart.RIGHT_LEG.bit();

		// Head base. The front face is allowed to get wet; the rest of the head
		// is treated as hair by default. The face and all hair remain editable.
		fill(autoRole, partMask, allowed, width, factor, 8, 0, 8, 8, HAIR, head, true);
		fill(autoRole, partMask, allowed, width, factor, 16, 0, 8, 8, HAIR, head, true);
		fill(autoRole, partMask, allowed, width, factor, 0, 8, 8, 8, HAIR, head, true);
		fill(autoRole, partMask, allowed, width, factor, 8, 8, 8, 8, SKIN, head, true);
		fill(autoRole, partMask, allowed, width, factor, 16, 8, 8, 8, HAIR, head, true);
		fill(autoRole, partMask, allowed, width, factor, 24, 8, 8, 8, HAIR, head, true);

		// Hat / hair outer layer.
		fill(autoRole, partMask, allowed, width, factor, 40, 0, 8, 8, HAIR, head, true);
		fill(autoRole, partMask, allowed, width, factor, 48, 0, 8, 8, HAIR, head, true);
		fill(autoRole, partMask, allowed, width, factor, 32, 8, 8, 8, HAIR, head, true);
		fill(autoRole, partMask, allowed, width, factor, 40, 8, 8, 8, HAIR, head, true);
		fill(autoRole, partMask, allowed, width, factor, 48, 8, 8, 8, HAIR, head, true);
		fill(autoRole, partMask, allowed, width, factor, 56, 8, 8, 8, HAIR, head, true);

		// Torso base and outer layer.
		fill(autoRole, partMask, allowed, width, factor, 20, 16, 8, 4, CLOTHES, torso, true);
		fill(autoRole, partMask, allowed, width, factor, 28, 16, 8, 4, CLOTHES, torso, true);
		fill(autoRole, partMask, allowed, width, factor, 16, 20, 4, 12, CLOTHES, torso, true);
		fill(autoRole, partMask, allowed, width, factor, 20, 20, 8, 12, CLOTHES, torso, true);
		fill(autoRole, partMask, allowed, width, factor, 28, 20, 4, 12, CLOTHES, torso, true);
		fill(autoRole, partMask, allowed, width, factor, 32, 20, 8, 12, CLOTHES, torso, true);

		if (!legacy) {
			fill(autoRole, partMask, allowed, width, factor, 20, 32, 8, 4, CLOTHES, torso, true);
			fill(autoRole, partMask, allowed, width, factor, 28, 32, 8, 4, CLOTHES, torso, true);
			fill(autoRole, partMask, allowed, width, factor, 16, 36, 4, 12, CLOTHES, torso, true);
			fill(autoRole, partMask, allowed, width, factor, 20, 36, 8, 12, CLOTHES, torso, true);
			fill(autoRole, partMask, allowed, width, factor, 28, 36, 4, 12, CLOTHES, torso, true);
			fill(autoRole, partMask, allowed, width, factor, 32, 36, 8, 12, CLOTHES, torso, true);
		}

		// Right arm / right leg base.
		fill(autoRole, partMask, allowed, width, factor, 44, 16, 4, 4, CLOTHES, rightArm, true);
		fill(autoRole, partMask, allowed, width, factor, 48, 16, 4, 4, CLOTHES, rightArm, true);
		fill(autoRole, partMask, allowed, width, factor, 40, 20, 4, 12, CLOTHES, rightArm, true);
		fill(autoRole, partMask, allowed, width, factor, 44, 20, 4, 12, CLOTHES, rightArm, true);
		fill(autoRole, partMask, allowed, width, factor, 48, 20, 4, 12, CLOTHES, rightArm, true);
		fill(autoRole, partMask, allowed, width, factor, 52, 20, 4, 12, CLOTHES, rightArm, true);
		fill(autoRole, partMask, allowed, width, factor, 4, 16, 4, 4, CLOTHES, rightLeg, true);
		fill(autoRole, partMask, allowed, width, factor, 8, 16, 4, 4, CLOTHES, rightLeg, true);
		fill(autoRole, partMask, allowed, width, factor, 0, 20, 4, 12, CLOTHES, rightLeg, true);
		fill(autoRole, partMask, allowed, width, factor, 4, 20, 4, 12, CLOTHES, rightLeg, true);
		fill(autoRole, partMask, allowed, width, factor, 8, 20, 4, 12, CLOTHES, rightLeg, true);
		fill(autoRole, partMask, allowed, width, factor, 12, 20, 4, 12, CLOTHES, rightLeg, true);

		if (!legacy) {
			// Right sleeves and trousers.
			fill(autoRole, partMask, allowed, width, factor, 44, 32, 4, 4, CLOTHES, rightArm, true);
			fill(autoRole, partMask, allowed, width, factor, 48, 32, 4, 4, CLOTHES, rightArm, true);
			fill(autoRole, partMask, allowed, width, factor, 40, 36, 4, 12, CLOTHES, rightArm, true);
			fill(autoRole, partMask, allowed, width, factor, 44, 36, 4, 12, CLOTHES, rightArm, true);
			fill(autoRole, partMask, allowed, width, factor, 48, 36, 4, 12, CLOTHES, rightArm, true);
			fill(autoRole, partMask, allowed, width, factor, 52, 36, 4, 12, CLOTHES, rightArm, true);
			fill(autoRole, partMask, allowed, width, factor, 4, 32, 4, 4, CLOTHES, rightLeg, true);
			fill(autoRole, partMask, allowed, width, factor, 8, 32, 4, 4, CLOTHES, rightLeg, true);
			fill(autoRole, partMask, allowed, width, factor, 0, 36, 4, 12, CLOTHES, rightLeg, true);
			fill(autoRole, partMask, allowed, width, factor, 4, 36, 4, 12, CLOTHES, rightLeg, true);
			fill(autoRole, partMask, allowed, width, factor, 8, 36, 4, 12, CLOTHES, rightLeg, true);
			fill(autoRole, partMask, allowed, width, factor, 12, 36, 4, 12, CLOTHES, rightLeg, true);

			// Left arm / left leg base.
			fill(autoRole, partMask, allowed, width, factor, 36, 48, 4, 4, CLOTHES, leftArm, true);
			fill(autoRole, partMask, allowed, width, factor, 40, 48, 4, 4, CLOTHES, leftArm, true);
			fill(autoRole, partMask, allowed, width, factor, 32, 52, 4, 12, CLOTHES, leftArm, true);
			fill(autoRole, partMask, allowed, width, factor, 36, 52, 4, 12, CLOTHES, leftArm, true);
			fill(autoRole, partMask, allowed, width, factor, 40, 52, 4, 12, CLOTHES, leftArm, true);
			fill(autoRole, partMask, allowed, width, factor, 44, 52, 4, 12, CLOTHES, leftArm, true);
			fill(autoRole, partMask, allowed, width, factor, 20, 48, 4, 4, CLOTHES, leftLeg, true);
			fill(autoRole, partMask, allowed, width, factor, 24, 48, 4, 4, CLOTHES, leftLeg, true);
			fill(autoRole, partMask, allowed, width, factor, 16, 52, 4, 12, CLOTHES, leftLeg, true);
			fill(autoRole, partMask, allowed, width, factor, 20, 52, 4, 12, CLOTHES, leftLeg, true);
			fill(autoRole, partMask, allowed, width, factor, 24, 52, 4, 12, CLOTHES, leftLeg, true);
			fill(autoRole, partMask, allowed, width, factor, 28, 52, 4, 12, CLOTHES, leftLeg, true);

			// Left sleeves and trousers.
			fill(autoRole, partMask, allowed, width, factor, 52, 48, 4, 4, CLOTHES, leftArm, true);
			fill(autoRole, partMask, allowed, width, factor, 56, 48, 4, 4, CLOTHES, leftArm, true);
			fill(autoRole, partMask, allowed, width, factor, 48, 52, 4, 12, CLOTHES, leftArm, true);
			fill(autoRole, partMask, allowed, width, factor, 52, 52, 4, 12, CLOTHES, leftArm, true);
			fill(autoRole, partMask, allowed, width, factor, 56, 52, 4, 12, CLOTHES, leftArm, true);
			fill(autoRole, partMask, allowed, width, factor, 60, 52, 4, 12, CLOTHES, leftArm, true);
			fill(autoRole, partMask, allowed, width, factor, 4, 48, 4, 4, CLOTHES, leftLeg, true);
			fill(autoRole, partMask, allowed, width, factor, 8, 48, 4, 4, CLOTHES, leftLeg, true);
			fill(autoRole, partMask, allowed, width, factor, 0, 52, 4, 12, CLOTHES, leftLeg, true);
			fill(autoRole, partMask, allowed, width, factor, 4, 52, 4, 12, CLOTHES, leftLeg, true);
			fill(autoRole, partMask, allowed, width, factor, 8, 52, 4, 12, CLOTHES, leftLeg, true);
			fill(autoRole, partMask, allowed, width, factor, 12, 52, 4, 12, CLOTHES, leftLeg, true);
		} else {
			// Legacy skins reuse the right-limb texture for the mirrored left limb.
			for (int i = 0; i < cells; i++) {
				int mask = partMask[i] & 0xFF;
				if ((mask & rightArm) != 0) {
					partMask[i] = (byte) (mask | leftArm);
				} else if ((mask & rightLeg) != 0) {
					partMask[i] = (byte) (mask | leftLeg);
				}
			}
		}

		// The torso/leg junction is the only area that must avoid flesh tone.
		// Only the top/bottom caps and one-texel seam remain protected.
		protect(allowed, width, factor, 28, 16, 8, 4); // torso bottom
		protect(allowed, width, factor, 16, 31, 4, 1);
		protect(allowed, width, factor, 20, 31, 8, 1);
		protect(allowed, width, factor, 28, 31, 4, 1);
		protect(allowed, width, factor, 32, 31, 8, 1);
		protect(allowed, width, factor, 4, 16, 4, 4); // right leg top
		protect(allowed, width, factor, 0, 20, 16, 1);
		if (!legacy) {
			protect(allowed, width, factor, 20, 48, 4, 4); // left leg top
			protect(allowed, width, factor, 16, 52, 16, 1);
			protect(allowed, width, factor, 28, 32, 8, 4); // outer torso bottom
			protect(allowed, width, factor, 16, 47, 4, 1);
			protect(allowed, width, factor, 20, 47, 8, 1);
			protect(allowed, width, factor, 28, 47, 4, 1);
			protect(allowed, width, factor, 32, 47, 8, 1);
			protect(allowed, width, factor, 4, 32, 4, 4); // outer right leg top
			protect(allowed, width, factor, 0, 36, 16, 1);
			protect(allowed, width, factor, 4, 48, 4, 4); // outer left leg top
			protect(allowed, width, factor, 0, 52, 16, 1);
		}

		if (slim) {
			// The extra classic-arm columns are not used by the slim AABB.
			clearParts(autoRole, partMask, width, factor, 50, 16, 2, 4);
			clearParts(autoRole, partMask, width, factor, 54, 20, 2, 12);
			clearParts(autoRole, partMask, width, factor, 50, 32, 2, 4);
			clearParts(autoRole, partMask, width, factor, 54, 36, 2, 12);
			clearParts(autoRole, partMask, width, factor, 42, 48, 2, 4);
			clearParts(autoRole, partMask, width, factor, 46, 52, 2, 12);
			clearParts(autoRole, partMask, width, factor, 58, 48, 2, 4);
			clearParts(autoRole, partMask, width, factor, 62, 52, 2, 12);
		}

		for (int i = 0; i < cells; i++) {
			if (partMask[i] == 0) {
				allowed[i] = false;
			}
			if (!opaque[i]) {
				autoRole[i] = NONE;
			}
		}

		// Automatic materials use palettes sampled from this skin itself:
		// lower-face colours for skin, head-side/hat colours for hair and
		// torso colours for clothing. No fixed flesh colour is assumed.
		// Nearby palette entries are found by small k-means clusters so shaded
		// areas and multi-coloured outfits are handled better than one median.
		Palette skinPalette = buildPalette(collectColors(image, width, factor, opaque, partMask,
				SKIN_SEED_RECTS, true), 3);
		Palette hairPalette = buildPalette(collectColors(image, width, factor, opaque, partMask,
				HAIR_SEED_RECTS, false), 3);
		Palette clothesPalette = buildPalette(collectColors(image, width, factor, opaque, partMask,
				TORSO_SEED_RECTS, false), 4);
		int[] fallback = faceReference(image, factor);
		int skinColor = skinPalette.isEmpty()
				? (fallback == null ? 0xE0AC69 : packRgb(fallback[0], fallback[1], fallback[2]))
				: skinPalette.dominantColor();

		for (int i = 0; i < cells; i++) {
			if (!opaque[i] || partMask[i] == 0) {
				continue;
			}
			int x = i % width;
			int y = i / width;
			int mask = partMask[i] & 0xFF;
			int color = image.getPixelRGBA(x, y);
			int red = color & 0xFF;
			int green = (color >>> 8) & 0xFF;
			int blue = (color >>> 16) & 0xFF;
			float skinDistance = skinPalette.distanceSquared(red, green, blue);
			float hairDistance = hairPalette.distanceSquared(red, green, blue);
			float clothesDistance = clothesPalette.distanceSquared(red, green, blue);

			if ((mask & head) != 0) {
				if (isFaceFront(x, y, factor)) {
					if (y < 11 * factor && !hairPalette.isEmpty()) {
						autoRole[i] = hairDistance < skinDistance * 1.1F ? HAIR : SKIN;
					} else {
						autoRole[i] = SKIN;
					}
				} else if (skinPalette.isEmpty() || hairPalette.isEmpty()) {
					autoRole[i] = HAIR;
				} else {
					autoRole[i] = skinDistance * 0.8F < hairDistance ? SKIN : HAIR;
				}
			} else if ((mask & torso) != 0) {
				if (clothesPalette.isEmpty()) {
					autoRole[i] = CLOTHES;
				} else {
					boolean useSkin = !skinPalette.isEmpty()
							&& skinDistance * 0.75F < clothesDistance
							&& (hairPalette.isEmpty() || skinDistance < hairDistance);
					boolean useHair = !hairPalette.isEmpty()
							&& hairDistance * 0.85F < clothesDistance
							&& (skinPalette.isEmpty() || hairDistance < skinDistance);
					autoRole[i] = useSkin ? SKIN : (useHair ? HAIR : CLOTHES);
				}
			} else if ((mask & BodyPart.LIMB_MASK) != 0) {
				if (clothesPalette.isEmpty()) {
					autoRole[i] = CLOTHES;
				} else {
					boolean outer = isOuterLimb(x, y, factor);
					float skinScore = skinPalette.isEmpty() ? Float.POSITIVE_INFINITY
							: skinDistance * (outer ? 1.1F : 1.0F);
					float hairScore = hairPalette.isEmpty() ? Float.POSITIVE_INFINITY
							: hairDistance * (outer ? 1.0F : 1.05F);
					float clothesScore = clothesDistance * (outer ? 0.85F : 0.95F);
					if (skinScore <= hairScore && skinScore <= clothesScore) {
						autoRole[i] = SKIN;
					} else if (hairScore <= clothesScore) {
						autoRole[i] = HAIR;
					} else {
						autoRole[i] = CLOTHES;
					}
				}
			} else {
				autoRole[i] = CLOTHES;
			}
		}

		return new SkinClassification(width, height, factor, legacy, hash, skinColor,
				autoRole, partMask, allowed, opaque);
	}

	private static void fill(byte[] autoRole, byte[] partMask, boolean[] allowed, int width, int factor,
							 int x, int y, int rectWidth, int rectHeight, byte role, int bodyMask,
							 boolean safe) {
		for (int yy = y * factor; yy < (y + rectHeight) * factor; yy++) {
			for (int xx = x * factor; xx < (x + rectWidth) * factor; xx++) {
				int index = yy * width + xx;
				partMask[index] |= (byte) bodyMask;
				autoRole[index] = role;
				if (!safe) {
					allowed[index] = false;
				}
			}
		}
	}

	private static void protect(boolean[] allowed, int width, int factor,
								int x, int y, int rectWidth, int rectHeight) {
		for (int yy = y * factor; yy < (y + rectHeight) * factor; yy++) {
			for (int xx = x * factor; xx < (x + rectWidth) * factor; xx++) {
				allowed[yy * width + xx] = false;
			}
		}
	}

	private static void clearParts(byte[] autoRole, byte[] partMask, int width, int factor,
								   int x, int y, int rectWidth, int rectHeight) {
		for (int yy = y * factor; yy < (y + rectHeight) * factor; yy++) {
			for (int xx = x * factor; xx < (x + rectWidth) * factor; xx++) {
				int index = yy * width + xx;
				partMask[index] = 0;
				autoRole[index] = 0;
			}
		}
	}

	private static int[] faceReference(NativeImage image, int factor) {
		int x0 = 8 * factor;
		int y0 = 8 * factor;
		int x1 = 16 * factor;
		int y1 = 16 * factor;
		int capacity = (x1 - x0) * (y1 - y0);
		int[] reds = new int[capacity];
		int[] greens = new int[capacity];
		int[] blues = new int[capacity];
		int count = 0;
		for (int y = y0; y < y1; y++) {
			for (int x = x0; x < x1; x++) {
				int color = image.getPixelRGBA(x, y);
				if ((color >>> 24) < 128) {
					continue;
				}
				int red = color & 0xFF;
				int green = (color >>> 8) & 0xFF;
				int blue = (color >>> 16) & 0xFF;
				int luminance = (red * 299 + green * 587 + blue * 114) / 1000;
				if (luminance < 16) {
					continue;
				}
				reds[count] = red;
				greens[count] = green;
				blues[count] = blue;
				count++;
			}
		}
		if (count < 8) {
			return null;
		}
		Arrays.sort(reds, 0, count);
		Arrays.sort(greens, 0, count);
		Arrays.sort(blues, 0, count);
		int middle = count / 2;
		return new int[]{reds[middle], greens[middle], blues[middle]};
	}

	private static boolean isFaceFront(int x, int y, int factor) {
		return x >= 8 * factor && x < 16 * factor && y >= 8 * factor && y < 16 * factor;
	}

	private static boolean isOuterLimb(int x, int y, int factor) {
		boolean rightOuter = y >= 32 * factor && y < 48 * factor
				&& (x < 16 * factor || (x >= 40 * factor && x < 56 * factor));
		boolean leftOuter = y >= 48 * factor && y < 64 * factor
				&& (x < 16 * factor || (x >= 48 * factor && x < 64 * factor));
		return rightOuter || leftOuter;
	}

	private static int packRgb(int red, int green, int blue) {
		return red << 16 | green << 8 | blue;
	}

	private static int luminance(int rgb) {
		int red = (rgb >>> 16) & 0xFF;
		int green = (rgb >>> 8) & 0xFF;
		int blue = rgb & 0xFF;
		return (red * 299 + green * 587 + blue * 114) / 1000;
	}

	private static List<Integer> collectColors(NativeImage image, int width, int factor,
											   boolean[] opaque, byte[] partMask, int[][] rects,
											   boolean filterDark) {
		List<Integer> colors = new ArrayList<>();
		for (int[] rect : rects) {
			int x0 = rect[0] * factor;
			int y0 = rect[1] * factor;
			int x1 = (rect[0] + rect[2]) * factor;
			int y1 = (rect[1] + rect[3]) * factor;
			for (int y = y0; y < y1; y++) {
				for (int x = x0; x < x1; x++) {
					int index = y * width + x;
					if (!opaque[index] || partMask[index] == 0) {
						continue;
					}
					int color = image.getPixelRGBA(x, y);
					int red = color & 0xFF;
					int green = (color >>> 8) & 0xFF;
					int blue = (color >>> 16) & 0xFF;
					int rgb = packRgb(red, green, blue);
					if (filterDark && luminance(rgb) < 20) {
						continue;
					}
					colors.add(rgb);
				}
			}
		}
		return colors;
	}

	private static Palette buildPalette(List<Integer> colors, int requestedK) {
		if (colors.isEmpty()) {
			return new Palette(new int[0], new int[0]);
		}
		int k = Math.min(requestedK, Math.max(1, colors.size() / 4));
		List<Integer> sorted = new ArrayList<>(colors);
		sorted.sort(Comparator.comparingInt(SkinClassification::luminance));
		int[] centers = new int[k];
		for (int i = 0; i < k; i++) {
			int index = (int) (((long) (2 * i + 1) * colors.size()) / (2L * k));
			centers[i] = sorted.get(Math.min(colors.size() - 1, index));
		}
		for (int iteration = 0; iteration < 10; iteration++) {
			long[] sumRed = new long[k];
			long[] sumGreen = new long[k];
			long[] sumBlue = new long[k];
			int[] counts = new int[k];
			for (int rgb : colors) {
				int red = (rgb >>> 16) & 0xFF;
				int green = (rgb >>> 8) & 0xFF;
				int blue = rgb & 0xFF;
				int best = 0;
				float bestDistance = Float.MAX_VALUE;
				for (int i = 0; i < k; i++) {
					int center = centers[i];
					int dr = red - ((center >>> 16) & 0xFF);
					int dg = green - ((center >>> 8) & 0xFF);
					int db = blue - (center & 0xFF);
					float distance = dr * dr + dg * dg + db * db;
					if (distance < bestDistance) {
						bestDistance = distance;
						best = i;
					}
				}
				counts[best]++;
				sumRed[best] += red;
				sumGreen[best] += green;
				sumBlue[best] += blue;
			}
			boolean changed = false;
			for (int i = 0; i < k; i++) {
				if (counts[i] == 0) {
					continue;
				}
				int center = packRgb(
						Math.round((float) sumRed[i] / counts[i]),
						Math.round((float) sumGreen[i] / counts[i]),
						Math.round((float) sumBlue[i] / counts[i]));
				if (center != centers[i]) {
					centers[i] = center;
					changed = true;
				}
			}
			if (!changed) {
				break;
			}
		}
		int[] counts = new int[k];
		for (int rgb : colors) {
			int red = (rgb >>> 16) & 0xFF;
			int green = (rgb >>> 8) & 0xFF;
			int blue = rgb & 0xFF;
			int best = 0;
			float bestDistance = Float.MAX_VALUE;
			for (int i = 0; i < k; i++) {
				int center = centers[i];
				int dr = red - ((center >>> 16) & 0xFF);
				int dg = green - ((center >>> 8) & 0xFF);
				int db = blue - (center & 0xFF);
				float distance = dr * dr + dg * dg + db * db;
				if (distance < bestDistance) {
					bestDistance = distance;
					best = i;
				}
			}
			counts[best]++;
		}
		return new Palette(centers, counts);
	}

	private static final class Palette {
		final int[] centers;
		final int[] counts;

		Palette(int[] centers, int[] counts) {
			this.centers = centers;
			this.counts = counts;
		}

		boolean isEmpty() {
			return this.centers.length == 0;
		}

		float distanceSquared(int red, int green, int blue) {
			if (this.centers.length == 0) {
				return 1.0E30F;
			}
			float best = Float.MAX_VALUE;
			for (int center : this.centers) {
				int dr = red - ((center >>> 16) & 0xFF);
				int dg = green - ((center >>> 8) & 0xFF);
				int db = blue - (center & 0xFF);
				best = Math.min(best, dr * dr + dg * dg + db * db);
			}
			return best;
		}

		int dominantColor() {
			if (this.centers.length == 0) {
				return 0;
			}
			int best = 0;
			for (int i = 1; i < this.centers.length; i++) {
				if (this.counts[i] > this.counts[best]) {
					best = i;
				}
			}
			return this.centers[best];
		}
	}

	public byte effectiveRole(int index, Map<Integer, Byte> overrides) {
		if (index < 0 || index >= this.autoRole.length || !this.opaque[index]
				|| this.partMask[index] == 0) {
			return NONE;
		}
		Byte override = overrides == null ? null : overrides.get(index);
		int role = override == null ? this.autoRole[index] : override;
		if (role < CLOTHES || role > EXCLUDED) {
			return NONE;
		}
		return (byte) role;
	}

	/**
	 * Pixels in the remaining torso/leg safety seam still receive wetness and
	 * clothing reveals, but clothing must show white rather than flesh there.
	 * Invalid/transparent pixels are not part of this seam.
	 */
	public boolean whiteOnly(int index) {
		return index >= 0 && index < this.allowed.length
				&& !this.allowed[index] && this.opaque[index]
				&& this.partMask[index] != 0;
	}

	public float wetnessFor(int index, byte[] levels) {
		if (index < 0 || index >= this.partMask.length || levels == null || levels.length != BodyPart.COUNT) {
			return 0.0F;
		}
		int mask = this.partMask[index] & 0xFF;
		if (mask == 0) {
			return 0.0F;
		}
		float result = 0.0F;
		for (BodyPart part : BodyPart.values()) {
			if ((mask & part.bit()) != 0) {
				result = Math.max(result, (levels[part.index()] & 0xFF) / 255.0F);
			}
		}
		return result;
	}

	/**
	 * Role used by stains. The wetness safety mask is intentionally ignored:
	 * stains are allowed on every body part. Manual EXCLUDED pixels and
	 * transparent pixels remain excluded.
	 */
	public byte dirtRole(int index, Map<Integer, Byte> overrides) {
		if (index < 0 || index >= this.autoRole.length || !this.opaque[index]) {
			return NONE;
		}
		Byte override = overrides == null ? null : overrides.get(index);
		int role = override == null ? this.autoRole[index] : override;
		if (role < CLOTHES || role > SKIN) {
			return NONE;
		}
		return (byte) role;
	}

	public float dirtFor(int index, byte[] dirtyLevels, StainKind kind) {
		if (index < 0 || index >= this.partMask.length || dirtyLevels == null
				|| dirtyLevels.length != BodyPart.COUNT * StainKind.COUNT) {
			return 0.0F;
		}
		int mask = this.partMask[index] & 0xFF;
		if (mask == 0) {
			return 0.0F;
		}
		float result = 0.0F;
		for (BodyPart part : BodyPart.values()) {
			if ((mask & part.bit()) != 0) {
				result = Math.max(result, (dirtyLevels[kind.indexFor(part)] & 0xFF) / 255.0F);
			}
		}
		return result;
	}

	public boolean paintable(int index) {
		return index >= 0 && index < this.autoRole.length && this.partMask[index] != 0 && this.opaque[index];
	}
}
