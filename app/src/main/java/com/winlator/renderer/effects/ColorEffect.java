package com.winlator.renderer.effects;

public class ColorEffect extends Effect {
    private float brightness = 0.0f;
    private float contrast = 0.0f;
    private float gamma = 1.0f;

    public float getBrightness() {
        return brightness;
    }

    public void setBrightness(float brightness) {
        this.brightness = brightness;
    }

    public float getContrast() {
        return contrast;
    }

    public void setContrast(float contrast) {
        this.contrast = contrast;
    }

    public float getGamma() {
        return gamma;
    }

    public void setGamma(float gamma) {
        this.gamma = gamma;
    }

    @Override
    public int getNativeType() {
        return TYPE_COLORADJ;
    }

    @Override
    public float[] getParams() {
        return new float[]{0f, brightness, contrast, gamma};
    }

    @Override
    public void writeParams(float[] out, int offset) {
        out[offset] = 0f;
        out[offset + 1] = brightness;
        out[offset + 2] = contrast;
        out[offset + 3] = gamma;
    }
}