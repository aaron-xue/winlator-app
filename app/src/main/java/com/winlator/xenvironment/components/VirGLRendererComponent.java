package com.winlator.xenvironment.components;

import android.opengl.GLES20;

import androidx.annotation.Keep;

import com.winlator.renderer.GPUImage;
import com.winlator.xconnector.ConnectedClient;
import com.winlator.xconnector.ConnectionHandler;
import com.winlator.xconnector.RequestHandler;
import com.winlator.xconnector.UnixSocketConfig;
import com.winlator.xconnector.XConnectorEpoll;
import com.winlator.xenvironment.EnvironmentComponent;
import com.winlator.xserver.Drawable;
import com.winlator.xserver.XServer;

import java.io.IOException;
import java.nio.ByteBuffer;

public class VirGLRendererComponent extends EnvironmentComponent implements ConnectionHandler, RequestHandler {
    private final XServer xServer;
    private final UnixSocketConfig socketConfig;
    private XConnectorEpoll connector;

    static {
        System.loadLibrary("virglrenderer");
    }

    public VirGLRendererComponent(XServer xServer, UnixSocketConfig socketConfig) {
        this.xServer = xServer;
        this.socketConfig = socketConfig;
    }

    @Override
    public void start() {
        if (connector != null) return;
        connector = new XConnectorEpoll(socketConfig, this, this);
        connector.setInitialInputBufferCapacity(0);
        connector.setInitialOutputBufferCapacity(0);
        connector.start();
    }

    @Override
    public void stop() {
        if (connector != null) {
            connector.destroy();
            connector = null;
        }
    }

    @Keep
    private void killConnection(int fd) {
        connector.killConnection(connector.getClientWidthFd(fd));
    }

    @Override
    public void handleConnectionShutdown(ConnectedClient client) {
        long clientPtr = (long)client.getTag();
        destroyClient(clientPtr);
    }

    @Override
    public void handleNewConnection(ConnectedClient client) {
        long clientPtr = handleNewConnection(client.fd);
        client.setTag(clientPtr);
    }

    @Override
    public boolean handleRequest(ConnectedClient client) throws IOException {
        long clientPtr = (long)client.getTag();
        handleRequest(clientPtr);
        return true;
    }

    @Keep
    private void flushFrontbuffer(int drawableId, int framebuffer) {
        Drawable drawable = xServer.drawableManager.getDrawable(drawableId);
        if (drawable == null) return;

        synchronized (drawable.renderLock) {
            GPUImage gpuImage = GPUImage.createOrObtain(xServer, drawable, true, true);
            ByteBuffer data = gpuImage.getVirtualData();
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, framebuffer);
            if (data != null) {
                data.clear();
                GLES20.glPixelStorei(GLES20.GL_PACK_ALIGNMENT, 1);
                GLES20.glPixelStorei(GL_PACK_ROW_LENGTH, gpuImage.getStride());
                GLES20.glReadPixels(0, 0, drawable.width, drawable.height, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, data);
                GLES20.glPixelStorei(GL_PACK_ROW_LENGTH, 0);
                swapRedBlue(data, drawable.width, drawable.height, gpuImage.getStride());
            }
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0);
            drawable.forceUpdate();
        }

        Runnable onDrawListener = drawable.getOnDrawListener();
        if (onDrawListener != null) onDrawListener.run();
    }

    private static final int GL_PACK_ROW_LENGTH = 0x0D02;

    // The AHB is allocated as HAL_PIXEL_FORMAT_BGRA_8888 and imported as VK_FORMAT_B8G8R8A8_UNORM,
    // which expects B,G,R,A byte order. glReadPixels(GL_RGBA) yields R,G,B,A, so swap the R and B
    // channels here to match the software 2D path (drawable.c unpackColor) that already writes BGRA.
    private static void swapRedBlue(ByteBuffer data, int width, int height, int stridePixels) {
        int strideBytes = stridePixels * 4;
        byte[] row = new byte[width * 4];
        for (int y = 0; y < height; y++) {
            int rowOffset = y * strideBytes;
            data.position(rowOffset);
            data.get(row, 0, row.length);
            for (int x = 0; x < row.length; x += 4) {
                byte tmp = row[x];
                row[x] = row[x + 2];
                row[x + 2] = tmp;
            }
            data.position(rowOffset);
            data.put(row, 0, row.length);
        }
    }

    private native long handleNewConnection(int fd);

    private native void handleRequest(long clientPtr);

    private native long getCurrentEGLContextPtr();

    private native void destroyClient(long clientPtr);

    private native void destroyRenderer(long clientPtr);
}