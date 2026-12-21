package watch.toob.youtubeapi.actions.models;

import watch.toob.googlecommon.common.converters.jsonpath.JsonPath;

public class ActionResult {
    @JsonPath("$.responseContext.serviceTrackingParams[0].service")
    private String mTrackingParams;

    @JsonPath("$.responseContext.visitorData")
    private String mVisitorData;
}
