package watch.toob.youtubeapi.videoinfo;

public final class FormatUrlRefusedException extends RuntimeException {
    public FormatUrlRefusedException(int code) {
        super("Format URL refused: " + code);
    }
}
