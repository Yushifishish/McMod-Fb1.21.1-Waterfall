package com.yushifishish.waterfall.body;

public enum BodyPart {
	HEAD(0),
	TORSO(1),
	LEFT_ARM(2),
	RIGHT_ARM(3),
	LEFT_LEG(4),
	RIGHT_LEG(5);

	public static final int COUNT = 6;
	public static final int LIMB_MASK = 1 << 2 | 1 << 3 | 1 << 4 | 1 << 5;
	public static final int ARM_MASK = 1 << 2 | 1 << 3;
	public static final int LEG_MASK = 1 << 4 | 1 << 5;

	private final int index;

	BodyPart(int index) {
		this.index = index;
	}

	public int index() {
		return this.index;
	}

	public int bit() {
		return 1 << this.index;
	}
}

