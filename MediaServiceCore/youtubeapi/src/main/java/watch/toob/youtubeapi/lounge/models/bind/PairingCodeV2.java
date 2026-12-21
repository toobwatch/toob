package watch.toob.youtubeapi.lounge.models.bind;

import watch.toob.googlecommon.common.converters.regexp.RegExp;
import watch.toob.googlecommon.common.helpers.ServiceHelper;

public class PairingCodeV2 {
    @RegExp({"\"code\"\\s*:\\s*\"?(\\d+)", "^\\s*(\\d+)\\s*$"})
    private String mPairingCode;
    private String mPairingCodeAlt;

    public String getPairingCode() {
        if (mPairingCode == null) {
            return null;
        }

        if (mPairingCodeAlt == null) {
            mPairingCodeAlt = ServiceHelper.insertSeparator(mPairingCode, " ", 3);
        }

        return mPairingCodeAlt;
    }
}
