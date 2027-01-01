package com.yushifishish.waterfall.material;

public final class SkinTagLimits {
	public static final int CHUNK_SIZE = 256;
	public static final int MAX_ENTRIES = 4096;
	public static final int MAX_CHUNKS = (MAX_ENTRIES + CHUNK_SIZE - 1) / CHUNK_SIZE;
	public static final int MAX_DIMENSION = 1024;

	private SkinTagLimits() {
	}
}

