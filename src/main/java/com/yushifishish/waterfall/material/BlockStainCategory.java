package com.yushifishish.waterfall.material;

public enum BlockStainCategory {
	NONE(0),
	DUST(1),
	MUD(2),
	SAND(4),
	SLIME(8),
	CLEANER(16);

	private final int bit;

	BlockStainCategory(int bit) {
		this.bit = bit;
	}

	public int bit() {
		return this.bit;
	}
}
