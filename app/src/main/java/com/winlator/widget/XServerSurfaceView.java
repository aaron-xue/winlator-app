package com.winlator.widget;

import android.annotation.SuppressLint;
import android.content.Context;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import com.winlator.renderer.VulkanRenderer;
import com.winlator.xserver.XServer;

import java.util.ArrayDeque;

/**
 * Vulkan 上屏容器（替换旧 XServerView / GLSurfaceView）。使用独立的渲染线程驱动
 * {@link VulkanRenderer}：所有 Surface 生命周期回调、场景更新事件与帧提交都在同一线程
 * 内联执行，与 native 侧"单线程单 command buffer 合成"的架构保持一致。
 */
@SuppressLint("ViewConstructor")
public class XServerSurfaceView extends SurfaceView implements SurfaceHolder.Callback {
    private final VulkanRenderer renderer;

    private final Object renderLock = new Object();
    private final ArrayDeque<Runnable> eventQueue = new ArrayDeque<>();
    private boolean renderRequested = false;
    private boolean running = true;
    private Thread renderThread;

    private volatile int surfaceWidth;
    private volatile int surfaceHeight;
    private volatile boolean paused = false;

    public XServerSurfaceView(Context context, XServer xServer) {
        super(context);
        setLayoutParams(new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        getHolder().addCallback(this);
        renderer = new VulkanRenderer(this, xServer);
    }

    public VulkanRenderer getRenderer() {
        return renderer;
    }

    public int getSurfaceWidth() {
        return surfaceWidth;
    }

    public int getSurfaceHeight() {
        return surfaceHeight;
    }

    /**
     * 把任务投递到渲染线程执行（线程安全，可从任意线程调用）。
     */
    public void queueEvent(Runnable runnable) {
        synchronized (renderLock) {
            if (!running) return;
            eventQueue.add(runnable);
            renderLock.notifyAll();
        }
    }

    /**
     * 请求一帧渲染（合并语义，等价于旧 GLSurfaceView 的 RENDERMODE_WHEN_DIRTY）。
     */
    public void requestRender() {
        synchronized (renderLock) {
            if (!running) return;
            renderRequested = true;
            renderLock.notifyAll();
        }
    }

    /**
     * 恢复渲染（Activity 生命周期回调，等价于旧 GLSurfaceView 的 onResume）。
     */
    public void onResume() {
        paused = false;
        requestRender();
    }

    /**
     * 暂停渲染（Activity 生命周期回调，等价于旧 GLSurfaceView 的 onPause）。
     */
    public void onPause() {
        paused = true;
    }

    private void renderLoop() {
        while (true) {
            Runnable event = null;
            boolean doRender = false;
            synchronized (renderLock) {
                while (!renderRequested && eventQueue.isEmpty() && running) {
                    try {
                        renderLock.wait();
                    } catch (InterruptedException e) {
                        return;
                    }
                }
                if (!running && !renderRequested && eventQueue.isEmpty()) {
                    break;
                }
                event = eventQueue.poll();
                if (event == null) {
                    renderRequested = false;
                    doRender = true;
                }
            }
            if (event != null) {
                event.run();
            } else if (doRender && !paused) {
                renderer.onDrawFrame();
            }
        }
    }

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        queueEvent(() -> renderer.attachSurface(holder.getSurface()));
    }

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
        surfaceWidth = width;
        surfaceHeight = height;
        queueEvent(() -> {
            renderer.notifySurfaceChanged(width, height);
            renderer.onDrawFrame();
        });
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder holder) {
        surfaceWidth = 0;
        surfaceHeight = 0;
        queueEvent(renderer::detachSurface);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        synchronized (renderLock) {
            running = true;
        }
        renderThread = new Thread(this::renderLoop, "VulkanRenderThread");
        renderThread.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        shutdown();
    }

    private void shutdown() {
        synchronized (renderLock) {
            if (!running) return;
            running = false;
            renderLock.notifyAll();
        }
        if (renderThread != null) {
            try {
                renderThread.join(2000);
            } catch (InterruptedException ignored) {
            }
            renderThread = null;
        }
        renderer.destroy();
    }
}