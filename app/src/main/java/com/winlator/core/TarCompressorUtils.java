package com.winlator.core;

import android.content.Context;
import android.net.Uri;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicLong;

public abstract class TarCompressorUtils {
    public enum Type {XZ, ZSTD}

    public interface OnExtractFileListener {
        File onExtractFile(File destination, long size);
    }

    public static void compress(Type type, File file, File destination) {
        compress(type, file, destination, 3);
    }

    public static void compress(Type type, File file, File destination, int level) {
        compress(type, new File[]{file}, destination, level);
    }

    public static void compress(Type type, File[] files, File destination, int level) {
        if (files == null || files.length == 0 || destination == null) return;
        try {
            NativeContentIO.compress(toNativeType(type), files, destination, level);
        }
        catch (Throwable e) {}
    }

    public static boolean extract(Type type, Context context, String assetFile, File destination) {
        return extract(type, context, assetFile, destination, null);
    }

    public static boolean extract(Type type, Context context, String assetFile, File destination, OnExtractFileListener onExtractFileListener) {
        if (context == null || assetFile == null || destination == null) return false;
        int nativeType = toNativeType(type);
        try {
            return NativeContentIO.extractAsset(nativeType, context.getAssets(), assetFile, destination, onExtractFileListener);
        }
        catch (Throwable e) {
            return false;
        }
    }

    public static boolean extract(Type type, Context context, Uri source, File destination) {
        return extract(type, context, source, destination, null);
    }

    public static boolean extract(Type type, Context context, Uri source, File destination, OnExtractFileListener onExtractFileListener) {
        if (context == null || source == null || destination == null) return false;
        try {
            String scheme = source.getScheme();
            if (source.toString().startsWith("/") || scheme == null || scheme.isEmpty() || "file".equalsIgnoreCase(scheme)) {
                String filePath = source.getPath();
                if (filePath == null || filePath.isEmpty()) filePath = source.toString();
                File sourceFile = new File(filePath);
                if (sourceFile.isFile()) {
                    return extract(type, sourceFile, destination, onExtractFileListener);
                }
            }

            String resolvedPath = null;
            try {
                resolvedPath = FileUtils.getFilePathFromUri(source);
            }
            catch (Exception ignored) {}
            if (resolvedPath != null && !resolvedPath.isEmpty()) {
                File sourceFile = new File(resolvedPath);
                if (sourceFile.isFile()) {
                    return extract(type, sourceFile, destination, onExtractFileListener);
                }
            }

            File stagedArchive = stageUriArchive(context, source, type);
            if (stagedArchive == null) return false;
            try {
                return extract(type, stagedArchive, destination, onExtractFileListener);
            }
            finally {
                if (!stagedArchive.delete() && stagedArchive.exists()) {
                    stagedArchive.deleteOnExit();
                }
            }
        }
        catch (FileNotFoundException e) {
            return false;
        }
        catch (Throwable e) {
            return false;
        }
    }

    public static boolean extract(Type type, File source, File destination) {
        return extract(type, source, destination, null);
    }

    public static boolean extract(Type type, File source, File destination, OnExtractFileListener onExtractFileListener) {
        if (source == null || destination == null || !source.isFile()) return false;
        int nativeType = toNativeType(type);
        try {
            return NativeContentIO.extractArchive(nativeType, source, destination, onExtractFileListener);
        }
        catch (Throwable e) {
            return false;
        }
    }

    private static int toNativeType(Type type) {
        return type == Type.XZ ? NativeContentIO.TYPE_XZ : NativeContentIO.TYPE_ZSTD;
    }

    private static File stageUriArchive(Context context, Uri source, Type type) throws IOException {
        File stagingDir = new File(context.getCacheDir(), "native-archive-stage");
        if (!stagingDir.isDirectory() && !stagingDir.mkdirs()) return null;

        File stagedArchive = FileUtils.createTempFile(stagingDir, "archive-" + type.name().toLowerCase(Locale.ROOT));
        try (InputStream inputStream = context.getContentResolver().openInputStream(source)) {
            if (inputStream == null) {
                stagedArchive.delete();
                return null;
            }
            try (BufferedInputStream inStream = new BufferedInputStream(inputStream, StreamUtils.BUFFER_SIZE);
                 BufferedOutputStream outStream = new BufferedOutputStream(new FileOutputStream(stagedArchive), StreamUtils.BUFFER_SIZE)) {
                if (!StreamUtils.copy(inStream, outStream)) {
                    stagedArchive.delete();
                    return null;
                }
            }
        }
        catch (IOException e) {
            stagedArchive.delete();
            throw e;
        }
        return stagedArchive;
    }

    public static long getContentLength(Type type, Context context, String assetFile, File destination) {
        AtomicLong totalSizeRef = new AtomicLong();
        extract(type, context, assetFile, destination, (file, size) -> {
            totalSizeRef.addAndGet(size);
            return null;
        });
        return totalSizeRef.get();
    }

    public static byte[] read(Type type, File source, String localPath) {
        if (source == null || !source.isFile() || localPath == null || localPath.isEmpty()) return null;
        try {
            return NativeContentIO.readFile(toNativeType(type), source, localPath);
        }
        catch (Throwable e) {
            return null;
        }
    }
}