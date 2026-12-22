package com.google.android.exoplayer2.source.sabr;

import android.net.Uri;

import androidx.annotation.Nullable;

import com.google.android.exoplayer2.source.sabr.manifest.SabrManifest;
import com.google.android.exoplayer2.upstream.DataSource;
import com.google.android.exoplayer2.upstream.DataSpec;
import com.google.android.exoplayer2.upstream.TransferListener;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.util.List;
import java.util.Map;

final class StallAwareDataSource implements DataSource {
    private final DataSource upstream;
    private final SabrManifest manifest;
    @Nullable private String url;

    StallAwareDataSource(DataSource upstream, SabrManifest manifest) {
        this.upstream = upstream;
        this.manifest = manifest;
    }

    @Override
    public void addTransferListener(TransferListener transferListener) {
        upstream.addTransferListener(transferListener);
    }

    @Override
    public long open(DataSpec dataSpec) throws IOException {
        url = dataSpec.uri.toString();

        try {
            return upstream.open(dataSpec);
        } catch (IOException e) {
            findAlternateIfStalled(e);
            throw e;
        }
    }

    @Override
    public int read(byte[] buffer, int offset, int readLength) throws IOException {
        try {
            return upstream.read(buffer, offset, readLength);
        } catch (IOException e) {
            findAlternateIfStalled(e);
            throw e;
        }
    }

    @Nullable
    @Override
    public Uri getUri() {
        return upstream.getUri();
    }

    @Override
    public Map<String, List<String>> getResponseHeaders() {
        return upstream.getResponseHeaders();
    }

    @Override
    public void close() throws IOException {
        upstream.close();
    }

    private void findAlternateIfStalled(IOException error) {
        if (DefaultSabrChunkSource.hasCause(error, SocketTimeoutException.class) && ValidatedNetwork.isAvailable()) {
            manifest.findAlternateCdn(url);
        }
    }
}
