package watch.toob.youtubeapi.videoinfo;

import androidx.annotation.Nullable;

import watch.toob.mediaserviceinterfaces.data.MediaItemFormatInfo;

import java.io.IOException;

public final class SabrLiveHead {
    @Nullable private static volatile Source sSource;
    public final int headSequenceNumber;
    public final long headTimeMs;
    public final long wallTimeMs;

    public interface Source {
        @Nullable
        SabrLiveHead fetch(String serverAbrStreamingUrl, String videoPlaybackUstreamerConfig, @Nullable String poToken,
                           MediaItemFormatInfo.ClientInfo clientInfo, Format audio, @Nullable Format video) throws IOException;
    }

    public static final class Format {
        public final int itag;
        public final long lastModified;
        @Nullable public final String xtags;
        public final int bitrate;

        public Format(int itag, long lastModified, @Nullable String xtags, int bitrate) {
            this.itag = itag;
            this.lastModified = lastModified;
            this.xtags = xtags;
            this.bitrate = bitrate;
        }
    }

    public SabrLiveHead(int headSequenceNumber, long headTimeMs, long wallTimeMs) {
        this.headSequenceNumber = headSequenceNumber;
        this.headTimeMs = headTimeMs;
        this.wallTimeMs = wallTimeMs;
    }

    public static void setSource(@Nullable Source source) {
        sSource = source;
    }

    @Nullable
    public static Source getSource() {
        return sSource;
    }

    @Override
    public String toString() {
        return "head " + headSequenceNumber + " at " + headTimeMs + " ms";
    }
}
