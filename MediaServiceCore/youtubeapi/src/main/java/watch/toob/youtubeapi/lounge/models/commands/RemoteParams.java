package watch.toob.youtubeapi.lounge.models.commands;

import watch.toob.googlecommon.common.converters.jsonpath.JsonPath;

public class RemoteParams {
    private static final String PAIRING_TYPE_MANUAL = "manual";
    private static final String REMOTE_TYPE = "REMOTE_CONTROL";

    @JsonPath("$.id")
    private String mDeviceId;

    @JsonPath("$.name")
    private String mDeviceName;

    @JsonPath("$.pairingType")
    private String mPairingType;

    @JsonPath("$.devices")
    private String mDevices;

    public String getDeviceId() {
        return mDeviceId;
    }

    public String getDeviceName() {
        return mDeviceName;
    }

    public String getPairingType() {
        return mPairingType;
    }

    public boolean hasDevices() {
        return mDevices != null;
    }

    public boolean hasRemoteDevice() {
        return mDevices != null && mDevices.contains(REMOTE_TYPE);
    }

    public boolean isPairedManually() {
        return PAIRING_TYPE_MANUAL.equals(mPairingType);
    }
}
