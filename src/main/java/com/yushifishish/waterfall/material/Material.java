package com.yushifishish.waterfall.material;

public enum Material {
	AUTO(0),
	CLOTHES(1),
	HAIR(2),
	SKIN(3),
	EXCLUDED(4);

	private final int id;

	Material(int id) {
		this.id = id;
	}

	public int id() {
		return this.id;
	}

	public static Material byId(int id) {
		for (Material material : values()) {
			if (material.id == id) {
				return material;
			}
		}
		return AUTO;
	}
}

