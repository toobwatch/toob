package watch.toob.common.exoplayer.versions.selector;

import androidx.annotation.Nullable;
import com.google.android.exoplayer2.mediacodec.MediaCodecInfo;
import com.google.android.exoplayer2.mediacodec.MediaCodecSelector;
import com.google.android.exoplayer2.mediacodec.MediaCodecUtil;
import watch.toob.sharedutils.mylogger.Log;
import watch.toob.common.exoplayer.versions.renderer.CustomOverridesRenderersFactory;

import java.util.ArrayList;
import java.util.List;

public class BlacklistMediaCodecSelector implements MediaCodecSelector {
    private static final String TAG = BlacklistMediaCodecSelector.class.getSimpleName();

    private final static String[] ALL_DECODERS = {
            "OMX.google.h264.decoder", "OMX.google.vp9.decoder", "OMX.Nvidia.vp9.decoder",
            "OMX.MTK.VIDEO.DECODER.VP9", "OMX.amlogic.vp9.decoder.awesome", "OMX.amlogic.avc.decoder.awesome",
            "OMX.qcom.video.decoder.avc", "OMX.rk.video_decoder.avc", "OMX.allwinner.video.decoder.avc"
    };
    private final static String[] SW_DECODERS = {"OMX.google"};
    private final static String[] HW_DECODERS = {
            "OMX.amlogic", "OMX.MTK", "OMX.Nvidia", "OMX.qcom", "OMX.rk", "OMX.allwinner",
            "OMX.MS.", "c2.qti.", "c2.mtk.", "c2.rk."
    };

    @Override
    public List<MediaCodecInfo> getDecoderInfos(String mimeType, boolean requiresSecureDecoder, boolean requiresTunnelingDecoder) throws MediaCodecUtil.DecoderQueryException {

        List<MediaCodecInfo> codecInfos = MediaCodecUtil.getDecoderInfos(
                mimeType, requiresSecureDecoder, requiresTunnelingDecoder);
        List<MediaCodecInfo> filteredCodecInfos = new ArrayList<>();
        for (MediaCodecInfo codecInfo: codecInfos) {
            Log.d(TAG, "Checking codec: " + codecInfo);
            boolean blacklisted = false;
            for (String blacklistedDecoder: HW_DECODERS) {
                if (codecInfo != null && codecInfo.name.toLowerCase().startsWith(blacklistedDecoder.toLowerCase())) {
                    Log.d(TAG, "Blacklisting decoder: " + blacklistedDecoder);
                    blacklisted = true;
                    break;
                }
            }
            if (!blacklisted) {
                filteredCodecInfos.add(codecInfo);
            }
        }
        return filteredCodecInfos;
    }

    @Nullable
    @Override
    public MediaCodecInfo getPassthroughDecoderInfo() throws MediaCodecUtil.DecoderQueryException {
        return MediaCodecUtil.getPassthroughDecoderInfo();
    }
}