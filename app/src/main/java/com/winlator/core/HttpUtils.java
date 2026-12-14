package com.winlator.core;

import android.app.Activity;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import okhttp3.Call;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

public abstract class HttpUtils {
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

    // 下载前先探测候选源连通性，优先从第一个可达源开始下载，快速切换可用源，避免长时间 loading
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

        Request headRequest = new Request.Builder().url(urls.get(index)).head().build();
        Network.INSTANCE.getProbeClient().newCall(headRequest).enqueue(new okhttp3.Callback() {
            @Override
            public void onFailure(Call call, java.io.IOException e) {
                probeAndDownload(activity, urls, index + 1, destination, dialog, interruptRef, onDownloadComplete);
            }

            @Override
            public void onResponse(Call call, Response response) {
                boolean reachable = response.isSuccessful();
                response.close();
                if (reachable) {
                    download(activity, urls, index, destination, dialog, interruptRef, onDownloadComplete);
                }
                else {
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