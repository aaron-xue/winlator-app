package com.winlator.core;

import android.app.Activity;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import okhttp3.Call;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

public abstract class HttpUtils {
    private static final int SEGMENT_COUNT = 8;
    private static final int MAX_SEGMENT_RETRIES = 3;
    private static final long SEGMENT_THRESHOLD = 8L * 1024 * 1024; // 8MB

    public static void download(final String url, final Callback<String> onDownloadComplete) {
        download(Collections.singletonList(url), onDownloadComplete);
    }

    public static void download(final List<String> urls, final Callback<String> onDownloadComplete) {
        download(urls, 0, onDownloadComplete);
    }

    private static void download(final List<String> urls, final int index, final Callback<String> onDownloadComplete) {
        if (index >= urls.size()) {
            onDownloadComplete.call(null);
            return;
        }

        Request request = new Request.Builder().url(urls.get(index)).build();
        Network.INSTANCE.getClient().newCall(request).enqueue(new okhttp3.Callback() {
            @Override
            public void onFailure(Call call, java.io.IOException e) {
                download(urls, index + 1, onDownloadComplete);
            }

            @Override
            public void onResponse(Call call, Response response) {
                try (Response resp = response) {
                    if (!resp.isSuccessful()) {
                        download(urls, index + 1, onDownloadComplete);
                        return;
                    }
                    ResponseBody body = resp.body();
                    if (body == null) {
                        download(urls, index + 1, onDownloadComplete);
                        return;
                    }
                    onDownloadComplete.call(body.string());
                }
                catch (Exception e) {
                    download(urls, index + 1, onDownloadComplete);
                }
            }
        });
    }

    public static void download(final Activity activity, final String url, final File destination, final Callback<Boolean> onDownloadComplete) {
        download(activity, Collections.singletonList(url), destination, onDownloadComplete);
    }

    public static void download(final Activity activity, final List<String> urls, final File destination, final Callback<Boolean> onDownloadComplete) {
        final DownloadProgressDialog dialog = new DownloadProgressDialog(activity);
        final AtomicBoolean interruptRef = new AtomicBoolean(false);
        dialog.show(() -> interruptRef.set(true));
        probeAndDownload(activity, urls, 0, destination, dialog, interruptRef, onDownloadComplete);
    }

    // 下载前先探测候选源：用 Range 请求确认连通性、Range 支持与总大小，
    // 大于阈值且支持 Range 时走多线程分段下载，否则退回单连接下载
    private static void probeAndDownload(final Activity activity, final List<String> urls, final int index, final File destination,
                                         final DownloadProgressDialog dialog, final AtomicBoolean interruptRef, final Callback<Boolean> onDownloadComplete) {
        if (interruptRef.get()) {
            finish(activity, dialog, destination, false, onDownloadComplete);
            return;
        }
        if (index >= urls.size()) {
            // 全部源探测失败，仍从第一个源开始下载（下载内部会逐源回退）
            download(activity, urls, 0, destination, dialog, interruptRef, onDownloadComplete);
            return;
        }

        Request probeRequest = new Request.Builder().url(urls.get(index)).header("Range", "bytes=0-0").build();
        Network.INSTANCE.getProbeClient().newCall(probeRequest).enqueue(new okhttp3.Callback() {
            @Override
            public void onFailure(Call call, java.io.IOException e) {
                probeAndDownload(activity, urls, index + 1, destination, dialog, interruptRef, onDownloadComplete);
            }

            @Override
            public void onResponse(Call call, Response response) {
                try (Response resp = response) {
                    if (interruptRef.get()) {
                        finish(activity, dialog, destination, false, onDownloadComplete);
                        return;
                    }

                    if (resp.code() == 206) {
                        long total = resolveContentLength(resp, 0L);
                        if (total > SEGMENT_THRESHOLD) {
                            downloadSegmented(activity, urls, index, destination, dialog, interruptRef, total, onDownloadComplete);
                            return;
                        }
                    }

                    // 不支持 Range 或文件较小：退回单连接下载
                    download(activity, urls, index, destination, dialog, interruptRef, onDownloadComplete);
                }
                catch (Exception e) {
                    probeAndDownload(activity, urls, index + 1, destination, dialog, interruptRef, onDownloadComplete);
                }
            }
        });
    }

    private static void download(final Activity activity, final List<String> urls, final int index, final File destination,
                                 final DownloadProgressDialog dialog, final AtomicBoolean interruptRef, final Callback<Boolean> onDownloadComplete) {
        if (interruptRef.get()) {
            finish(activity, dialog, destination, false, onDownloadComplete);
            return;
        }
        if (index >= urls.size()) {
            finish(activity, dialog, destination, false, onDownloadComplete);
            return;
        }

        final String url = urls.get(index);
        final long existing = destination.isFile() ? destination.length() : 0L;
        final Request.Builder builder = new Request.Builder().url(url);
        if (existing > 0) builder.header("Range", "bytes=" + existing + "-");

        Network.INSTANCE.getClient().newCall(builder.build()).enqueue(new okhttp3.Callback() {
            @Override
            public void onFailure(Call call, java.io.IOException e) {
                download(activity, urls, index + 1, destination, dialog, interruptRef, onDownloadComplete);
            }

            @Override
            public void onResponse(Call call, Response response) {
                try (Response resp = response) {
                    if (resp.code() == 416) { // 已下载完整
                        activity.runOnUiThread(() -> {
                            dialog.close();
                            onDownloadComplete.call(true);
                        });
                        return;
                    }
                    if (resp.code() != 200 && resp.code() != 206) {
                        download(activity, urls, index + 1, destination, dialog, interruptRef, onDownloadComplete);
                        return;
                    }

                    ResponseBody body = resp.body();
                    if (body == null) {
                        download(activity, urls, index + 1, destination, dialog, interruptRef, onDownloadComplete);
                        return;
                    }

                    final boolean append = resp.code() == 206;
                    final long contentLength = resolveContentLength(resp, existing);

                    try (InputStream inStream = new BufferedInputStream(body.byteStream(), StreamUtils.BUFFER_SIZE);
                         OutputStream outStream = new FileOutputStream(destination, append)) {
                        byte[] buffer = new byte[StreamUtils.BUFFER_SIZE];
                        long totalSize = append ? existing : 0L;
                        int lastProgress = -1;
                        long lastBytesUpdate = 0L;
                        int bytesRead;
                        if (contentLength <= 0) {
                            activity.runOnUiThread(() -> {
                                dialog.setIndeterminate(true);
                                dialog.setProgressText(StringUtils.formatBytes(existing));
                            });
                        }
                        while ((bytesRead = inStream.read(buffer)) != -1 && !interruptRef.get()) {
                            totalSize += bytesRead;
                            if (contentLength > 0) {
                                final int progress = (int)((totalSize * 100) / contentLength);
                                if (progress != lastProgress) {
                                    lastProgress = progress;
                                    final int p = progress;
                                    activity.runOnUiThread(() -> dialog.setProgress(p));
                                }
                            }
                            else if (totalSize - lastBytesUpdate >= 200 * 1024) {
                                lastBytesUpdate = totalSize;
                                final String downloadedText = StringUtils.formatBytes(totalSize);
                                activity.runOnUiThread(() -> dialog.setProgressText(downloadedText));
                            }
                            outStream.write(buffer, 0, bytesRead);
                        }
                    }

                    if (!interruptRef.get()) {
                        activity.runOnUiThread(() -> {
                            dialog.close();
                            onDownloadComplete.call(true);
                        });
                    }
                    else {
                        finish(activity, dialog, destination, false, onDownloadComplete);
                    }
                }
                catch (Exception e) {
                    download(activity, urls, index + 1, destination, dialog, interruptRef, onDownloadComplete);
                }
            }
        });
    }

    private static void downloadSegmented(final Activity activity, final List<String> urls, final int sourceIndex, final File destination,
                                          final DownloadProgressDialog dialog, final AtomicBoolean interruptRef, final long total, final Callback<Boolean> onDownloadComplete) {
        final File parent = destination.getParentFile();
        if (parent == null) {
            download(activity, urls, sourceIndex, destination, dialog, interruptRef, onDownloadComplete);
            return;
        }
        if (!parent.isDirectory()) parent.mkdirs();

        final long chunk = (total + SEGMENT_COUNT - 1) / SEGMENT_COUNT;
        final int count = Math.max(1, (int) ((total + chunk - 1) / chunk));

        final List<String> sources = new ArrayList<>(urls.subList(sourceIndex, urls.size()));
        if (sources.isEmpty()) sources.add(urls.get(urls.size() - 1));

        final AtomicInteger failures = new AtomicInteger(0);
        final CountDownLatch latch = new CountDownLatch(count);

        activity.runOnUiThread(() -> {
            dialog.setIndeterminate(false);
            dialog.setProgress(0);
        });

        final ExecutorService executor = Executors.newFixedThreadPool(SEGMENT_COUNT);
        for (int i = 0; i < count; i++) {
            final int idx = i;
            final long start = i * chunk;
            final long end = Math.min(start + chunk - 1, total - 1);
            final File segFile = new File(parent, destination.getName() + ".seg" + idx);
            executor.execute(() -> {
                boolean ok = false;
                try {
                    ok = downloadSegment(segFile, sources, start, end, interruptRef);
                }
                catch (Exception ignored) {}
                if (!ok) failures.incrementAndGet();
                latch.countDown();
            });
        }

        final AtomicBoolean progressDone = new AtomicBoolean(false);
        Thread progressThread = new Thread(() -> {
            int lastProgress = -1;
            while (!progressDone.get()) {
                try {
                    Thread.sleep(200);
                }
                catch (InterruptedException ignored) {
                    break;
                }
                final int progress = (int) (sumSegmentSizes(destination, count) * 100 / total);
                if (progress != lastProgress) {
                    lastProgress = progress;
                    final int p = progress;
                    activity.runOnUiThread(() -> dialog.setProgress(p));
                }
                if (interruptRef.get()) break;
            }
        });
        progressThread.start();

        new Thread(() -> {
            try {
                latch.await();
            }
            catch (InterruptedException ignored) {}
            progressDone.set(true);
            try {
                progressThread.join(1000);
            }
            catch (InterruptedException ignored) {}
            executor.shutdownNow();

            if (interruptRef.get()) {
                cleanupSegments(destination, count);
                finish(activity, dialog, destination, false, onDownloadComplete);
                return;
            }

            if (failures.get() > 0) {
                cleanupSegments(destination, count);
                download(activity, urls, sourceIndex, destination, dialog, interruptRef, onDownloadComplete);
                return;
            }

            if (assembleSegments(destination, count)) {
                activity.runOnUiThread(() -> {
                    dialog.close();
                    onDownloadComplete.call(true);
                });
            }
            else {
                cleanupSegments(destination, count);
                download(activity, urls, sourceIndex, destination, dialog, interruptRef, onDownloadComplete);
            }
        }).start();
    }

    private static boolean downloadSegment(final File segFile, final List<String> sources, final long start, final long end, final AtomicBoolean interruptRef) {
        final long expected = end - start + 1;
        if (segFile.isFile() && segFile.length() >= expected) return true;

        final int maxAttempts = Math.max(sources.size() * 2, MAX_SEGMENT_RETRIES);
        for (int attempt = 0; attempt < maxAttempts; attempt++) {
            if (interruptRef.get()) return false;
            if (segFile.isFile() && segFile.length() >= expected) return true;

            final long offset = segFile.isFile() ? segFile.length() : 0L;
            final long resumeStart = start + offset;
            if (resumeStart > end) return true;

            final String url = sources.get(attempt % sources.size());
            Request request = new Request.Builder().url(url).header("Range", "bytes=" + resumeStart + "-" + end).build();
            Call call = Network.INSTANCE.getClient().newCall(request);
            try (Response response = call.execute()) {
                if (response.code() == 416) return true;
                if (response.code() != 206) continue;

                ResponseBody body = response.body();
                if (body == null) continue;

                try (InputStream in = new BufferedInputStream(body.byteStream(), StreamUtils.BUFFER_SIZE);
                     OutputStream out = new FileOutputStream(segFile, true)) {
                    byte[] buffer = new byte[StreamUtils.BUFFER_SIZE];
                    int read;
                    while ((read = in.read(buffer)) != -1 && !interruptRef.get()) {
                        out.write(buffer, 0, read);
                    }
                }

                if (interruptRef.get()) return false;
                if (segFile.isFile() && segFile.length() >= expected) return true;
            }
            catch (Exception ignored) {}
        }
        return false;
    }

    private static long sumSegmentSizes(final File destination, final int count) {
        final File parent = destination.getParentFile();
        long sum = 0;
        for (int i = 0; i < count; i++) {
            File segFile = new File(parent, destination.getName() + ".seg" + i);
            if (segFile.isFile()) sum += segFile.length();
        }
        return sum;
    }

    private static void cleanupSegments(final File destination, final int count) {
        final File parent = destination.getParentFile();
        for (int i = 0; i < count; i++) {
            new File(parent, destination.getName() + ".seg" + i).delete();
        }
    }

    private static boolean assembleSegments(final File destination, final int count) {
        final File parent = destination.getParentFile();
        final File staging = new File(parent, destination.getName() + ".part");
        try {
            for (int i = 0; i < count; i++) {
                if (!new File(parent, destination.getName() + ".seg" + i).isFile()) return false;
            }

            byte[] buffer = new byte[StreamUtils.BUFFER_SIZE];
            try (OutputStream out = new FileOutputStream(staging)) {
                for (int i = 0; i < count; i++) {
                    File segFile = new File(parent, destination.getName() + ".seg" + i);
                    try (InputStream in = new BufferedInputStream(new FileInputStream(segFile), StreamUtils.BUFFER_SIZE)) {
                        int read;
                        while ((read = in.read(buffer)) != -1) out.write(buffer, 0, read);
                    }
                }
            }

            if (destination.isFile()) destination.delete();
            if (!staging.renameTo(destination)) return false;
            cleanupSegments(destination, count);
            return true;
        }
        catch (Exception e) {
            staging.delete();
            return false;
        }
    }

    private static long resolveContentLength(Response resp, long existing) {
        ResponseBody body = resp.body();
        long bodyLength = body != null ? body.contentLength() : -1;

        String contentRange = resp.header("Content-Range");
        if (contentRange != null) {
            int slash = contentRange.lastIndexOf('/');
            if (slash >= 0 && slash + 1 < contentRange.length()) {
                String totalStr = contentRange.substring(slash + 1).trim();
                if (!"*".equals(totalStr)) {
                    try {
                        return Long.parseLong(totalStr);
                    }
                    catch (NumberFormatException ignored) {}
                }
            }
        }

        if (resp.code() == 206 && bodyLength >= 0) return existing + bodyLength;

        if (bodyLength >= 0) return bodyLength;

        String etag = resp.header("ETag");
        if (etag != null) {
            try {
                String hex = etag.replace("W/", "").replace("\"", "");
                int dash = hex.indexOf('-');
                if (dash > 0) return Long.parseLong(hex.substring(0, dash), 16);
            }
            catch (Exception ignored) {}
        }

        return -1;
    }

    private static void finish(final Activity activity, final DownloadProgressDialog dialog, final File destination, final boolean success, final Callback<Boolean> onDownloadComplete) {
        if (!success && destination.isFile()) destination.delete();
        activity.runOnUiThread(() -> {
            dialog.close();
            onDownloadComplete.call(success);
        });
    }
}