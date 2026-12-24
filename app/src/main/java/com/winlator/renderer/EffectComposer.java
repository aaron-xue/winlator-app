package com.winlator.renderer;

import com.winlator.renderer.effects.Effect;

import java.util.ArrayList;

public class EffectComposer {
    private final VulkanRenderer renderer;
    private final ArrayList<Effect> effects = new ArrayList<>();
    private Effect[] snapshot = new Effect[0];

    public EffectComposer(VulkanRenderer renderer) {
        this.renderer = renderer;
    }

    public synchronized void addEffect(Effect effect) {
        if (effect == null || effects.contains(effect)) return;
        effects.add(effect);
        rebuildSnapshot();
        renderer.xServerView.requestRender();
    }

    public synchronized void removeEffect(Effect effect) {
        if (effect == null || !effects.remove(effect)) return;
        rebuildSnapshot();
        renderer.xServerView.requestRender();
    }

    public synchronized <T extends Effect> T getEffect(Class<T> effectClass) {
        for (Effect effect : effects) {
            if (effect.getClass() == effectClass) return (T)effect;
        }
        return null;
    }

    public synchronized boolean hasEffects() {
        return !effects.isEmpty();
    }

    public synchronized Effect[] snapshot() {
        return snapshot;
    }

    private void rebuildSnapshot() {
        snapshot = effects.toArray(new Effect[0]);
    }
}