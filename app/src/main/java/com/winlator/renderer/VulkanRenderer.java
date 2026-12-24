package com.winlator.renderer;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Log;
import android.view.Surface;

import androidx.core.graphics.ColorUtils;

import com.winlator.R;
import com.winlator.core.Bitmask;
import com.winlator.core.Callback;
import com.winlator.core.ImageUtils;
import com.winlator.math.Mathf;
import com.winlator.math.XForm;
import com.winlator.renderer.effects.Effect;
import com.winlator.widget.XServerSurfaceView;
import com.winlator.xserver.Cursor;
import com.winlator.xserver.Decoration;
import com.winlator.xserver.Drawable;
import com.winlator.xserver.Pointer;
import com.winlator.xserver.ScreenInfo;
import com.winlator.xserver.Window;
import com.winlator.xserver.WindowAttributes;
import com.winlator.xserver.WindowManager;
import com.winlator.xserver.XLock;
import com.winlator.xserver.XServer;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Vulkan 合成器（替换旧 GLRenderer）。所有窗口/光标纹理上传、场景组装、提交、Present
 * 以及内联插帧均由 native 侧 vk_renderer.c 完成。本类仅负责：
 * <ul>
 *   <li>把窗口几何、光标几何、特效快照写入单一场景缓冲区并提交；</li>
 *   <li>把 X 侧窗口/内容/指针变更转换为渲染请求；</li>
 *   <li>保留旧 GLRenderer 的全部公共 API，使既有调用点无需改动。</li>
 * </ul>
 */
public class VulkanRenderer implements WindowManager.OnWindowModificationListener, Pointer.OnPointerMotionListener {
    private static final String TAG = "VulkanRenderer";

    // 场景缓冲区布局，必须与 native 侧 vk_renderer.c 的 SCENE_OFF_* 常量严格一致。
    private static final int OFF_CURSOR_HANDLE       = 0;
    private static final int OFF_WINDOW_HANDLES      = 8;
    private static final int OFF_WINDOW_COUNT        = 520;
    private static final int OFF_CURSOR_VISIBLE      = 524;
    private static final int OFF_CURSOR_GEOM         = 528;
    private static final int OFF_XFORM               = 544;
    private static final int OFF_VIEWPORT            = 568;
    private static final int OFF_SCISSOR_ENABLED     = 584;
    private static final int OFF_SCISSOR             = 588;
    private static final int OFF_SCREEN_W            = 604;
    private static final int OFF_SCREEN_H            = 608;
    private static final int OFF_EFFECT_COUNT        = 612;
    private static final int OFF_EFFECT_TYPES        = 616;
    private static final int OFF_EFFECT_PARAMS       = 648;
    private static final int OFF_WINDOW_GEOM         = 776;
    private static final int OFF_WINDOW_UV           = 1800;
    private static final int OFF_SWAP_RB             = 2824;
    private static final int OFF_SOURCE_W            = 2828;
    private static final int OFF_SOURCE_H            = 2832;
    private static final int SCENE_BUF_SIZE          = 2836;

    private static final int MAX_WINDOWS = 64;
    private static final int MAX_EFFECTS = 8;

    // Compositor present-mode constants must mirror the switch in nativeSetPresentMode.
    public static final int PRESENT_MODE_FIFO      = 0;
    public static final int PRESENT_MODE_MAILBOX   = 1;
    public static final int PRESENT_MODE_IMMEDIATE = 2;

    // Scale-filter constants must mirror the switch in nativeSetScaleFilter.
    public static final int SCALE_FILTER_OFF     = 0;
    public static final int SCALE_FILTER_NEAREST = 1;
    public static final int SCALE_FILTER_LINEAR  = 2;
    public static final int SCALE_FILTER_BICUBIC = 3;

    public final XServerSurfaceView xServerView;
    private final XServer xServer;

    private volatile long nativeHandle = 0;
    private final ReentrantLock nativeLock = new ReentrantLock();

    public final EffectComposer effectComposer = new EffectComposer(this);
    public final ViewTransformation viewTransformation = new ViewTransformation();

    private final Drawable rootCursorDrawable;
    private final ArrayList<RenderableWindow> renderableWindows = new ArrayList<>();
    private final Texture.UploadBatch textureUploadBatch =
            new Texture.UploadBatch((MAX_WINDOWS + 1) * Texture.MAX_UPLOAD_RECTS);

    private final ByteBuffer sceneBuf =
            ByteBuffer.allocateDirect(SCENE_BUF_SIZE).order(ByteOrder.LITTLE_ENDIAN);
    private final float[] sceneXform = XForm.getInstance();
    private final float[] effectParamsScratch = new float[MAX_EFFECTS * 4];

    private volatile String graphicsDriverName = null;

    private boolean forceWindowsFullscreen;
    private boolean fullscreen = false;
    private boolean toggleFullscreen = false;
    public boolean viewportNeedsUpdate = true;
    private boolean cursorVisible = true;
    private float cursorScale = 1.0f;
    private int cursorBackColor = 0xffffff;
    private int cursorForeColor = 0x000000;
    private boolean screenOffsetYRelativeToCursor = false;
    private float magnifierZoom = 1.0f;
    private int fpsLimit = 0;
    public volatile int surfaceWidth;
    public volatile int surfaceHeight;
    private boolean swapRB = false;

    private final AtomicBoolean destroyed = new AtomicBoolean(false);
    private final AtomicLong sourceFrames = new AtomicLong();
    private final AtomicLong presentFrames = new AtomicLong();

    // 缓存配置：可在 native 渲染器创建之前设置，attachSurface 时统一应用。
    private int requestedPresentMode = PRESENT_MODE_FIFO;
    private int requestedScaleFilter = SCALE_FILTER_OFF;
    private boolean frameGenerationRequested = false;
    private String frameGenerationShaderCache = null;
    private int frameGenerationMultiplier = 2;
    private int frameGenerationTargetRate = 0;
    private int frameGenerationFlowScale = 70;
    private float frameGenerationRefreshRate = 0f;

    static {
        System.loadLibrary("winlator");
    }

    public VulkanRenderer(XServerSurfaceView xServerView, XServer xServer) {
        this.xServerView = xServerView;
        this.xServer = xServer;
        rootCursorDrawable = createRootCursorDrawable();

        xServer.windowManager.addOnWindowModificationListener(this);
        xServer.pointer.addOnPointerMotionListener(this);
    }

    // ---- Surface 生命周期 ---------------------------------------------------

    public void setGraphicsDriver(String driverName) {
        this.graphicsDriverName = driverName;
    }

    public void attachSurface(Surface surface) {
        if (destroyed.get()) return;
        if (surface == null) {
            detachSurface();
            return;
        }
        nativeLock.lock();
        try {
            if (nativeHandle == 0) {
                nativeHandle = nativeCreate(false, graphicsDriverName, xServerView.getContext());
                if (nativeHandle == 0) {
                    Log.e(TAG, "nativeCreate failed");
                    return;
                }
                Texture.setRendererHandle(nativeHandle);
                applyCachedConfiguration();
            }
            nativeSurfaceCreated(nativeHandle, surface);
            if (surfaceWidth > 0 && surfaceHeight > 0) {
                nativeSurfaceChanged(nativeHandle, surfaceWidth, surfaceHeight);
            }
        } finally {
            nativeLock.unlock();
        }
    }

    public void detachSurface() {
        nativeLock.lock();
        try {
            if (nativeHandle != 0) nativeSurfaceDestroyed(nativeHandle);
        } finally {
            nativeLock.unlock();
        }
    }

    public void notifySurfaceChanged(int width, int height) {
        if (width <= 0 || height <= 0) return;
        surfaceWidth = width;
        surfaceHeight = height;
        viewTransformation.update(width, height, xServer.screenInfo.width, xServer.screenInfo.height);
        viewportNeedsUpdate = true;
        if (nativeHandle != 0) nativeSurfaceChanged(nativeHandle, width, height);
    }

    public void onDrawFrame() {
        if (nativeHandle == 0) return;
        buildAndSubmitFrame();
    }

    private void applyCachedConfiguration() {
        nativeSetPresentMode(nativeHandle, requestedPresentMode);
        nativeSetScaleFilter(nativeHandle, requestedScaleFilter);
        if (frameGenerationShaderCache != null) {
            nativeSetFrameGenerationShaders(nativeHandle, frameGenerationShaderCache);
        }
        nativeSetFrameGenerationMode(nativeHandle, frameGenerationMultiplier,
                frameGenerationTargetRate, frameGenerationFlowScale);
        if (frameGenerationRefreshRate > 0f) {
            nativeSetFrameGenerationRefreshRate(nativeHandle, frameGenerationRefreshRate);
        }
        nativeSetFrameGenerationEnabled(nativeHandle, frameGenerationRequested);
    }

    private void destroyNativeRenderer() {
        nativeLock.lock();
        try {
            if (nativeHandle != 0) {
                Texture.setRendererHandle(0);
                nativeDestroy(nativeHandle);
                nativeHandle = 0;
            }
        } finally {
            nativeLock.unlock();
        }
    }

    public void destroy() {
        if (!destroyed.compareAndSet(false, true)) return;
        xServer.windowManager.removeOnWindowModificationListener(this);
        xServer.pointer.removeOnPointerMotionListener(this);
        destroyNativeRenderer();
    }

    // ---- 场景组装 -----------------------------------------------------------

    private void buildAndSubmitFrame() {
        if (nativeHandle == 0) return;

        // Self-heal: 若真实 surface 尺寸与缓存不一致（显示重挂载），重算视口。
        int actualW = xServerView.getSurfaceWidth();
        int actualH = xServerView.getSurfaceHeight();
        if (actualW > 0 && actualH > 0 && (actualW != surfaceWidth || actualH != surfaceHeight)) {
            surfaceWidth = actualW;
            surfaceHeight = actualH;
            viewTransformation.update(actualW, actualH, xServer.screenInfo.width, xServer.screenInfo.height);
            viewportNeedsUpdate = true;
        }

        textureUploadBatch.reset();

        if (toggleFullscreen) {
            fullscreen = !fullscreen;
            toggleFullscreen = false;
            viewportNeedsUpdate = true;
        }

        // 场景变换（放大镜/屏幕偏移），与 GLRenderer.drawFrame 的算法一致。
        float pointerX = 0f;
        float pointerY = 0f;
        float effectiveZoom = !screenOffsetYRelativeToCursor ? magnifierZoom : 1.0f;
        if (effectiveZoom != 1.0f) {
            pointerX = Mathf.clamp(xServer.pointer.getX() * effectiveZoom - xServer.screenInfo.width * 0.5f,
                    0, xServer.screenInfo.width * Math.abs(1.0f - effectiveZoom));
        }
        if (screenOffsetYRelativeToCursor || effectiveZoom != 1.0f) {
            float scaleY = effectiveZoom != 1.0f ? Math.abs(1.0f - effectiveZoom) : 0.5f;
            float offsetY = xServer.screenInfo.height * (screenOffsetYRelativeToCursor ? 0.25f : 0.5f);
            pointerY = Mathf.clamp(xServer.pointer.getY() * effectiveZoom - offsetY,
                    0, xServer.screenInfo.height * scaleY);
        }
        XForm.makeTransform(sceneXform, -pointerX, -pointerY, effectiveZoom, effectiveZoom, 0);

        final ByteBuffer buf = sceneBuf;

        int viewX, viewY, viewW, viewH;
        if (fullscreen) {
            viewX = 0;
            viewY = 0;
            viewW = surfaceWidth;
            viewH = surfaceHeight;
        } else {
            viewX = viewTransformation.viewOffsetX;
            viewY = viewTransformation.viewOffsetY;
            viewW = viewTransformation.viewWidth;
            viewH = viewTransformation.viewHeight;
        }
        buf.putInt(OFF_VIEWPORT,      viewX);
        buf.putInt(OFF_VIEWPORT + 4,  viewY);
        buf.putInt(OFF_VIEWPORT + 8,  viewW);
        buf.putInt(OFF_VIEWPORT + 12, viewH);

        buf.putInt(OFF_SCISSOR_ENABLED, 0);
        buf.putInt(OFF_SCISSOR,      0);
        buf.putInt(OFF_SCISSOR + 4,  0);
        buf.putInt(OFF_SCISSOR + 8,  0);
        buf.putInt(OFF_SCISSOR + 12, 0);

        buf.putFloat(OFF_XFORM,      sceneXform[0]);
        buf.putFloat(OFF_XFORM + 4,  sceneXform[1]);
        buf.putFloat(OFF_XFORM + 8,  sceneXform[2]);
        buf.putFloat(OFF_XFORM + 12, sceneXform[3]);
        buf.putFloat(OFF_XFORM + 16, sceneXform[4]);
        buf.putFloat(OFF_XFORM + 20, sceneXform[5]);

        viewportNeedsUpdate = false;

        int winCount = 0;
        long cursorHandle = 0;
        boolean cursorOnscreen = false;
        int cursorPosX = 0, cursorPosY = 0, cursorW = 0, cursorH = 0;

        try (XLock lock = xServer.lock(XServer.Lockable.WINDOW_MANAGER, XServer.Lockable.DRAWABLE_MANAGER)) {
            for (int i = 0; i < renderableWindows.size() && winCount < MAX_WINDOWS; i++) {
                RenderableWindow rw = renderableWindows.get(i);
                Drawable drawable = rw.content;
                if (drawable == null) continue;

                Texture tex;
                synchronized (drawable.renderLock) {
                    tex = drawable.getTexture();
                    if (tex != null) tex.appendUploadFromDrawable(drawable, textureUploadBatch);
                }
                if (tex == null || !tex.isAllocated()) continue;

                buf.putLong(OFF_WINDOW_HANDLES + winCount * 8, tex.getNativeHandle());
                int gOff = OFF_WINDOW_GEOM + winCount * 16;
                if (rw.fullscreenTransformation != null) {
                    buf.putInt(gOff,      rw.fullscreenTransformation.x);
                    buf.putInt(gOff + 4,  rw.fullscreenTransformation.y);
                    buf.putInt(gOff + 8,  Short.toUnsignedInt(rw.fullscreenTransformation.width));
                    buf.putInt(gOff + 12, Short.toUnsignedInt(rw.fullscreenTransformation.height));
                } else {
                    buf.putInt(gOff,      rw.rootX);
                    buf.putInt(gOff + 4,  rw.rootY);
                    buf.putInt(gOff + 8,  Short.toUnsignedInt(drawable.width));
                    buf.putInt(gOff + 12, Short.toUnsignedInt(drawable.height));
                }
                int uvOff = OFF_WINDOW_UV + winCount * 16;
                buf.putFloat(uvOff,      0.0f);
                buf.putFloat(uvOff + 4,  0.0f);
                buf.putFloat(uvOff + 8,  1.0f);
                buf.putFloat(uvOff + 12, 1.0f);
                winCount++;
            }

            if (cursorVisible) {
                Window pointWindow = xServer.inputDeviceManager.getPointWindow();
                Cursor cursor = pointWindow != null ? pointWindow.attributes.getCursor() : null;
                short x = xServer.pointer.getClampedX();
                short y = xServer.pointer.getClampedY();

                Drawable cursorDrawable = null;
                int hotX = 0, hotY = 0;
                if (cursor != null) {
                    if (cursor.isVisible()) {
                        cursorDrawable = cursor.cursorImage;
                        hotX = cursor.hotSpotX;
                        hotY = cursor.hotSpotY;
                    }
                } else {
                    cursorDrawable = rootCursorDrawable;
                }

                if (cursorDrawable != null) {
                    Texture tex = cursorDrawable.getTexture();
                    synchronized (cursorDrawable.renderLock) {
                        if (tex != null) tex.appendUploadFromDrawable(cursorDrawable, textureUploadBatch);
                    }
                    if (tex != null && tex.isAllocated()) {
                        cursorHandle = tex.getNativeHandle();
                        cursorPosX = x - hotX;
                        cursorPosY = y - hotY;
                        cursorW = (int)(Short.toUnsignedInt(cursorDrawable.width) * cursorScale);
                        cursorH = (int)(Short.toUnsignedInt(cursorDrawable.height) * cursorScale);
                        cursorOnscreen = true;
                    }
                }
            }
        }

        textureUploadBatch.flush(nativeHandle);

        buf.putInt(OFF_WINDOW_COUNT, winCount);
        buf.putLong(OFF_CURSOR_HANDLE, cursorHandle);
        buf.putInt(OFF_CURSOR_VISIBLE, cursorOnscreen ? 1 : 0);
        buf.putInt(OFF_CURSOR_GEOM,      cursorPosX);
        buf.putInt(OFF_CURSOR_GEOM + 4,  cursorPosY);
        buf.putInt(OFF_CURSOR_GEOM + 8,  cursorW);
        buf.putInt(OFF_CURSOR_GEOM + 12, cursorH);

        buf.putInt(OFF_SCREEN_W, xServer.screenInfo.width);
        buf.putInt(OFF_SCREEN_H, xServer.screenInfo.height);
        buf.putInt(OFF_SWAP_RB, swapRB ? 1 : 0);
        buf.putInt(OFF_SOURCE_W, 0);
        buf.putInt(OFF_SOURCE_H, 0);

        Effect[] active = effectComposer.snapshot();
        int effectCount = Math.min(active.length, MAX_EFFECTS);
        buf.putInt(OFF_EFFECT_COUNT, effectCount);
        for (int i = 0; i < effectCount; i++) {
            buf.putInt(OFF_EFFECT_TYPES + i * 4, active[i].getNativeType());
            active[i].writeParams(effectParamsScratch, i * 4);
            int pOff = OFF_EFFECT_PARAMS + i * 16;
            buf.putFloat(pOff,      effectParamsScratch[i * 4]);
            buf.putFloat(pOff + 4,  effectParamsScratch[i * 4 + 1]);
            buf.putFloat(pOff + 8,  effectParamsScratch[i * 4 + 2]);
            buf.putFloat(pOff + 12, effectParamsScratch[i * 4 + 3]);
        }

        nativeSetScene(nativeHandle, buf);
        long presents = presentFrames.get();
        nativeSetSourceFrameCount(nativeHandle, presents > 0 ? presents : sourceFrames.get());
        nativeRenderFrame(nativeHandle);
    }

    // ---- WindowManager.OnWindowModificationListener -------------------------

    @Override
    public void onMapWindow(Window window) {
        xServerView.queueEvent(this::updateScene);
        xServerView.requestRender();
    }

    @Override
    public void onUnmapWindow(Window window) {
        xServerView.queueEvent(this::updateScene);
        xServerView.requestRender();
    }

    @Override
    public void onChangeWindowZOrder(Window window) {
        xServerView.queueEvent(this::updateScene);
        xServerView.requestRender();
    }

    @Override
    public void onUpdateWindowContent(Window window) {
        sourceFrames.incrementAndGet();
        xServerView.requestRender();
    }

    @Override
    public void onUpdateWindowGeometry(final Window window, boolean resized) {
        if (resized) {
            xServerView.queueEvent(this::updateScene);
        } else {
            xServerView.queueEvent(() -> updateWindowPosition(window));
        }
        xServerView.requestRender();
    }

    @Override
    public void onUpdateWindowAttributes(Window window, Bitmask mask) {
        if (mask.isSet(WindowAttributes.FLAG_CURSOR)) xServerView.requestRender();
    }

    @Override
    public void onFramePresented(Window window, WindowManager.FrameSource source, int serial) {
        // DRI3_BUFFER 在 pixmap 分配时触发，不是可见变化；真正的 present 已唤醒我们。
        if (source == WindowManager.FrameSource.DRI3_BUFFER) return;
        presentFrames.incrementAndGet();
        xServerView.requestRender();
    }

    // ---- Pointer.OnPointerMotionListener ------------------------------------

    @Override
    public void onPointerMove(short x, short y) {
        xServerView.requestRender();
    }

    // ---- 场景更新 -----------------------------------------------------------

    private Drawable createRootCursorDrawable() {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inScaled = false;
        Bitmap bitmap = BitmapFactory.decodeResource(xServerView.getContext().getResources(), R.drawable.cursor, options);
        return Drawable.fromBitmap(bitmap);
    }

    private void updateScene() {
        try (XLock lock = xServer.lock(XServer.Lockable.WINDOW_MANAGER, XServer.Lockable.DRAWABLE_MANAGER)) {
            renderableWindows.clear();
            collectRenderableWindows(xServer.windowManager.rootWindow,
                    xServer.windowManager.rootWindow.getX(), xServer.windowManager.rootWindow.getY());
        }
    }

    private void collectRenderableWindows(Window window, int x, int y) {
        if (!window.isRenderable()) return;
        if (window != xServer.windowManager.rootWindow && window.attributes.isViewable()) {
            Window parent = window.getParent();
            boolean transparent = window.attributes.isTransparent() || parent.attributes.isTransparent()
                    || parent.isLayered() || window.isLayered();

            if (forceWindowsFullscreen) {
                short width = window.getWidth();
                short height = window.getHeight();
                FullscreenTransformation fullscreenTransformation = null;

                boolean inBounds = width >= ScreenInfo.MIN_WIDTH && height >= ScreenInfo.MIN_HEIGHT
                        && width < xServer.screenInfo.width && height < xServer.screenInfo.height;
                if (window.getType() == Window.Type.NORMAL && inBounds && window.hasNoDecorations()) {
                    fullscreenTransformation = window.getFullscreenTransformation();
                    if (fullscreenTransformation == null) {
                        window.setFullscreenTransformation(fullscreenTransformation = new FullscreenTransformation(window));
                    }
                    fullscreenTransformation.update(xServer.screenInfo, window.getWidth(), window.getHeight());

                    if (parent != xServer.windowManager.rootWindow && parent.getChildCount() == 1
                            && parent.hasDecoration(Decoration.BORDER) && parent.hasDecoration(Decoration.TITLE)) {
                        FullscreenTransformation parentFullscreenTransformation = parent.getFullscreenTransformation();
                        if (parentFullscreenTransformation == null) {
                            parent.setFullscreenTransformation(parentFullscreenTransformation = new FullscreenTransformation(parent));
                        }
                        parentFullscreenTransformation.update(xServer.screenInfo, parent.getWidth(), parent.getHeight());

                        removeRenderableWindow(parent);
                    } else {
                        parent.setFullscreenTransformation(null);
                    }
                } else {
                    window.setFullscreenTransformation(null);
                }

                renderableWindows.add(new RenderableWindow(window.getContent(), x, y, transparent, fullscreenTransformation));
            } else {
                renderableWindows.add(new RenderableWindow(window.getContent(), x, y, transparent, null));
            }
        }

        for (Window child : window.getChildren()) {
            collectRenderableWindows(child, child.getX() + x, child.getY() + y);
        }
    }

    private void removeRenderableWindow(Window window) {
        for (int i = 0; i < renderableWindows.size(); i++) {
            if (renderableWindows.get(i).content == window.getContent()) {
                renderableWindows.remove(i);
                break;
            }
        }
    }

    private void updateWindowPosition(Window window) {
        for (RenderableWindow renderableWindow : renderableWindows) {
            if (renderableWindow.content == window.getContent()) {
                renderableWindow.rootX = (short)window.getRootX();
                renderableWindow.rootY = (short)window.getRootY();
                break;
            }
        }
    }

    // ---- 帧生成配置 ---------------------------------------------------------

    public void setFrameGenerationEnabled(boolean enabled) {
        frameGenerationRequested = enabled;
        if (nativeHandle != 0) nativeSetFrameGenerationEnabled(nativeHandle, enabled);
    }

    public boolean isFrameGenerationSupported() {
        return nativeHandle != 0 && nativeIsFrameGenerationSupported(nativeHandle);
    }

    public void setFrameGenerationShaders(String cachePath) {
        if (java.util.Objects.equals(frameGenerationShaderCache, cachePath)) return;
        frameGenerationShaderCache = cachePath;
        if (nativeHandle != 0) nativeSetFrameGenerationShaders(nativeHandle, cachePath);
    }

    public void setFrameGenerationMode(int multiplier, int targetRate, int flowScalePercent) {
        int wantMultiplier = Math.max(2, multiplier);
        int wantTargetRate = Math.max(0, targetRate);
        int wantFlowScale = flowScalePercent <= 0 ? 70 : flowScalePercent;
        if (wantMultiplier == frameGenerationMultiplier
                && wantTargetRate == frameGenerationTargetRate
                && wantFlowScale == frameGenerationFlowScale) {
            return;
        }
        frameGenerationMultiplier = wantMultiplier;
        frameGenerationTargetRate = wantTargetRate;
        frameGenerationFlowScale = wantFlowScale;
        if (nativeHandle != 0) {
            nativeSetFrameGenerationMode(nativeHandle, frameGenerationMultiplier,
                    frameGenerationTargetRate, frameGenerationFlowScale);
        }
    }

    public void setFrameGenerationRefreshRate(float refreshRate) {
        frameGenerationRefreshRate = refreshRate > 0f ? refreshRate : 0f;
        if (nativeHandle != 0) {
            nativeSetFrameGenerationRefreshRate(nativeHandle, frameGenerationRefreshRate);
        }
    }

    public boolean isFrameGenerationRequested() {
        return frameGenerationRequested;
    }

    public long getGeneratedFrameCount() {
        return nativeHandle != 0 ? nativeGetGeneratedFrameCount(nativeHandle) : 0L;
    }

    public long getPresentedFrameCount() {
        return nativeHandle != 0 ? nativeGetPresentedFrameCount(nativeHandle) : 0L;
    }

    public void setPresentMode(int mode) {
        requestedPresentMode = mode;
        if (nativeHandle != 0) nativeSetPresentMode(nativeHandle, mode);
    }

    public int getPresentMode() {
        return requestedPresentMode;
    }

    public void setScaleFilter(int mode) {
        requestedScaleFilter = mode;
        if (nativeHandle != 0) {
            nativeSetScaleFilter(nativeHandle, mode);
            xServerView.requestRender();
        }
    }

    // ---- 录制（可选，供屏幕录制功能后续接线使用）------------------------------

    public boolean startRecording(Surface encoderSurface, int fps, boolean recordUI) {
        if (nativeHandle == 0 || encoderSurface == null) return false;
        return nativeStartRecording(nativeHandle, encoderSurface, fps, recordUI);
    }

    public void stopRecording() {
        if (nativeHandle != 0) nativeStopRecording(nativeHandle);
    }

    public void updateRecordUITexture(ByteBuffer bgra, int width, int height) {
        if (nativeHandle != 0) nativeUpdateRecordUITexture(nativeHandle, bgra, width, height);
    }

    public int getRecordWidth() {
        return nativeHandle != 0 ? nativeGetRecordWidth(nativeHandle) : 0;
    }

    public int getRecordHeight() {
        return nativeHandle != 0 ? nativeGetRecordHeight(nativeHandle) : 0;
    }

    public int getRecordOrientationHint() {
        return nativeHandle != 0 ? nativeGetRecordOrientationHint(nativeHandle) : 0;
    }

    // ---- 旧 GLRenderer 公共 API 兼容 ----------------------------------------

    public void toggleFullscreen() {
        toggleFullscreen = true;
        xServerView.requestRender();
    }

    public boolean isFullscreen() {
        return fullscreen;
    }

    public void setCursorVisible(boolean cursorVisible) {
        this.cursorVisible = cursorVisible;
        xServerView.requestRender();
    }

    public boolean isCursorVisible() {
        return cursorVisible;
    }

    public float getCursorScale() {
        return cursorScale;
    }

    public void setCursorScale(float cursorScale) {
        this.cursorScale = cursorScale;
    }

    public int getCursorColor() {
        return cursorBackColor;
    }

    public void setCursorColor(int cursorColor) {
        this.cursorBackColor = cursorColor;
        this.cursorForeColor = ColorUtils.calculateLuminance(cursorColor) < 0.5f ? 0xffffff : 0x000000;
    }

    public boolean isScreenOffsetYRelativeToCursor() {
        return screenOffsetYRelativeToCursor;
    }

    public void setScreenOffsetYRelativeToCursor(boolean screenOffsetYRelativeToCursor) {
        this.screenOffsetYRelativeToCursor = screenOffsetYRelativeToCursor;
        xServerView.requestRender();
    }

    public boolean isForceWindowsFullscreen() {
        return forceWindowsFullscreen;
    }

    public void setForceWindowsFullscreen(boolean forceWindowsFullscreen) {
        this.forceWindowsFullscreen = forceWindowsFullscreen;
    }

    public int getFpsLimit() {
        return fpsLimit;
    }

    public void setFpsLimit(int fpsLimit) {
        this.fpsLimit = Math.max(0, fpsLimit);
    }

    public float getMagnifierZoom() {
        return magnifierZoom;
    }

    public void setMagnifierZoom(float magnifierZoom) {
        this.magnifierZoom = magnifierZoom;
        xServerView.requestRender();
    }

    public void setSwapRB(boolean swapRB) {
        this.swapRB = swapRB;
    }

    /**
     * 窗口截图：直接从 Drawable 的 BGRA 字节缓冲生成 Bitmap（无需额外帧缓冲与 Vulkan 读回）。
     */
    public void takeWindowScreenshot(final Drawable drawable, final Callback<Bitmap> callback) {
        xServerView.queueEvent(() -> {
            Bitmap bitmap = null;
            synchronized (drawable.renderLock) {
                ByteBuffer data = drawable.getData();
                if (data != null) {
                    int w = Short.toUnsignedInt(drawable.width);
                    int h = Short.toUnsignedInt(drawable.height);
                    int[] scaledSize = ImageUtils.getScaledSize(w, h, 0, 256);

                    Bitmap full = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                    ByteBuffer src = data.duplicate();
                    src.rewind();
                    full.copyPixelsFromBuffer(src.asIntBuffer());

                    bitmap = (scaledSize[0] == w && scaledSize[1] == h)
                            ? full
                            : Bitmap.createScaledBitmap(full, scaledSize[0], scaledSize[1], true);
                }
            }
            callback.call(bitmap);
        });
    }

    // ---- JNI ----------------------------------------------------------------

    private static native long nativeCreate(boolean enableValidationLayers, String driverName, Object context);
    private static native void nativeDestroy(long handle);
    private static native void nativeSurfaceCreated(long handle, Surface surface);
    private static native void nativeSurfaceChanged(long handle, int w, int h);
    private static native void nativeSurfaceDestroyed(long handle);
    private static native boolean nativeStartRecording(long handle, Surface encoderSurface, int fps, boolean recordUI);
    private static native void nativeStopRecording(long handle);
    private static native void nativeUpdateRecordUITexture(long handle, ByteBuffer bgra, int width, int height);
    private static native int nativeGetRecordWidth(long handle);
    private static native int nativeGetRecordHeight(long handle);
    private static native int nativeGetRecordOrientationHint(long handle);
    private static native boolean nativeRenderFrame(long handle);
    private static native void nativeSetScene(long handle, ByteBuffer sceneBuf);
    private static native void nativeSetFpsLimit(long handle, int fps);
    private static native void nativeSetPresentMode(long handle, int mode);
    private static native void nativeSetScaleFilter(long handle, int mode);
    private static native void nativeSetFrameGenerationEnabled(long handle, boolean enabled);
    private static native boolean nativeIsFrameGenerationSupported(long handle);
    private static native void nativeSetFrameGenerationShaders(long handle, String cachePath);
    private static native void nativeSetSourceFrameCount(long handle, long count);
    private static native void nativeSetFrameGenerationRefreshRate(long handle, float hz);
    private static native void nativeSetFrameGenerationMode(long handle, int multiplier, int targetRate, int flowScalePercent);
    private static native long nativeGetGeneratedFrameCount(long handle);
    private static native long nativeGetPresentedFrameCount(long handle);
}