package com.yushifishish.waterfall.material;

import com.yushifishish.waterfall.body.BodyPart;

public enum StainKind {
	DUST(0),
	MUD(1),
	SAND(2);

	public static final int COUNT = 3;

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
}

