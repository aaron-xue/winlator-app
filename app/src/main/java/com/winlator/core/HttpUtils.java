package com.winlator.core;

import android.app.Activity;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.concurrent.atomic.AtomicBoolean;

import okhttp3.Call;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

public abstract class HttpUtils {
    public static void download(final String url, final Callback<String> onDownloadComplete) {
        Request request = new Request.Builder().url(url).build();
        Network.INSTANCE.getClient().newCall(request).enqueue(new okhttp3.Callback() {
            @Override
            public void onFailure(Call call, java.io.IOException e) {
                onDownloadComplete.call(null);
            }

            @Override
            public void onResponse(Call call, Response response) {
                try (Response resp = response) {
                    if (!resp.isSuccessful()) {
                        onDownloadComplete.call(null);
                        return;
                    }
                    ResponseBody body = resp.body();
                    onDownloadComplete.call(body != null ? body.string() : null);
                }
                catch (Exception e) {
                    onDownloadComplete.call(null);
                }
            }
        });
    }

    public static void download(final Activity activity, final String url, final File destination, final Callback<Boolean> onDownloadComplete) {
        final DownloadProgressDialog dialog = new DownloadProgressDialog(activity);
        final AtomicBoolean interruptRef = new AtomicBoolean(false);
        dialog.show(() -> interruptRef.set(true));

        Request request = new Request.Builder().url(url).build();
        Network.INSTANCE.getClient().newCall(request).enqueue(new okhttp3.Callback() {
            @Override
            public void onFailure(Call call, java.io.IOException e) {
                if (destination.isFile()) destination.delete();
                activity.runOnUiThread(() -> {
                    dialog.close();
                    onDownloadComplete.call(false);
                });
            }

            @Override
            public void onResponse(Call call, Response response) {
                try (Response resp = response) {
                    if (!resp.isSuccessful()) {
                        if (destination.isFile()) destination.delete();
                        activity.runOnUiThread(() -> {
                            dialog.close();
                            onDownloadComplete.call(false);
                        });
                        return;
                    }

                    ResponseBody body = resp.body();
                    if (body == null) {
                        if (destination.isFile()) destination.delete();
                        activity.runOnUiThread(() -> {
                            dialog.close();
                            onDownloadComplete.call(false);
                        });
                        return;
                    }

                    long contentLength = body.contentLength();
                    try (InputStream inStream = new BufferedInputStream(body.byteStream(), StreamUtils.BUFFER_SIZE);
                         OutputStream outStream = new FileOutputStream(destination)) {
                        byte[] buffer = new byte[1024];
                        int totalSize = 0;
                        int bytesRead;
                        while ((bytesRead = inStream.read(buffer)) != -1 && !interruptRef.get()) {
                            totalSize += bytesRead;
                            if (contentLength > 0) {
                                final int progress = (int)(((float)totalSize / contentLength) * 100);
                                activity.runOnUiThread(() -> dialog.setProgress(progress));
                            }
                            outStream.write(buffer, 0, bytesRead);
                        }
                    }

                    final boolean success = !interruptRef.get();
                    if (!success && destination.isFile()) destination.delete();
                    activity.runOnUiThread(() -> {
                        dialog.close();
                        onDownloadComplete.call(success);
                    });
                }
                catch (Exception e) {
                    if (destination.isFile()) destination.delete();
                    activity.runOnUiThread(() -> {
                        dialog.close();
                        onDownloadComplete.call(false);
                    });
                }
            }
        });
    }
}