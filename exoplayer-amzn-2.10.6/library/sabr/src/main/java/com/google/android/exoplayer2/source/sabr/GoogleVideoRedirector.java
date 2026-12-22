package com.google.android.exoplayer2.source.sabr;

import androidx.annotation.Nullable;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;

public final class GoogleVideoRedirector {
    private static final int TIMEOUT_MS = 2_000;
    private static final String HOST_SUFFIX = ".googlevideo.com";

    private GoogleVideoRedirector() {
    }

    @Nullable
    public static String findAlternateUrl(@Nullable String url) {
        String redirectorUrl = GoogleVideoHosts.toRedirectorUrl(url);

        if (redirectorUrl == null) {
            return null;
        }

        HttpURLConnection connection = null;

        try {
            connection = (HttpURLConnection) new URL(redirectorUrl).openConnection();
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout(TIMEOUT_MS);
            connection.setReadTimeout(TIMEOUT_MS);
            int code = connection.getResponseCode();
            return code >= 300 && code < 400 ? acceptAlternate(url, connection.getHeaderField("Location")) : null;
        } catch (IOException | RuntimeException e) {
            return null;
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    @Nullable
    static String acceptAlternate(String url, @Nullable String location) {
        String host = GoogleVideoHosts.getHost(location);

        if (host == null || !location.startsWith("https://") || !host.endsWith(HOST_SUFFIX)
                || host.equalsIgnoreCase(GoogleVideoHosts.REDIRECTOR_HOST) || host.equalsIgnoreCase(GoogleVideoHosts.getHost(url))) {
            return null;
        }

        return location;
    }
}
