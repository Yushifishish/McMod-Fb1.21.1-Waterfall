package com.yushifishish.waterfall.material;

import com.yushifishish.waterfall.body.BodyPart;

public enum StainKind {
	DUST(0),
	MUD(1),
	SAND(2),
	SLIME(3);

	public static final int COUNT = 4;

	private final int index;

	StainKind(int index) {
		this.index = index;
	}

	public int index() {
		return this.index;
	}

	public int indexFor(BodyPart part) {
		return part.index() * COUNT + this.index;
	}

	public int bit() {
		return 1 << this.index;
	}
}
