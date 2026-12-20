package com.winlator.renderer;

public interface RenderCallback {
    void onSurfaceCreated();

    void onSurfaceChanged(int width, int height);

    void onSurfaceDestroyed();

    void onDrawFrame();
}