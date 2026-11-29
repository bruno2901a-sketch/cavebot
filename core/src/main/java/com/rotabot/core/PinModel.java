package com.rotabot.core;

/** A route pin observation/model independent of Android Bitmap. */
public final class PinModel {
    public final int index;
    public final int x;
    public final int y;
    public final int width;
    public final int height;

    public PinModel(int index, int x, int y, int width, int height) {
        if (index < 1 || x < 0 || y < 0 || width < 1 || height < 1) throw new IllegalArgumentException("invalid pin model");
        this.index = index;
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }
}
