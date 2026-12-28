package com.winlator.core;

import android.content.res.AssetManager;

import java.io.File;

public final class NativeContentIO {
    public static final int TYPE_XZ = 0;
    public static final int TYPE_ZSTD = 1;

    public static final int RESULT_OK = 0;
    public static final int RESULT_CANCELLED = 1;
    public static final int RESULT_ERROR = -1;

    public interface StreamProgressListener {
        void onProgress(float fraction);
        boolean isActive();
    }

    static {
        System.loadLibrary("winlator");
    }

    private NativeContentIO() {}

    public static boolean compress(int type, File[] sources, File destination, int level) {
        if (sources == null || sources.length == 0 || destination == null) return false;
        String[] paths = new String[sources.length];
        for (int i = 0; i < sources.length; i++) {
            if (sources[i] == null) return false;
            paths[i] = sources[i].getAbsolutePath();
        }
        return nativeCompress(type, paths, destination.getAbsolutePath(), level);
    }

    public static byte[] readFile(int type, File source, String localPath) {
        if (source == null || !source.isFile() || localPath == null || localPath.isEmpty()) return null;
        return nativeReadFile(type, source.getAbsolutePath(), localPath);
    }

    public static int extractStream(
            int type, File source, File destinationDir, String baseName, StreamProgressListener listener) {
        if (source == null || destinationDir == null || baseName == null || baseName.isEmpty()) {
            return RESULT_ERROR;
        }
        return nativeExtractStream(type, source.getAbsolutePath(), destinationDir.getAbsolutePath(), baseName, listener);
    }

    public static boolean extractArchive(
            int type, File source, File destination, TarCompressorUtils.OnExtractFileListener listener) {
        if (source == null || destination == null || !source.isFile()) return false;
        return nativeExtractArchive(
                type, source.getAbsolutePath(), destination.getAbsolutePath(), listener);
    }

    public static boolean extractAsset(
            int type,
            AssetManager assetManager,
            String assetFile,
            File destination,
            TarCompressorUtils.OnExtractFileListener listener) {
        if (assetManager == null || assetFile == null || assetFile.isEmpty() || destination == null) {
            return false;
        }
        return nativeExtractAsset(type, assetManager, assetFile, destination.getAbsolutePath(), listener);
    }

    private static native boolean nativeExtractArchive(
            int type,
            String sourcePath,
            String destinationPath,
            TarCompressorUtils.OnExtractFileListener listener);

    private static native boolean nativeExtractAsset(
            int type,
            AssetManager assetManager,
            String assetFile,
            String destinationPath,
            TarCompressorUtils.OnExtractFileListener listener);

    private static native boolean nativeCompress(
            int type,
            String[] sourcePaths,
            String destinationPath,
            int level);

    private static native byte[] nativeReadFile(
            int type,
            String sourcePath,
            String localPath);

    private static native int nativeExtractStream(
            int type,
            String sourcePath,
            String destinationPath,
            String baseName,
            StreamProgressListener listener);
}